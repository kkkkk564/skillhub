from PIL import Image, ImageDraw, ImageFont, ImageFilter

W, H = 1200, 675
im = Image.new("RGB", (W, H), (24, 26, 44))
d = ImageDraw.Draw(im)
for y in range(H):
    t = y / (H - 1)
    r = int(20 + (99 - 20) * t)
    g = int(22 + (86 - 22) * t)
    b = int(40 + (214 - 40) * t)
    d.line([(0, y), (W, y)], fill=(r, g, b))

glow = Image.new("L", (W, H), 0)
ImageDraw.Draw(glow).ellipse((W * 0.45, H * 0.05, W * 1.1, H * 1.1), fill=70)
glow = glow.filter(ImageFilter.GaussianBlur(120))
white = Image.new("RGB", (W, H), (255, 255, 255))
im = Image.composite(white, im, glow.point(lambda v: int(v * 0.5)))

d = ImageDraw.Draw(im)
f1 = ImageFont.truetype(r"C:\Windows\Fonts\msyhbd.ttc", 82)
f2 = ImageFont.truetype(r"C:\Windows\Fonts\msyh.ttc", 38)
f3 = ImageFont.truetype(r"C:\Windows\Fonts\msyh.ttc", 29)
d.text((88, 205), "2.4.0 公告配图", font=f1, fill=(255, 255, 255))
d.text((92, 320), "一条公告一张图 · 16:9 预览 · 点击全屏", font=f2, fill=(224, 226, 245))
d.rounded_rectangle((92, 412, 296, 470), 24, fill=(255, 255, 255))
d.text((124, 424), "立即查看", font=f3, fill=(60, 52, 150))
im.save(r"design/notice-image/promo-240.png")
print("saved", im.size)
