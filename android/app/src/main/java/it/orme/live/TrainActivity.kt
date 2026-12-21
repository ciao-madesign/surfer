package it.orme.live

import android.Manifest
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Ingresso «Allenamento / Escursione»: una persona che si fa seguire.
 * Schermate: scelta della modalità → nome (+ GPX, + rientro previsto) → consenso → condivisione attiva → termina.
 */
class TrainActivity : BaseActivity() {
    private val io = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private val RC_GPX = 11; private val RC_SAVE = 12; private val RC_PERM = 13

    private var kind = Outing.TRAINING
    private var name = ""
    private var returnAt: Long? = null
    private var course: JSONArray? = null
    private var courseFile = ""
    private var outing: Outing? = null
    private var screen = "choice"
    private var error = ""
    private var lastRefresh = 0L
    private var warnDismissed = false
    private var extendedMsg = ""
    private var busy = false

    // viste che si aggiornano ogni 2 secondi nella schermata attiva
    private var statusView: TextView? = null
    private var endsView: TextView? = null
    private var batteryView: TextView? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setupScreen()
        Role.set(this, Role.TRAIN)
        outing = Outing.load(this)
        val o = outing
        if (o != null && o.expiresAt > System.currentTimeMillis()) {
            kind = o.kind; name = o.name
            if (!TrackingService.running) { TrackingService.message = null; TrackingService.start(this) }
            show("active")
        } else { if (o != null) Outing.clear(this); outing = null; show("choice") }
        tick()
    }

    override fun onDestroy() { ui.removeCallbacksAndMessages(null); io.shutdown(); super.onDestroy() }

    // ---------- schermate ----------
    private fun show(s: String) {
        screen = s; statusView = null; endsView = null; batteryView = null
        while (root.childCount > 1) root.removeViewAt(1)
        when (s) {
            "choice" -> choice()
            "form" -> form()
            "consent" -> consent()
            "active" -> active()
            "done" -> done()
        }
        if (error.isNotEmpty() && s != "active") tv(error, 14f, R.color.error).add(12)
    }

    private fun choice() {
        tv(getString(R.string.role_train), 30f, R.color.ink, 600).add(18)
        mode(R.string.train_workout, R.string.train_workout_desc) { kind = Outing.TRAINING; error = ""; show("form") }.add(12)
        mode(R.string.train_hike, R.string.train_hike_desc) { kind = Outing.HIKE; error = ""; show("form") }.add(12)
        tv(getString(R.string.train_warning), 13f, R.color.muted).add(18)
        btn(getString(R.string.change_role), 1) { changeRole() }.add(10)
    }

    private fun mode(title: Int, desc: Int, f: () -> Unit): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; isClickable = true
        setPadding(dp(18), dp(18), dp(18), dp(18)); background = box(col(R.color.card), col(R.color.border), 12)
        addView(tv(getString(title), 20f, R.color.ink, 600))
        addView(tv(getString(desc), 14f, R.color.muted).apply { setPadding(0, dp(6), 0, 0) })
        setOnClickListener { f() }
    }

    private fun form() {
        val hike = kind == Outing.HIKE
        tv(getString(if (hike) R.string.train_hike else R.string.train_title), 30f, R.color.ink, 600).add(18)
        val nameBox = EditText(this).apply {
            hint = getString(if (hike) R.string.hike_name_hint else R.string.train_name_hint); setText(name); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            font(); textSize = 16f; setTextColor(col(R.color.ink)); setHintTextColor(col(R.color.faint)); setSingleLine(true)
            setPadding(dp(14), dp(12), dp(14), dp(12)); background = box(col(R.color.panel), col(R.color.border))
        }.add(16)
        btn(getString(R.string.train_gpx) + if (courseFile.isNotEmpty()) " · $courseFile" else "", 1) { name = nameBox.text.toString(); pickGpx() }.add(12)
        if (hike) {
            val hh = returnAt?.let { " · " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it)) } ?: ""
            btn(getString(R.string.hike_return) + hh, 1) { name = nameBox.text.toString(); pickReturn() }.add(10)
            tv(getString(R.string.hike_return_note), 13f, R.color.faint).add(6)
        }
        btn(getString(R.string.continue_btn), 0) {
            name = nameBox.text.toString().trim()
            if (name.isEmpty()) { nameBox.requestFocus(); return@btn }
            error = ""; show("consent")
        }.add(20)
        btn(getString(R.string.cancel), 1) { error = ""; show("choice") }.add(10)
    }

    private fun consent() {
        tv(getString(R.string.consent_title), 30f, R.color.ink, 600).add(18)
        card(tv(getString(R.string.consent_body), 14f)).add(14)
        val go = btn(getString(R.string.start_btn), 0) { startOuting() }
        val c1 = CheckBox(this); val c2 = CheckBox(this)
        fun upd() { val ok = c1.isChecked && c2.isChecked && !busy; go.isEnabled = ok; go.alpha = if (ok) 1f else 0.4f }
        for ((c, t) in listOf(c1 to R.string.consent_check1, c2 to R.string.consent_check2)) {
            c.apply { text = getString(t); textSize = 14f; font(); setTextColor(col(R.color.muted)); setOnCheckedChangeListener { _, _ -> upd() } }.add(8)
        }
        go.add(14); upd()
        btn(getString(R.string.cancel), 1) { error = ""; show("form") }.add(10)
    }

    private fun active() {
        val o = outing ?: return show("choice")
        tv(o.name, 30f, R.color.ink, 600).add(18)
        statusView = tv("", 16f, R.color.ink).add(6)
        endsView = tv("", 14f, R.color.muted).add(4)
        if (o.isHike) batteryView = tv("", 14f, R.color.muted).add(2)
        card(tv(getString(R.string.share_hint) + "\n\n" + o.viewUrl, 14f).apply { typeface = mono; setLineSpacing(0f, 1.3f) }).add(16)
        btn(getString(R.string.share_btn), 0) { share(o) }.add(12)
        btn(getString(R.string.copy_btn), 1) { copy(o) }.add(10)
        btn(getString(R.string.new_link), 1) { confirmNewLink(o) }.add(10)
        val warn = o.expiresAt - System.currentTimeMillis() <= 30 * 60_000L && !warnDismissed
        if (warn) {
            tv(getString(R.string.warn30), 15f, R.color.warn, 600).add(18)
            btn(getString(R.string.extend_btn), 0) { doExtend(o) }.add(8)
            btn(getString(R.string.let_end), 1) { warnDismissed = true; show("active") }.add(8)
        }
        if (extendedMsg.isNotEmpty()) tv(extendedMsg, 14f, R.color.teal).add(10)
        if (error.isNotEmpty()) tv(error, 14f, R.color.error).add(10)
        btn(getString(R.string.end_btn), 2) { confirmEnd(o) }.add(24)
        tv(getString(R.string.train_warning), 13f, R.color.faint).add(16)
        refreshLive()
    }

    private fun done() {
        tv(getString(R.string.outing_ended), 20f, R.color.ink, 600).add(24)
        btn(getString(R.string.change_role), 1) { changeRole() }.add(24)
    }

    // ---------- aggiornamento periodico ----------
    private fun tick() {
        if (screen == "active") {
            refreshLive()
            val o = outing
            if (o != null && System.currentTimeMillis() - lastRefresh > 60_000) { lastRefresh = System.currentTimeMillis(); syncServer(o) }
        }
        ui.postDelayed({ tick() }, 2000)
    }

    private fun refreshLive() {
        val o = outing ?: return
        val left = o.expiresAt - System.currentTimeMillis()
        if (left <= 0) { gone(); return }
        val up = TrackingService.uploader(this)
        statusView?.text = when {
            !gpsOn() -> getString(R.string.outing_no_gps)
            TrackingService.noGps -> getString(R.string.outing_no_gps)
            up.lastError == "Connessione assente" -> getString(R.string.outing_no_net)
            else -> getString(R.string.sharing_active)
        }
        val h = left / 3600_000; val m = (left / 60_000) % 60
        endsView?.text = getString(R.string.ends_in, if (h > 0) "$h h $m min" else "$m min")
        batteryView?.text = batteryPct()?.let { getString(R.string.battery_fmt, it) } ?: ""
        TrackingService.message?.let { if (!TrackingService.running) { gone() } }
        if (!warnDismissed && left <= 30 * 60_000L && root.childCount > 0 && screen == "active" && root.indexOfChild(statusView) >= 0) {
            // compare l'avviso dei 30 minuti
            if ((0 until root.childCount).none { (root.getChildAt(it) as? TextView)?.text == getString(R.string.warn30) }) show("active")
        }
    }

    private fun batteryPct(): Int? = getSystemService(android.os.BatteryManager::class.java).getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 }

    /** Scadenza aggiornata dal server; se l'uscita non esiste più, si chiude. */
    private fun syncServer(o: Outing) = io.execute {
        val (r, fresh) = Outing.refresh(o)
        ui.post {
            when {
                fresh != null -> { outing = fresh; Outing.save(this, fresh) }
                r.code == 401 || r.code == 404 || r.code == 410 -> gone()
            }
        }
    }

    /** L'uscita è scaduta o cancellata altrove: ferma tutto, cancella lo stato locale. */
    private fun gone() {
        if (screen == "done") return
        TrackingService.stop(this); TrackingService.uploader(this).discard(); Outing.clear(this); outing = null
        error = getString(R.string.outing_gone); show("choice")
    }

    // ---------- azioni ----------
    private fun gpsOn() = getSystemService(android.location.LocationManager::class.java).isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)

    private fun startOuting() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION) +
                (if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray<String>()), RC_PERM)
            return
        }
        if (!gpsOn()) { error = getString(R.string.err_gps_off); show("consent"); startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); return }
        error = ""; busy = true; show("consent")
        io.execute {
            val (r, o) = Outing.create(kind, name, returnAt, course)
            ui.post {
                busy = false
                if (o != null) {
                    Outing.save(this, o); outing = o; warnDismissed = false; extendedMsg = ""
                    TrackingService.uploader(this).discard()
                    TrackingService.message = null; TrackingService.start(this); show("active")
                } else { error = r.body?.optString("error")?.takeIf { it.isNotEmpty() } ?: getString(R.string.err_connect); show("consent") }
            }
        }
    }

    override fun onRequestPermissionsResult(rc: Int, perms: Array<out String>, res: IntArray) {
        if (rc != RC_PERM) return
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) startOuting()
        else {
            error = getString(R.string.err_no_perm); show("consent")
            if (!shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION))
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun pickGpx() = startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), RC_GPX)

    private fun pickReturn() {
        val c = Calendar.getInstance()
        TimePickerDialog(this, { _, h, m ->
            val t = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            if (t.timeInMillis < System.currentTimeMillis()) t.add(Calendar.DAY_OF_YEAR, 1)
            returnAt = t.timeInMillis; show("form")
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
    }

    private fun share(o: Outing) = startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, o.viewUrl), getString(R.string.share_btn)))

    private fun copy(o: Outing) { getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Orme", o.viewUrl)) }

    private fun confirmNewLink(o: Outing) {
        AlertDialog.Builder(this).setMessage(getString(R.string.new_link_confirm))
            .setPositiveButton(getString(R.string.new_link)) { _, _ ->
                io.execute {
                    val (r, link) = Outing.newLink(o)
                    ui.post { if (link != null) { val n = o.copy(viewUrl = link); outing = n; Outing.save(this, n); error = ""; show("active") } else { error = getString(R.string.err_connect); show("active") } }
                }
            }.setNegativeButton(getString(R.string.cancel), null).show()
    }

    private fun doExtend(o: Outing) {
        io.execute {
            val (r, fresh) = Outing.extend(o)
            ui.post {
                if (fresh != null) {
                    outing = fresh; Outing.save(this, fresh); warnDismissed = false; error = ""
                    extendedMsg = getString(R.string.extended, SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(fresh.expiresAt)))
                } else error = r.body?.optString("error")?.takeIf { it.isNotEmpty() } ?: getString(R.string.err_connect)
                show("active")
            }
        }
    }

    private fun confirmEnd(o: Outing) {
        AlertDialog.Builder(this).setTitle(getString(R.string.end_title)).setMessage(getString(R.string.end_body))
            .setPositiveButton(getString(R.string.end_confirm)) { _, _ -> if (Outing.hasTrack(this)) askSave(o) else finishEnd(o) }
            .setNegativeButton(getString(R.string.cancel), null).show()
    }

    private fun askSave(o: Outing) {
        AlertDialog.Builder(this).setMessage(getString(R.string.save_q)).setCancelable(false)
            .setPositiveButton(getString(R.string.save_gpx)) { _, _ ->
                startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/gpx+xml")
                    .putExtra(Intent.EXTRA_TITLE, o.name.replace(Regex("[^A-Za-z0-9À-ÿ _-]"), "").ifBlank { "orme" } + ".gpx"), RC_SAVE)
            }
            .setNegativeButton(getString(R.string.no_thanks)) { _, _ -> finishEnd(o) }.show()
    }

    /** Ferma il GPS, cancella tutto sul server e sul telefono. Se la rete manca resta attivo, così nulla va perso. */
    private fun finishEnd(o: Outing) {
        io.execute {
            val r = Outing.end(o)
            ui.post {
                if (r.code == 200 || r.code == 401 || r.code == 404 || r.code == 410) {
                    TrackingService.stop(this); TrackingService.uploader(this).discard(); Outing.clear(this); outing = null; error = ""; show("done")
                } else { error = getString(R.string.err_connect); show("active") }
            }
        }
    }

    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        val uri = data?.data
        when (rc) {
            RC_GPX -> if (res == RESULT_OK && uri != null) {
                io.execute {
                    val text = try { contentResolver.openInputStream(uri)?.bufferedReader()?.readText() } catch (e: Exception) { null }
                    val pts = text?.let { Outing.parseGpx(it) }
                    val label = try { contentResolver.query(uri, null, null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null } } catch (e: Exception) { null }
                    ui.post { if (pts != null) { course = pts; courseFile = label ?: "GPX"; error = "" } else error = getString(R.string.err_gpx); show("form") }
                }
            }
            RC_SAVE -> {
                val o = outing ?: return
                if (res == RESULT_OK && uri != null) io.execute {
                    try { contentResolver.openOutputStream(uri)?.use { it.write(Outing.gpx(this, o.name).toByteArray()) } } catch (_: Exception) {}
                    ui.post { finishEnd(o) }
                } else askSave(o)   // salvataggio annullato: si chiede di nuovo, nulla viene cancellato
            }
        }
    }
}
