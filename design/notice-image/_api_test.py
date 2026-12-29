import base64
import json
import urllib.error
import urllib.request

BASE = "http://127.0.0.1:8080"


def call(path, method="GET", body=None, token=None):
    data = None
    headers = {}
    if body is not None:
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json; charset=utf-8"
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            return r.status, r.read(), dict(r.headers)
    except urllib.error.HTTPError as e:
        return e.code, e.read(), dict(e.headers)


st, body, _ = call("/api/v1/auth/login/password", "POST",
                   {"email": "admin@skillhub.local", "password": "Admin12345"})
token = json.loads(body)["token"]

# 1) 不带图
st, body, _ = call("/api/v1/announcements", "POST",
                   {"title": "无图公告", "content": "这条没有配图，imageUrl 应为 null。"}, token)
d = json.loads(body)
print("no-image POST", st, "imageUrl=", d["imageUrl"])
st, body, hdr = call(f"/api/v1/announcements/{d['id']}/image")
print("no-image GET image ->", st, hdr.get("Content-Type"))

# 2) 超大图（服务端 660KB 上限）
big = b"\xff\xd8\xff" + b"\x00" * (700 * 1024)
st, body, _ = call("/api/v1/announcements", "POST",
                   {"title": "大图", "content": "x", "imageBase64": base64.b64encode(big).decode()}, token)
print("big image ->", st, body.decode("utf-8")[:160])

# 3) 非图片
st, body, _ = call("/api/v1/announcements", "POST",
                   {"title": "坏图", "content": "x", "imageBase64": base64.b64encode(b"hello").decode()}, token)
print("bad image ->", st, body.decode("utf-8")[:160])

# 4) 列表里中文与 imageUrl
st, body, _ = call("/api/v1/announcements?page=1&pageSize=5")
d = json.loads(body)
print("list", st, "total", d["total"])
for it in d["items"]:
    print("  -", it["id"], it["title"], "|", it["imageUrl"])
