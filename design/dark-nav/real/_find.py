import re
import sys

path = r"design/dark-nav/real/_ui.xml"
x = open(path, encoding="utf-8").read()
keys = sys.argv[1:] or ["设置", "主题外观", "浅色", "深色"]
for m in re.finditer(r"<node[^>]*>", x):
    t = m.group(0)
    txt = re.search(r'text="([^"]*)"', t)
    cd = re.search(r'content-desc="([^"]*)"', t)
    b = re.search(r'bounds="([^"]*)"', t)
    label = (txt.group(1) if txt else "") + "|" + (cd.group(1) if cd else "")
    if any(k in label for k in keys):
        print(label[:30], b.group(1) if b else "")
