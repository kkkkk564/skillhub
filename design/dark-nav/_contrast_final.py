# -*- coding: utf-8 -*-
"""终版 token 对比度验算（WCAG 2.1）。运行：python design/dark-nav/_contrast_final.py"""


def rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def lum(c):
    def f(v):
        v /= 255
        return v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4
    r, g, b = (f(x) for x in c)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def cr(a, b):
    la, lb = lum(a), lum(b)
    hi, lo = max(la, lb), min(la, lb)
    return (hi + 0.05) / (lo + 0.05)


def over(fg, alpha, bg):
    return tuple(round(fg[i] * alpha + bg[i] * (1 - alpha)) for i in range(3))


def hexs(c):
    return "#%02X%02X%02X" % c


BG = rgb("#0F1216")     # 页面底
CARD = rgb("#191D24")   # 卡片底（导航浮在卡片上时最接近的实底）

# 玻璃有效色：tint @ alpha 叠在卡片上（忽略模糊带来的轻微提亮）
eff = {
    "现状": over(rgb("#191D24"), .66, CARD),
    "A": over(rgb("#2A3047"), .78, CARD),
    "B": over(rgb("#212630"), .78, CARD),
    "C": rgb("#232833"),
}
rows = [
    ("现状", "选中图标", "#655CE8", "#272C50", "图标 ≥3"),
    ("现状", "选中文字", "#ABA4F6", "#272C50", "文字 ≥4.5"),
    ("现状", "未选中图标/文字", "#A7AFBC", hexs(eff["现状"]), "文字 ≥4.5"),
    ("A", "选中图标/文字（白）", "#FFFFFF", "#5148D9", "文字 ≥4.5"),
    ("A", "未选中图标/文字", "#A2AAB8", hexs(eff["A"]), "文字 ≥4.5"),
    ("B", "选中图标/文字（深墨）", "#171B23", "#E8EBF2", "文字 ≥4.5"),
    ("B", "未选中图标/文字", "#A9B1BF", hexs(eff["B"]), "文字 ≥4.5"),
    ("C", "选中图标/文字", "#D8D4FF", "#323A63", "文字 ≥4.5"),
    ("C", "未选中图标/文字", "#9AA3B2", hexs(eff["C"]), "文字 ≥4.5"),
]
print("| 方案 | 元素 | 前景 | 背景 | 对比度 | 门槛 |")
print("|---|---|---|---|---|---|")
for name, el, fg, bg, need in rows:
    print(f"| {name} | {el} | `{fg}` | `{bg}` | **{cr(rgb(fg), rgb(bg)):.2f}:1** | {need} |")

print()
print("玻璃有效色 / 与页面底、卡片底的分离度：")
for k, c in eff.items():
    print(f"  {k}: {hexs(c)}  vs bg {cr(c, BG):.2f}:1  vs card {cr(c, CARD):.2f}:1")
print(f"  A 玻璃 tint #2A3047 @78% 叠卡片 -> {hexs(eff['A'])}")
print(f"  B 玻璃 tint #212630 @78% 叠卡片 -> {hexs(eff['B'])}")
print()
print("FAB：white on #655CE8 = %.2f:1；white on #5148D9 = %.2f:1" % (
    cr(rgb("#FFFFFF"), rgb("#655CE8")), cr(rgb("#FFFFFF"), rgb("#5148D9"))))
print("层级：B 的选中胶囊 %s 亮度 %.3f > FAB #655CE8 亮度 %.3f（白胶囊更亮，需接受主次对调）" % (
    "#E8EBF2", lum(rgb("#E8EBF2")), lum(rgb("#655CE8"))))
