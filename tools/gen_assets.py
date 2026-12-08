#!/usr/bin/env python3
"""DB (fihirana_baiboly.db) -> assets Baiboly + Fihirana. Usage: gen_assets.py <db> <assets_dir>"""
import sqlite3, json, os, sys, shutil, re
db, A = sys.argv[1:3]
c = sqlite3.connect('file:%s?mode=ro' % db, uri=True)
KEEP = {'mg1865': 'mg', 'diem': 'mg', 'kjv': 'en', 'ls': 'fr', 'bdm': 'fr'}   # DIEM tafiditra na tsy feno; HEB (tsy angatahana) tsy ampidirina
tr = {r[1]: r for r in c.execute("select id,code,name,short,lang from bible_tr order by ord")}
bdir = os.path.join(A, 'bible')
web = os.path.join(bdir, 'en')
if os.path.isdir(web) and not os.path.isdir(os.path.join(bdir, 'web')): os.rename(web, os.path.join(bdir, 'web'))
for l in ('mg', 'fr'): shutil.rmtree(os.path.join(bdir, l), ignore_errors=True)
versions = []
for code, lang in KEEP.items():
    tid, _, name, short, _ = tr[code]
    d = os.path.join(bdir, code); os.makedirs(d, exist_ok=True)
    books = {}
    for b, ch, v, t, h in c.execute("select book,chapter,verse,text,heading from bible_verses where tr=? order by book,chapter,verse", (tid,)):
        bk = books.setdefault(b // 10, {'c': {}, 't': {}})
        bk['c'].setdefault(ch, {})[v] = re.sub(r'<[^>]+>', '', (t or '')).strip()
        if h and h.strip() and v == 1: bk['t'][str(ch)] = re.sub(r'<[^>]+>', '', h).strip()
    assert len(books) == 66, code
    for b in range(1, 67):
        chs = books[b]['c']
        out = [[chs[ch].get(v, '') for v in range(1, max(chs[ch]) + 1)] for ch in range(1, max(chs) + 1)]
        json.dump({'c': out, 't': books[b]['t']}, open(os.path.join(d, '%02d.json' % b), 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
    versions.append({'code': code, 'name': name, 'short': short, 'lang': lang})
versions.append({'code': 'web', 'name': 'World English Bible', 'short': 'WEB', 'lang': 'en'})
order = {'mg': 0, 'fr': 1, 'en': 2}
versions.sort(key=lambda v: order[v['lang']])
json.dump(versions, open(os.path.join(bdir, 'versions.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
# Hymns
themes = {(l, i): n for l, i, n in c.execute("select lang,id,name from hymn_themes")}
langs = [dict(zip(('code', 'name', 'short'), r)) for r in c.execute("select code,name,short from hymn_langs order by ord")]
st = {}
for l, n, k, t in c.execute("select lang,num,kind,text from stanzas order by lang,num,idx"): st.setdefault((l, n), []).append([k, t])
def clean_url(u):
    u = (u or '').strip()
    return re.sub(r'=\.mp3$', '', u)
hy = []
for l, n, title, theme, url, dl in c.execute("select lang,num,title,theme,url,dl from hymns order by lang,num"):
    audio = [clean_url(x) for x in (dl, url) if x and x.strip()]
    hy.append({'lang': l, 'number': n, 'title': title, 'category': themes.get((l, theme), ''), 'stanzas': st[(l, n)], 'audio': audio})
os.makedirs(os.path.join(A, 'hymns'), exist_ok=True)
json.dump({'langs': langs, 'hymns': hy}, open(os.path.join(A, 'hymns', 'hymns.json'), 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
print('versions', [v['code'] for v in versions], 'hymns', len(hy), 'audio', sum(1 for h in hy if h['audio']))
