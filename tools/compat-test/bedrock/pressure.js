// Bedrock players doing what players do: walking, commands, menus, sitting, dying, answering menus and respawn screens
const { Bot, sleep, rnd, pick } = require('./bed.js');
module.exports = async cfg => {
  const bots = new Map(); let stop = false; const cmds = {}; const lat = []; const tot = {};
  const plain = s => s.replace(/§./g, '');
  const start = i => { const b = new Bot(cfg, i); bots.set(i, b); (async () => {
    for (let k = 0; k < 60 && !b.spawned && !b.closed; k++) await sleep(1000);
    if (!b.spawned) { console.log(b.name, '沒進服'); try { b.c.close(); } catch {} }
    await sleep(4000);
    while (!stop && !b.closed) { try { await act(b); } catch (e) { b.inc('actError'); console.log(b.name, 'act', String(e.message).slice(0, 150)); } await sleep(rnd(700, 2500)); }
    for (const [k, v] of Object.entries(b.n)) tot[k] = (tot[k] || 0) + v;
    if (!stop) { console.log(b.name, '離線，15 秒後重連'); await sleep(15000); start(i); }
  })(); };
  async function act (b) { if (b.dead) return; const r = Math.random();
    if (r < 0.4) { const a = rnd(0, 6.283), s = rnd(0.1, 0.25); b.yaw = a * 57.3; b.walk = { x: -Math.sin(a) * s, z: Math.cos(a) * s }; await sleep(rnd(600, 2500)); b.walk = null; b.inc('walk'); }
    else if (r < 0.75) { const c = pick(cfg.commands).replace('{player}', '.' + b.name); const t = Date.now(); const n = b.msgs.length; b.cmd(c); const w = await Promise.race([b.wait('text', 3000), b.wait('form', 3000), b.wait('open', 3000), b.wait('teleport', 3000), b.wait('dimension', 3000)]); const k = c.split(' ')[0]; const x = cmds[k] = cmds[k] || [0, 0]; if (w) { x[0]++; lat.push(Date.now() - t); } else x[1]++; if (b.win) { await sleep(rnd(500, 1500)); if (b.win) b.w('container_close', { window_id: b.win.window_id, window_type: b.win.window_type, server: false }); b.win = null; } }
    else { b.w('animate', { action_id: 'swing_arm', runtime_entity_id: b.id, data: 0, has_swing_source: false, hand: 'main_hand' }); b.inc('swing'); } }
  const rep = () => { lat.sort((a, b) => a - b); const on = [...bots.values()].filter(b => b.spawned && !b.closed); const s = { ...tot }; for (const b of on) for (const [k, v] of Object.entries(b.n)) s[k] = (s[k] || 0) + v; console.log(`BEDROCK 在線 ${on.length}/${cfg.count}｜回應 中位 ${lat[lat.length >> 1] || 0} ms、p95 ${lat[Math.floor(lat.length * 0.95)] || 0} ms｜${JSON.stringify(s)}`); lat.length = 0; };
  setInterval(rep, 30000);
  setTimeout(() => { stop = true; rep(); console.log('BEDROCK 指令［有回應,沒回應］', JSON.stringify(cmds)); for (const b of bots.values()) try { b.c.close(); } catch {} setTimeout(() => { console.log('BEDROCK DONE'); process.exit(); }, 3000); }, cfg.minutes * 60000);
  for (let i = 1; i <= cfg.count; i++) { start(i); await sleep(cfg.joinDelayMs || 3000); }
};
process.on('uncaughtException', e => console.log('BEDROCK 例外', String(e && e.stack || e).slice(0, 400)));
process.on('unhandledRejection', e => console.log('BEDROCK 拒絕', String(e && e.message || e).slice(0, 200)));
