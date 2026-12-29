# -*- coding: utf-8 -*-
"""
SkillHub 深色底部导航 · 配色方案预览生成器（Pillow 绘制，仅供设计评审）。

产出（preview/）：
  00-current.png        现状 2.1.2（深色玻璃 #191D24@66% + #272C50 选中胶囊）
  01-option-a.png       方案 A 靛蓝夜光（深靛玻璃 + 实心靛蓝胶囊 + 白字）
  02-option-b.png       方案 B 月光白胶囊（冷炭玻璃 + 近白胶囊 + 深墨字）
  03-option-c.png       方案 C 哑光石墨（无模糊实底 + 描边胶囊 + 亮靛字）
  compare.png           四机并排对比
  compare-nav-zoom.png  2×2 导航特写
运行：python design/dark-nav/render_previews.py
"""
import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageEnhance

S = 4                      # 绘制倍率：先 4x 画，再降采样到 3x 消锯齿
OUT = 3
DW, DH = 390, 844
W, H = DW * S, DH * S
HERE = os.path.dirname(os.path.abspath(__file__))
PREV = os.path.join(HERE, "preview")
os.makedirs(PREV, exist_ok=True)

FONT_R = r"C:\Windows\Fonts\msyh.ttc"
FONT_B = r"C:\Windows\Fonts\msyhbd.ttc"
_fc = {}


def dp(v):
    return int(round(v * S))


def font(size, bold=False, scale=S):
    key = (size, bold, scale)
    if key not in _fc:
        _fc[key] = ImageFont.truetype(FONT_B if bold else FONT_R, int(round(size * scale)))
    return _fc[key]


def hx(h, a=255):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


def T(d, x, y, s, size, col, bold=False, anchor="la", scale=S):
    d.text((x, y), s, font=font(size, bold, scale), fill=col, anchor=anchor)


def Tpx(d, x, y, s, px, col, bold=False, anchor="la"):
    d.text((x, y), s, font=font(px, bold, 1), fill=col, anchor=anchor)


def tw(d, s, size, bold=False):
    return d.textlength(s, font=font(size, bold))


def wrap(d, s, size, maxw):
    out, cur = [], ""
    for ch in s:
        if ch == "\n":
            out.append(cur); cur = ""; continue
        if tw(d, cur + ch, size) > maxw and cur:
            out.append(cur); cur = ch
        else:
            cur += ch
    if cur:
        out.append(cur)
    return out


def mask_round(size, r):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), r, fill=255)
    return m


def layer_round(size, r, fill):
    ov = Image.new("RGBA", size, (0, 0, 0, 0))
    ImageDraw.Draw(ov).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), r, fill=fill)
    return ov


# ---------------------------------------------------------------- icons
def ic_compass(d, cx, cy, r, col, w):
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=col, width=w)
    pts = [(cx, cy - r * 0.52), (cx + r * 0.28, cy), (cx, cy + r * 0.52), (cx - r * 0.28, cy)]
    d.polygon(pts, fill=col)


def ic_person(d, cx, cy, r, col, w):
    d.ellipse((cx - r * 0.40, cy - r * 0.86, cx + r * 0.40, cy - r * 0.06), outline=col, width=w)
    d.arc((cx - r * 0.82, cy - r * 0.06, cx + r * 0.82, cy + r * 1.5),
          180, 360, fill=col, width=w)


def ic_search(d, cx, cy, r, col, w):
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=col, width=w)
    k = r * 0.72
    d.line((cx + k, cy + k, cx + r * 1.5, cy + r * 1.5), fill=col, width=w)


def ic_more(d, cx, cy, r, col):
    for dx in (-1.55, 0, 1.55):
        d.ellipse((cx + dx * r - r * 0.46, cy - r * 0.46,
                   cx + dx * r + r * 0.46, cy + r * 0.46), fill=col)


def ic_plus(d, cx, cy, r, col, w):
    d.line((cx - r, cy, cx + r, cy), fill=col, width=w)
    d.line((cx, cy - r, cx, cy + r), fill=col, width=w)


def ic_wifi(d, cx, y, col):
    r = dp(7.4)
    for k in (1.0, 0.62, 0.26):
        d.arc((cx - r * k, y - r * k * 0.72, cx + r * k, y + r * k * 0.72),
              215, 325, fill=col, width=dp(1.1))
    d.ellipse((cx - dp(1.1), y + dp(3.1), cx + dp(1.1), y + dp(5.3)), fill=col)


