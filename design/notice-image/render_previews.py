# -*- coding: utf-8 -*-
"""公告配图 · 效果预览（Pillow 绘制，4x 画 / 3x 出图）"""
import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

S = 4                 # 绘制倍率
OUT = 3               # 输出倍率（390x844dp -> 1170x2532）
HERE = os.path.dirname(os.path.abspath(__file__))

# ---------------------------------------------------------------- 主题 token
LIGHT = dict(
    bg="#F4F5F7", card="#FFFFFF", text="#14171C", text2="#5A6270", text3="#8B93A1",
    line="#E6E8EE", soft="#F2F3F6", primary="#4F46E5", primaryInk="#4F46E5",
    white="#FFFFFF", scrim=0.32, img_badge="rgba(0,0,0,0.55)",
)
DARK = dict(
    bg="#0F1216", card="#191D24", text="#F2F4F8", text2="#A7AFBC", text3="#7E8794",
    line="#2A313C", soft="#222833", primary="#655CE8", primaryInk="#ABA4F6",
    white="#FFFFFF", scrim=0.55, img_badge="rgba(0,0,0,0.55)",
)

FONT_R = "C:/Windows/Fonts/msyh.ttc"
FONT_B = "C:/Windows/Fonts/msyhbd.ttc"


def dp(v):
    return int(round(v * S))


def px(v):
    return int(round(v * S))


def font(size, bold=False):
    path = FONT_B if bold else FONT_R
    return ImageFont.truetype(path, size * S)


def col(hexv, alpha=255):
    hexv = hexv.lstrip("#")
    return tuple(int(hexv[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def rr(d, box, r, fill=None, outline=None, width=1):
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)


def text(d, xy, s, f, fill, anchor="la"):
    d.text(xy, s, font=f, fill=fill, anchor=anchor)


def wrap(d, s, f, maxw):
    """按字符断行（中文友好），返回行列表"""
    lines, cur = [], ""
    for ch in s:
        t = cur + ch
        if d.textlength(t, font=f) > maxw and cur:
            lines.append(cur)
            cur = ch
        else:
            cur = t
    if cur:
        lines.append(cur)
    return lines


def draw_para(d, xy, s, f, fill, maxw, lh):
    x, y = xy
    for line in wrap(d, s, f, maxw):
        d.text((x, y), line, font=f, fill=fill)
        y += lh
    return y


def shadow_card(base, box, r, theme, blur=18, dy=8, alpha=70):
    lay = Image.new("RGBA", base.size, (0, 0, 0, 0))
    ImageDraw.Draw(lay).rounded_rectangle(box, radius=r, fill=(0, 0, 0, alpha))
    lay = lay.filter(ImageFilter.GaussianBlur(blur))
    base.alpha_composite(lay, (0, dy))
    d = ImageDraw.Draw(base)
    rr(d, box, r, fill=theme["card"].lstrip("#") if False else col(theme["card"]))


# ---------------------------------------------------------------- 配图素材
def promo(w=1280, h=720):
    """一张 16:9 的公告配图示意"""
    im = Image.new("RGB", (w, h), "#1B1E2E")
    d = ImageDraw.Draw(im)
    # 竖向渐变底
    for y in range(h):
        t = y / h
        c = (int(27 + 60 * t), int(30 + 40 * t), int(46 + 120 * t))
        d.line([(0, y), (w, y)], fill=c)
    # 柔光圆
    gl = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(gl)
    gd.ellipse((w * 0.55, -h * 0.5, w * 1.25, h * 0.9), fill=(124, 108, 255, 120))
    gd.ellipse((-w * 0.25, h * 0.35, w * 0.45, h * 1.35), fill=(90, 210, 255, 70))
    gl = gl.filter(ImageFilter.GaussianBlur(70))
    im = Image.alpha_composite(im.convert("RGBA"), gl)

    d = ImageDraw.Draw(im)
    f1 = ImageFont.truetype(FONT_B, 92)
    f2 = ImageFont.truetype(FONT_R, 40)
    f3 = ImageFont.truetype(FONT_B, 30)
    d.text((84, 180), "2.3.0 已上线", font=f1, fill=(255, 255, 255, 255))
    d.text((88, 312), "版本更新检查 · 公告未读红点", font=f2, fill=(206, 210, 255, 255))
    # 小胶囊
    tw = d.textlength("立即体验", font=f3)
    rr(d, (88, 404, 88 + tw + 64, 404 + 74), 37, fill=(255, 255, 255, 235))
    d.text((88 + 32, 404 + 37), "立即体验", font=f3, fill=(50, 44, 160, 255), anchor="lm")
    return im.convert("RGB")


def thumb(im, box, radius):
    """centerCrop 到 box"""
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    scale = max(w / im.width, h / im.height)
    nw, nh = int(im.width * scale + 0.5), int(im.height * scale + 0.5)
    r = im.resize((nw, nh), Image.LANCZOS)
    left = (nw - w) // 2
    top = (nh - h) // 2
    r = r.crop((left, top, left + w, top + h))
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), radius, fill=255)
    return r.convert("RGBA"), mask


