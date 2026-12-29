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
WARN_INK = "#B4740B"
GRAY_INK = "#4B5563"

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
    lines = wrap(d, s, size, max_w, bold)
    for i, line in enumerate(lines):
        text(d, x, y + i * size * lh, line, size, bold, color)


def card(d, x, y, w, h, r=18, fill=CARD, outline=None, ow=1):
    d.rounded_rectangle(
        [px(x), px(y), px(x + w), px(y + h)], radius=px(r), fill=fill,
        outline=outline, width=px(ow) if outline else 0,
    )


def avatar(d, x, y, size, color, initial):
    d.ellipse([px(x), px(y), px(x + size), px(y + size)], fill=color)
    text(d, x + size / 2, y + size / 2 - 0.5, initial, size * 0.38, True, "#FFFFFF", "mm")


def chip(d, x, y, label, ink, soft, size=10, padx=7, h=20, bold=True, anchor_right=None):
    w = tw(d, label, size, bold) + padx * 2
    if anchor_right is not None:
        x = anchor_right - w
    d.rounded_rectangle([px(x), px(y), px(x + w), px(y + h)], radius=px(h / 2), fill=soft)
    text(d, x + w / 2, y + h / 2 - 0.5, label, size, bold, ink, "mm")
    return w


def statusbar(d):
    text(d, 20, 7, "23:16", 11, True)
    # signal dots
    for i in range(4):
        d.ellipse([px(286 + i * 6), px(15), px(289 + i * 6), px(18)], fill=TEXT)
    # battery
    d.rounded_rectangle([px(318), px(13), px(336), px(21)], radius=px(2), outline=TEXT, width=px(1))
    d.rectangle([px(320), px(15), px(332), px(19)], fill=TEXT)
    d.rectangle([px(337), px(16), px(339), px(18)], fill=TEXT)


def backbtn(d, dim=False):
    c = "#B9BDC5" if dim else CARD
    d.ellipse([px(20), px(44), px(60), px(84)], fill=c)
    col = "#A0A5AD" if dim else TEXT
    d.line([px(42), px(56), px(33), px(64), px(42), px(72)], fill=col, width=px(1.6), joint="curve")


def title(d, s, dim=False):
    text(d, 20, 96, s, 29, True, "#B9BDC5" if dim else TEXT)


def chevron(d, x, y, color=TEXT3, size=7):
    d.line([px(x), px(y), px(x + size / 2), px(y + size / 2), px(x), px(y + size)],
           fill=color, width=px(1.4), joint="curve")


def divider(d, x, y, w):
    d.line([px(x), px(y), px(x + w), px(y)], fill=LINE, width=px(1))


def new_screen():
    img = Image.new("RGB", (W * S, H * S), BG)
    d = ImageDraw.Draw(img)
    statusbar(d)
    return img, d


