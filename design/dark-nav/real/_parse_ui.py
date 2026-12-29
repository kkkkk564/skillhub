import re

s = open("design/dark-nav/real/_ui.xml", encoding="utf-8").read()
keys = ("设置", "主题", "深色", "浅色", "我的", "发现")
for m in re.finditer(r"<node[^>]*>", s):
    tag = m.group(0)
    t = re.search(r'text="([^"]*)"', tag).group(1)
    d = re.search(r'content-desc="([^"]*)"', tag).group(1)
    b = re.search(r'bounds="([^"]*)"', tag).group(1)
    label = (t + " " + d).strip()
    if label and any(k in label for k in keys):
        print(label, b)
