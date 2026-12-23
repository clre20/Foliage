// Bedrock test players (bedrock-protocol). node bed.js config.json
'use strict';
// raknet-native only ships a prebuild for kernel 5; it runs on newer ones too
{ const fs = require('fs'), path = require('path'), d = path.join(path.dirname(require.resolve('raknet-native/package.json')), 'prebuilds'), w = path.join(d, `linux-${require('os').release().split('.')[0]}-x64`); if (!fs.existsSync(w)) fs.cpSync(path.join(d, 'linux-5-x64'), w, { recursive: true }); }
const bedrock = require('bedrock-protocol');
const { uuidFrom } = require('bedrock-protocol/src/datatypes/util');
const t0 = Date.now(), now = () => ((Date.now() - t0) / 1000).toFixed(1);
const sleep = ms => new Promise(r => setTimeout(r, ms)), rnd = (a, b) => a + Math.random() * (b - a), pick = a => a[Math.floor(Math.random() * a.length)];
const DIM = { 0: 'overworld', 1: 'the_nether', 2: 'the_end' };
class Bot {
  constructor (cfg, i) {
    this.i = i; this.name = `${cfg.prefix || 'BedBot'}${i}`; this.cfg = cfg; this.n = {}; this.log = (...a) => console.log(now(), this.name, ...a);
    this.pos = null; this.dim = 'overworld'; this.ground = false; this.vy = 0; this.walk = null; this.tick = 0n; this.msgs = []; this.waiters = [];
    const c = this.c = bedrock.createClient({ host: cfg.host, port: cfg.port, username: this.name, offline: true, version: cfg.version || '1.26.60', skipPing: true, transport: 'raknet', raknetBackend: 'raknet-native', delayedInit: true, connectTimeout: 20000, viewDistance: 6 });
    this.hook();
  }
  inc (k) { this.n[k] = (this.n[k] || 0) + 1; }
  hook () {
    const c = this.c;
    c.on('error', e => { this.inc('error'); this.log('ERR', String(e.message || e).slice(0, 200)); });
    c.on('kick', r => this.log('KICK', JSON.stringify(r).slice(0, 300)));
    c.on('close', () => { this.closed = true; clearInterval(this.loop); this.log('close'); });
    c.on('disconnect', r => this.log('DISCONNECT', JSON.stringify(r).slice(0, 300)));
    c.on('start_game', p => { this.id = p.runtime_entity_id; this.uid = p.entity_id; this.pos = { ...p.player_position }; this.dim = p.dimension; this.log('start_game', JSON.stringify(this.pos), p.dimension); });
    c.on('spawn', () => { this.inc('spawn'); this.log('spawned'); this.spawned = true; this.loop = setInterval(() => this.move(), 50); });
    c.on('move_player', p => { if (BigInt(p.runtime_id) !== BigInt(this.id)) return; const o = this.pos; const d = Math.hypot(p.position.x - o.x, p.position.z - o.z); this.pos = { ...p.position }; this.yaw = p.yaw; this.pitch = p.pitch;
      if (d < 3 && p.position.y >= o.y - 0.01) { this.ground = true; } else { this.ground = false; this.vy = 0; } this.vy = 0; this.handled = true; if (d > 8 || Math.abs(p.position.y - o.y) > 8) { this.inc('teleport'); this.fire('teleport'); } });
    c.on('change_dimension', p => { this.dim = DIM[p.dimension] ?? p.dimension; this.pos = { ...p.position }; this.ground = false; this.vy = 0; this.inc('dimension'); this.log('change_dimension', this.dim, JSON.stringify(p.position));
      setTimeout(() => { this.w('player_action', { runtime_entity_id: this.id, action: 'dimension_change_ack', position: { x: 0, y: 0, z: 0 }, result_position: { x: 0, y: 0, z: 0 }, face: 0 }); this.fire('dimension'); }, 800); });
    c.on('respawn', p => { if (p.state === 1) { this.pos = { ...p.position }; this.inc('respawned'); this.fire('respawned'); } else if (p.state === 0) this.inc('respawnSearch'); });
    c.on('set_health', p => { this.health = p.health; if (p.health <= 0) this.die(); });
    c.on('update_attributes', p => { if (BigInt(p.runtime_entity_id) !== BigInt(this.id ?? -1)) return; for (const a of p.attributes) if (a.name === 'minecraft:health') { this.health = a.current; if (a.current <= 0) this.die(); else this.dead = false; } });
    c.on('show_credits', p => { this.inc('credits'); this.log('show_credits', p.status); setTimeout(() => this.w('show_credits', { runtime_entity_id: this.id, status: 1 }), 3000); this.fire('credits'); });
    c.on('text', p => { const m = (p.message || '') + (p.parameters ? ' ' + p.parameters.join(' ') : ''); this.msgs.push(m); if (this.msgs.length > 200) this.msgs.shift(); if (this.cfg.verbose) this.log('text', m.replace(/§./g, '').slice(0, 160)); this.fire('text'); });
    c.on('modal_form_request', p => { this.inc('form'); let t = ''; try { const f = JSON.parse(p.data); t = f.type + ':' + (typeof f.title === 'string' ? f.title : JSON.stringify(f.title)); } catch {} if (this.cfg.verbose) this.log('form', t.slice(0, 120)); this.form = p; setTimeout(() => this.w('modal_form_response', { form_id: p.form_id, has_response_data: false, has_cancel_reason: true, cancel_reason: 'closed' }), 600); this.fire('form'); });
    c.on('container_open', p => { this.win = p; this.inc('open'); this.fire('open'); if (this.cfg.verbose) this.log('open', p.window_id, p.window_type); });
    c.on('container_close', p => { this.win = null; this.inc('close'); if (p.server) this.w('container_close', { window_id: p.window_id, window_type: p.window_type, server: false }); });
    c.on('set_entity_link', p => { const l = p.link; if (l && BigInt(l.rider_entity_id ?? -1) === BigInt(this.uid ?? -2)) { this.riding = l.type !== 0; this.inc('link'); this.fire('link'); } });
  }
  w (n, p) { if (!this.closed) try { this.c.queue(n, p); } catch (e) { this.inc('writeError'); this.log('WRITE', n, String(e.message).slice(0, 200)); } }
  fire (k) { const l = this.waiters.filter(x => x.k === k); this.waiters = this.waiters.filter(x => x.k !== k); l.forEach(x => x.r(true)); }
  wait (k, ms) { return new Promise(r => { const x = { k, r }; this.waiters.push(x); setTimeout(() => { this.waiters = this.waiters.filter(y => y !== x); r(false); }, ms); }); }
  die () { if (this.dead) return; this.dead = true; this.inc('death'); setTimeout(() => { this.w('respawn', { position: { x: 0, y: 0, z: 0 }, state: 2, runtime_entity_id: this.id }); this.w('player_action', { runtime_entity_id: this.id, action: 'respawn', position: { x: 0, y: 0, z: 0 }, result_position: { x: 0, y: 0, z: 0 }, face: 0 }); this.fire('deathRespawn'); }, 1500); }
  move () {
    if (!this.pos || this.dead) return;
    const d = { x: 0, y: 0, z: 0 }, input = ['block_breaking_delay_enabled'];
    if (this.walk) { d.x = this.walk.x; d.z = this.walk.z; input.push('up'); }
    if (!this.ground) { this.vy = Math.max(-0.5, this.vy - 0.08); d.y = this.vy; } else input.push('vertical_collision');
    if (++this.gt % 40 === 0 || (this.walk && Math.random() < 0.05)) this.ground = false;
    if (this.handled) { input.push('handled_teleport'); this.handled = false; }
    if (!this.riding) this.pos = { x: this.pos.x + d.x, y: this.pos.y + d.y, z: this.pos.z + d.z };
    const yaw = this.yaw || 0;
    this.w('player_auth_input', { pitch: this.pitch || 0, yaw, position: this.pos, move_vector: { x: 0, z: this.walk ? 1 : 0, y: this.walk ? 1 : 0 }, head_yaw: yaw, input_data: input, input_mode: 'mouse', play_mode: 'normal', interaction_model: 'crosshair', interact_rotation: { x: 0, z: 0, y: 0 }, tick: this.tick++, delta: d, analogue_move_vector: { x: 0, z: 0, y: 0 }, camera_orientation: { x: 0, y: 0, z: 1 }, raw_move_vector: { x: 0, z: 0, y: 0 } });
  }
  cmd (s) { this.inc('command'); if (this.cfg.verbose) this.log('>', s); this.w('command_request', { command: s, origin: { type: 'player', uuid: uuidFrom(this.name), request_id: '', player_entity_id: 0n }, internal: false, version: 'latest' }); }
  chat (s) { this.w('text', { needs_translation: false, category: 'authored', type: 'chat', source_name: this.name, message: s, xuid: '', platform_chat_id: '', has_filtered_message: false }); }
  use (hotbar, item) { this.w('inventory_transaction', { transaction: { legacy: { legacy_request_id: 0 }, transaction_type: 'item_use', actions: [], transaction_data: { action_type: 'click_air', trigger_type: 'player_input', block_position: { x: 0, y: 0, z: 0 }, face: 255, hotbar_slot: hotbar, held_item: item, player_pos: this.pos, click_pos: { x: 0, y: 0, z: 0 }, block_runtime_id: 0, client_prediction: 'success', client_cooldown_state: 'off' } } }); }
}
Bot.prototype.gt = 0;
module.exports = { Bot, sleep, rnd, pick, now };
// every bot needs an XUID of its own: Floodgate derives the Java UUID from it
const src = require('fs');
const f = require.resolve('bedrock-protocol/src/client/auth.js'), a = src.readFileSync(f, 'utf8');
if (a.includes('    xuid: 0\n')) { src.writeFileSync(f, a.replace('    xuid: 0\n', "    xuid: String(2535400000000000 + [...options.username].reduce((h, ch) => (h * 31 + ch.charCodeAt(0)) % 1000000007, 7))\n")); console.log('patched xuid, start again'); process.exit(1); }
if (require.main === module) {
  const cfg = JSON.parse(src.readFileSync(process.argv[2] || 'bed.json', 'utf8'));
  require(cfg.scenario || './scenario.js')(cfg);
}
