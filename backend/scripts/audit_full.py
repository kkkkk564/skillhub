#!/usr/bin/env python3
"""交付前全量审计：文档 ↔ 实现 ↔ 行为 三方对照。

用法：
    # 起一个隔离实例（建议用独立库 + 小间隔/小日限，便于测限流）
    DB_URL='jdbc:mysql://127.0.0.1:3306/skillhub_verify?...' CODE_INTERVAL_SECONDS=1 CODE_DAILY_LIMIT=3 \
    SEED_ENABLED=true java -jar target/skillhub-backend.jar --server.port=8011
    python scripts/audit_full.py http://127.0.0.1:8011

检查项：
  A. docs/API.md 列出的接口 ↔ /v3/api-docs 实际接口
  B. docs/API.md 错误码 ↔ Java 源码里实际返回的 code
  C. docs/API.md 枚举 ↔ GET /api/v1/meta/enums
  D. docs/API.md 里 DTO 字段 ↔ 真实响应字段
  E. PRD 关键规则是否真的实现（信任作者、驳回重提、密码锁定、验证码日限、邮箱隔离…）
"""

import json
import re
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8011").rstrip("/")
ROOT = Path(__file__).resolve().parent.parent
DOC_PATH = ROOT / "docs" / "API.md"
SRC_DIR = ROOT / "src" / "main" / "java"

PASSED = 0
FAILED = []
SKIPPED = []


def check(name, cond, detail=""):
    global PASSED
    if cond:
        PASSED += 1
        print(f"  ok   {name}")
    else:
        FAILED.append(f"{name}  {detail}")
        print(f"  FAIL {name}  {detail}")


def skip(name, why):
    SKIPPED.append(f"{name}（{why}）")
    print(f"  skip {name}  ({why})")


def http(method, path, body=None, token=None):
    data = json.dumps(body, ensure_ascii=False).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    if body is not None:
        req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            raw = r.read()
            return r.status, _parse(raw), dict(r.headers)
    except urllib.error.HTTPError as e:
        return e.code, _parse(e.read()), dict(e.headers)


def _parse(raw):
    try:
        return json.loads(raw.decode("utf-8"))
    except Exception:
        return raw.decode("utf-8", "replace")


def code_of(payload):
    return (payload or {}).get("error", {}).get("code") if isinstance(payload, dict) else None


def register(email, nickname):
    s, b, _ = http("POST", "/api/v1/auth/code", {"email": email, "scene": "register"})
    if s != 200:
        return s, b
    code = b.get("debugCode")
    if not code:
        return 0, {"error": {"code": "NO_DEBUG_CODE", "message": "需要 DEV_MODE=true"}}
    return http("POST", "/api/v1/auth/register", {"email": email, "code": code, "nickname": nickname})


def login_password(email, password):
    return http("POST", "/api/v1/auth/login/password", {"email": email, "password": password})


def make_md(name, version, body_word):
    return (
        "---\n"
        f"name: {name}\n"
        "description: 审计自动生成的技能，关键词只写在正文里\n"
        "tags:\n  - 审计\n  - 测试\n"
        f"version: {version}\n"
        "---\n\n"
        f"# {name}\n\n正文关键词 {body_word}，用于验证搜索与下载。\n"
    )


doc = DOC_PATH.read_text(encoding="utf-8")
stamp = str(int(time.time()) % 100000)

print("== A. 接口清单：docs/API.md ↔ OpenAPI ==")
spec = http("GET", "/v3/api-docs")[1]
live_ops = set()
for path, ops in spec["paths"].items():
    if not path.startswith("/api/v1"):
        continue
    for m in ops:
        live_ops.add((m.upper(), path))

doc_ops = set()
for m in re.finditer(r"^(GET|POST|PUT|DELETE|PATCH)\s+(/api/v1/[^\s`]+)", doc, re.M):
    doc_ops.add((m.group(1), m.group(2).split("?")[0]))

missing_in_code = sorted(doc_ops - live_ops)
missing_in_doc = sorted(live_ops - doc_ops)
check(f"接口完全对应（文档 {len(doc_ops)} / 实际 {len(live_ops)}）",
      not missing_in_code and not missing_in_doc,
      f"文档有但代码没有={missing_in_code} 代码有但文档没写={missing_in_doc}")