# ---------------------------------------------------------------- 页面底
def backdrop(theme, title="发现"):
    im = Image.new("RGBA", (px(390), px(844)), col(theme["bg"]))
    d = ImageDraw.Draw(im)
    # 标题
    text(d, (px(24), px(44)), title, font(28, True), col(theme["text"]))
    # 右上三按钮
    for i in range(3):
        cx = px(390) - px(24) - px(21) - i * px(51)
        cy = px(58)
        r = px(21)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=col(theme["soft"]))
    # 卡片骨架
    y = px(110)
    for k in range(5):
        h = px(112 if k % 2 else 86)
        rr(d, (px(20), y, px(370), y + h), px(16), fill=col(theme["card"]),
           outline=col(theme["line"]))
        d.ellipse((px(36), y + px(24), px(36) + px(38), y + px(24) + px(38)), fill=col(theme["soft"]))
        rr(d, (px(88), y + px(30), px(88) + px(150), y + px(30) + px(14)), px(7), fill=col(theme["line"]))
        rr(d, (px(36), y + h - px(30), px(330), y + h - px(30) + px(10)), px(5), fill=col(theme["soft"]))
        y += h + px(16)
    # 底部导航占位
    rr(d, (px(105), px(766), px(285), px(824)), px(29), fill=col(theme["card"]),
       outline=col(theme["line"]))
    d.ellipse((px(318), px(765), px(318) + px(58), px(765) + px(58)), fill=col("#5A50EA"))
    return im, d


def dim(im, amount):
    lay = Image.new("RGBA", im.size, (0, 0, 0, int(255 * amount)))
    im.alpha_composite(lay)


# ---------------------------------------------------------------- 公告弹窗
CARD_W = 344
PAD = 20


def dialog_shell(theme, body_h):
    """返回 (卡片层, 绘制器, 起始 y)"""
    w = px(CARD_W)
    h = body_h
    card = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(card)
    rr(d, (0, 0, w - 1, h - 1), px(22), fill=col(theme["card"]))
    return card, d


def notice_dialog(theme, with_image=True):
    img = promo()
    inner = CARD_W - PAD * 2

    # 先算高度
    item_gap = 18
    h = PAD
    h += 26            # 标题行
    h += 14            # 标题与内容间距
    content_h = 0
    # 条目 1：有图
    content_h += 24 + 5 + 18 + 9          # title / meta
    if with_image:
        content_h += int(inner * 9 / 16) + 10
    content_h += 21 * 2 + 7               # 正文两行
    h += content_h
    h += item_gap * 2 + 1                 # 分割线
    # 条目 2：纯文字
    h += 24 + 5 + 18 + 7 + 21 * 2
    h += 14 + 44 + 18                     # 按钮条
    h += 16                               # 底部内边距

    card, d = dialog_shell(theme, px(h))
    W = card.width
    x = px(PAD)
    y = px(PAD)
    text(d, (x, y), "公告", font(17.5, True), col(theme["text"]))
    y += px(26 + 14)
    maxw = px(inner)

    # 条目 1
    text(d, (x, y), "2.3.0 上线：公告配图", font(15.5, True), col(theme["text"]))
    y += px(24)
    text(d, (x, y), "刚刚 · 管理", font(12), col(theme["text3"]))
    y += px(18 + 9)
    if with_image:
        ih = int(inner * 9 / 16)
        box = (x, y, x + px(inner), y + px(ih))
        src, mask = thumb(img, box, px(12))
        card.paste(src, (box[0], box[1]), mask)
        y += px(ih) + px(10)
    draw_para(d, (x, y), "管理员现在可以给公告配一张图：发版说明、活动海报、教程截图都能直接放进弹窗。",
              font(14), col(theme["text2"]), maxw, px(21))
    y += px(21 * 2 + 7 + 18)

    # 分割线
    d.line([(x, y), (x + maxw, y)], fill=col(theme["line"]), width=max(1, px(1)))
    y += px(18)

    # 条目 2
    text(d, (x, y), "2.2.0 上线：公告功能", font(15.5, True), col(theme["text"]))
    y += px(24)
    text(d, (x, y), "13 小时前 · 管理", font(12), col(theme["text3"]))
    y += px(18 + 7)
    draw_para(d, (x, y), "发现页右上角新增公告按钮（喇叭图标），点开即可查看管理员发布的最新公告。",
              font(14), col(theme["text2"]), maxw, px(21))
    y += px(21 * 2 + 7 + 14)

    # 按钮条
    bh = px(44)
    by = y
    # 关闭
    f14 = font(14.5)
    tw = d.textlength("关闭", font=f14)
    nx = W - px(PAD) - px(88) - px(6) - tw - px(32)
    d.text((nx + px(16), by + bh / 2), "关闭", font=f14, fill=col(theme["text2"]), anchor="lm")
    # 主按钮
    bx0 = W - px(PAD) - px(88)
    rr(d, (bx0, by, bx0 + px(88), by + bh), px(22), fill=col(theme["primary"]))
    d.text((bx0 + px(44), by + bh / 2), "发布公告", font=font(14.5), fill=col(theme["white"]),
           anchor="mm")
    return card


