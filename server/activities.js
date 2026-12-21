// Attività (Allenamento ed Escursione): una sola persona che si fa seguire, senza organizzatore né account.
// È una «gara» con un solo partecipante e un campo `kind`. Regole proprie:
// - il consenso si dà alla creazione; l'attività parte subito;
// - scade 12 ore dopo l'avvio, si prolunga di 12 ore alla volta (al massimo 7 giorni dall'avvio);
// - «Termina» cancella subito posizioni, traccia e nome; il link mostra «Attività conclusa» per 10 minuti;
// - niente archivio né report; le attività non entrano nell'elenco delle gare (la pulizia notturna non le tocca).
// La persona si identifica con il codice del dispositivo (Authorization: Bearer), lo stesso usato per inviare le posizioni.
import { HttpError, bad, token, shortId, sha256 } from './util.js';
import { buildCourse, haversine, decodePoint } from './geo.js';
import { DAY, CONSENT_VERSION, COLORS, ACTIVITY_KINDS, ACTIVITY_HOURS, ACTIVITY_MAX_DAYS, ENDED_NOTICE, PRIVACY_M, ACTIVITY_PER_DAY } from './config.js';

export function createActivities({ common, env, now }) {
  const { repo, loadRace, lifeTtl, saveRace, expireRace, bearer, num, text, parseCoursePoints, ipId } = common;
  const H = 3600000;

  // Orario di rientro previsto: facoltativo, tra adesso e la scadenza massima.
  const parseReturn = (v, m) => (v == null ? null : num(v, now() - 60000, m.startedAt + ACTIVITY_MAX_DAYS * DAY * 1000, 'Rientro previsto'));

  const pubActivity = (m) => ({ id: m.id, name: m.name, kind: m.kind, status: m.status, startedAt: m.startedAt,
    expiresAt: m.expiresAt, maxUntil: m.startedAt + ACTIVITY_MAX_DAYS * DAY * 1000, returnAt: m.returnAt ?? null });

  async function create(headers, body, reqOrigin) {
    const kind = body?.kind;
    if (!ACTIVITY_KINDS.includes(kind)) throw bad('Modalità non valida (training o hike)');
    if (body?.accept !== true || body?.ageOk !== true) throw bad('Serve il consenso esplicito');
    const name = text(body?.name, 80, 'Nome');
    const n = await repo.count(`ac:${ipId(headers)}:${Math.floor(now() / 86400000)}`, 2 * DAY);
    if (n > (Number(env.ACTIVITY_PER_DAY) || ACTIVITY_PER_DAY)) throw new HttpError(429, 'Troppe attività avviate oggi da questa rete: riprova domani');
    let course = null;
    if (body.course) {
      course = buildCourse(parseCoursePoints(body.course.points));
      course.name = body.course.name ? String(body.course.name).slice(0, 80) : name;
    }
    const t = now(), dev = token(24), view = token(24);
    const m = { id: shortId(), kind, name, status: 'live', createdAt: t, startedAt: t, endedAt: null, expiresAt: t + ACTIVITY_HOURS * H,
      returnAt: null, viewHash: sha256(view), orgHash: null, checkpoints: [],
      participants: [{ id: 'p1', name, color: COLORS[1], deviceHash: sha256(dev), consentAt: t, consentVersion: CONSENT_VERSION }] };
    m.returnAt = parseReturn(body.returnAt, m);
    const ttl = lifeTtl(m);
    await saveRace(m, ttl);
    if (course) await repo.putCourse(m.id, course, ttl);
    await repo.putDevice(m.participants[0].deviceHash, { raceId: m.id, pid: 'p1' }, ttl);
    await repo.setViewLink(m.id, m.viewHash, null, ttl);
    const pairing = Buffer.from(JSON.stringify({ u: reqOrigin, t: dev, n: name })).toString('base64url');
    return { activity: pubActivity(m), deviceToken: dev, viewToken: view, viewPath: `/live#${view}`, pairing,
      course: course && { totalKm: course.totalKm, gain: course.gain, loss: course.loss } };
  }

  // Attività della persona che ha il codice del dispositivo.
  async function mine(headers) {
    const dev = bearer(headers);
    if (!dev) throw new HttpError(401, 'Credenziale dispositivo mancante');
    const ref = await repo.deviceRef(sha256(dev));
    if (!ref) throw new HttpError(401, 'Attività non trovata o scaduta');
    const m = await loadRace(ref.raceId);
    if (!m.kind) throw new HttpError(400, 'Questo codice appartiene a una gara, non a un\'attività');
    return m;
  }

  // «Termina condivisione»: cancella tutto subito. Resta solo un segnaposto senza dati, per l'avviso di 10 minuti.
  async function end(m) {
    await repo.deleteRace(m);
    const stub = { id: m.id, kind: m.kind, name: '', status: 'ended', createdAt: m.createdAt, startedAt: m.startedAt, endedAt: now(),
      expiresAt: null, returnAt: null, viewHash: m.viewHash, orgHash: null, participants: [], checkpoints: [] };
    await saveRace(stub, ENDED_NOTICE);
    if (m.viewHash) await repo.setViewLink(m.id, m.viewHash, null, ENDED_NOTICE);
    return { ok: true, endedAt: stub.endedAt };
  }

  async function routes(method, sub, headers, body) {
    const m = await mine(headers);
    if (!sub && method === 'GET') {
      const l = await repo.getLast(m.id, 'p1');
      return { activity: pubActivity(m), points: l?.n ?? 0, lastAt: l?.t ?? null, serverTime: now() };
    }
    if (m.status !== 'live') throw new HttpError(410, 'Attività conclusa');
    if (sub === 'end' && method === 'POST') return end(m);
    if (sub === 'extend' && method === 'POST') {
      const max = m.startedAt + ACTIVITY_MAX_DAYS * DAY * 1000;
      if (m.expiresAt >= max) throw bad('Durata massima raggiunta');
      m.expiresAt = Math.min(max, Math.max(m.expiresAt, now()) + ACTIVITY_HOURS * H);
      await saveRace(m);
      await expireRace(m, lifeTtl(m));   // anche link, codice, traccia e posizioni
      return { activity: pubActivity(m) };
    }
    if (sub === 'return' && method === 'POST') {
      m.returnAt = parseReturn(body?.returnAt, m);
      await saveRace(m);
      return { activity: pubActivity(m) };
    }
    if (sub === 'link' && method === 'POST') {   // link smarrito: ne crea uno nuovo, il vecchio smette di funzionare
      const t = token(24), h = sha256(t);
      await repo.setViewLink(m.id, h, m.viewHash, lifeTtl(m));
      m.viewHash = h; await saveRace(m);
      return { viewToken: t, viewPath: `/live#${t}` };
    }
    throw new HttpError(404, 'Non trovato');
  }

  // ---------- per chi segue ----------
  // Allenamento: le posizioni vicine al punto di partenza non si mostrano (per non rivelare dove si abita).
  const hidden = (m, l, lat, lon) => m.kind === 'training' && l?.s0 && haversine(l.s0[0], l.s0[1], lat, lon) <= PRIVACY_M;

  // Dati dell'attività per la pagina live (una sola persona).
  function liveView(m, l, course, participantStatus, statusLabel) {
    const t = now();
    const out = { race: { name: m.name, kind: m.kind, status: m.status, startedAt: m.startedAt, endedAt: m.endedAt, expiresAt: m.expiresAt,
      returnAt: m.returnAt ?? null, overdue: !!(m.status === 'live' && m.returnAt && t > m.returnAt), totalKm: course?.totalKm ?? null, reportPath: null },
    participants: [], serverTime: t };
    const p = m.participants[0];
    if (!p) return out;   // attività conclusa: nessun dato
    const st = participantStatus(m, l);
    const has = l?.t != null, priv = has && hidden(m, l, l.lat, l.lon);
    const elapsedSec = Math.round((t - m.startedAt) / 1000);
    out.participants.push({ id: p.id, name: p.name, color: p.color, status: st, statusLabel: statusLabel[st],
      privacy: priv,   // allenamento: posizione nascosta perché vicina alla partenza
      last: has ? { t: l.t, lat: priv ? null : l.lat, lon: priv ? null : l.lon, ele: l.ele, ageSec: Math.round((t - l.t) / 1000) } : null,
      battery: l?.bat ?? null,
      elapsedSec, distKm: Math.round((l?.dist ?? 0) / 10) / 100, gainM: Math.round(l?.gain ?? 0),
      avgKmh: elapsedSec > 60 && l?.dist ? Math.round((l.dist / elapsedSec) * 36) / 10 : null,
      offCourseM: has && course ? l.off ?? null : null,
      remainingKm: has && course ? Math.round(Math.max(0, course.totalKm - l.km) * 100) / 100 : null });
    return out;
  }

  // Percorso fatto finora (al massimo 1500 punti), senza i punti nella zona privata.
  async function trackView(m) {
    if (!m.kind) throw new HttpError(404, 'Non trovato');
    const p = m.participants[0];
    if (!p) return { points: [] };
    const [rows, l] = await Promise.all([repo.getTrack(m.id, p.id), repo.getLast(m.id, p.id)]);
    let pts = (rows || []).map(decodePoint).filter((q) => !hidden(m, l, q.lat, q.lon)).map((q) => [q.lat, q.lon, q.ele ?? null]);
    if (pts.length > 1500) { const step = pts.length / 1500; pts = Array.from({ length: 1500 }, (_, i) => pts[Math.floor(i * step)]).concat([pts[pts.length - 1]]); }
    return { points: pts, serverTime: now() };
  }

  return { create, routes, end, mine, liveView, trackView };
}