methods = {}
for m, _ in live_ops:
    methods[m] = methods.get(m, 0) + 1
print(f"       实际 {len(live_ops)} 个操作 / {len({p for _, p in live_ops})} 个业务路径；方法分布 {methods}")

print("== B. 错误码：文档 ↔ 源码 ==")
sec2 = doc.split("## 2. 错误码总表")[1].split("## 3.")[0]
doc_codes = set(re.findall(r"^\| `([A-Z][A-Z0-9_]+)` \|", sec2, re.M))
src_text = "\n".join(p.read_text(encoding="utf-8") for p in SRC_DIR.rglob("*.java"))
src_codes = set(re.findall(r'ApiException\.[a-zA-Z]+\(\s*"([A-Z][A-Z0-9_]+)"', src_text))
src_codes |= set(re.findall(r'new ApiException\([^,]+,\s*"([A-Z][A-Z0-9_]+)"', src_text))
src_codes |= set(re.findall(r'"code",\s*"([A-Z][A-Z0-9_]+)"', src_text))
src_codes |= {"VALIDATION_ERROR", "BAD_REQUEST", "NOT_FOUND", "INTERNAL_ERROR", "UNAUTHORIZED"}
check("文档里的错误码全部在源码中出现", not (doc_codes - src_codes),
      f"缺: {sorted(doc_codes - src_codes)}")
check("源码里的错误码全部写进文档", not (src_codes - doc_codes),
      f"未记录: {sorted(src_codes - doc_codes)}")
print(f"       文档 {len(doc_codes)} 个 code，源码 {len(src_codes)} 个")

print("== C. 枚举：文档 ↔ /meta/enums ==")
s, enums, _ = http("GET", "/api/v1/meta/enums")
check("枚举接口 200", s == 200)
doc_enum_rows = {}
for group in enums:
    m = re.search(rf"^\| {group} \| (.+?) \|$", doc, re.M)
    if m:
        doc_enum_rows[group] = m.group(1)
live_enum_names = set(enums.keys())
doc_enum_names = set(doc_enum_rows.keys())
check("枚举组名一致", live_enum_names == doc_enum_names,
      f"仅文档: {doc_enum_names - live_enum_names} 仅代码: {live_enum_names - doc_enum_names}")
for group, items in enums.items():
    live_vals = [v["value"] for v in items["values"]]
    row = doc_enum_rows.get(group, "")
    doc_vals = re.findall(r"`(\w+)`", row)
    check(f"枚举 {group} 取值一致", live_vals == doc_vals, f"代码={live_vals} 文档={doc_vals}")
    check(f"枚举 {group} 有中文标签", all(v.get("label") for v in items["values"]))

print("== D/E. DTO 字段与 PRD 行为（需要干净库 + SEED）==")
s, guest_list, _ = http("GET", "/api/v1/skills?pageSize=50")
check("游客列表 200", s == 200)
check("列表项没有 contentMd", "contentMd" not in guest_list["items"][0])
check("列表 author 不含 email", "email" not in guest_list["items"][0]["author"])
page_keys = set(guest_list.keys())
check("分页外壳字段", page_keys == {"items", "total", "page", "pageSize", "hasMore"}, str(page_keys))

s, admin_login, _ = login_password("admin@skillhub.local", "Admin12345")
check("管理员密码登录 200", s == 200, str(admin_login)[:200])
token_admin = admin_login["token"]

email_author = f"audit_a{stamp}@example.com"
s, reg, _ = register(email_author, f"审计A{stamp}")
check("注册 201", s == 201, str(reg)[:300])
token_author = reg["token"]
dto = {"Auth": reg, "Me": reg["user"]}

email_rep = f"audit_r{stamp}@example.com"
s, reg2, _ = register(email_rep, f"审计R{stamp}")
check("第二个用户注册 201", s == 201)
token_rep = reg2["token"]

# —— 新作者发布 → pending ——
md_r = make_md(f"审计技能R{stamp}", "1.0.0", f"AUDITBODY{stamp}")
s, created, _ = http("POST", "/api/v1/skills", {"contentMd": md_r}, token_author)
check("新作者发布 201", s == 201, str(created)[:300])
sid_r = created["id"]
check("新作者发布进 pending", created["status"] == "pending", created.get("status"))

