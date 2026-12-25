// Mapa en vivo de Alexia. Todo llega ya cifrado: la llave va en la liga, despues del #, y nunca pasa por aqui.
import PAGINA from './pagina.html';
const MAX_U = 3000, MAX_F = 300, DIAS = 3, DIA = 86400000;
const j = (o, s = 200) => new Response(JSON.stringify(o), { status: s, headers: { 'content-type': 'application/json', 'cache-control': 'no-store' } });
const huella = async t => [...new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(t)))].map(b => b.toString(16).padStart(2, '0')).join('');
const limpiar = async (env, ahora) => { const v = ahora - DIAS * DIA; await env.DB.batch([env.DB.prepare('DELETE FROM filas WHERE id IN (SELECT id FROM sesiones WHERE visto < ?)').bind(v), env.DB.prepare('DELETE FROM sesiones WHERE visto < ?').bind(v)]); };
export default {
  async fetch(req, env) {
    const u = new URL(req.url), ahora = Date.now();
    if (u.pathname === '/' && req.method === 'GET') return new Response(PAGINA, { headers: { 'content-type': 'text/html; charset=utf-8', 'cache-control': 'no-store', 'x-content-type-options': 'nosniff', 'x-frame-options': 'DENY',
      'content-security-policy': "default-src 'none'; script-src 'unsafe-inline' https://cdnjs.cloudflare.com; style-src 'unsafe-inline' https://cdnjs.cloudflare.com; img-src blob: data: https://tile.openstreetmap.org https://cdnjs.cloudflare.com; connect-src 'self'; base-uri 'none'" } });
    const m = u.pathname.match(/^\/s\/([\w-]{16})(?:\/(u|f|fin)(?:\/(\d{1,12}))?)?$/);
    if (!m) return j({ error: 'no' }, 404);
    const [, id, k, n] = m;
    if (req.method === 'GET') {
      if (k === 'f' && n) {
        const f = await env.DB.prepare("SELECT d FROM filas WHERE n = ? AND id = ? AND k = 'f'").bind(+n, id).first();
        return f ? new Response(new Uint8Array(f.d), { headers: { 'content-type': 'application/octet-stream', 'cache-control': 'private, max-age=86400' } }) : j({ error: 'no' }, 404);
      }
      if (k) return j({ error: 'no' }, 404);
      const d = Math.max(0, parseInt(u.searchParams.get('d')) || 0);
      const [s, l] = await env.DB.batch([env.DB.prepare('SELECT fin FROM sesiones WHERE id = ?').bind(id), env.DB.prepare("SELECT n, t, k, CASE k WHEN 'u' THEN d END AS d FROM filas WHERE id = ? AND n > ? ORDER BY n LIMIT 500").bind(id, d)]);
      return j({ fin: !!(s.results[0] && s.results[0].fin), filas: l.results });
    }
    if (req.method !== 'POST' || !k || n) return j({ error: 'no' }, 405);
    const ll = req.headers.get('x-llave') || '';
    if (!/^[\w-]{22}$/.test(ll)) return j({ error: 'llave' }, 401);
    const mia = await huella(ll);
    let s = await env.DB.prepare('SELECT * FROM sesiones WHERE id = ?').bind(id).first();
    if (!s) {
      const ip = (await huella((req.headers.get('cf-connecting-ip') || '') + Math.floor(ahora / DIA))).slice(0, 16);
      const c = await env.DB.prepare('SELECT COUNT(*) AS c FROM sesiones WHERE ip = ?').bind(ip).first();
      if (c.c >= 30) return j({ error: 'muchas' }, 429);
      await limpiar(env, ahora);
      await env.DB.prepare('INSERT OR IGNORE INTO sesiones (id, llave, ip, visto, fin, us, fs) VALUES (?, ?, ?, ?, 0, 0, 0)').bind(id, mia, ip, ahora).run();
      s = await env.DB.prepare('SELECT * FROM sesiones WHERE id = ?').bind(id).first();
    }
    if (s.llave !== mia) return j({ error: 'llave' }, 403);
    if (k === 'fin') { await env.DB.prepare('UPDATE sesiones SET fin = 1, visto = ? WHERE id = ?').bind(ahora, id).run(); return j({ ok: 1 }); }
    if (s.fin) return j({ error: 'fin' }, 410);
    if (k === 'u') {
      const t = await req.text();
      if (!/^[\w-]{40,800}$/.test(t)) return j({ error: 'dato' }, 400);
      const q = [env.DB.prepare("INSERT INTO filas (id, t, k, d) VALUES (?, ?, 'u', ?)").bind(id, ahora, t), env.DB.prepare('UPDATE sesiones SET us = us + 1, visto = ? WHERE id = ?').bind(ahora, id)];
      // Se quedan los ultimos puntos: la sesion puede durar todo lo que haga falta.
      if (s.us > MAX_U && s.us % 200 === 0) q.push(env.DB.prepare("DELETE FROM filas WHERE id = ?1 AND k = 'u' AND n < (SELECT n FROM filas WHERE id = ?1 AND k = 'u' ORDER BY n DESC LIMIT 1 OFFSET " + MAX_U + ')').bind(id));
      await env.DB.batch(q);
      return j({ ok: 1 });
    }
    if (s.fs >= MAX_F) return j({ error: 'lleno' }, 429);
    if (+(req.headers.get('content-length') || 0) > 450000) return j({ error: 'grande' }, 413);
    const b = await req.arrayBuffer();
    if (b.byteLength < 100 || b.byteLength > 450000) return j({ error: 'dato' }, 400);
    await env.DB.batch([env.DB.prepare("INSERT INTO filas (id, t, k, d) VALUES (?, ?, 'f', ?)").bind(id, ahora, b), env.DB.prepare('UPDATE sesiones SET fs = fs + 1, visto = ? WHERE id = ?').bind(ahora, id)]);
    return j({ ok: 1 });
  },
  async scheduled(e, env) { await limpiar(env, Date.now()); }
};
