package it.orme.live

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Un'uscita (allenamento o escursione): una sola persona che si fa seguire. Stato salvato sul telefono + chiamate al server. */
data class Outing(val kind: String, val name: String, val server: String, val token: String, val viewUrl: String, val expiresAt: Long, val returnAt: Long?) {
    val isHike get() = kind == "hike"
    fun pairing() = Pairing(server, token, name)

    companion object {
        const val TRAINING = "training"
        const val HIKE = "hike"
        // Valori fissi (decisione del progetto, per contenere i costi): un punto ogni…, invio ogni…
        fun recordMs(kind: String) = if (kind == HIKE) 60_000L else 10_000L
        fun sendMs(kind: String) = if (kind == HIKE) 120_000L else 30_000L

        private fun prefs(c: Context) = c.getSharedPreferences("outing", Context.MODE_PRIVATE)
        fun load(c: Context): Outing? = prefs(c).run {
            val t = getString("t", null) ?: return null
            Outing(getString("k", TRAINING)!!, getString("n", "")!!, getString("u", "")!!, t, getString("v", "")!!, getLong("e", 0), if (contains("r")) getLong("r", 0) else null)
        }
        fun save(c: Context, o: Outing?) = prefs(c).edit().apply {
            clear(); if (o != null) { putString("k", o.kind); putString("n", o.name); putString("u", o.server); putString("t", o.token); putString("v", o.viewUrl); putLong("e", o.expiresAt); o.returnAt?.let { putLong("r", it) } }
        }.apply()
        fun clear(c: Context) { save(c, null); track(c).delete() }

        // ---- copia locale del percorso (per «Salva GPX») ----
        private fun track(c: Context) = File(c.filesDir, "outing_track.csv")
        fun appendTrack(c: Context, t: Long, lat: Double, lon: Double, ele: Double?) {
            try { track(c).appendText("$t,$lat,$lon,${ele ?: ""}\n") } catch (_: Exception) {}
        }
        fun hasTrack(c: Context) = track(c).let { it.exists() && it.length() > 0 }
        fun gpx(c: Context, name: String): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8"?>""" + "\n" +
                """<gpx version="1.1" creator="Orme" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>${name.replace("&", "&amp;").replace("<", "&lt;")}</name><trkseg>""" + "\n")
            try { track(c).forEachLine { l ->
                val f = l.split(','); if (f.size >= 4) sb.append("<trkpt lat=\"${f[1]}\" lon=\"${f[2]}\">").append(if (f[3].isNotEmpty()) "<ele>${f[3]}</ele>" else "")
                    .append("<time>${fmt.format(Date(f[0].toLong()))}</time></trkpt>\n")
            } } catch (_: Exception) {}
            return sb.append("</trkseg></trk></gpx>\n").toString()
        }

        // ---- percorso GPX scelto dall'utente (facoltativo): max 5000 punti, come accetta il server ----
        fun parseGpx(text: String): JSONArray? = try {
            val p = android.util.Xml.newPullParser(); p.setInput(java.io.StringReader(text))
            val pts = ArrayList<DoubleArray>(); var lat = 0.0; var lon = 0.0; var ele = 0.0; var inPt = false; var inEle = false
            var ev = p.eventType
            while (ev != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    org.xmlpull.v1.XmlPullParser.START_TAG -> when (p.name) {
                        "trkpt", "rtept" -> { inPt = true; lat = p.getAttributeValue(null, "lat").toDouble(); lon = p.getAttributeValue(null, "lon").toDouble(); ele = 0.0 }
                        "ele" -> inEle = inPt
                    }
                    org.xmlpull.v1.XmlPullParser.TEXT -> if (inEle) ele = p.text.trim().toDoubleOrNull() ?: 0.0
                    org.xmlpull.v1.XmlPullParser.END_TAG -> when (p.name) {
                        "ele" -> inEle = false
                        "trkpt", "rtept" -> { pts.add(doubleArrayOf(lat, lon, ele)); inPt = false }
                    }
                }
                ev = p.next()
            }
            if (pts.size < 2) null else {
                val step = Math.ceil(pts.size / 5000.0).toInt().coerceAtLeast(1)
                val out = JSONArray()
                pts.forEachIndexed { i, a -> if (i % step == 0 || i == pts.size - 1) out.put(JSONArray().put(a[0]).put(a[1]).put(a[2])) }
                out
            }
        } catch (e: Exception) { null }

        // ---- chiamate al server (fuori dal thread principale) ----
        class Reply(val code: Int, val body: JSONObject?)
        private fun call(server: String, token: String?, method: String, path: String, body: JSONObject? = null): Reply = try {
            val c = URL(server + path).openConnection() as HttpURLConnection
            c.requestMethod = method; c.connectTimeout = 15000; c.readTimeout = 25000
            if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) { c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(body.toString().toByteArray()) } }
            val code = c.responseCode
            val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: ""
            c.disconnect(); Reply(code, try { JSONObject(text) } catch (_: Exception) { null })
        } catch (e: Exception) { Reply(0, null) }   // 0 = rete assente

        private fun fromReply(r: JSONObject, server: String, prev: Outing?): Outing? = try {
            val a = r.getJSONObject("activity")
            Outing(a.optString("kind", prev?.kind ?: TRAINING), a.optString("name", prev?.name ?: ""), server, r.optString("deviceToken", prev?.token ?: ""),
                r.optString("viewPath", "").let { if (it.isNotEmpty()) "$server$it" else prev?.viewUrl ?: "" }, a.optLong("expiresAt", prev?.expiresAt ?: 0),
                if (a.isNull("returnAt")) null else a.optLong("returnAt"))
        } catch (e: Exception) { null }

        fun create(kind: String, name: String, returnAt: Long?, course: JSONArray?): Pair<Reply, Outing?> {
            val b = JSONObject().put("kind", kind).put("name", name).put("accept", true).put("ageOk", true)
            if (returnAt != null) b.put("returnAt", returnAt)
            if (course != null) b.put("course", JSONObject().put("points", course))
            val r = call(Config.SERVER, null, "POST", "/api/activity", b)
            return r to r.body?.takeIf { r.code == 200 }?.let { fromReply(it, Config.SERVER, null) }
        }
        /** Stato aggiornato: la scadenza può cambiare con «Prolunga». 404/401/410 = l'uscita non esiste più. */
        fun refresh(o: Outing): Pair<Reply, Outing?> {
            val r = call(o.server, o.token, "GET", "/api/activity")
            return r to r.body?.takeIf { r.code == 200 }?.let { fromReply(it, o.server, o) }?.copy(viewUrl = o.viewUrl, token = o.token)
        }
        fun extend(o: Outing): Pair<Reply, Outing?> { val r = call(o.server, o.token, "POST", "/api/activity/extend"); return r to r.body?.takeIf { r.code == 200 }?.let { fromReply(it, o.server, o) }?.copy(viewUrl = o.viewUrl, token = o.token) }
        fun newLink(o: Outing): Pair<Reply, String?> { val r = call(o.server, o.token, "POST", "/api/activity/link"); return r to r.body?.optString("viewPath")?.takeIf { r.code == 200 && it.isNotEmpty() }?.let { o.server + it } }
        fun end(o: Outing): Reply = call(o.server, o.token, "POST", "/api/activity/end")
    }
}