s, detail, _ = http("GET", f"/api/v1/skills/{sid_r}", token=token_author)
check("作者看自己 pending 详情 200", s == 200)
dto["SkillDetail"] = detail
check("详情含 contentMd", bool(detail.get("contentMd")))
check("详情含 rejectReason 字段", "rejectReason" in detail)

s, guest_detail, hdr = http("GET", f"/api/v1/skills/{sid_r}")
check("游客看详情 401", s == 401 and code_of(guest_detail) == "UNAUTHORIZED", f"{s} {code_of(guest_detail)}")

# —— 审核：驳回 → 编辑重提 → 通过 ——
s, b, _ = http("POST", f"/api/v1/admin/skills/{sid_r}/review", {"action": "reject", "reason": "缺少使用说明"}, token_admin)
check("驳回 200", s == 200, str(b)[:200])
s, b, _ = http("GET", f"/api/v1/skills/{sid_r}", token=token_author)
check("驳回后状态 rejected", b.get("status") == "rejected", b.get("status"))
check("驳回原因可见", b.get("rejectReason") == "缺少使用说明", str(b.get("rejectReason")))

s, b, _ = http("PUT", f"/api/v1/skills/{sid_r}", {"contentMd": md_r + "\n补充使用说明。\n"}, token_author)
check("作者编辑重提 200", s == 200, str(b)[:200])
check("编辑后回到 pending", b.get("status") == "pending", b.get("status"))
s, b, _ = http("GET", f"/api/v1/skills/{sid_r}", token=token_author)
check("重提后 rejectReason 清空", b.get("rejectReason") is None, str(b.get("rejectReason")))

s, b, _ = http("POST", f"/api/v1/admin/skills/{sid_r}/review", {"action": "approve"}, token_admin)
check("审核通过 200", s == 200)
s, b, _ = http("GET", f"/api/v1/skills/{sid_r}", token=token_author)
check("审核后 published", b.get("status") == "published", b.get("status"))

# —— 信任作者阈值：已上架 3 条后直接 published ——
for i in range(2):
    md = make_md(f"审计技能{i}{stamp}", f"1.0.{i}", f"TRUST{stamp}{i}")
    s, b, _ = http("POST", "/api/v1/skills", {"contentMd": md}, token_author)
    check(f"第 {i + 2} 条发布 201", s == 201)
    s, b, _ = http("POST", f"/api/v1/admin/skills/{b['id']}/review", {"action": "approve"}, token_admin)
s, b, _ = http("POST", "/api/v1/skills", {"contentMd": make_md(f"审计技能T{stamp}", "1.0.0", f"TRUSTED{stamp}")}, token_author)
check("信任作者第 4 条直接 published", s == 201 and b.get("status") == "published", f"{s} {b.get('status')}")

# —— 管理员发布直接上架 ——
s, b, _ = http("POST", "/api/v1/skills", {"contentMd": make_md(f"管理员技能{stamp}", "1.0.0", f"ADMINMD{stamp}")}, token_admin)
check("管理员发布直接 published", s == 201 and b.get("status") == "published", f"{s} {b.get('status')}")

# —— 举报 ——
s, b, _ = http("POST", f"/api/v1/skills/{sid_r}/report", {"reason": "other", "detail": "审计举报说明"}, token_rep)
check("举报 201", s == 201, str(b)[:300])
s, b, _ = http("POST", f"/api/v1/skills/{sid_r}/report", {"reason": "other", "detail": "重复"}, token_rep)
check("重复举报 409 ALREADY_REPORTED", s == 409 and code_of(b) == "ALREADY_REPORTED", f"{s} {code_of(b)}")
s, b, _ = http("POST", f"/api/v1/skills/{sid_r}/report", {"reason": "illegal"}, token_author)
check("举报自己 400 CANNOT_REPORT_SELF", s == 400 and code_of(b) == "CANNOT_REPORT_SELF", f"{s} {code_of(b)}")

s, groups, _ = http("GET", "/api/v1/admin/reports?page=1&pageSize=20", token=token_admin)
check("举报聚合列表 200", s == 200)
dto["ReportGroup"] = [g for g in groups["items"] if g["skillId"] == sid_r][0]
check("聚合里含待处理数", dto["ReportGroup"]["pendingCount"] >= 1)

