import re
import sys

path = sys.argv[1] if len(sys.argv) > 1 else 'design/dark-nav/real/_ui.xml'
xml = open(path, encoding='utf-8').read()

pat = re.compile(r'<node[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"[^>]*>')
rows = []
for m in pat.finditer(xml):
    x1, y1, x2, y2 = map(int, m.groups())
    tag = m.group(0)
    text = re.search(r'text="([^"]*)"', tag)
    cd = re.search(r'content-desc="([^"]*)"', tag)
    cl = re.search(r'class="([^"]*)"', tag)
    clk = re.search(r'clickable="([^"]*)"', tag)
    rows.append((y1, x1, x2, y2, (x1 + x2) // 2, (y1 + y2) // 2,
                 text.group(1) if text else '',
                 cd.group(1) if cd else '',
                 cl.group(1) if cl else '',
                 clk.group(1) if clk else ''))

for y1, x1, x2, y2, cx, cy, text, cd, cls, clk in rows:
    if y1 < 320:
        print(f'[{x1},{y1}][{x2},{y2}] center=({cx},{cy}) clickable={clk} '
              f'cls={cls.split(".")[-1]} text={text!r} desc={cd!r}')
