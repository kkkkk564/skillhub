"""真机对比拼图：2.1.2 现状 vs 2.1.3 方案 B（同一台 OPPO PHQ110 1080×2412）。"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
OLD = ROOT.parents[2] / "docs/design/dark-theme/screens/real-device/dark-discover.png"
NEW = ROOT / "dark-b-discover.png"
OUT = ROOT / "compare-real.png"

FONT = "C:/Windows/Fonts/msyhbd.ttc"
FONT_R = "C:/Windows/Fonts/msyh.ttc"

BG = (11, 13, 17)
INK = (242, 244, 248)
INK2 = (154, 163, 178)
ACCENT = (156, 149, 255)

# 裁导航条 + FAB（1080 宽屏，导航本体 y 2178..2352，FAB 846..1020）
BOX = (250, 2140, 1030, 2360)


def font(size: int, bold: bool = True) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(FONT if bold else FONT_R, size)


def main() -> None:
    old = Image.open(OLD).convert("RGB").crop(BOX)
    new = Image.open(NEW).convert("RGB").crop(BOX)
    scale = 1.7
    old = old.resize((int(old.width * scale), int(old.height * scale)), Image.LANCZOS)
    new = new.resize((int(new.width * scale), int(new.height * scale)), Image.LANCZOS)

    pad, gap, top, bottom = 40, 36, 154, 84
    w = pad * 2 + old.width + gap + new.width
    h = top + old.height + bottom
    im = Image.new("RGB", (w, h), BG)
    d = ImageDraw.Draw(im)

    d.text((pad, 24), "真机对比 · 深色底部导航", font=font(38), fill=INK)
    d.text((pad, 76), "OPPO PHQ110 · 1080×2412 · 同一导航区域放大", font=font(19, False), fill=INK2)

    x2 = pad + old.width + gap
    im.paste(old, (pad, top))
    im.paste(new, (x2, top))

    d.text((pad, 112), "2.1.2 现状：灰玻璃 + 深靛胶囊", font=font(26), fill=INK2)
    d.text((x2, 112), "2.1.3 方案 B：冷炭玻璃 + 月光白胶囊", font=font(26), fill=ACCENT)

    d.text((pad, top + old.height + 18), "选中图标 2.72:1 · 胶囊与 FAB 两套强调", font=font(19, False), fill=INK2)
    d.text((x2, top + new.height + 18), "深墨 on 近白 14.45:1 · FAB 90%", font=font(19, False), fill=INK2)

    im.save(OUT)
    print("saved", OUT, im.size)


if __name__ == "__main__":
    main()