def settings():
    img, d = new_screen()
    backbtn(d)
    title(d, "设置")

    card(d, 20, 148, 320, 94)
    avatar(d, 36, 164, 44, "#5B8DEF", "管")
    text(d, 92, 164, "管理员", 16, True)
    text(d, 92, 188, "2630307115@qq.com", 12, False, TEXT3)
    text(d, 92, 207, "点击头像上传新头像", 11.5, False, TEXT3)
    d.ellipse([px(292), px(170), px(326), px(204)], fill=SOFT)
    d.line([px(304), px(180), px(314), px(190)], fill=TEXT2, width=px(1.3))
    d.line([px(314), px(180), px(304), px(190)], fill=TEXT2, width=px(1.3))

    card(d, 20, 254, 320, 109)
    text(d, 36, 270, "昵称", 14.5, True)
    text(d, 308, 271, "管理员", 12.5, False, TEXT3, "ra")
    chevron(d, 318, 270)
    divider(d, 36, 308, 288)
    text(d, 36, 324, "修改密码", 14.5, True)
    text(d, 308, 325, "已设置", 12.5, False, TEXT3, "ra")
    chevron(d, 318, 324)

    text(d, 24, 380, "管理", 12, True, TEXT3)
    card(d, 20, 400, 320, 76)
    d.rounded_rectangle([px(34), px(418), px(68), px(452)], radius=px(11), fill=PRIMARY_SOFT)
    # users icon
    d.ellipse([px(43), px(424), px(51), px(432)], outline=PRIMARY, width=px(1.4))
    d.arc([px(38), px(434), px(56), px(449)], start=200, end=340, fill=PRIMARY, width=px(1.4))
    d.ellipse([px(53), px(426), px(59), px(432)], outline=PRIMARY, width=px(1.2))
    d.arc([px(50), px(435), px(63), px(446)], start=200, end=340, fill=PRIMARY, width=px(1.2))
    text(d, 82, 414, "人员管理", 14.5, True)
    text(d, 82, 434, "查看全部注册用户，封禁 / 解封", 10.5, False, TEXT3)
    cw = tw(d, "8 位", 10.5, True) + 14
    d.rounded_rectangle([px(232), px(425), px(232 + cw), px(445)], radius=px(10), fill=PRIMARY_SOFT)
    text(d, 232 + cw / 2, 434, "8 位", 10.5, True, PRIMARY, "mm")
    chevron(d, 312, 430)

    card(d, 20, 496, 320, 50, r=14, fill=DANGER_SOFT)
    text(d, 180, 510, "退出登录", 15, True, DANGER, "ma")
    text(d, 180, 574, "SkillHub Android v1.0.5", 11.5, False, TEXT3, "ma")

    img.save(os.path.join(OUT, "1-settings.png"))
    return img


def user_row(d, y, color, initial, name, role, email, meta, state, state_kind, role_admin=False):
    avatar(d, 34, y + 14, 38, color, initial)
    text(d, 82, y + 11, name, 14.5, True)
    cw = tw(d, role, 9.5, True) + 10
    d.rounded_rectangle([px(82 + tw(d, name, 14.5, True) + 6), px(y + 14), px(82 + tw(d, name, 14.5, True) + 6 + cw), px(y + 30)],
                        radius=px(4), fill=PRIMARY_SOFT if role_admin else "#EFF1F4")
    text(d, 82 + tw(d, name, 14.5, True) + 6 + cw / 2, y + 22, role, 9.5, True,
         PRIMARY if role_admin else GRAY_INK, "mm")
    text(d, 82, y + 34, email, 11, False, TEXT3)
    text(d, 82, y + 51, meta, 10.5, False, TEXT3)
    ink, soft = (OK_INK, OK_SOFT) if state_kind == "ok" else (DANGER_INK, DANGER_SOFT)
    chip(d, 0, y + 20, state, ink, soft, 10, 8, 20, True, anchor_right=326)


def users():
    img, d = new_screen()
    backbtn(d)
    title(d, "人员管理")
    text(d, 20, 141, "共 8 位注册用户 · 按注册时间倒序", 12, False, TEXT3)

    card(d, 20, 170, 320, 5 * 84)
    rows = [
        ("#5B8DEF", "管", "管理员", "管理员", "2630307115@qq.com", "注册于 11-20 · 7 个已上架技能", "正常", "ok", True),
        ("#F2994A", "D", "DJ", "普通用户", "dj@skillhub.local", "注册于 11-20 · 1 个已上架技能", "正常", "ok", False),
        ("#EB5757", "李", "李四", "普通用户", "lisi@example.com", "举报成立 3 次 · 2 个已上架技能", "正常", "ok", False),
        ("#27AE60", "王", "王五", "普通用户", "wangwu@example.com", "注册于 11-19 · 0 个已上架技能", "已封禁", "banned", False),
        ("#9B51E0", "赵", "赵六", "普通用户", "zhaoliu@example.com", "注册于 11-18 · 0 个已上架技能", "正常", "ok", False),
    ]
    for i, r in enumerate(rows):
        y = 170 + i * 84
        user_row(d, y, *r)
        if i < len(rows) - 1:
            divider(d, 82, y + 84, 244)
    text(d, 180, 606, "点击用户查看注册信息 · 封禁 / 解封", 11, False, TEXT3, "ma")

    img.save(os.path.join(OUT, "2-users.png"))
    return img


