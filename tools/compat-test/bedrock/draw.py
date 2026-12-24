#!/usr/bin/env python3
# draw.py <shots folder> <out folder>: pictures of what a Bedrock client was told to show (own simple layout, not the game's textures)
import sys, json, glob, os, re
from PIL import Image, ImageDraw, ImageFont
F = '/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc'
def font(s): return ImageFont.truetype(F, s, index=3)
f12, f14, f16, f20 = font(12), font(14), font(16), font(20)
COL = dict(zip('0123456789abcdef', ['#000000', '#0000aa', '#00aa00', '#00aaaa', '#aa0000', '#aa00aa', '#ffaa00', '#aaaaaa', '#555555', '#5555ff', '#55ff55', '#55ffff', '#ff5555', '#ff55ff', '#ffff55', '#ffffff']))
COL['g'] = '#ddd605'
def plain(s): return re.sub('§.', '', s or '')
def text(d, x, y, s, f, base='#ffffff', width=9999):
    c = base; x0 = x
    for part in re.split('(§.|\n)', s or ''):
        if part == '\n': x = x0; y += f.size + 5; continue
        if len(part) == 2 and part[0] == '§': c = COL.get(part[1].lower(), base if part[1] in 'rR' else c); continue
        for ch in part:
            if ch < ' ' or 0xE000 <= ord(ch) <= 0xF8FF: ch = '□' if ch >= ' ' else ''
            w = d.textlength(ch, font=f)
            if x + w > x0 + width: x = x0; y += f.size + 5
            d.text((x, y), ch, font=f, fill=c); x += w
    return y + f.size + 5
def tint(s): import hashlib; h = hashlib.md5(s.encode()).digest(); return tuple(70 + v % 110 for v in h[:3])
def draw(s, out):
    W, H = 1280, 760; im = Image.new('RGB', (W, H), '#22303c'); d = ImageDraw.Draw(im)
    text(d, 16, 10, '指令：' + (s['cmd'] or '（剛進服）') + '　玩家：' + s['player'] + '　世界：' + str(s['dim']), f16)
    y = 44
    for b in s['boss'][:3]:
        text(d, 460, y, b['t'] or '', f14); p = max(0, min(1, float(b.get('p') or 0))); d.rectangle((420, y + 22, 860, y + 30), fill='#444'); d.rectangle((420, y + 22, 420 + 440 * p, y + 30), fill='#c050d0'); y += 40
    w = s['window']
    if w:
        n = max([w.get('size') or 0] + [int(k) + 1 for k in w['slots']]); rows = max(1, (n + 8) // 9); cell = 58; x0, y0 = 40, max(y, 90)
        d.rectangle((x0 - 10, y0 - 32, x0 + 9 * cell + 10, y0 + rows * cell + 10), fill='#c6c6c6'); text(d, x0, y0 - 28, f"箱子介面（{w['type']}，{n} 格，{len(w['slots'])} 格有物品）", f14, '#222222')
        for i in range(rows * 9):
            x, yy = x0 + i % 9 * cell, y0 + i // 9 * cell; d.rectangle((x, yy, x + cell - 4, yy + cell - 4), fill='#8b8b8b', outline='#555')
            it = w['slots'].get(str(i))
            if it:
                iid = it['id'].split(':')[-1]; d.rectangle((x + 3, yy + 3, x + cell - 7, yy + cell - 7), fill=tint(iid), outline='#e0c0ff' if it.get('ench') else None)
                text(d, x + 4, yy + 3, plain(it['name']) if it['name'] else iid, font(10), '#fff', cell - 12)
                if it['n'] > 1: d.text((x + cell - 24, yy + cell - 24), str(it['n']), font=f14, fill='#ffff80')
        yy = y0 + rows * cell + 20
        for i, it in list(sorted(((int(k), v) for k, v in w['slots'].items())))[:60]:
            if not plain(it['name']).strip() or '不可用的物品欄' in it['name'] or yy > H - 24: continue
            line = f"[{i}] {it['name']}§7 {' / '.join(plain(l) for l in it['lore'][:3] if plain(l).strip())}"
            text(d, x0, yy, line if len(plain(line)) < 62 else line[:66] + '…', f12, '#fff', 900); yy += 18
    for i, fm in enumerate(s['forms'][:2]):
        x0 = 620; yy = 90 + i * 320; t = fm.get('title'); d.rectangle((x0, yy, x0 + 380, yy + 300 if i == 0 and len(s['forms']) > 1 else H - 40), fill='#313233', outline='#888'); yy = text(d, x0 + 12, yy + 8, '表單：' + (t if isinstance(t, str) else json.dumps(t, ensure_ascii=False)), f16, '#fff', 350)
        c = fm.get('content'); 
        if isinstance(c, str): yy = text(d, x0 + 12, yy + 4, c, f12, '#ddd', 350)
        for q in (c if isinstance(c, list) else []): yy = text(d, x0 + 12, yy + 4, f"• {q.get('type')}：{q.get('text')}", f12, '#ddd', 350)
        for b in (fm.get('buttons') or []) + [fm[k] for k in ('button1', 'button2') if fm.get(k)]:
            bt = b.get('text') if isinstance(b, dict) else b
            if yy > H - 70: text(d, x0 + 12, yy, '……', f12); break
            d.rectangle((x0 + 12, yy + 4, x0 + 366, yy + 36), fill='#4c4f52', outline='#aaa'); text(d, x0 + 20, yy + 10, (bt or '').replace('\n', ' '), f14, '#fff', 340); yy += 40
    if s['sidebar']:
        L = s['sidebar']['lines']; x0 = 1030; yy = 120; h = 30 + 21 * len(L); d.rectangle((x0, yy, W - 14, yy + h), fill='#101820'); text(d, x0 + 8, yy + 4, s['sidebar']['title'], f14); yy += 28
        for l in L: text(d, x0 + 8, yy, l['n'], f12, '#fff', 200); yy += 21
    yy = H - 24 - 20 * min(8, len(s['chat']))
    if not w or yy > 640:
        for m in s['chat'][-8:]: text(d, 620 if w or s['forms'] else 16, yy, plain(m)[:90], f12, '#cfd8dc'); yy += 20
    for i, t in enumerate(s['titles'][-1:]): text(d, 1010, H - 60, ('動作列：' if 'action' in t['type'] else t['type'] + '：') + re.sub(' {3,}', '  ', t['text']), f14)
    im.save(out)
src, out = sys.argv[1:3]; os.makedirs(out, exist_ok=True)
for f in sorted(glob.glob(src + '/*.json')): draw(json.load(open(f)), os.path.join(out, os.path.basename(f)[:-5] + '.png'))
print('drawn', len(glob.glob(src + '/*.json')))
