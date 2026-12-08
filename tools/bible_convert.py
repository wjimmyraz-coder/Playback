#!/usr/bin/env python3
"""Mamadika ny Baiboly (USFM zip fr/en + SWORD .imp mg) ho JSON ao amin'ny assets.

Fampiasana:  python tools/bible_convert.py <en_usfm_dir> <fr_usfm_dir> <mg.imp> <out_dir>
Vokatra:     <out_dir>/{mg,fr,en}/NN.json   (NN = 01..66)
Format:      {"c": [[v1, v2, ...], [..]], "t": {"3": "lohateny salamo"}}
             c[toko-1][andininy-1] ; "" = tsy misy andininy (bridge / tsy ao amin'ity dika ity)
"""
import json, os, re, sys

USFM = "GEN EXO LEV NUM DEU JOS JDG RUT 1SA 2SA 1KI 2KI 1CH 2CH EZR NEH EST JOB PSA PRO ECC SNG ISA JER LAM EZK DAN HOS JOL AMO OBA JON MIC NAM HAB ZEP HAG ZEC MAL MAT MRK LUK JHN ACT ROM 1CO 2CO GAL EPH PHP COL 1TH 2TH 1TI 2TI TIT PHM HEB JAS 1PE 2PE 1JN 2JN 3JN JUD REV".split()
OSIS = "Gen Exod Lev Num Deut Josh Judg Ruth 1Sam 2Sam 1Kgs 2Kgs 1Chr 2Chr Ezra Neh Esth Job Ps Prov Eccl Song Isa Jer Lam Ezek Dan Hos Joel Amos Obad Jonah Mic Nah Hab Zeph Hag Zech Mal Matt Mark Luke John Acts Rom 1Cor 2Cor Gal Eph Phil Col 1Thess 2Thess 1Tim 2Tim Titus Phlm Heb Jas 1Pet 2Pet 1John 2John 3John Jude Rev".split()
assert len(USFM) == 66 and len(OSIS) == 66

def clean(s):
    s = re.sub(r'\\f\s.*?\\f\*', '', s, flags=re.S)          # fanamarihana ambany pejy
    s = re.sub(r'\\x\s.*?\\x\*', '', s, flags=re.S)          # fanondroana
    s = re.sub(r'\\\+?w\s+([^|\\]*?)(\|[^\\]*)?\\\+?w\*', r'\1', s)  # \w teny|strong..\w*
    s = re.sub(r'\\\+?wh\s+([^\\]*?)\\\+?wh\*', r'\1', s)
    s = re.sub(r'\\\+?[a-z]+[0-9]?\*?', '', s)               # marika sisa (\add, \nd, \wj, \qs...)
    s = s.replace('|', '')
    return re.sub(r'\s+', ' ', s).strip()

def parse_usfm(path):
    raw = open(path, encoding='utf-8').read()
    chapters, titles = {}, {}
    ch, vs = 0, None
    # tehirizo ao anaty lisitra: (marika, andian-teny)
    for line in raw.split('\n'):
        m = re.match(r'\\(\w+)\s*(.*)$', line.rstrip())
        if not m:
            if vs is not None and line.strip():
                chapters[ch][vs] += ' ' + line.strip()
            continue
        tag, rest = m.group(1), m.group(2)
        if tag == 'c':
            ch = int(re.match(r'\d+', rest).group()); chapters.setdefault(ch, {}); vs = None
        elif tag == 'd' and ch:
            titles[ch] = (titles.get(ch, '') + ' ' + rest).strip()
        elif tag == 'v':
            vm = re.match(r'(\d+)\S*\s*(.*)$', rest)
            if not vm or not ch: continue
            vs = int(vm.group(1))
            chapters[ch][vs] = vm.group(2)
        elif tag in ('p', 'm', 'q', 'q1', 'q2', 'q3', 'q4', 'qr', 'qc', 'qm1', 'qm2', 'pi', 'pi1', 'pi2', 'mi', 'nb', 'li', 'li1', 'li2', 'ph', 'ph1', 'ph2', 'b', 'qs', 'qa'):
            if vs is not None and rest.strip() and tag != 'qa':
                chapters[ch][vs] += ' ' + rest
        # marika hafa (s, r, mt, h, toc, ip, id...) : lavina
    out = []
    for c in sorted(chapters):
        d = chapters[c]
        n = max(d) if d else 0
        out.append([clean(d.get(i, '')) for i in range(1, n + 1)])
    return {"c": out, "t": {str(k): clean(v) for k, v in titles.items() if clean(v)}}

def find(dirp, code):
    for f in os.listdir(dirp):
        if f.endswith('.usfm') and re.match(r'\d+-' + code, f):
            return os.path.join(dirp, f)

def parse_imp(path):
    books = {}
    key, buf = None, []
    def flush():
        if key: 
            m = re.match(r'(\w+)\s+(\d+):(\d+)', key)
            b, c, v = m.group(1), int(m.group(2)), int(m.group(3))
            books.setdefault(b, {}).setdefault(c, {})[v] = clean(' '.join(buf))
    for line in open(path, encoding='utf-8'):
        line = line.rstrip('\n')
        if line.startswith('$$$'):
            flush(); key, buf = line[3:].strip(), []
        else:
            buf.append(line)
    flush()
    return books

def write(out, lang, idx, data):
    d = os.path.join(out, lang); os.makedirs(d, exist_ok=True)
    with open(os.path.join(d, '%02d.json' % idx), 'w', encoding='utf-8') as f:
        json.dump(data, f, ensure_ascii=False, separators=(',', ':'))

def main():
    en, fr, imp, out = sys.argv[1:5]
    stats = {}
    for i, code in enumerate(USFM, 1):
        for lang, dirp in (('en', en), ('fr', fr)):
            p = find(dirp, code)
            if not p: print('MANQUE', lang, code); continue
            data = parse_usfm(p); write(out, lang, i, data)
            stats[(lang, i)] = sum(1 for c in data['c'] for v in c if v)
    mg = parse_imp(imp)
    for i, o in enumerate(OSIS, 1):
        b = mg.get(o)
        if not b: print('MANQUE mg', o); continue
        chs = []
        for c in range(1, max(b) + 1):
            d = b.get(c, {}); n = max(d) if d else 0
            chs.append([d.get(v, '') for v in range(1, n + 1)])
        write(out, 'mg', i, {"c": chs, "t": {}})
        stats[('mg', i)] = sum(1 for c in chs for v in c if v)
    for lang in ('mg', 'fr', 'en'):
        print(lang, sum(v for (l, _), v in stats.items() if l == lang), 'andininy')

if __name__ == '__main__':
    main()
