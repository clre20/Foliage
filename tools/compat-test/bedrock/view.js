// Records what the Bedrock client is told to show after each command: containers, forms, scoreboard, boss bars, titles, chat.
// config: commands: [...], shots: folder. One JSON file per command; draw.py turns them into pictures.
'use strict';
const fs = require('fs'), path = require('path'); const { Bot, sleep } = require('./bed.js');
const nbtOf = it => { const n = it && it.extra && it.extra.nbt; let c = n && (n.nbt || n); try { return c ? require('prismarine-nbt').simplify(c) : {}; } catch { return {}; } };
class View {
  constructor (b) {
    this.b = b; this.names = {}; this.win = null; this.inv = {}; this.objectives = {}; this.sidebar = null; this.scores = new Map(); this.boss = new Map(); this.titles = []; this.forms = [];
    const c = b.c;
    c.on('start_game', p => { for (const s of p.itemstates || []) this.names[s.runtime_id] = s.name; });
    c.on('item_registry', p => { for (const s of p.itemstates || p.items || []) this.names[s.runtime_id] = s.name; });
    c.on('container_open', p => { this.win = { id: p.window_id, type: p.window_type, slots: {} }; });
    c.on('container_close', p => { this.win = null; });
    c.on('inventory_content', p => { const l = {}; (p.input || []).forEach((it, i) => { const x = this.item(it); if (x) l[i] = x; }); if (this.win && String(p.window_id) === String(this.win.id)) { this.win.slots = l; this.win.size = p.input.length; } else this.inv[p.window_id] = l; });
    c.on('inventory_slot', p => { const x = this.item(p.item); const t = this.win && String(p.window_id) === String(this.win.id) ? this.win.slots : (this.inv[p.window_id] ??= {}); if (x) t[p.slot] = x; else delete t[p.slot]; });
    c.on('modal_form_request', p => { try { this.forms.push(JSON.parse(p.data)); } catch { this.forms.push({ raw: p.data }); } });
    c.on('set_display_objective', p => { this.objectives[p.objective_name] = p.display_name; if (p.display_slot === 'sidebar') this.sidebar = p.objective_name; });
    c.on('remove_objective', p => { delete this.objectives[p.objective_name]; if (this.sidebar === p.objective_name) this.sidebar = null; });
    c.on('set_score', p => { for (const e of p.entries) { const k = String(e.scoreboard_id); if (p.action === 'remove') this.scores.delete(k); else this.scores.set(k, { o: e.objective_name, s: e.score, n: e.custom_name ?? String(e.entity_unique_id) }); } });
    c.on('boss_event', p => { const k = String(p.boss_entity_id); if (p.type === 'show_bar') this.boss.set(k, { t: p.title, p: p.bar_progress ?? p.progress }); else if (p.type === 'hide_bar') this.boss.delete(k); else if (this.boss.has(k)) { const x = this.boss.get(k); if (p.title !== undefined) x.t = p.title; if (p.bar_progress !== undefined) x.p = p.bar_progress; } });
    c.on('set_title', p => { this.titles.push({ type: p.type, text: p.text }); if (this.titles.length > 20) this.titles.shift(); });
  }
  item (it) { if (!it || !it.network_id) return null; const n = nbtOf(it), d = n.display || {}; return { id: this.names[it.network_id] || String(it.network_id), n: it.count, name: d.Name || null, lore: d.Lore || [], ench: !!(n.ench && n.ench.length) || undefined }; }
  shot (cmd) { return { cmd, player: this.b.name, dim: this.b.dim, pos: this.b.pos, window: this.win, title: this.title, forms: this.forms, sidebar: this.sidebar ? { title: this.objectives[this.sidebar], lines: [...this.scores.values()].filter(x => x.o === this.sidebar).sort((a, b) => a.s - b.s) } : null, boss: [...this.boss.values()], titles: this.titles.slice(-4), chat: this.b.msgs.slice(-10), health: this.b.health, inventory: this.inv }; }
}
module.exports = async cfg => {
  const dir = path.resolve(cfg.shots || 'shots'); fs.mkdirSync(dir, { recursive: true }); const b = new Bot({ ...cfg, prefix: cfg.prefix || 'BedBot' }, cfg.index || 1); const v = new View(b);
  for (let k = 0; k < 90 && !b.spawned; k++) await sleep(1000); if (!b.spawned) { console.log('VIEW 沒進服'); process.exit(1); } await sleep(cfg.settleMs || 6000);
  let i = 0; for (const c of ['', ...cfg.commands]) {
    v.forms = []; v.titles = []; b.msgs.length = 0; if (c) b.cmd(c); await sleep(cfg.waitMs || 2500); const s = v.shot(c); s.at = Date.now();
    const f = path.join(dir, String(i++).padStart(3, '0') + '.json'); fs.writeFileSync(f, JSON.stringify(s, (k, x) => typeof x === 'bigint' ? String(x) : x, 1)); console.log('VIEW', f, c || '(進服)', s.window ? `箱子 ${Object.keys(s.window.slots).length} 格` : '', s.forms.length ? `表單 ${s.forms.length}` : '', s.sidebar ? `記分板 ${s.sidebar.lines.length} 行` : '');
    if (cfg.truth) { b.cmd('/truth'); await sleep(900); }
    if (v.win) { b.w('container_close', { window_id: v.win.id, window_type: v.win.type, server: false }); await sleep(700); }
  }
  console.log('VIEW DONE'); try { b.c.close(); } catch {} setTimeout(() => process.exit(), 1500);
};