def battery(d, x, y, col):
    w, h = dp(20), dp(10)
    d.rounded_rectangle((x, y, x + w, y + h), dp(2.6), outline=col, width=dp(0.9))
    d.rounded_rectangle((x + dp(1.6), y + dp(1.6), x + w - dp(5.2), y + h - dp(1.6)),
                        dp(1.5), fill=col)
    d.rounded_rectangle((x + w + dp(0.5), y + dp(3), x + w + dp(2), y + dp(7)),
                        dp(0.8), fill=col)


# ---------------------------------------------------------------- content
CARDS = [
    ("D", "#EB5757", "睡觉", "v1.0.0", "昨天", ["酒店试睡"]),
    ("短", "#F2994A", "短视频脚本分镜生成器", "v1.0.1", "昨天",
     ["输入主题、平台和时长，输出前 3 秒钩子、逐", "镜分镜表、台词字幕和拍摄清单。"]),
    ("S", "#2D9CDB", "SQL 查询优化助手", "v1.0.1", "昨天",
     ["根据表结构、索引和 EXPLAIN 诊断慢 SQL，", "给出等价改写、索引建议和验证方案。"]),
    ("会", "#27AE60", "会议纪要生成器", "v1.0.2", "今天",
     ["把会议录音转写或聊天记录整理成结构化纪", "要，自动提取待办、负责人和截止时间。"]),
    ("简", "#9B51E0", "简历优化顾问", "v1.0.1", "昨天",
     ["对照目标岗位 JD 优化简历，给出关键词覆盖、", "STAR 改写和删减建议。"]),
]


def draw_status_bar(im, col):
    d = ImageDraw.Draw(im)
    T(d, dp(24), dp(11), "00:14", 13, col, True)
    ic_wifi(d, W - dp(58), dp(17), col)
    battery(d, W - dp(38), dp(12), col)


def draw_header(im, text="#F2F4F8", sub="#7E8794"):
    d = ImageDraw.Draw(im)
    T(d, dp(22), dp(48), "发现", 30, text, True)
    for cx, kind in ((W - dp(88), "search"), (W - dp(34), "more")):
        cy = dp(66)
        r = dp(21)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=hx("#222731"))
        if kind == "search":
            ic_search(d, cx - dp(1), cy - dp(1), dp(6.6), text, dp(1.7))
        else:
            ic_more(d, cx, cy, dp(1.5), text)


def draw_card(im, x, y, w, card):
    letter, tone, title, ver, date, desc = card
    d = ImageDraw.Draw(im)
    pad = dp(16)
    line_h = dp(22)
    hh = dp(66) + line_h * len(desc) + dp(30)
    d.rounded_rectangle((x, y, x + w, y + hh), dp(20), fill=hx("#191D24"),
                        outline=hx("#313845", 190), width=dp(0.8))
    # avatar
    ar = dp(19)
    acx, acy = x + pad + ar, y + pad + ar
    d.ellipse((acx - ar, acy - ar, acx + ar, acy + ar), fill=hx(tone))
    T(d, acx, acy, letter, 15, hx("#FFFFFF"), True, "mm")
    # title row
    tx = acx + ar + dp(11)
    T(d, tx, y + pad + dp(2), title, 16.5, hx("#F2F4F8"), True)
    ttw = tw(d, title, 16.5, True)
    T(d, tx + ttw + dp(7), y + pad + dp(7), ver, 10.5, hx("#7E8794"))
    T(d, x + w - pad, y + pad + dp(7), date, 11.5, hx("#7E8794"), anchor="ra")
    # divider
    dy = y + dp(66)
    d.line((x + pad, dy, x + w - pad, dy), fill=hx("#252B34"), width=dp(0.9))
    # desc
    yy = dy + dp(13)
    for ln in desc:
        T(d, x + pad, yy, ln, 14, hx("#C6CCD6"))
        yy += line_h
    # footer
    T(d, x + w - pad, y + hh - dp(17), "0 次使用", 11, hx("#7E8794"), anchor="ra")
    return hh


def draw_content(im):
    d = ImageDraw.Draw(im)
    x, w = dp(18), W - dp(36)
    y = dp(112)
    for card in CARDS:
        hh = draw_card(im, x, y, w, card)
        y += hh + dp(11)
        if y > H:
            break


