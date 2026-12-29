from PIL import Image, ImageDraw, ImageFont
import os

S = 3
W, H = 360, 804
OUT = os.path.dirname(os.path.abspath(__file__))

BG = "#F4F5F7"
CARD = "#FFFFFF"
TEXT = "#14161A"
TEXT2 = "#6B7280"
TEXT3 = "#9CA3AF"
LINE = "#EDEFF2"
SOFT = "#F1F2F5"
PRIMARY = "#4F46E5"
PRIMARY_SOFT = "#EEF0FF"
DANGER = "#EF4444"
DANGER_SOFT = "#FDECEA"
DANGER_INK = "#B42318"
OK = "#22C55E"
OK_SOFT = "#E8F8EE"
OK_INK = "#16794A"
WARN = "#F59E0B"
WARN_SOFT = "#FDF3E1"

REG = r"C:\Windows\Fonts\msyh.ttc"
BOLD = r"C:\Windows\Fonts\msyhbd.ttc"


def f(size, bold=False):
    return ImageFont.truetype(BOLD if bold else REG, int(size * S))


def px(v):
    return int(round(v * S))


def text(d, x, y, s, size=12, bold=False, color=TEXT, anchor="la"):
    d.text((px(x), px(y)), s, font=f(size, bold), fill=color, anchor=anchor)


def tw(d, s, size=12, bold=False):
    return d.textlength(s, font=f(size, bold)) / S


def wrap(d, s, size, max_w, bold=False):
    font = f(size, bold)
    lines, cur = [], ""
    for ch in s:
        if ch == "\n":
            lines.append(cur)
            cur = ""
            continue
        if d.textlength(cur + ch, font=font) <= px(max_w):
            cur += ch
        else:
            if cur:
                lines.append(cur)
            cur = ch
    if cur:
        lines.append(cur)
    return lines


def paragraph(d, x, y, s, size=12, color=TEXT2, max_w=280, lh=1.55, bold=False):
    for i, line in enumerate(wrap(d, s, size, max_w, bold)):
        text(d, x, y + i * size * lh, line, size, bold, color)


def new_screen(bg=BG):
    img = Image.new("RGBA", (W * S, H * S), bg)
    d = ImageDraw.Draw(img)
    statusbar(d)
    return img, d


def statusbar(d):
    text(d, 20, 7, "01:10", 11, True)
    text(d, 274, 7, "5G", 8, True, TEXT)
    for i in range(3):
        d.rectangle([px(292 + i * 4), px(15 - i * 2), px(294 + i * 4), px(20)], fill=TEXT)
    d.rounded_rectangle([px(318), px(12), px(338), px(21)], radius=px(3), outline=TEXT, width=px(1))
    d.rectangle([px(320), px(14), px(334), px(19)], fill=TEXT)
    d.rectangle([px(339), px(15), px(341), px(18)], fill=TEXT)


def round_soft(d, x, y, size=42, fill=SOFT, outline=None):
    d.ellipse([px(x), px(y), px(x + size), px(y + size)], fill=fill,
              outline=outline, width=px(1) if outline else 0)


def icon_back(d, cx, cy, color=TEXT, s=1.0):
    d.line([px(cx + 4 * s), px(cy - 7 * s), px(cx - 3 * s), px(cy), px(cx + 4 * s), px(cy + 7 * s)],
           fill=color, width=px(1.8), joint="curve")


def icon_more(d, cx, cy, color=TEXT, s=1.0):
    for dy in (-7 * s, 0, 7 * s):
        d.ellipse([px(cx - 1.8 * s), px(cy + dy - 1.8 * s), px(cx + 1.8 * s), px(cy + dy + 1.8 * s)], fill=color)


def icon_star(d, cx, cy, color=TEXT, size=9.0):
    import math
    pts = []
    for i in range(10):
        r = size if i % 2 == 0 else size * 0.45
        a = -math.pi / 2 + i * math.pi / 5
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    d.polygon([(px(a), px(b)) for a, b in pts], outline=color, width=px(1.7))


