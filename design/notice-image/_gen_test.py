from PIL import Image, ImageDraw, ImageFont

im = Image.new("RGB", (960, 540), "#1b1e2e")
d = ImageDraw.Draw(im)
for y in range(540):
    t = y / 540
    d.line([(0, y), (960, y)], fill=(int(27 + 50 * t), int(30 + 36 * t), int(46 + 96 * t)))
f = ImageFont.truetype("C:/Windows/Fonts/msyhbd.ttc", 64)
d.text((64, 120), "公告配图测试", font=f, fill="white")
f2 = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 30)
d.text((66, 220), "base64 上传 / 公开读接口联调", font=f2, fill="#cfd2ff")
im.save("design/notice-image/_test.jpg", quality=85)
print("ok")
