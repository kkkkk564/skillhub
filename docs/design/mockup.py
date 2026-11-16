# -*- coding: utf-8 -*-
"""SkillHub Android 视觉样张生成器（Pillow 绘制，仅供设计评审，不是运行时资源）。"""
import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

S = 3.0
OUT = os.path.dirname(os.path.abspath(__file__))


def dp(v):
    return int(round(v * S))


W, H = dp(360), dp(800)

# ---- tokens ----
BG = (244, 245, 247)
CARD = (255, 255, 255)
TEXT = (20, 22, 26)
TEXT2 = (107, 114, 128)
TEXT3 = (156, 163, 175)
LINE = (237, 239, 242)
SOFT = (241, 242, 245)
PRIMARY = (79, 70, 229)
DANGER = (239, 68, 68)
WARN = (245, 158, 11)

PALETTE = ["#5B8DEF", "#F2994A", "#27AE60", "#EB5757", "#9B51E0",
           "#2D9CDB", "#F2C94C", "#219653", "#E07A5F", "#6C6CE5"]

FONT_R = r"C:\Windows\Fonts\msyh.ttc"
FONT_B = r"C:\Windows\Fonts\msyhbd.ttc"
_cache = {}


def font(size_dp, bold=False):
    key = (size_dp, bold)
    if key not in _cache:
        _cache[key] = ImageFont.truetype(FONT_B if bold else FONT_R, dp(size_dp))
    return _cache[key]


def hexrgb(h, a=None):
    h = h.lstrip("#")
    rgb = tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
    return rgb + (a,) if a is not None else rgb


def pick(name):
    return hexrgb(PALETTE[sum(name.encode("utf-8")) % len(PALETTE)])


def tint(rgb, alpha=0.12):
    return tuple(int(255 + (c - 255) * alpha) for c in rgb)


# ---- primitives ----
def rrect(im, box, r, fill=None, outline=None, width=1):
    ImageDraw.Draw(im).rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)


def shadow(im, box, r, blur=dp(6), alpha=26, dy=dp(2)):
    lay = Image.new("RGBA", im.size, (0, 0, 0, 0))
    b = (box[0], box[1] + dy, box[2], box[3] + dy)
    ImageDraw.Draw(lay).rounded_rectangle(b, radius=r, fill=(17, 20, 25, alpha))
    lay = lay.filter(ImageFilter.GaussianBlur(blur))
    im.alpha_composite(lay)


def tl(d, x, cy, s, f, fill, spacing=0):
    """left aligned, vertically centered at cy"""
    if spacing:
        for ch in s:
            d.text((x, cy), ch, font=f, fill=fill, anchor="lm")
            x += d.textlength(ch, font=f) + spacing
        return x
    d.text((x, cy), s, font=f, fill=fill, anchor="lm")
    return x + d.textlength(s, font=f)


def tr(d, xr, cy, s, f, fill):
    d.text((xr, cy), s, font=f, fill=fill, anchor="rm")


def tm(d, xc, cy, s, f, fill):
    d.text((xc, cy), s, font=f, fill=fill, anchor="mm")


def measure(d, s, f):
    return d.textlength(s, font=f)


def wrap(d, s, f, maxw):
    lines, cur = [], ""
    for ch in s:
        if ch == "\n":
            lines.append(cur)
            cur = ""
            continue
        if measure(d, cur + ch, f) <= maxw:
            cur += ch
        else:
            lines.append(cur)
            cur = ch
    if cur:
        lines.append(cur)
    return lines


# ---- icons ----
def ic_search(d, cx, cy, s=dp(7), w=dp(2.2), col=TEXT):
    d.ellipse((cx - s, cy - s, cx + s, cy + s), outline=col, width=w)
    d.line((cx + s * 0.72, cy + s * 0.72, cx + s * 1.55, cy + s * 1.55), fill=col, width=w)


def ic_sort(d, cx, cy, col=TEXT, w=dp(2.2)):
    for i, ln in enumerate((dp(13), dp(10), dp(6))):
        y = cy - dp(5) + i * dp(5)
        d.line((cx - ln / 2, y, cx + ln / 2, y), fill=col, width=w)