# ---------------------------------------------------------------- 发布弹窗
def compose_dialog(theme, picked=True):
    inner = CARD_W - PAD * 2
    img = promo()
    h = PAD + 26 + 14
    h += 48 + 9 + 128 + 12          # 标题框 / 正文框
    h += 18                          # 小标题「配图」
    if picked:
        h += int(inner * 9 / 16)
    else:
        h += int(inner * 9 / 16)
    h += 8 + 18                      # 说明行
    h += 14 + 44 + 18 + 16

    card, d = dialog_shell(theme, px(h))
    W = card.width
    x = px(PAD)
    y = px(PAD)
    text(d, (x, y), "发布公告", font(17.5, True), col(theme["text"]))
    y += px(26 + 14)

    # 标题 / 正文输入框
    rr(d, (x, y, x + px(inner), y + px(48)), px(14), fill=col(theme["soft"]))
    text(d, (x + px(14), y + px(24)), "标题，例如「2.3.0 更新说明」", font(14.5), col(theme["text3"]), "lm")
    y += px(48 + 9)
    rr(d, (x, y, x + px(inner), y + px(128)), px(14), fill=col(theme["soft"]))
    text(d, (x + px(14), y + px(20)), "公告内容：影响范围、时间、需要注意什么", font(14.5), col(theme["text3"]))
    y += px(128 + 12)

    # 配图区
    text(d, (x, y), "配图（选填）", font(12.5), col(theme["text3"]))
    y += px(18)
    ih = int(inner * 9 / 16)
    box = (x, y, x + px(inner), y + px(ih))
    if picked:
        src, mask = thumb(img, box, px(12))
        card.paste(src, (box[0], box[1]), mask)
        # 右上移除
        cx, cy, r = box[2] - px(16), box[1] + px(16), px(13)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(0, 0, 0, 145))
        d.line([(cx - px(5), cy - px(5)), (cx + px(5), cy + px(5))], fill=(255, 255, 255), width=px(1.6))
        d.line([(cx - px(5), cy + px(5)), (cx + px(5), cy - px(5))], fill=(255, 255, 255), width=px(1.6))
        # 右下「点击更换」
        tw = d.textlength("点击图片可更换", font=font(11.5))
        rr(d, (box[2] - tw - px(20), box[3] - px(26), box[2] - px(8), box[3] - px(8)), px(9),
           fill=(0, 0, 0, 130))
        d.text((box[2] - tw - px(14), box[3] - px(17)), "点击图片可更换", font=font(11.5),
               fill=(255, 255, 255, 235), anchor="lm")
    else:
        # 空态：虚线框 + 加号
        rr(d, box, px(12), fill=col(theme["soft"]))
        dash = px(6)
        step = dash * 2
        for xx in range(box[0], box[2], step):
            d.line([(xx, box[1]), (min(xx + dash, box[2]), box[1])], fill=col(theme["text3"]), width=max(1, px(1)))
            d.line([(xx, box[3]), (min(xx + dash, box[2]), box[3])], fill=col(theme["text3"]), width=max(1, px(1)))
        for yy in range(box[1], box[3], step):
            d.line([(box[0], yy), (box[0], min(yy + dash, box[3]))], fill=col(theme["text3"]), width=max(1, px(1)))
            d.line([(box[2], yy), (box[2], min(yy + dash, box[3]))], fill=col(theme["text3"]), width=max(1, px(1)))
        cx, cy = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2 - px(10)
        d.ellipse((cx - px(15), cy - px(15), cx + px(15), cy + px(15)), fill=col(theme["primary"]))
        d.line([(cx - px(6), cy), (cx + px(6), cy)], fill=(255, 255, 255), width=px(2))
        d.line([(cx, cy - px(6)), (cx, cy + px(6))], fill=(255, 255, 255), width=px(2))
        d.text((cx, cy + px(28)), "添加配图", font=font(13.5, True), fill=col(theme["text2"]), anchor="mm")
        d.text((cx, cy + px(50)), "JPG / PNG · 建议 16:9 · ≤ 8MB", font=font(11.5),
               fill=col(theme["text3"]), anchor="mm")
    y += px(ih + 8)

    text(d, (x, y), "用户会在公告弹窗里看到这张图，点击可全屏查看" if picked else "不配图也可以发布，和现在一样",
         font(11.5), col(theme["text3"]))
    y += px(18 + 14)

    bh = px(44)
    by = y
    f14 = font(14.5)
    tw = d.textlength("取消", font=f14)
    nx = W - px(PAD) - px(88) - px(6) - tw - px(32)
    d.text((nx + px(16), by + bh / 2), "取消", font=f14, fill=col(theme["text2"]), anchor="lm")
    bx0 = W - px(PAD) - px(88)
    rr(d, (bx0, by, bx0 + px(88), by + bh), px(22), fill=col(theme["primary"]))
    d.text((bx0 + px(44), by + bh / 2), "发布", font=f14, fill=col(theme["white"]), anchor="mm")
    return card