def icon_mail(d, cx, cy, color=TEXT, s=1.0):
    d.rounded_rectangle([px(cx - 9 * s), px(cy - 6 * s), px(cx + 9 * s), px(cy + 7 * s)],
                        radius=px(2.5), outline=color, width=px(1.7))
    d.line([px(cx - 9 * s), px(cy - 5 * s), px(cx), px(cy + 3 * s), px(cx + 9 * s), px(cy - 5 * s)],
           fill=color, width=px(1.7), joint="curve")


def icon_close(d, cx, cy, color=TEXT, s=1.0):
    d.line([px(cx - 6 * s), px(cy - 6 * s), px(cx + 6 * s), px(cy + 6 * s)], fill=color, width=px(1.8))
    d.line([px(cx + 6 * s), px(cy - 6 * s), px(cx - 6 * s), px(cy + 6 * s)], fill=color, width=px(1.8))


def icon_copy(d, cx, cy, color=TEXT, s=1.0):
    d.rounded_rectangle([px(cx - 6 * s), px(cy - 7 * s), px(cx + 3 * s), px(cy + 4 * s)],
                        radius=px(2), outline=color, width=px(1.5))
    d.rounded_rectangle([px(cx - 1 * s), px(cy - 3 * s), px(cx + 7 * s), px(cy + 7 * s)],
                        radius=px(2), fill=CARD, outline=color, width=px(1.5))


def icon_check(d, cx, cy, color=CARD, s=1.0):
    d.line([px(cx - 6 * s), px(cy), px(cx - 1.5 * s), px(cy + 5 * s), px(cx + 7 * s), px(cy - 5 * s)],
           fill=color, width=px(2.2), joint="curve")


def icon_download(d, cx, cy, color=CARD, s=1.0):
    d.line([px(cx), px(cy - 7 * s), px(cx), px(cy + 2 * s)], fill=color, width=px(1.8))
    d.line([px(cx - 4 * s), px(cy - 1 * s), px(cx), px(cy + 3 * s), px(cx + 4 * s), px(cy - 1 * s)],
           fill=color, width=px(1.8), joint="curve")
    d.line([px(cx - 6 * s), px(cy + 7 * s), px(cx + 6 * s), px(cy + 7 * s)], fill=color, width=px(1.8))


def round_btn(d, x, y, kind, size=42, icon_size=19):
    round_soft(d, x, y, size)
    cx, cy = x + size / 2, y + size / 2
    if kind == "back":
        icon_back(d, cx, cy, TEXT, 1.0)
    elif kind == "mail":
        icon_mail(d, cx, cy, TEXT, 1.0)
    elif kind == "star":
        icon_star(d, cx, cy, TEXT, 8.5)
    elif kind == "more":
        icon_more(d, cx, cy, TEXT, 1.0)
    elif kind == "close":
        icon_close(d, cx, cy, TEXT, 0.9)


def switch(d, x, y, w=44, h=26, on=True):
    d.rounded_rectangle([px(x), px(y), px(x + w), px(y + h)], radius=px(h / 2),
                        fill=PRIMARY if on else "#D1D5DB")
    knob = h - 6
    kx = x + w - knob - 3 if on else x + 3
    d.ellipse([px(kx), px(y + 3), px(kx + knob), px(y + 3 + knob)], fill=CARD)


def icon_people(d, cx, cy, color=TEXT, s=1.0):
    d.ellipse([px(cx - 8 * s), px(cy - 8 * s), px(cx - 3 * s), px(cy - 3 * s)], outline=color, width=px(1.5))
    d.ellipse([px(cx + 3 * s), px(cy - 8 * s), px(cx + 8 * s), px(cy - 3 * s)], outline=color, width=px(1.5))
    d.arc([px(cx - 10 * s), px(cy - 1 * s), px(cx - 1 * s), px(cy + 7 * s)], 200, 340, fill=color, width=px(1.5))
    d.arc([px(cx + 1 * s), px(cy - 1 * s), px(cx + 10 * s), px(cy + 7 * s)], 200, 340, fill=color, width=px(1.5))