def user_modal():
    # dimmed users background
    img, d = new_screen()
    backbtn(d, dim=True)
    title(d, "人员管理", dim=True)
    text(d, 20, 141, "共 8 位注册用户", 12, False, "#B9BDC5")
    card(d, 20, 170, 320, 420)
    for i in range(4):
        y = 170 + i * 84
        avatar(d, 34, y + 14, 38, ["#5B8DEF", "#F2994A", "#EB5757", "#27AE60"][i], ["管", "D", "李", "王"][i])
        text(d, 82, y + 15, ["管理员", "DJ", "李四", "王五"][i], 14.5, True, "#B9BDC5")
        text(d, 82, y + 38, ["2630307115@qq.com", "dj@skillhub.local", "lisi@example.com", "wangwu@example.com"][i], 11, False, "#C5C9CF")
    # 背景压暗（RGBA 合成，RGB 直接画黑色会盖住底层）
    img = img.convert("RGBA")
    shade = Image.new("RGBA", img.size, (20, 22, 26, 110))
    img = Image.alpha_composite(img, shade)
    d = ImageDraw.Draw(img)

    # modal
    card(d, 20, 96, 320, 510, r=24)
    d.rounded_rectangle([px(163), px(108), px(197), px(112)], radius=px(2), fill="#E2E5EB")
    text(d, 40, 128, "用户资料", 18, True)
    text(d, 40, 154, "查看注册信息并管理账号状态", 11.5, False, TEXT3)
    d.ellipse([px(306), px(128), px(336), px(158)], fill=SOFT)
    d.line([px(315), px(137), px(327), px(149)], fill=TEXT2, width=px(1.3))
    d.line([px(327), px(137), px(315), px(149)], fill=TEXT2, width=px(1.3))

    avatar(d, 40, 188, 56, "#EB5757", "李")
    text(d, 108, 190, "李四", 17, True)
    text(d, 108, 216, "lisi@example.com", 11.5, False, TEXT3)
    chip(d, 108, 235, "普通用户", PRIMARY, PRIMARY_SOFT, 9.5, 6, 18)
    chip(d, 108 + tw(d, "普通用户", 9.5, True) + 22, 235, "正常", OK_INK, OK_SOFT, 9.5, 6, 18)

    card(d, 40, 274, 280, 152, r=14, fill="#F7F8FA")
    info = [
        ("用户 ID", "#12"), ("角色", "普通用户"),
        ("注册时间", "2026-11-20 18:42"), ("账号状态", "正常"),
        ("已发布技能", "2 个（均已上架）"), ("举报成立", "3 次（3 个技能）"),
    ]
    for i, (label, val) in enumerate(info):
        col, row = i % 2, i // 2
        x = 54 + col * 140
        y = 288 + row * 43
        text(d, x, y, label, 10.5, False, TEXT3)
        text(d, x, y + 14, val, 12.5, True, DANGER_INK if label == "举报成立" else TEXT)

    # buttons: ban enabled, unban disabled
    d.rounded_rectangle([px(40), px(450), px(175), px(496)], radius=px(23), fill=DANGER)
    text(d, 107.5, 464, "封禁", 14, True, "#FFFFFF", "ma")
    d.rounded_rectangle([px(185), px(450), px(320), px(496)], radius=px(23), fill=SOFT)
    text(d, 252.5, 464, "解封", 14, True, "#B9BDC5", "ma")
    text(d, 180, 514, "封禁需填写原因并二次确认；封禁后该用户将无法登录、发布与互动。", 10.5, False, TEXT3, "ma")
    text(d, 180, 538, "当前账号状态：正常（封禁按钮可用）", 10.5, False, TEXT3, "ma")

    img.save(os.path.join(OUT, "3-user-modal.png"))
    return img