def ic_more(d, cx, cy, col=TEXT, r=dp(1.6)):
    for i in (-1, 0, 1):
        y = cy + i * dp(5.2)
        d.ellipse((cx - r, y - r, cx + r, y + r), fill=col)


def ic_back(d, cx, cy, col=TEXT, w=dp(2.4)):
    d.line((cx + dp(3), cy - dp(6), cx - dp(3), cy), fill=col, width=w)
    d.line((cx - dp(3), cy, cx + dp(3), cy + dp(6)), fill=col, width=w)


def ic_star(d, cx, cy, col=TEXT, r=dp(7), fill=None):
    import math
    pts = []
    for i in range(10):
        ang = -math.pi / 2 + i * math.pi / 5
        rr = r if i % 2 == 0 else r * 0.45
        pts.append((cx + rr * math.cos(ang), cy + rr * math.sin(ang)))
    d.polygon(pts, outline=col, fill=fill)
    d.line(pts + [pts[0]], fill=col, width=dp(1.8))


def ic_copy(d, cx, cy, col=TEXT, w=dp(2)):
    d.rounded_rectangle((cx - dp(6), cy - dp(6), cx + dp(3), cy + dp(3)), radius=dp(1.6), outline=col, width=w)
    d.rounded_rectangle((cx - dp(2), cy - dp(2), cx + dp(6), cy + dp(6)), radius=dp(1.6), outline=col, width=w)


def ic_flag(d, cx, cy, col=TEXT, w=dp(2)):
    d.line((cx - dp(4), cy + dp(6), cx - dp(4), cy - dp(6)), fill=col, width=w)
    d.line((cx - dp(4), cy - dp(6), cx + dp(5), cy - dp(3)), fill=col, width=w)
    d.line((cx - dp(4), cy - dp(1), cx + dp(5), cy + dp(2)), fill=col, width=w)


def ic_download(d, cx, cy, col=(255, 255, 255), w=dp(2.2)):
    d.line((cx, cy - dp(6), cx, cy + dp(3)), fill=col, width=w)
    d.line((cx - dp(4), cy, cx, cy + dp(4)), fill=col, width=w)
    d.line((cx + dp(4), cy, cx, cy + dp(4)), fill=col, width=w)
    d.line((cx - dp(5), cy + dp(7), cx + dp(5), cy + dp(7)), fill=col, width=w)


def ic_plus(d, cx, cy, col=(255, 255, 255), w=dp(2.8)):
    d.line((cx - dp(9), cy, cx + dp(9), cy), fill=col, width=w)
    d.line((cx, cy - dp(9), cx, cy + dp(9)), fill=col, width=w)


def ic_compass(d, cx, cy, col=TEXT, w=dp(2)):
    d.ellipse((cx - dp(8), cy - dp(8), cx + dp(8), cy + dp(8)), outline=col, width=w)
    d.polygon([(cx + dp(3.5), cy - dp(3.5)), (cx - dp(1), cy + dp(1)), (cx - dp(3.5), cy + dp(3.5)), (cx + dp(1), cy - dp(1))], fill=col)


def ic_person(d, cx, cy, col=TEXT, w=dp(2)):
    d.ellipse((cx - dp(3.4), cy - dp(8), cx + dp(3.4), cy - dp(1.2)), outline=col, width=w)
    d.arc((cx - dp(7), cy - dp(1), cx + dp(7), cy + dp(9)), 180, 360, fill=col, width=w)


def ic_gear(d, cx, cy, col=TEXT, w=dp(2)):
    d.ellipse((cx - dp(7), cy - dp(7), cx + dp(7), cy + dp(7)), outline=col, width=w)
    d.ellipse((cx - dp(2.4), cy - dp(2.4), cx + dp(2.4), cy + dp(2.4)), outline=col, width=w)


def ic_eye(d, cx, cy, col=TEXT, w=dp(2)):
    d.ellipse((cx - dp(8), cy - dp(4.6), cx + dp(8), cy + dp(4.6)), outline=col, width=w)
    d.ellipse((cx - dp(2.4), cy - dp(2.4), cx + dp(2.4), cy + dp(2.4)), fill=col)