# ---------------------------------------------------------------- glass
def glass(im, box, radius, tint, alpha, rim=None, sheen=None, blur=42,
          shadow=None, border=None, inner_top=None):
    """在 RGBA 图上绘制一块磨砂玻璃（或实底）表面。"""
    x0, y0, x1, y1 = [int(v) for v in box]
    w, h = x1 - x0, y1 - y0
    r = radius
    if shadow:
        sc, sa, sb = shadow
        pad = dp(30)
        sh = Image.new("RGBA", (w + pad * 2, h + pad * 2), (0, 0, 0, 0))
        ImageDraw.Draw(sh).rounded_rectangle(
            (pad, pad, pad + w, pad + h), r, fill=sc + (sa,))
        sh = sh.filter(ImageFilter.GaussianBlur(sb))
        im.alpha_composite(sh, (x0 - pad, y0 - pad))
    if blur:
        region = im.crop((x0, y0, x1, y1)).filter(ImageFilter.GaussianBlur(blur))
        region = ImageEnhance.Color(region).enhance(1.32)
        if alpha > 0:
            region = Image.alpha_composite(region, layer_round((w, h), r, tint + (int(255 * alpha),)))
        if sheen:
            g = Image.new("RGBA", (w, h))
            gd = ImageDraw.Draw(g)
            for i in range(h):
                t = i / max(1, h - 1)
                if t < 0.5:
                    k = 1 - t / 0.5
                    a = int(sheen[1] * k)
                elif t < 0.8:
                    k = 1 - (t - 0.5) / 0.3
                    a = int(sheen[2] * k)
                else:
                    a = 0
                gd.line((0, i, w, i), fill=sheen[0] + (a,))
            region = Image.alpha_composite(region, g)
        m = mask_round((w, h), r)
        im.paste(region, (x0, y0), m)
    else:
        im.alpha_composite(layer_round((w, h), r, tint + (255,)), (x0, y0))
    if border:
        bcol = hx(border) if isinstance(border, str) else border
        ov = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        ImageDraw.Draw(ov).rounded_rectangle((0, 0, w - 1, h - 1), r,
                                             outline=bcol + (255,) if len(bcol) == 3 else bcol,
                                             width=dp(1))
        im.alpha_composite(ov, (x0, y0))
    if inner_top:
        ov = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        gd = ImageDraw.Draw(ov)
        for i in range(dp(5)):
            a = int(inner_top * (1 - i / dp(5)))
            gd.line((0, i, w, i), fill=(255, 255, 255, a))
        ov.putalpha(Image.composite(ov.getchannel("A"), Image.new("L", (w, h), 0),
                                    mask_round((w, h), r)))
        im.alpha_composite(ov, (x0, y0))
    if rim:
        ov = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        ImageDraw.Draw(ov).rounded_rectangle((0, 0, w - 1, h - 1), r,
                                             outline=rim, width=max(2, dp(1)))
        im.alpha_composite(ov, (x0, y0))