def icon_edit(d, cx, cy, color=TEXT, s=1.0):
    d.line([px(cx - 5 * s), px(cy + 5 * s), px(cx + 5 * s), px(cy - 5 * s)], fill=color, width=px(1.7))
    d.polygon([(px(cx + 3 * s), px(cy - 7 * s)), (px(cx + 7 * s), px(cy - 3 * s)), (px(cx + 5 * s), px(cy - 5 * s))], fill=color)


def avatar(d, x, y, size, color, initial):
    d.ellipse([px(x), px(y), px(x + size), px(y + size)], fill=color)
    text(d, x + size / 2, y + size / 2 - 0.5, initial, size * 0.38, True, "#FFFFFF", "mm")


def divider(d, x, y, w):
    d.line([px(x), px(y), px(x + w), px(y)], fill=LINE, width=px(1))


def card(d, x, y, w, h, r=18, fill=CARD, outline=None):
    d.rounded_rectangle([px(x), px(y), px(x + w), px(y + h)], radius=px(r), fill=fill,
                        outline=outline, width=px(1) if outline else 0)


def topbar(d, with_mail=True, y=42):
    round_btn(d, 20, y, "back")
    x = 298
    round_btn(d, x, y, "more")
    x -= 51
    round_btn(d, x, y, "star")
    if with_mail:
        x -= 51
        round_btn(d, x, y, "mail")


def detail_screen(with_mail=True, title="睡觉", author="DJ", email="2013044615@qq.com"):
    img, d = new_screen()
    topbar(d, with_mail)
    text(d, 20, 108, title, 28, True)
    avatar(d, 20, 158, 30, "#EB5757", "D")
    text(d, 58, 158, author, 12, True, TEXT2)
    text(d, 58, 178, "v1.0.0 · 更新于 4 小时前", 11, False, TEXT3)
    text(d, 340, 180, "0 次使用", 11, False, TEXT3, "ra")
    card(d, 20, 212, 320, 380, r=18)
    text(d, 36, 230, "技能内容", 18, True)
    paragraph(d, 36, 262, "酒店试睡：从普通房间到总统套房，帮您发现并解决住宿体验中的问题。", 13, TEXT2, 286, 1.65)
    text(d, 36, 330, "使用方式", 18, True)
    for i, s in enumerate([
        "先确认城市、预算和入住日期。",
        "把酒店名称、房型和需求发给作者。",
        "作者会给出试睡观察清单与反馈模板。",
    ]):
        text(d, 36, 360 + i * 27, f"{i+1}.", 12, True, PRIMARY)
        paragraph(d, 52, 360 + i * 27, s, 12, TEXT2, 270, 1.25)
    text(d, 36, 456, "示例", 18, True)
    d.rounded_rectangle([px(36), px(482), px(324), px(560)], radius=px(10), fill="#1F2430")
    for j, line in enumerate(["城市：广州", "预算：600–900", "需求：安静、可延迟退房"]):
        text(d, 48, 494 + j * 15, line, 9, False, "#C7D2FE")
    # bottom action bar
    d.rounded_rectangle([px(20), px(706), px(340), px(772)], radius=px(33), fill=CARD)
    icon_copy(d, 64, 739, TEXT, 1.0)
    text(d, 84, 727, "复制", 10, False, TEXT2)
    d.rounded_rectangle([px(170), px(720), px(322), px(772)], radius=px(26), fill=PRIMARY)
    icon_download(d, 216, 746, CARD, 1.0)
    text(d, 238, 736, "下载 md", 13, True, CARD)
    return img, d


