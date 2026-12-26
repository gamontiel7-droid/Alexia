import UBICAME from './ubicame.html';
const MINUTOS = 10, DIA = 86400000;
const j = (o, s = 200) => new Response(JSON.stringify(o), { status: s, headers: { 'content-type': 'application/json', 'cache-control': 'no-store' } });
const huella = async t => [...new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(t)))].map(b => b.toString(16).padStart(2, '0')).join('');
// Recibir una direccion de cualquier telefono, sin app. El buzon lo abre Alexia, dura 10 minutos y lo que llega se borra al leerse.
const buzon = async (req, env, u, ahora) => {
  const m = u.pathname.match(/^\/r\/([\w-]{16})(\/abrir)?$/);
  if (!m) return j({ error: 'no' }, 404);
  const [, id, abrir] = m;
  if (req.method === 'POST' && !abrir) { // lo que manda la otra persona: solo a un buzon abierto, y de una en una
    const t = await req.text();
    if (!/^[\w-]{40,2400}$/.test(t)) return j({ error: 'dato' }, 400);
    const q = await env.DB.prepare("UPDATE buzones SET d = ?, c = c + 1 WHERE id = ? AND vence > ? AND d = '' AND c < 20").bind(t, id, ahora).run();
    if (q.meta.changes) return j({ ok: 1 });
    const b = await env.DB.prepare('SELECT vence, d, c FROM buzones WHERE id = ?').bind(id).first();
    return !b ? j({ error: 'no' }, 404) : b.vence <= ahora || b.c >= 20 ? j({ error: 'vencio' }, 410) : j({ error: 'espera' }, 409);
  }
  const ll = req.headers.get('x-llave') || '';
  if (!/^[\w-]{22}$/.test(ll)) return j({ error: 'llave' }, 401);
  const mia = await huella(ll);
  if (abrir) {
    if (req.method !== 'POST') return j({ error: 'no' }, 405);
    const ip = (await huella((req.headers.get('cf-connecting-ip') || '') + Math.floor(ahora / DIA))).slice(0, 16);
    await env.DB.prepare('DELETE FROM buzones WHERE vence < ?').bind(ahora - 600000).run();
    if ((await env.DB.prepare('SELECT COUNT(*) AS c FROM buzones WHERE ip = ?').bind(ip).first()).c >= 40) return j({ error: 'muchas' }, 429);
    const q = await env.DB.prepare("INSERT OR IGNORE INTO buzones (id, llave, ip, vence, d, c) VALUES (?, ?, ?, ?, '', 0)").bind(id, mia, ip, ahora + MINUTOS * 60000).run();
    return q.meta.changes ? j({ ok: 1, dura: MINUTOS * 60 }) : j({ error: 'ya' }, 409);
  }
  const b = await env.DB.prepare('SELECT llave, vence, d FROM buzones WHERE id = ?').bind(id).first();
  if (!b) return j({ error: 'no' }, 404);
  if (b.llave !== mia) return j({ error: 'llave' }, 403);
  if (req.method === 'DELETE') { await env.DB.prepare('DELETE FROM buzones WHERE id = ?').bind(id).run(); return j({ ok: 1 }); }
  if (req.method !== 'GET') return j({ error: 'no' }, 405);
  if (b.d) await env.DB.prepare("UPDATE buzones SET d = '' WHERE id = ? AND d = ?").bind(id, b.d).run();
  return b.vence <= ahora && !b.d ? j({ error: 'vencio' }, 410) : j({ d: b.d });
};
export default {
  async fetch(req, env) {
    const u = new URL(req.url);
    if (u.pathname === '/' && req.method === 'GET') return new Response(UBICAME, { headers: { 'content-type': 'text/html; charset=utf-8', 'cache-control': 'no-store', 'x-content-type-options': 'nosniff', 'x-frame-options': 'DENY', 'referrer-policy': 'no-referrer',
      'content-security-policy': "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'none'" } });
    return buzon(req, env, u, Date.now());
  }
};