s, rdetail, _ = http("GET", f"/api/v1/admin/reports/{sid_r}", token=token_admin)
check("举报明细 200", s == 200)
dto["ReportItem"] = rdetail["reports"][0]
dto["SkillAdminDetail"] = rdetail["skill"]
check("举报明细里 reporter 不含 email", "email" not in dto["ReportItem"]["reporter"])

s, b, _ = http("GET", "/api/v1/admin/users?page=1&pageSize=20", token=token_admin)
check("用户列表 200", s == 200)
dto["AdminUser"] = b["items"][0]
s, b, _ = http("GET", "/api/v1/admin/audit-logs?page=1&pageSize=20", token=token_admin)
check("审计日志 200", s == 200)
dto["AuditItem"] = b["items"][0]

# —— 下架 / 恢复 ——
s, b, _ = http("POST", f"/api/v1/admin/skills/{sid_r}/takedown", {"reason": "审计下架"}, token_admin)
check("下架 200", s == 200)
s, b, _ = http("GET", f"/api/v1/skills/{sid_r}/raw", token=token_author)
check("下架后作者下载 409 SKILL_TAKEN_DOWN", s == 409 and code_of(b) == "SKILL_TAKEN_DOWN", f"{s} {code_of(b)}")
s, b, _ = http("GET", "/api/v1/skills?pageSize=50")
check("下架后不在公开列表", all(x["id"] != sid_r for x in b["items"]))
s, b, _ = http("POST", f"/api/v1/admin/skills/{sid_r}/restore", {}, token_admin)
check("恢复上架 200", s == 200)
s, b, _ = http("GET", f"/api/v1/skills?pageSize=50")
check("恢复后回到列表", any(x["id"] == sid_r for x in b["items"]))

# —— 下载头 / 中文文件名 ——
s, raw, hdr = http("GET", f"/api/v1/skills/{sid_r}/raw", token=token_author)
cd = hdr.get("Content-Disposition", "")
check("下载 200", s == 200)
check("下载 Content-Type 是 markdown", "text/markdown" in hdr.get("Content-Type", ""), hdr.get("Content-Type"))
check("下载文件名带版本号", ".md" in cd and "-v1.0.0" in cd, cd)
check("下载文件名有 UTF-8 编码形式", "filename*=UTF-8''" in cd, cd)
check("下载内容是带 frontmatter 的原始 md", isinstance(raw, str) and raw.startswith("---\n"), str(raw)[:40])

# —— 使用计数只加一次 ——
s, b, _ = http("GET", f"/api/v1/skills/{sid_r}", token=token_author)
before = b["useCount"]
http("POST", f"/api/v1/skills/{sid_r}/use", {}, token_rep)
http("POST", f"/api/v1/skills/{sid_r}/use", {}, token_rep)
s, b, _ = http("GET", f"/api/v1/skills/{sid_r}", token=token_author)
check("同一用户重复使用只计一次", b["useCount"] == before + 1, f"{before} -> {b['useCount']}")

# —— 收藏 ——
s, b, _ = http("POST", f"/api/v1/skills/{sid_r}/favorite", {}, token_rep)
check("收藏 200", s == 200, str(b)[:200])
s, b, _ = http("GET", "/api/v1/skills?pageSize=50", token=token_rep)
check("列表里 favorited=true", [x for x in b["items"] if x["id"] == sid_r][0]["favorited"] is True)
s, b, _ = http("GET", "/api/v1/users/me/favorites?page=1&pageSize=20", token=token_rep)
check("收藏列表包含该技能", any(x["id"] == sid_r for x in b["items"]))

# —— 搜索：游客不搜正文，登录后搜正文 ——
s, b, _ = http("GET", f"/api/v1/skills?q=AUDITBODY{stamp}&pageSize=50")
check("游客搜正文关键词 0 条", b["total"] == 0, str(b["total"]))
s, b, _ = http("GET", f"/api/v1/skills?q=AUDITBODY{stamp}&pageSize=50", token=token_author)
check("登录后能搜到正文关键词", b["total"] >= 1, str(b["total"]))