def settings_screen(contactable=True):
    img, d = new_screen()
    round_btn(d, 20, 42, "back")
    text(d, 20, 108, "设置", 28, True)

    card(d, 20, 150, 320, 88, r=18)
    avatar(d, 36, 166, 48, "#5B8DEF", "管")
    text(d, 98, 166, "管理员", 17, True)
    text(d, 98, 190, "2630307115@qq.com", 11, False, TEXT2)
    round_soft(d, 292, 170, 28)
    icon_edit(d, 306, 184, TEXT2, 0.85)

    card(d, 20, 252, 320, 104, r=18)
    text(d, 36, 268, "昵称", 13, True)
    text(d, 322, 268, "管理员", 11, False, TEXT3, "ra")
    divider(d, 36, 304, 288)
    text(d, 36, 320, "修改密码", 13, True)
    text(d, 322, 320, "已设置", 11, False, TEXT3, "ra")

    text(d, 20, 374, "隐私", 11, True, TEXT3)
    card(d, 20, 392, 320, 68, r=18)
    text(d, 36, 406, "允许联系", 13, True)
    text(d, 36, 428, "开启后其他登录用户可在你的技能页看到邮箱" if contactable else "已关闭：详情页不会显示邮件按钮",
         9.5, False, TEXT3)
    switch(d, 286, 412, 44, 26, contactable)

    text(d, 20, 478, "管理", 11, True, TEXT3)
    card(d, 20, 496, 320, 68, r=18)
    round_soft(d, 34, 512, 36, PRIMARY_SOFT)
    icon_people(d, 52, 530, PRIMARY, 0.85)
    text(d, 82, 510, "人员管理", 13, True)
    text(d, 82, 532, "查看全部用户", 9.5, False, TEXT3)
    text(d, 324, 522, "›", 18, False, TEXT3, "ra")

    text(d, 20, 582, "帮助", 11, True, TEXT3)
    card(d, 20, 600, 320, 68, r=18)
    round_soft(d, 34, 616, 36, PRIMARY_SOFT)
    icon_mail(d, 52, 634, PRIMARY, 0.85)
    text(d, 82, 614, "联系管理员", 13, True)
    text(d, 82, 636, "账号、举报或使用问题", 9.5, False, TEXT3)
    text(d, 324, 626, "›", 18, False, TEXT3, "ra")

    d.rounded_rectangle([px(20), px(692), px(340), px(748)], radius=px(28), fill=DANGER_SOFT)
    text(d, 180, 710, "退出登录", 13, True, DANGER, "ma")

    text(d, 180, 776, "SkillHub Android v1.0.7", 10, False, TEXT3, "ma")
    return img, d


def overlay_dim(img):
    layer = Image.new("RGBA", img.size, (20, 22, 26, 110))
    img.alpha_composite(layer)


def dialog_card(d, x=20, y=190, w=320, h=370, r=22):
    card(d, x, y, w, h, r=r, fill=CARD)


