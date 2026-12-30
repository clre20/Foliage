#!/usr/bin/env python3
# compare.py <shots folder> <server log>: is what the Bedrock client was told to show what the server has?
import sys, json, glob, re
plain = lambda s: re.sub('§.', '', s or '').strip()
shots = [json.load(open(f)) for f in sorted(glob.glob(sys.argv[1] + '/*.json'))]
who = shots[0]['player'] if shots else ''
truth = [json.loads(l[l.index('TRUTH ') + 6:]) for l in open(sys.argv[2], encoding='utf8', errors='replace') if 'TRUTH {' in l]
truth = [t for t in truth if t['player'].lstrip('.') == who.lstrip('.')][-len(shots):]
print(f'{who}: {len(shots)} shots, {len(truth)} server states'); bad = 0
for s, t in zip(shots, truth):
    e = []; w = s['window']; chest = t['type'] not in ('CRAFTING', 'CREATIVE')
    if chest and not s['forms']:
        if not w: e.append(f"伺服器開著 {t['type']}「{t['title']}」，客戶端沒有")
        else:
            a, b = w['slots'], t['slots']
            for k in sorted(set(a) | set(b), key=int):
                if int(k) >= t['size']: continue
                if k not in a: e.append(f"格 {k} 客戶端是空的，應為 {b[k]['id']}")
                elif k not in b: e.append(f"格 {k} 客戶端多了 {a[k]['id']}")
                else:
                    if a[k]['n'] != b[k]['n']: e.append(f"格 {k} 數量 {a[k]['n']} ≠ {b[k]['n']}")
                    if b[k]['name'] is not None and plain(a[k]['name']) != plain(b[k]['name']): e.append(f"格 {k} 名稱「{plain(a[k]['name'])}」≠「{plain(b[k]['name'])}」")
    elif w and not chest: e.append(f"客戶端開著 {w['type']}，伺服器沒有")
    if t['sidebar'] is not None and (not s['sidebar'] or plain(s['sidebar']['title']) != plain(t['sidebar'])): e.append(f"記分板標題 {s['sidebar'] and s['sidebar']['title']} ≠ {t['sidebar']}")
    p = s.get('pos') or {}
    if p and max(abs(p['x'] - t['pos'][0]), abs(p['z'] - t['pos'][2])) > 1.5: e.append(f"位置 {p} ≠ {t['pos']}")
    bad += bool(e); print('OK ' if not e else 'BAD', s['cmd'] or '(進服)', f"{t['type']} {len(t['slots'])} 格" if chest else '', f"表單 {len(s['forms'])}" if s['forms'] else '', *e[:6], sep=' | ')
print('all match' if not bad else f'{bad} differ')