# ---------------------------------------------------------------- 全屏看图
def fullscreen(theme):
    im = Image.new("RGBA", (px(390), px(844)), (8, 9, 12, 255))
    d = ImageDraw.Draw(im)
    img = promo()
    w = px(390) - px(24) * 2
    h = int(w * 9 / 16)
    y0 = (px(844) - h) // 2
    box = (px(24), y0, px(24) + w, y0 + h)
    src, mask = thumb(img, box, px(14))
    im.paste(src, (box[0], box[1]), mask)
    d.text((px(195), y0 + h + px(26)), "点击任意处关闭", font=font(12.5), fill=(255, 255, 255, 150), anchor="mm")
    # 关闭按钮
    cx, cy = px(390) - px(40), px(46)
    d.ellipse((cx - px(18), cy - px(18), cx + px(18), cy + px(18)), fill=(38, 40, 48, 255))
    d.line([(cx - px(6), cy - px(6)), (cx + px(6), cy + px(6))], fill=(255, 255, 255, 220), width=px(1.8))
    d.line([(cx - px(6), cy + px(6)), (cx + px(6), cy - px(6))], fill=(255, 255, 255, 220), width=px(1.8))
    return im


# ---------------------------------------------------------------- 组装
def compose_scene(theme, dialog_im, dark=False):
    base, d = backdrop(theme)
    dim(base, theme["scrim"] if not dark else 0.55)
    w, h = dialog_im.size
    x = (base.width - w) // 2
    y = max(px(70), (base.height - h) // 2 - px(20))
    lay = Image.new("RGBA", (w + px(40), h + px(40)), (0, 0, 0, 0))
    sm = Image.new("RGBA", lay.size, (0, 0, 0, 0))
    ImageDraw.Draw(sm).rounded_rectangle((px(20), px(24), px(20) + w, px(24) + h), px(22), fill=(0, 0, 0, 90))
    sm = sm.filter(ImageFilter.GaussianBlur(px(8)))
    base.alpha_composite(sm.crop((0, 0, base.width - x if False else sm.width, sm.height)), (x - px(20), y - px(20))) if False else None
    base.alpha_composite(sm, (x - px(20), y - px(24)))
    base.alpha_composite(dialog_im, (x, y))
    return base


def save(im, name):
    im = im.convert("RGB").resize((int(im.width * OUT / S), int(im.height * OUT / S)), Image.LANCZOS)
    p = os.path.join(HERE, name)
    im.save(p)
    print("saved", p)


def sheet(cells, title, sub, out_name, cols=2, pad=36, gap=28, cap_h=64):
    from PIL import Image as I
    cw = max(c[0].width for c in cells)
    chh = max(c[0].height for c in cells)
    rows = (len(cells) + cols - 1) // cols
    W = pad * 2 + cols * cw + (cols - 1) * gap
    H = pad * 2 + 96 + rows * (chh + cap_h) + (rows - 1) * gap
    canvas = I.new("RGB", (W, H), "#0B0D12")
    d = ImageDraw.Draw(canvas)
    f_t = ImageFont.truetype(FONT_B, 34)
    f_s = ImageFont.truetype(FONT_R, 19)
    f_c = ImageFont.truetype(FONT_R, 17)
    f_cb = ImageFont.truetype(FONT_B, 18)
    d.text((pad, pad), title, font=f_t, fill="#F2F4F8")
    d.text((pad, pad + 46), sub, font=f_s, fill="#8B93A1")
    y = pad + 96
    for i, (im, cap) in enumerate(cells):
        r, c = divmod(i, cols)
        x = pad + c * (cw + gap)
        yy = y + r * (chh + cap_h + gap)
        canvas.paste(im, (x, yy))
        d.text((x, yy + chh + 16), cap, font=f_cb, fill="#D8DEE9")
    canvas.save(os.path.join(HERE, out_name))
    print("saved", os.path.join(HERE, out_name))


def main():
    light = compose_scene(LIGHT, notice_dialog(LIGHT, True))
    dark = compose_scene(DARK, notice_dialog(DARK, True), dark=True)
    save(light, "01-dialog-light.png")
    save(dark, "02-dialog-dark.png")

    # 发布弹窗两种状态并排（单独画布）
    c_empty = compose_scene(LIGHT, compose_dialog(LIGHT, picked=False))
    c_pick = compose_scene(LIGHT, compose_dialog(LIGHT, picked=True))
    save(c_empty, "03-compose-empty.png")
    save(c_pick, "04-compose-picked.png")

    fs = fullscreen(DARK).convert("RGB").resize(
        (int(fullscreen(DARK).width * OUT / S), int(fullscreen(DARK).height * OUT / S)), Image.LANCZOS)
    fs.save(os.path.join(HERE, "05-fullscreen.png"))
    print("saved", os.path.join(HERE, "05-fullscreen.png"))

    dark_compose = compose_scene(DARK, compose_dialog(DARK, picked=True), dark=True)
    save(dark_compose, "06-compose-dark.png")

    # 对比拼图（缩到 ~84% 方便一屏看完）
    def small(p, k=0.84):
        im = Image.open(os.path.join(HERE, p)).convert("RGB")
        return im.resize((int(im.width * k), int(im.height * k)), Image.LANCZOS), im.height * k

    cells = []
    for p, cap in [
        ("01-dialog-light.png", "用户视角 · 浅色公告弹窗（有图 / 无图混排）"),
        ("02-dialog-dark.png", "用户视角 · 深色公告弹窗"),
        ("03-compose-empty.png", "管理员 · 未选图（虚线占位，可直接发）"),
        ("04-compose-picked.png", "管理员 · 已选图（预览 + 移除 / 更换）"),
        ("06-compose-dark.png", "管理员 · 深色下的发布弹窗"),
        ("05-fullscreen.png", "用户点图 · 全屏查看（点任意处关闭）"),
    ]:
        im, h = small(p)
        cells.append((im, cap))
    sheet(cells, "公告配图 · 效果预览", "Pillow 绘制，1:1 对应弹窗规格（卡片 344dp、圆角 22dp、图片 16:9 圆角 12dp）",
          "compare.png", cols=3, cap_h=44, gap=24)

    fs_small, _ = small("05-fullscreen.png", 0.62)
    sheet([(fs_small, "用户点图 → 全屏查看（点击任意处关闭）")],
          "全屏查看", "图片按 FIT_CENTER 显示，黑色背景，右上角关闭", "compare-fullscreen.png",
          cols=1, cap_h=44)


if __name__ == "__main__":
    main()