def ic_info(d, cx, cy, col=TEXT, w=dp(2)):
    d.ellipse((cx - dp(7), cy - dp(7), cx + dp(7), cy + dp(7)), outline=col, width=w)
    d.ellipse((cx - dp(1.2), cy - dp(3.6), cx + dp(1.2), cy - dp(1.2)), fill=col)
    d.line((cx, cy + dp(0.4), cx, cy + dp(4)), fill=col, width=w)


def circle_btn(im, x, y, d, icon=None, bg=SOFT, r=None):
    r = d // 2
    shadow(im, (x, y, x + d, y + d), r, blur=dp(4), alpha=14, dy=dp(1))
    rrect(im, (x, y, x + d, y + d), r, fill=bg)
    if icon:
        icon(ImageDraw.Draw(im), x + r, y + r)


# ---- shared chrome ----
def status_bar(im, t="20:25"):
    d = ImageDraw.Draw(im)
    tl(d, dp(26), dp(22), t, font(13.5, True), TEXT)
    x = W - dp(26)
    # battery
    d.rounded_rectangle((x - dp(22), dp(17), x - dp(2), dp(27)), radius=dp(2.4), outline=TEXT, width=dp(1.4))
    d.rounded_rectangle((x - dp(20), dp(19), x - dp(12), dp(25)), radius=dp(1), fill=TEXT)
    d.rectangle((x - dp(1.2), dp(20), x, dp(24)), fill=TEXT)
    x -= dp(30)
    # wifi
    for i, rr in enumerate((dp(3), dp(6), dp(9))):
        d.arc((x - rr, dp(25) - rr, x + rr, dp(25) + rr), 210, 330, fill=TEXT, width=dp(1.6))
    d.ellipse((x - dp(1.4), dp(22), x + dp(1.4), dp(25)), fill=TEXT)
    x -= dp(26)
    # signal
    for i in range(4):
        h = dp(3) + i * dp(2)
        d.rounded_rectangle((x - dp(16) + i * dp(4.4), dp(26) - h, x - dp(13) + i * dp(4.4), dp(26)),
                            radius=dp(0.8), fill=TEXT)


def big_header(im, title, icons):
    d = ImageDraw.Draw(im)
    tl(d, dp(18), dp(52), title, font(30, True), TEXT)
    x = W - dp(18) - dp(42)
    for icon in reversed(icons):
        circle_btn(im, x, dp(30), dp(42), icon)
        x -= dp(42) + dp(9)


