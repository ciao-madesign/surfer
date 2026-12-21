import test from 'node:test';
import assert from 'node:assert/strict';
import { createStore } from '../server/store.js';
import { createHandler } from '../server/handler.js';

const H = 3600000;
const at = (m) => 46 + m / 111195;   // latitudine a `m` metri verso nord

function setup() {
  let t = Date.parse('2026-12-21T08:00:00Z');
  const clock = { now: () => t, advance: (ms) => { t += ms; } };
  const store = createStore({}, clock.now);
  const handle = createHandler({ store, env: { ADMIN_KEY: 'segreto' }, now: clock.now });
  const api = (method, path, body, headers = {}, query = {}) => handle({ method, path, body, headers, query, origin: 'https://x.test' });
  return { clock, store, api };
}
const auth = (dev) => ({ authorization: `Bearer ${dev}` });
const start = (api, extra = {}) => api('POST', '/api/activity', { kind: 'hike', name: 'Giro al rifugio', accept: true, ageOk: true, ...extra });
const send = (api, dev, points, extra = {}) => api('POST', '/api/device/positions', { points, ...extra }, auth(dev));
const pt = (t, m, ele = 1000) => ({ t, lat: at(m), lon: 8, ele, acc: 5 });

test('attività: creazione con consenso, link e codice', async () => {
  const { api } = setup();
  assert.equal((await start(api, { accept: false })).status, 400);
  assert.equal((await start(api, { kind: 'gara' })).status, 400);
  const r = await start(api);
  assert.equal(r.status, 200, JSON.stringify(r.json));
  assert.equal(r.json.activity.kind, 'hike');
  assert.equal(r.json.activity.status, 'live');
  assert.equal(r.json.activity.expiresAt - r.json.activity.startedAt, 12 * H);
  assert.match(r.json.viewPath, /^\/live#/);
  const me = await api('GET', '/api/activity', null, auth(r.json.deviceToken));
  assert.equal(me.json.activity.name, 'Giro al rifugio');
});

test('escursione: coordinate, quota, batteria, distanza e dislivello per chi segue', async () => {
  const { api, clock } = setup();
  const r = (await start(api)).json;
  const t0 = clock.now();
  let s = await send(api, r.deviceToken, [pt(t0 + 1000, 0, 1000), pt(t0 + 60000, 300, 1020)], { battery: 80 });
  assert.equal(s.json.accepted, 2);
  const live = await api('GET', '/api/live', null, {}, { t: r.viewToken });
  const p = live.json.participants[0];
  assert.equal(live.json.race.kind, 'hike');
  assert.ok(p.last.lat > 46 && p.last.lon === 8);
  assert.equal(p.last.ele, 1020);
  assert.equal(p.battery, 80);
  assert.ok(Math.abs(p.distKm - 0.3) < 0.01, `distKm=${p.distKm}`);
  assert.equal(p.gainM, 20);
  const tr = await api('GET', '/api/track', null, {}, { t: r.viewToken });
  assert.equal(tr.json.points.length, 2);
});

test('frequenza: gli invii troppo ravvicinati vengono rifiutati (escursione 90 s, allenamento 20 s)', async () => {
  const { api, clock } = setup();
  const h = (await start(api)).json;
  assert.equal((await send(api, h.deviceToken, [pt(clock.now(), 0)])).status, 200);
  clock.advance(30000);
  assert.equal((await send(api, h.deviceToken, [pt(clock.now(), 50)])).status, 429);
  clock.advance(61000);
  assert.equal((await send(api, h.deviceToken, [pt(clock.now(), 100)])).status, 200);
  const tr = (await start(api, { kind: 'training' })).json;
  assert.equal((await send(api, tr.deviceToken, [pt(clock.now(), 0)])).status, 200);
  clock.advance(25000);
  assert.equal((await send(api, tr.deviceToken, [pt(clock.now(), 80)])).status, 200);
});

test('allenamento: posizione nascosta entro 200 m dalla partenza', async () => {
  const { api, clock } = setup();
  const r = (await start(api, { kind: 'training', name: 'Corsa' })).json;
  await send(api, r.deviceToken, [pt(clock.now(), 0), pt(clock.now() + 20000, 100)]);
  let p = (await api('GET', '/api/live', null, {}, { t: r.viewToken })).json.participants[0];
  assert.equal(p.privacy, true);
  assert.equal(p.last.lat, null);
  clock.advance(180000);
  await send(api, r.deviceToken, [pt(clock.now(), 500)]);
  p = (await api('GET', '/api/live', null, {}, { t: r.viewToken })).json.participants[0];
  assert.equal(p.privacy, false);
  assert.ok(p.last.lat > 46);
  const tr = await api('GET', '/api/track', null, {}, { t: r.viewToken });
  assert.equal(tr.json.points.length, 1, 'i punti vicino alla partenza non escono');
});

test('rientro previsto: avviso a chi segue quando passa l\'orario', async () => {
  const { api, clock } = setup();
  const r = (await start(api, { returnAt: clock.now() + 2 * H })).json;
  let live = await api('GET', '/api/live', null, {}, { t: r.viewToken });
  assert.equal(live.json.race.overdue, false);
  clock.advance(2 * H + 60000);
  live = await api('GET', '/api/live', null, {}, { t: r.viewToken });
  assert.equal(live.json.race.overdue, true);
  await api('POST', '/api/activity/return', { returnAt: clock.now() + H }, auth(r.deviceToken));
  live = await api('GET', '/api/live', null, {}, { t: r.viewToken });
  assert.equal(live.json.race.overdue, false);
});

test('scadenza: 12 ore dall\'avvio, prolungabile di 12 ore', async () => {
  const { api, clock } = setup();
  const r = (await start(api)).json;
  clock.advance(11 * H);
  const ext = await api('POST', '/api/activity/extend', null, auth(r.deviceToken));
  assert.equal(ext.status, 200);
  assert.equal(ext.json.activity.expiresAt - ext.json.activity.startedAt, 24 * H);
  clock.advance(12 * H);
  assert.equal((await api('GET', '/api/live', null, {}, { t: r.viewToken })).status, 200);
  clock.advance(2 * H);
  assert.equal((await api('GET', '/api/live', null, {}, { t: r.viewToken })).status, 401, 'dopo la scadenza il link non funziona più');
  assert.equal((await api('GET', '/api/activity', null, auth(r.deviceToken))).status, 401);
});

test('«Termina»: tutto cancellato, il link mostra «conclusa» per 10 minuti', async () => {
  const { api, clock, store } = setup();
  const r = (await start(api)).json;
  await send(api, r.deviceToken, [pt(clock.now(), 0)]);
  const e = await api('POST', '/api/activity/end', null, auth(r.deviceToken));
  assert.equal(e.status, 200);
  const live = await api('GET', '/api/live', null, {}, { t: r.viewToken });
  assert.equal(live.status, 200);
  assert.equal(live.json.race.status, 'ended');
  assert.equal(live.json.race.name, '');
  assert.equal(live.json.participants.length, 0);
  assert.equal((await send(api, r.deviceToken, [pt(clock.now(), 10)])).status, 401, 'il codice non funziona più');
  const id = r.activity.id;
  for (const k of [`pos:${id}:p1`, `last:${id}`, `course:${id}`]) assert.equal(await store.cmd(['EXISTS', k]), 0, `resta ${k}`);
  clock.advance(11 * 60000);
  assert.equal((await api('GET', '/api/live', null, {}, { t: r.viewToken })).status, 401);
});

test('attività: non entra nell\'elenco delle gare e non si archivia', async () => {
  const { api } = setup();
  await start(api);
  const list = await api('GET', '/api/admin/races', null, { 'x-admin-key': 'segreto' });
  assert.equal(list.json.races.length, 0);
});

test('attività con traccia GPX: rimanente e fuori percorso', async () => {
  const { api, clock } = setup();
  const course = { points: Array.from({ length: 11 }, (_, i) => [46 + i * 0.01, 8, 1000]) };
  const r = (await start(api, { course })).json;
  assert.ok(r.course.totalKm > 10);
  await send(api, r.deviceToken, [pt(clock.now(), 2000)]);
  const p = (await api('GET', '/api/live', null, {}, { t: r.viewToken })).json.participants[0];
  assert.ok(Math.abs(p.remainingKm - (r.course.totalKm - 2)) < 0.05, `rimanenti=${p.remainingKm}`);
  assert.equal(p.offCourseM, 0);
});