# —— 权限与校验 ——
s, b, _ = http("GET", "/api/v1/admin/skills/pending", token=token_author)
check("普通用户访问管理端 403 ADMIN_ONLY", s == 403 and code_of(b) == "ADMIN_ONLY", f"{s} {code_of(b)}")
s, b, _ = http("PATCH", "/api/v1/users/me", {"nickname": "x"}, token_author)
check("昵称过短 422", s == 422 and code_of(b) == "VALIDATION_ERROR", f"{s} {code_of(b)}")
s, b, _ = http("PATCH", "/api/v1/users/me", {"nickname": "x" * 21}, token_author)
check("昵称过长 422", s == 422, f"{s} {code_of(b)}")
s, b, _ = http("GET", "/api/v1/skills/99999999", token=token_author)
check("不存在技能 404 SKILL_NOT_FOUND", s == 404 and code_of(b) == "SKILL_NOT_FOUND", f"{s} {code_of(b)}")
s, b, _ = http("POST", "/api/v1/skills", {"contentMd": "没有 frontmatter"}, token_author)
check("格式错误 400 SKILL_FORMAT_ERROR", s == 400 and code_of(b) == "SKILL_FORMAT_ERROR", f"{s} {code_of(b)}")
s, b, _ = http("POST", f"/api/v1/skills/{sid_r}/favorite", {}, None)
check("未登录收藏 401", s == 401, str(s))
s, b, _ = http("GET", "/api/v1/nope")
check("未知路径 404", s == 404, str(s))

# —— 密码锁定 ——
s, b, _ = http("POST", "/api/v1/auth/password", {"newPassword": "Audit12345"}, token_rep)
check("设置密码 200", s == 200, str(b)[:200])
attempts = []
for i in range(4):
    s_i, b_i, _ = login_password(email_rep, "WrongPass123")
    attempts.append(f"{s_i}/{code_of(b_i)}/{(b_i.get('error') or {}).get('details')}")
s, b, _ = login_password(email_rep, "WrongPass123")
check("第 5 次密码错误 423 ACCOUNT_LOCKED", s == 423 and code_of(b) == "ACCOUNT_LOCKED",
      f"{s} {code_of(b)} 前四次={attempts}")
check("锁定返回 retryAfter", isinstance((b.get("error", {}).get("details") or {}).get("retryAfter"), int), str(b)[:200])
s, b, _ = login_password(email_rep, "Audit12345")
check("锁定期间正确密码也 423", s == 423, f"{s} {code_of(b)}")

# —— 验证码限流 ——
email_daily = f"audit_d{stamp}@example.com"
ok_sends = 0
for i in range(3):
    s, b, _ = http("POST", "/api/v1/auth/code", {"email": email_daily, "scene": "register"})
    if s == 200:
        ok_sends += 1
    time.sleep(1.2)
s, b, _ = http("POST", "/api/v1/auth/code", {"email": email_daily, "scene": "register"})
if ok_sends == 3 and s == 429 and code_of(b) == "CODE_DAILY_LIMIT":
    check("验证码每日上限 429 CODE_DAILY_LIMIT", True)
elif s == 429 and code_of(b) == "CODE_TOO_FREQUENT":
    skip("验证码每日上限", "服务端 CODE_INTERVAL_SECONDS/CODE_DAILY_LIMIT 未调小")
else:
    check("验证码每日上限 429 CODE_DAILY_LIMIT", False, f"sends={ok_sends} {s} {code_of(b)}")

print("== F. DTO 字段：文档 ↔ 真实响应 ==")


def doc_fields(name):
    block = doc.split(f"### {name}\n")[1].split("\n### ")[0]
    rows = re.findall(r"^\| (`.+?) \|", block, re.M)
    fields = set()
    for row in rows:
        fields |= set(re.findall(r"`(\w+)`", row))
    return fields


inherits = {"SkillDetail": "SkillSummary", "SkillAdminDetail": "SkillDetail"}
for name, obj in dto.items():
    expect = doc_fields(name)
    base = inherits.get(name)
    while base:
        expect |= doc_fields(base)
        base = inherits.get(base)
    live = set(obj.keys())
    check(f"DTO {name} 字段一致", expect == live,
          f"文档多={sorted(expect - live)} 响应多={sorted(live - expect)}")

print()
print("=" * 60)
if SKIPPED:
    print("跳过：")
    for s_ in SKIPPED:
        print("  - " + s_)
if FAILED:
    print(f"通过 {PASSED} 项，失败 {len(FAILED)} 项：")
    for f in FAILED:
        print("  ✗ " + f)
    sys.exit(1)
print(f"通过 {PASSED} 项，失败 0 项")