def contact_dialog(copied=False, admin=False):
    img, d = settings_screen() if admin else detail_screen(with_mail=True)
    overlay_dim(img)

    if admin:
        dialog_card(d, y=160, h=360)
        d.ellipse([px(40), px(182), px(84), px(226)], fill=PRIMARY_SOFT)
        icon_mail(d, 62, 204, PRIMARY, 0.95)
        text(d, 96, 184, "联系管理员", 19, True)
        text(d, 96, 212, "账号、举报与使用问题", 10, False, TEXT3)
        round_soft(d, 286, 182, 30)
        icon_close(d, 301, 197, TEXT3, 0.85)

        avatar(d, 40, 248, 40, "#5B8DEF", "管")
        text(d, 90, 250, "SkillHub 管理员", 14, True)
        text(d, 90, 272, "负责账号与内容审核", 10, False, TEXT3)

        card(d, 40, 312, 280, 72, r=14, fill="#F7F8FA")
        text(d, 54, 326, "管理员邮箱", 9, False, TEXT3)
        text(d, 54, 344, "2630307115@qq.com", 15, True, TEXT)
        icon_copy(d, 294, 348, PRIMARY, 0.95)

        if copied:
            d.rounded_rectangle([px(40), px(402), px(320), px(450)], radius=px(24), fill=OK_SOFT)
            icon_check(d, 86, 426, OK_INK, 0.9)
            text(d, 104, 413, "邮箱已复制", 12, True, OK_INK)
        else:
            d.rounded_rectangle([px(40), px(402), px(320), px(450)], radius=px(24), fill=PRIMARY)
            text(d, 180, 415, "复制邮箱", 13, True, CARD, "ma")

        paragraph(d, 40, 472, "邮箱用于账号、举报与使用问题；请勿发送营销内容。", 9.5, TEXT3, 280, 1.45)
        return img

    dialog_card(d, y=174, h=360)
    d.ellipse([px(40), px(196), px(84), px(240)], fill=PRIMARY_SOFT)
    icon_mail(d, 62, 218, PRIMARY, 0.95)
    text(d, 96, 198, "联系作者", 19, True)
    text(d, 96, 226, "技术交流 · 请勿发送营销内容", 10, False, TEXT3)
    round_soft(d, 286, 196, 30)
    icon_close(d, 301, 211, TEXT3, 0.85)

    avatar(d, 40, 260, 40, "#EB5757", "D")
    text(d, 90, 262, "DJ", 14, True)
    text(d, 90, 284, "来自《睡觉》", 10, False, TEXT3)

    card(d, 40, 324, 280, 72, r=14, fill="#F7F8FA")
    text(d, 54, 338, "作者邮箱", 9, False, TEXT3)
    text(d, 54, 356, "2013044615@qq.com", 15, True, TEXT)
    icon_copy(d, 294, 360, PRIMARY, 0.95)

    if copied:
        d.rounded_rectangle([px(40), px(414), px(320), px(462)], radius=px(24), fill=OK_SOFT)
        icon_check(d, 86, 438, OK_INK, 0.9)
        text(d, 104, 425, "邮箱已复制", 12, True, OK_INK)
        text(d, 180, 484, "直接去邮箱粘贴即可", 10, False, TEXT3, "ma")
    else:
        d.rounded_rectangle([px(40), px(414), px(320), px(462)], radius=px(24), fill=PRIMARY)
        text(d, 180, 427, "复制邮箱", 13, True, CARD, "ma")

    paragraph(d, 40, 490, "邮箱由作者注册时提供，仅用于技术交流；请勿骚扰或用于营销。", 9.5, TEXT3, 280, 1.45)
    return img


def topbar_callout():
    img, d = new_screen()
    # a focused topbar crop with annotations
    text(d, 20, 30, "详情页顶栏 · 新增入口", 18, True)
    text(d, 20, 58, "保留返回 / 收藏 / 更多，右侧插入邮件图标", 10, False, TEXT2)
    card(d, 20, 92, 320, 88, r=18)
    topbar(d, True, y=112)
    # dashed highlight around mail button (x=196, y=112)
    d.rounded_rectangle([px(192), px(108), px(242), px(158)], radius=px(25), outline=WARN, width=px(1.5))
    d.line([px(217), px(158), px(217), px(180)], fill=WARN, width=px(1.2))
    text(d, 217, 186, "联系作者", 10, True, WARN, "ma")
    paragraph(d, 20, 206, "详情页已要求登录；作者本人或未开启「允许联系」时不显示；仅已上架技能可联系。", 9.5, TEXT2, 320, 1.4)
    # second row: owner state
    card(d, 20, 236, 320, 88, r=18)
    topbar(d, False, y=256)
    text(d, 20, 340, "作者本人：不显示邮件按钮", 9.5, False, TEXT2)
    return img


def save(img, name):
    img.convert("RGB").save(os.path.join(OUT, name))


def main():
    os.makedirs(OUT, exist_ok=True)
    img, _ = detail_screen(True)
    save(img, "1-detail-entry.png")
    save(contact_dialog(False), "2-contact-dialog.png")
    save(contact_dialog(True), "3-copied.png")
    save(topbar_callout(), "0-topbar.png")
    save(settings_screen(True)[0], "5-settings.png")
    save(settings_screen(False)[0], "7-settings-off.png")
    save(contact_dialog(False, admin=True), "6-admin-contact.png")
    print("done")


if __name__ == "__main__":
    main()
