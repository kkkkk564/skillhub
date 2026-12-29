import re
import sys

path = sys.argv[1] if len(sys.argv) > 1 else 'design/dark-nav/real/_ui.xml'
xml = open(path, encoding='utf-8').read()

for m in re.finditer(r'<node[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"[^>]*>', xml):
    tag = m.group(0)
    x1, y1, x2, y2 = map(int, m.groups())
    text = re.search(r'text="([^"]*)"', tag)
    cd = re.search(r'content-desc="([^"]*)"', tag)
    cls = re.search(r'class="([^"]*)"', tag)
    label = (text.group(1) if text else '') or (cd.group(1) if cd else '')
    if not label:
        continue
    print(f'{label!r:40} bounds=({x1},{y1})-({x2},{y2}) center=({(x1+x2)//2},{(y1+y2)//2}) cls={cls.group(1).split(".")[-1] if cls else ""}')