def draw_nav(im, v, active=0):
    d = ImageDraw.Draw(im)
    nw, nh = dp(180), dp(58)
    nx, ny = (W - nw) // 2, H - dp(26) - nh
    fw, fh = dp(58), dp(58)
    fx, fy = W - dp(20) - fw, H - dp(26) - fh

    # 导航玻璃 / 实底
    glass(im, (nx, ny, nx + nw, ny + nh), nh // 2, hx(v["tint"])[:3],
          v["tint_a"], rim=v.get("rim"), sheen=v.get("sheen"),
          blur=v.get("blur", 42), shadow=v.get("shadow"),
          border=v.get("border"), inner_top=v.get("inner_top"))

    # 选中胶囊
    pw, ph = dp(66), dp(50)
    px = nx + dp(12) + active * dp(90)
    py = ny + dp(4)
    if v.get("glow"):
        gp = dp(12)
        gl = Image.new("RGBA", (pw + gp * 2, ph + gp * 2), (0, 0, 0, 0))
        ImageDraw.Draw(gl).rounded_rectangle((gp, gp, gp + pw, gp + ph), ph // 2,
                                             fill=v["glow"])
        gl = gl.filter(ImageFilter.GaussianBlur(dp(9)))
        im.alpha_composite(gl, (px - gp, py - gp))
    d.rounded_rectangle((px, py, px + pw, py + ph), ph // 2, fill=hx(v["pill"]))
    if v.get("pill_border"):
        d.rounded_rectangle((px, py, px + pw, py + ph), ph // 2,
                            outline=v["pill_border"], width=dp(1))
    # 胶囊顶部内高光
    ov = Image.new("RGBA", (pw, ph), (0, 0, 0, 0))
    gd = ImageDraw.Draw(ov)
    for i in range(dp(10)):
        a = int(v.get("pill_hi", 0) * (1 - i / dp(10)))
        gd.line((0, i, pw, i), fill=(255, 255, 255, a))
    ov.putalpha(Image.composite(ov.getchannel("A"), Image.new("L", (pw, ph), 0),
                                mask_round((pw, ph), ph // 2)))
    im.alpha_composite(ov, (px, py))

    items = [("发现", ic_compass), ("我的", ic_person)]
    for i, (label, icon) in enumerate(items):
        cx = nx + dp(45) + i * dp(90)
        icon_col = hx(v["ink"] if i == active else v["inactive"])
        label_col = hx(v["ink"] if i == active else v["inactive"])
        icon(d, cx, ny + dp(21), dp(10.5), icon_col, dp(1.75))
        T(d, cx, ny + dp(39), label, 10.5, label_col, True, "ma")

    # FAB
    if v.get("fab_solid"):
        sc, sa, sb = v["fab_shadow"]
        pad = dp(28)
        sh = Image.new("RGBA", (fw + pad * 2, fh + pad * 2), (0, 0, 0, 0))
        ImageDraw.Draw(sh).ellipse((pad, pad, pad + fw, pad + fh), fill=sc + (sa,))
        sh = sh.filter(ImageFilter.GaussianBlur(sb))
        im.alpha_composite(sh, (fx - pad, fy - pad))
        d.ellipse((fx, fy, fx + fw, fy + fh), fill=hx(v["fab"]))
        d.ellipse((fx, fy, fx + fw, fy + fh), outline=hx("#FFFFFF", 40), width=dp(1))
    else:
        glass(im, (fx, fy, fx + fw, fy + fh), fw // 2, hx("#655CE8")[:3],
              v.get("fab_a", 0.78), rim=hx("#FFFFFF", 100),
              sheen=(hx("#FFFFFF")[:3], 30, 6) if v.get("fab_sheen") else None, blur=42,
              shadow=((67, 56, 202), 56, dp(10)), inner_top=30)
    ic_plus(d, fx + fw // 2, fy + fh // 2, dp(11), hx("#FFFFFF"), dp(2.4))


VARIANTS = {
    "current": dict(
        tint="#191D24", tint_a=0.66, rim=hx("#FFFFFF", 31),
        sheen=(hx("#FFFFFF")[:3], 51, 13), pill="#272C50",
        ink="#FFFFFF", inactive="#A7AFBC", pill_hi=0,
        shadow=((20, 22, 26), 26, dp(10)), blur=42,
    ),
    "a": dict(
        tint="#2A3047", tint_a=0.78, rim=hx("#FFFFFF", 46),
        sheen=(hx("#FFFFFF")[:3], 51, 13), pill="#5148D9", pill_border=hx("#9C95FF", 60),
        ink="#FFFFFF", inactive="#A2AAB8", pill_hi=0,
        shadow=((10, 8, 40), 70, dp(11)), blur=42, fab_a=0.78, fab_sheen=True,
    ),
    "b": dict(
        tint="#212630", tint_a=0.78, rim=hx("#FFFFFF", 40),
        sheen=(hx("#FFFFFF")[:3], 51, 13), pill="#E8EBF2",
        ink="#171B23", inactive="#A9B1BF", pill_hi=0,
        shadow=((0, 0, 0), 60, dp(11)), blur=42, fab_a=0.9, fab_sheen=True,
    ),
    "c": dict(
        tint="#232833", tint_a=1.0, border="#39414F", inner_top=16,
        pill="#323A63", pill_border=hx("#B7B0FF", 55), pill_hi=22,
        ink="#D8D4FF", inactive="#9AA3B2",
        shadow=((0, 0, 0), 70, dp(10)), blur=0, fab_solid=True,
        fab="#5148D9", fab_shadow=((0, 0, 0), 80, dp(10)),
    ),
}


def build(key, active=0):
    im = Image.new("RGBA", (W, H), hx("#0F1216"))
    draw_content(im)
    draw_status_bar(im, hx("#F2F4F8"))
    draw_header(im)
    draw_nav(im, VARIANTS[key], active)
    # 系统手势条（极淡，仅交代安全区）
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((W // 2 - dp(20), H - dp(9), W // 2 + dp(20), H - dp(6)),
                        dp(2), fill=hx("#FFFFFF", 56))
    return im.convert("RGB")


def save(im, name):
    out = im.resize((DW * OUT, DH * OUT), Image.LANCZOS)
    out.save(os.path.join(PREV, name), quality=95)
    return out


# ---------------------------------------------------------------- sheets
def stage(w, h):
    im = Image.new("RGB", (w, h), hx("#0A0C10")[:3])
    # 顶部极淡冷光，避免死黑
    ov = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(ov)
    for i in range(h):
        a = int(16 * (1 - i / h))
        gd.line((0, i, w, i), fill=(120, 130, 255, a))
    return Image.alpha_composite(im.convert("RGBA"), ov)


def phone(im, thumb, x, y, scale, radius):
    w, h = int(DW * OUT * scale), int(DH * OUT * scale)
    t = thumb.resize((w, h), Image.LANCZOS)
    m = mask_round((w, h), radius)
    im.paste(t, (x, y), m)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((x, y, x + w, y + h), radius, outline=hx("#2A303B"), width=max(1, int(scale * 3)))


def compose():
    scale = 0.265
    pw, ph = int(DW * OUT * scale), int(DH * OUT * scale)
    gap = 44
    left = 56
    top = 172
    cw = left * 2 + pw * 4 + gap * 3
    ch = top + ph + 132
    im = stage(cw, ch)
    d = ImageDraw.Draw(im)
    Tpx(d, left, 46, "深色底部导航 · 配色方案对比", 34, hx("#F2F4F8"), True)
    Tpx(d, left, 96, "同一屏内容、同一几何尺寸，只换导航材质与配色（390×844dp 等比示意，以真机为准）",
        15, hx("#8A93A2"))
    names = [("current", "现状 2.1.2", "灰玻璃 · 深靛胶囊 · 选中图标 2.7:1"),
             ("a", "方案 A · 靛蓝夜光（推荐）", "深靛玻璃 · 实心靛胶囊 · 白字 6.4:1"),
             ("b", "方案 B · 月光白胶囊", "冷炭玻璃 · 近白胶囊 · 深墨 14.5:1"),
             ("c", "方案 C · 哑光石墨", "无模糊实底 · 描边靛胶囊 · 亮靛 7.7:1")]
    for i, (key, title, note) in enumerate(names):
        x = left + i * (pw + gap)
        thumb = THUMBS[key]
        phone(im, thumb, x, top, scale, int(22 * OUT * scale))
        Tpx(d, x, top + ph + 16, title, 19, hx("#EAEEF5"), True)
        Tpx(d, x, top + ph + 46, note, 14.5, hx("#87909F"))
        # 色点：玻璃底 / 胶囊
        v = VARIANTS[key]
        d.ellipse((x, top + ph + 76, x + 18, top + ph + 94), fill=hx(v["tint"]))
        d.ellipse((x + 24, top + ph + 76, x + 42, top + ph + 94), fill=hx(v["pill"]))
        Tpx(d, x + 50, top + ph + 79, "玻璃 / 胶囊", 12.5, hx("#5F6875"))
    out = os.path.join(PREV, "compare.png")
    im.convert("RGB").save(out, quality=95)
    return out


def compose_zoom():
    # 裁导航簇（含 FAB）：dp 坐标换算到 3x 缩略图
    box = tuple(int(v * OUT) for v in (92, 742, 386, 844))
    tw_, th_ = box[2] - box[0], box[3] - box[1]
    gap = 30
    left, top = 48, 132
    cw = left * 2 + tw_ * 2 + gap
    ch = top + (th_ + 76) * 2 + 24
    im = stage(cw, ch)
    d = ImageDraw.Draw(im)
    Tpx(d, left, 40, "导航特写 · 选中态 / 未选中态", 30, hx("#F2F4F8"), True)
    Tpx(d, left, 86, "放大看：胶囊底色、描边、图标与文字对比度、玻璃边缘", 14, hx("#8A93A2"))
    order = [("current", "现状 · 选中图标 #655CE8 on #272C50 = 2.7:1"),
             ("a", "A 靛蓝夜光 · 白字 on #5148D9 = 6.4:1"),
             ("b", "B 月光白 · 深墨 on #E8EBF2 = 14.5:1"),
             ("c", "C 哑光石墨 · 亮靛 on #323A63 = 7.7:1")]
    for i, (key, label) in enumerate(order):
        cx = left + (i % 2) * (tw_ + gap)
        cy = top + (i // 2) * (th_ + 76)
        src = THUMBS[key].crop(box)
        m = mask_round((tw_, th_), 20)
        im.paste(src, (cx, cy), m)
        d.rounded_rectangle((cx, cy, cx + tw_, cy + th_), 20, outline=hx("#2A303B"), width=2)
        Tpx(d, cx, cy + th_ + 14, label, 15, hx("#C7CEDA"), True)
    out = os.path.join(PREV, "compare-nav-zoom.png")
    im.convert("RGB").save(out, quality=95)
    return out


if __name__ == "__main__":
    THUMBS = {}
    for key, name in (("current", "00-current.png"), ("a", "01-option-a.png"),
                      ("b", "02-option-b.png"), ("c", "03-option-c.png")):
        THUMBS[key] = save(build(key), name)
    print("saved", compose())
    print("saved", compose_zoom())