def report_base(eligible=True):
    img, d = new_screen()
    backbtn(d)
    text(d, 20, 96, "睡觉", 24, True)
    chip(d, 280, 102, "已上架", OK_INK, OK_SOFT, 10, 8, 20)
    avatar(d, 20, 139, 20, "#EB5757", "D")
    text(d, 46, 139, "DJ", 11.5, True, TEXT2)
    text(d, 72, 140, "v1.0.0 · 2 小时前更新", 11, False, TEXT3)
    text(d, 340, 140, "0 次使用", 11, False, TEXT3, "ra")

    card(d, 20, 170, 320, 74)
    paragraph(d, 36, 186, "V我50帮助您试睡从普通房间到总统套房，为您发现并解决问题", 12.5, "#373C44", 288, 1.6)

    card(d, 20, 256, 320, 156)
    text(d, 36, 270, "举报记录 2 条", 13.5, True)
    text(d, 36, 296, "其他", 12, True, DANGER_INK)
    text(d, 322, 297, "2 分钟前 · boss", 10, False, TEXT3, "ra")
    text(d, 36, 315, "admin content view test", 11.5, False, TEXT2)
    divider(d, 36, 333, 288)
    text(d, 36, 345, "侵权盗用", 12, True, DANGER_INK)
    text(d, 322, 346, "2 小时前 · 管理员", 10, False, TEXT3, "ra")
    text(d, 36, 364, "疑似搬运外部付费内容，未能提供授权", 11.5, False, TEXT2)

    if eligible:
        card(d, 20, 424, 320, 180, r=18, fill="#FFF8F7", outline="#F6C9C5")
        text(d, 36, 438, "作者风控", 13.5, True, DANGER_INK)
        chip(d, 0, 436, "举报成立 3 次", DANGER_INK, DANGER_SOFT, 10.5, 8, 20, True, anchor_right=324)
        paragraph(d, 36, 464, "作者已有 3 个技能因举报被下架，达到封禁条件。封禁后该用户将无法登录和发布内容。", 11.5, TEXT2, 288, 1.55)
        d.rounded_rectangle([px(36), px(516), px(324), px(560)], radius=px(22), fill="#FFFFFF", outline=DANGER, width=px(1))
        # ban icon
        d.ellipse([px(120), px(529), px(134), px(543)], outline=DANGER, width=px(1.5))
        d.line([px(123), px(532), px(131), px(540)], fill=DANGER, width=px(1.5))
        text(d, 180, 530, "封禁用户", 13.5, True, DANGER, "ma")
        text(d, 180, 574, "封禁操作会记入审计日志，可在用户管理中解封", 10, False, TEXT3, "ma")
    else:
        card(d, 20, 424, 320, 170, r=18, fill="#FFFCF6", outline="#F4D7A4")
        text(d, 36, 438, "作者风控", 13.5, True, WARN_INK)
        chip(d, 0, 436, "举报成立 2 / 3 次", WARN_INK, WARN_SOFT, 10.5, 8, 20, True, anchor_right=324)
        text(d, 36, 464, "该用户已有 2 个技能因举报被下架，", 11.5, False, TEXT2)
        text(d, 36, 482, "再成立 1 次即可封禁。", 11.5, False, TEXT2)
        for i in range(3):
            d.rounded_rectangle([px(36 + i * 94), px(510), px(122 + i * 94), px(516)],
                                radius=px(3), fill=WARN if i < 2 else "#F4D7A4")
        text(d, 36, 528, "还差 1 次", 11.5, True, WARN_INK)
        text(d, 180, 556, "满 3 次后此处会出现「封禁用户」按钮", 10.5, False, TEXT3, "ma")

    # bottom action bar
    card(d, 20, 722, 320, 64, r=33, outline="#E2E5EB")
    d.rounded_rectangle([px(30), px(730), px(174), px(778)], radius=px(22), fill=GRAY_INK)
    text(d, 102, 744, "忽略举报", 13.5, True, "#FFFFFF", "ma")
    d.rounded_rectangle([px(184), px(730), px(328), px(778)], radius=px(22), fill=DANGER)
    text(d, 256, 744, "下架技能", 13.5, True, "#FFFFFF", "ma")

    name = "4-report-eligible.png" if eligible else "5-report-progress.png"
    img.save(os.path.join(OUT, name))
    return img


if __name__ == "__main__":
    settings()
    users()
    user_modal()
    report_base(True)
    report_base(False)
    print("done")