def bottom_nav(im, active=0):
    d = ImageDraw.Draw(im)
    pw, ph = dp(180), dp(58)
    px, py = (W - pw) // 2, H - dp(20) - ph
    shadow(im, (px, py, px + pw, py + ph), ph // 2, blur=dp(9), alpha=30, dy=dp(3))
    rrect(im, (px, py, px + pw, py + ph), ph // 2, fill=CARD)
    items = [(ic_compass, "发现"), (ic_person, "我的")]
    slot = pw // 2
    for i, (icon, label) in enumerate(items):
        cx = px + slot * i + slot // 2
        col = TEXT if i == active else TEXT3
        icon(d, cx, py + dp(20), col)
        tm(d, cx, py + dp(43), label, font(11), col)
    # FAB
    fd = dp(58)
    fx, fy = W - dp(20) - fd, H - dp(20) - fd
    shadow(im, (fx, fy, fx + fd, fy + fd), fd // 2, blur=dp(10), alpha=70, dy=dp(4))
    d.ellipse((fx, fy, fx + fd, fy + fd), fill=PRIMARY)
    ic_plus(d, fx + fd // 2, fy + fd // 2)


def chip(d, x, cy, label, selected=False, h=dp(32)):
    f = font(12.5)
    w = measure(d, label, f) + dp(26)
    y = cy - h // 2
    if selected:
        rrect(im_cur, (x, y, x + w, y + h), h // 2, fill=TEXT)
        tm(d, x + w / 2, cy, label, f, CARD)
    else:
        rrect(im_cur, (x, y, x + w, y + h), h // 2, fill=CARD)
        tm(d, x + w / 2, cy, label, f, TEXT2)
    return x + w + dp(8)


im_cur = None


def skill_icon(im, x, y, size, name):
    d = ImageDraw.Draw(im)
    col = pick(name)
    rrect(im, (x, y, x + size, y + size), dp(11), fill=tint(col, 0.14))
    tm(d, x + size / 2, y + size / 2 + dp(0.5), name[0], font(size / S * 0.42, True), col)


# ---- screen: 发现 ----
def screen_feed():
    global im_cur
    im = Image.new("RGBA", (W, H), BG + (255,))
    im_cur = im
    d = ImageDraw.Draw(im)
    status_bar(im)
    big_header(im, "发现", [ic_search, ic_sort, ic_more])

    x = dp(18)
    cy = dp(112)
    for i, t in enumerate(["全部", "编程", "写作", "效率", "旅行", "英语"]):
        x = chip(d, x, cy, t, selected=(i == 0))

    skills = [
        ("代码审查助手", "1.2.0", "按清单逐项检查提交，输出可直接贴进 PR 的评审意见。分三档给出问题位置与改法。",
         ["编程", "效率"], "小林", "128", "2 天前", True),
        ("会议纪要整理", "1.0.0", "把零散的会议记录整理成结论清晰、待办明确的纪要，人名时间原样保留。",
         ["写作", "会议"], "阿木", "96", "3 天前", False),
        ("旅行行程规划", "1.0.0", "根据天数、预算和偏好排出可执行的每日行程，含雨天备选方案与预算分项。",
         ["生活", "旅行"], "陈默", "41", "11/13", False),
        ("英语邮件润色", "1.1.0", "把中英混杂的草稿改成得体的商务英语邮件，附改动原因说明。",
         ["写作", "英语"], "小林", "37", "11/12", False),
    ]

    y = dp(146)
    for name, ver, desc, tags, author, uses, when, dot in skills:
        pad = dp(16)
        h = pad + dp(32) + dp(11)
        inner = W - dp(36) - pad * 2
        fdesc = font(14.5)
        lines = wrap(d, desc, fdesc, inner)[:3]
        h += dp(11) + len(lines) * dp(22) + dp(10) + dp(26) + pad
        if y > H - dp(120):
            break
        shadow(im, (dp(18), y, W - dp(18), y + h), dp(18), blur=dp(7), alpha=13, dy=dp(2))
        rrect(im, (dp(18), y, W - dp(18), y + h), dp(18), fill=CARD)
        d = ImageDraw.Draw(im)

        skill_icon(im, dp(18) + pad, y + pad, dp(32), name)
        cy1 = y + pad + dp(16)
        nx = tl(d, dp(18) + pad + dp(32) + dp(10), cy1, name, font(16, True), TEXT)
        tl(d, nx + dp(6), cy1 + dp(1), "v" + ver, font(10.5), TEXT3)
        tr(d, W - dp(18) - pad, cy1, when, font(12), TEXT3)
        if dot:
            rx = W - dp(18) - pad - measure(d, when, font(12)) - dp(9)
            d.ellipse((rx - dp(2.6), cy1 - dp(2.6), rx + dp(2.6), cy1 + dp(2.6)), fill=DANGER)

        ly = y + pad + dp(32) + dp(11)
        d.line((dp(18) + pad, ly, W - dp(18) - pad, ly), fill=LINE, width=max(1, dp(0.5)))

        ty = ly + dp(11) + dp(10)
        for ln in lines:
            tl(d, dp(18) + pad, ty, ln, fdesc, (55, 60, 68))
            ty += dp(22)

        fy = ty + dp(6)
        cx = dp(18) + pad
        for t in tags:
            f = font(11.5)
            tw = measure(d, t, f) + dp(18)
            rrect(im, (cx, fy - dp(12), cx + tw, fy + dp(12)), dp(12), fill=BG)
            tm(d, cx + tw / 2, fy, t, f, TEXT2)
            cx += tw + dp(6)
        meta = f"{author} · {uses} 次使用"
        tr(d, W - dp(18) - pad, fy, meta, font(11.5), TEXT3)

        y += h + dp(11)

    bottom_nav(im, 0)
    return im.convert("RGB")


# ---- screen: 详情 ----
def screen_detail():
    global im_cur
    im = Image.new("RGBA", (W, H), BG + (255,))
    im_cur = im
    d = ImageDraw.Draw(im)
    status_bar(im)

    circle_btn(im, dp(18), dp(30), dp(42), ic_back)
    d = ImageDraw.Draw(im)
    circle_btn(im, W - dp(18) - dp(42), dp(30), dp(42), ic_more)
    circle_btn(im, W - dp(18) - dp(42) * 2 - dp(9), dp(30), dp(42), ic_star)

    y = dp(96)
    tl(d, dp(18), y + dp(14), "代码审查助手", font(26, True), TEXT)
    y += dp(40)

    col = hexrgb("#F2994A")
    d.ellipse((dp(18), y, dp(30), y + dp(12)), fill=col)
    tm(d, dp(24), y + dp(6), "小", font(7, True), CARD)
    tl(d, dp(34), y + dp(6), "小林", font(12.5), TEXT2)
    tl(d, dp(34) + measure(d, "小林", font(12.5)) + dp(6), y + dp(6), "· 更新于 2 天前", font(12.5), TEXT3)
    tr(d, W - dp(18), y + dp(6), "128 次使用", font(12.5), TEXT3)

    y += dp(26)
    x = dp(18)
    for t in ["编程", "效率"]:
        f = font(11.5)
        tw = measure(d, t, f) + dp(18)
        rrect(im, (x, y - dp(12), x + tw, y + dp(12)), dp(12), fill=CARD)
        tm(d, x + tw / 2, y, t, f, TEXT2)
        x += tw + dp(6)

    y += dp(26)
    lines = [
        ("h", "审查清单"),
        ("li", "正确性：边界条件、空值、并发"),
        ("li", "可读性：命名、函数长度、注释是否解释「为什么」"),
        ("li", "错误处理：异常是否被吞掉、错误信息是否可定位"),
        ("li", "性能：明显的 N+1 查询、不必要的全量拷贝"),
        ("li", "安全：输入校验、越权、密钥泄露"),
        ("h", "输出格式"),
        ("p", "按「严重 / 建议 / 好评」三档分组，每条给出文件位置、问题、修改建议。没有问题就直说，不要为了凑数硬找问题。"),
    ]
    pad = dp(18)
    inner = W - dp(36) - pad * 2
    body = []
    for kind, text in lines:
        if kind == "h":
            body.append(("h", text, font(17, True)))
        elif kind == "li":
            body.append(("li", text, font(14.5)))
        else:
            body.append(("p", text, font(14.5)))

    total = pad
    for kind, text, f in body:
        if kind == "h":
            total += dp(6) + dp(24)
        else:
            n = len(wrap(d, text, f, inner - dp(14)))
            total += n * dp(22) + dp(4)
    total += pad - dp(4)

    shadow(im, (dp(18), y, W - dp(18), y + total), dp(18), blur=dp(7), alpha=13, dy=dp(2))
    rrect(im, (dp(18), y, W - dp(18), y + total), dp(18), fill=CARD)
    d = ImageDraw.Draw(im)

    cy = y + pad
    for kind, text, f in body:
        if kind == "h":
            cy += dp(6)
            tl(d, dp(18) + pad, cy + dp(10), text, f, TEXT)
            cy += dp(24)
        else:
            offset = dp(14) if kind == "li" else 0
            if kind == "li":
                d.ellipse((dp(18) + pad + dp(3), cy + dp(9), dp(18) + pad + dp(7), cy + dp(13)), fill=TEXT3)
            for ln in wrap(d, text, f, inner - offset):
                tl(d, dp(18) + pad + offset, cy + dp(11), ln, f, (55, 60, 68))
                cy += dp(22)
            cy += dp(4)

    # 底栏
    bar_h = dp(64)
    by = H - dp(20) - bar_h
    shadow(im, (dp(18), by, W - dp(18), by + bar_h), dp(20), blur=dp(8), alpha=20, dy=dp(3))
    rrect(im, (dp(18), by, W - dp(18), by + bar_h), dp(20), fill=CARD)
    d = ImageDraw.Draw(im)
    for i, (icon, label) in enumerate([(ic_copy, "复制"), (ic_flag, "举报")]):
        cx = dp(18) + dp(24) + i * dp(58)
        icon(d, cx, by + dp(24), TEXT2)
        tm(d, cx, by + dp(44), label, font(10), TEXT2)
    bw = dp(150)
    bx = W - dp(18) - dp(12) - bw
    rrect(im, (bx, by + dp(10), bx + bw, by + bar_h - dp(10)), (bar_h - dp(20)) // 2, fill=PRIMARY)
    ic_download(d, bx + dp(34), by + bar_h // 2 - dp(1))
    tl(d, bx + dp(48), by + bar_h // 2, "下载 md", font(14, True), CARD)
    return im.convert("RGB")


# ---- screen: 我的 ----
def screen_mine():
    global im_cur
    im = Image.new("RGBA", (W, H), BG + (255,))
    im_cur = im
    d = ImageDraw.Draw(im)
    status_bar(im)
    big_header(im, "我的", [ic_gear, ic_more])

    # 资料卡
    y = dp(96)
    h = dp(96)
    shadow(im, (dp(18), y, W - dp(18), y + h), dp(18), blur=dp(7), alpha=13, dy=dp(2))
    rrect(im, (dp(18), y, W - dp(18), y + h), dp(18), fill=CARD)
    d = ImageDraw.Draw(im)
    col = hexrgb("#F2994A")
    ax, ad = dp(18) + dp(18), dp(56)
    d.ellipse((ax, y + dp(20), ax + ad, y + dp(20) + ad), fill=col)
    tm(d, ax + ad / 2, y + dp(20) + ad / 2, "小", font(19, True), CARD)
    tx = ax + ad + dp(14)
    tl(d, tx, y + dp(38), "小林", font(19, True), TEXT)
    tl(d, tx, y + dp(62), "demo@skillhub.local", font(12), TEXT3)
    # 信任作者徽章
    bw = measure(d, "信任作者", font(10.5)) + dp(16)
    rrect(im, (tx + measure(d, "小林", font(19, True)) + dp(8), y + dp(29), tx + measure(d, "小林", font(19, True)) + dp(8) + bw, y + dp(47)), dp(9), fill=(232, 248, 238))
    tm(d, tx + measure(d, "小林", font(19, True)) + dp(8) + bw / 2, y + dp(38), "信任作者", font(10.5), (22, 140, 74))

    # 管理端入口
    y += h + dp(12)
    hw = (W - dp(36) - dp(10)) // 2
    for i, (label, num, colr) in enumerate([("审核列表", "2", WARN), ("举报列表", "3", DANGER)]):
        bx = dp(18) + i * (hw + dp(10))
        shadow(im, (bx, y, bx + hw, y + dp(74)), dp(18), blur=dp(6), alpha=12, dy=dp(2))
        rrect(im, (bx, y, bx + hw, y + dp(74)), dp(18), fill=CARD)
        d = ImageDraw.Draw(im)
        tl(d, bx + dp(16), y + dp(26), label, font(14, True), TEXT)
        tl(d, bx + dp(16), y + dp(48), "待处理", font(11), TEXT3)
        d.ellipse((bx + hw - dp(46), y + dp(20), bx + hw - dp(18), y + dp(48)), fill=colr)
        tm(d, bx + hw - dp(32), y + dp(34), num, font(13, True), CARD)

    # 分段
    y += dp(74) + dp(16)
    seg_h = dp(40)
    rrect(im, (dp(18), y, W - dp(18), y + seg_h), dp(12), fill=(233, 235, 239))
    for i, (label, on) in enumerate([("我发布的 4", True), ("我收藏的 2", False)]):
        sw = (W - dp(36)) // 2
        sx = dp(18) + i * sw
        if on:
            rrect(im, (sx + dp(3), y + dp(3), sx + sw - dp(3), y + seg_h - dp(3)), dp(9), fill=CARD)
        d = ImageDraw.Draw(im)
        tm(d, sx + sw / 2, y + seg_h / 2, label, font(13, True if on else False), TEXT if on else TEXT2)

    # 我的技能列表
    y += seg_h + dp(12)
    rows = [
        ("代码审查助手", "v1.2.0", "已上架", (34, 197, 94), "128 次使用"),
        ("英语邮件润色", "v1.1.0", "审核中", WARN, "提交于 3 小时前"),
        ("旅行行程规划", "v1.0.0", "未通过", DANGER, "正文太简单，缺少可执行步骤"),
    ]
    for name, ver, st, colr, sub in rows:
        if y > H - dp(120):
            break
        hh = dp(82)
        shadow(im, (dp(18), y, W - dp(18), y + hh), dp(18), blur=dp(6), alpha=12, dy=dp(2))
        rrect(im, (dp(18), y, W - dp(18), y + hh), dp(18), fill=CARD)
        d = ImageDraw.Draw(im)
        skill_icon(im, dp(18) + dp(16), y + dp(16), dp(34), name)
        d = ImageDraw.Draw(im)
        tl(d, dp(18) + dp(16) + dp(34) + dp(12), y + dp(28), name, font(15, True), TEXT)
        tl(d, dp(18) + dp(16) + dp(34) + dp(12) + measure(d, name, font(15, True)) + dp(6), y + dp(29), ver, font(10.5), TEXT3)
        tl(d, dp(18) + dp(16) + dp(34) + dp(12), y + dp(50), sub, font(11.5), TEXT3)
        bw = measure(d, st, font(10.5)) + dp(18)
        rrect(im, (W - dp(18) - dp(16) - bw, y + dp(20), W - dp(18) - dp(16), y + dp(38)), dp(9), fill=tint(colr, 0.14))
        tm(d, W - dp(18) - dp(16) - bw / 2, y + dp(29), st, font(10.5), colr)
        y += hh + dp(10)

    bottom_nav(im, 1)
    return im.convert("RGB")


def screen_publish():
    global im_cur
    im = Image.new("RGBA", (W, H), BG + (255,))
    im_cur = im
    d = ImageDraw.Draw(im)
    status_bar(im)
    circle_btn(im, dp(18), dp(30), dp(42), ic_back)
    circle_btn(im, W - dp(18) - dp(42), dp(30), dp(42), ic_eye)
    d = ImageDraw.Draw(im)

    y = dp(96)
    tl(d, dp(18), y + dp(13), "发布技能", font(26, True), TEXT)
    y += dp(38)
    tl(d, dp(18), y + dp(6), "直接粘贴 md 全文，元信息写在顶部头部里", font(12.5), TEXT3)

    # 提示条
    y += dp(24)
    ih = dp(52)
    rrect(im, (dp(18), y, W - dp(18), y + ih), dp(14), fill=tint(WARN, 0.13))
    d = ImageDraw.Draw(im)
    ic_info(d, dp(18) + dp(20), y + ih / 2, hexrgb("#B4740B"), w=dp(1.8))
    tl(d, dp(18) + dp(34), y + dp(19), "头部缺少 name / description / tags 会发布失败", font(11.5), hexrgb("#8A5A08"))
    tl(d, dp(18) + dp(34), y + dp(36), "版本号不写默认 1.0.0，标签最多 5 个", font(11.5), hexrgb("#B4740B"))
    y += ih + dp(12)

    # 编辑器卡
    by = H - dp(20) - dp(64)
    ch = by - dp(14) - y
    shadow(im, (dp(18), y, W - dp(18), y + ch), dp(18), blur=dp(7), alpha=13, dy=dp(2))
    rrect(im, (dp(18), y, W - dp(18), y + ch), dp(18), fill=CARD)
    d = ImageDraw.Draw(im)
    pad = dp(16)
    tl(d, dp(18) + pad, y + dp(20), "Markdown 正文", font(12, True), TEXT2)
    tr(d, W - dp(18) - pad, y + dp(20), "1,284 字", font(11), TEXT3)
    d.line((dp(18), y + dp(36), W - dp(18), y + dp(36)), fill=LINE, width=max(1, dp(0.5)))

    mono = font(12.5)
    mono_b = font(12.5, True)
    inner = W - dp(36) - pad * 2
    cy = y + dp(36) + dp(16)
    for kind, text in [
        ("fm", "---"),
        ("kv", "name: 代码审查助手"),
        ("kv", "description: 按清单逐项检查提交，输出可直接贴进 PR 的评审意见"),
        ("kv", "tags: [编程, 效率]"),
        ("kv", "version: 1.2.0"),
        ("fm", "---"),
        ("blank", ""),
        ("h", "## 审查清单"),
        ("li", "正确性：边界条件、空值、并发"),
        ("li", "可读性：命名、函数长度、注释是否解释「为什么」"),
        ("li", "错误处理：异常是否被吞掉、错误信息是否可定位"),
        ("li", "性能：明显的 N+1 查询、不必要的全量拷贝"),
        ("h", "## 输出格式"),
        ("p", "按「严重 / 建议 / 好评」三档分组，每条给出文件位置、问题与改法。"),
    ]:
        if cy > y + ch - dp(14):
            break
        if kind == "blank":
            cy += dp(10)
            continue
        if kind == "fm":
            tl(d, dp(18) + pad, cy, text, mono, TEXT3)
            cy += dp(21)
        elif kind == "kv":
            k = text.split(":", 1)
            kx = tl(d, dp(18) + pad, cy, k[0] + ":", mono, hexrgb("#9AA1AC"))
            for i, ln in enumerate(wrap(d, k[1].strip(), mono, inner - (kx - dp(18) - pad))):
                tl(d, kx + dp(3) if i == 0 else dp(18) + pad + dp(48), cy, ln, mono, TEXT)
                cy += dp(21)
        elif kind == "h":
            tl(d, dp(18) + pad, cy, text, mono_b, TEXT)
            cy += dp(21)
        elif kind == "li":
            d.ellipse((dp(18) + pad + dp(3), cy - dp(2.4), dp(18) + pad + dp(7.4), cy + dp(2)),
                      fill=TEXT3)
            for ln in wrap(d, text, mono, inner - dp(14)):
                tl(d, dp(18) + pad + dp(14), cy, ln, mono, (55, 60, 68))
                cy += dp(21)
        else:
            for ln in wrap(d, text, mono, inner):
                tl(d, dp(18) + pad, cy, ln, mono, (55, 60, 68))
                cy += dp(21)
        cy += dp(2)

    # 底部条
    shadow(im, (dp(18), by, W - dp(18), by + dp(64)), dp(20), blur=dp(8), alpha=20, dy=dp(3))
    rrect(im, (dp(18), by, W - dp(18), by + dp(64)), dp(20), fill=CARD)
    d = ImageDraw.Draw(im)
    tl(d, dp(18) + dp(22), by + dp(32), "已保存草稿", font(11.5), TEXT3)
    bw = dp(150)
    bx = W - dp(18) - dp(12) - bw
    rrect(im, (bx, by + dp(10), bx + bw, by + dp(54)), dp(22), fill=PRIMARY)
    tm(d, bx + bw / 2, by + dp(32), "发布", font(14, True), CARD)
    return im.convert("RGB")


def contact_sheet(imgs):
    gap = dp(24)
    cols = 2
    rows = (len(imgs) + cols - 1) // cols
    canvas = Image.new("RGB", (cols * W + (cols + 1) * gap, rows * H + (rows + 1) * gap), (228, 230, 234))
    for i, im in enumerate(imgs):
        x = gap + (i % cols) * (W + gap)
        y = gap + (i // cols) * (H + gap)
        canvas.paste(im, (x, y))
    return canvas


if __name__ == "__main__":
    feed = screen_feed()
    detail = screen_detail()
    publish = screen_publish()
    mine = screen_mine()
    feed.save(os.path.join(OUT, "screen-feed.png"))
    detail.save(os.path.join(OUT, "screen-detail.png"))
    publish.save(os.path.join(OUT, "screen-publish.png"))
    mine.save(os.path.join(OUT, "screen-mine.png"))
    contact_sheet([feed, detail, publish, mine]).save(os.path.join(OUT, "design-sheet.png"))
    print("ok")
