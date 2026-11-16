from PIL import Image
import os
base = r"D:\an\dsh-data\skill-project\docs\shots"
names = ["dialog-menu", "dialog-confirm", "dialog-report", "dialog-logout", "dialog-input", "dialog-preview"]
caps  = ["列表菜单", "确认（危险）", "单选 + 输入", "极简确认", "表单输入", "信息展示"]
imgs = [Image.open(os.path.join(base, n + ".png")).convert("RGB") for n in names]
W, H = 540, 1206
pad = 24
sheet = Image.new("RGB", (3*W + 4*pad, 2*H + 3*pad), (232, 234, 238))
for i, im in enumerate(imgs):
    im = im.resize((W, H), Image.LANCZOS)
    x = pad + (i % 3) * (W + pad)
    y = pad + (i // 3) * (H + pad)
    sheet.paste(im, (x, y))
sheet.save(os.path.join(base, "dialogs-sheet.png"))
print("ok", sheet.size)