#!/usr/bin/env python3
"""D5 专项验证：编辑已上架技能的 version 递增校验（仅标准库）。

用法：python scripts/verify_d5.py [BASE_URL]

只针对缺陷 D5 的服务端行为，不替代 smoke_test.py。
断言点：
  1. 新作者发布 -> pending -> 管理员通过 -> published
  2. 对 published 技能用同版本 PUT   -> 409 VERSION_MUST_INCREASE（含 currentVersion）
  3. 对 published 技能用更小版本 PUT -> 409 VERSION_MUST_INCREASE
  4. 对 published 技能用更大版本 PUT -> 200，且版本落库
  5. rejected 技能同版本重提         -> 200（PRD 驳回重提不受版本限制，防止回归）
"""

import json
import sys
import urllib.error
import urllib.request

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8099").rstrip("/")
PASSED = 0
FAILED = []


def call(method, path, token=None, body=None):
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Accept", "application/json")
    if data is not None:
        req.add_header("Content-Type", "application/json; charset=utf-8")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as err:
        raw = err.read().decode("utf-8")
        try:
            return err.code, json.loads(raw)
        except json.JSONDecodeError:
            return err.code, raw


def check(name, cond, extra=""):
    global PASSED
    if cond:
        PASSED += 1
        print("  ok   " + name)
    else:
        FAILED.append(name)
        print("  FAIL " + name + ("  -> " + str(extra) if extra else ""))


def code_of(body):
    return body.get("error", {}).get("code") if isinstance(body, dict) else None


def md(name, version, tag):
    return ("---\nname: %s\ndescription: D5 版本递增校验用例\nversion: %s\n---\n\n# %s\n\n正文 %s\n"
            % (name, version, name, tag))


def register(email, nickname):
    s, b = call("POST", "/api/v1/auth/code", body={"email": email, "scene": "register"})
    assert s == 200, (s, b)
    return call("POST", "/api/v1/auth/register",
                body={"email": email, "code": b["debugCode"], "nickname": nickname})


def main():
    stamp = str(int(__import__("time").time()) % 100000)

    s, admin = call("POST", "/api/v1/auth/login/password",
                    body={"email": "admin@skillhub.local", "password": "Admin12345"})
    check("管理员登录 200", s == 200, str(admin)[:200])
    if s != 200:
        return finish()
    admin_token = admin["token"]

    s, reg = register("d5_%s@example.com" % stamp, "D5作者%s" % stamp)
    check("新作者注册 201", s == 201, str(reg)[:200])
    if s != 201:
        return finish()
    author_token = reg["token"]

    # ---- published 技能的版本递增 ----
    s, created = call("POST", "/api/v1/skills", author_token, {"contentMd": md("D5校验技能%s" % stamp, "1.0.0", "V1")})
    check("新作者发布 201", s == 201, str(created)[:200])
    sid = created["id"]
    check("新作者发布进 pending", created["status"] == "pending", created.get("status"))

    s, b = call("POST", "/api/v1/admin/skills/%d/review" % sid, admin_token, {"action": "approve"})
    check("审核通过 200", s == 200 and b.get("status") == "published", str(b)[:200])

    s, b = call("PUT", "/api/v1/skills/%d" % sid, author_token,
                {"contentMd": md("D5校验技能%s" % stamp, "1.0.0", "SAME")})
    check("已上架同版本保存 409 VERSION_MUST_INCREASE",
          s == 409 and code_of(b) == "VERSION_MUST_INCREASE", (s, str(b)[:200]))
    check("错误详情带 currentVersion",
          isinstance(b, dict) and b.get("error", {}).get("details", {}).get("currentVersion") == "1.0.0",
          str(b)[:200])

    s, b = call("PUT", "/api/v1/skills/%d" % sid, author_token,
                {"contentMd": md("D5校验技能%s" % stamp, "0.9.0", "OLDER")})
    check("已上架版本回退 409 VERSION_MUST_INCREASE",
          s == 409 and code_of(b) == "VERSION_MUST_INCREASE", (s, str(b)[:200]))

    s, b = call("PUT", "/api/v1/skills/%d" % sid, author_token,
                {"contentMd": md("D5校验技能%s" % stamp, "1.0.1", "NEWER")})
    check("已上架版本递增保存 200", s == 200, (s, str(b)[:200]))
    check("新版本已落库", isinstance(b, dict) and b.get("version") == "1.0.1", str(b)[:200])

    s, b = call("PUT", "/api/v1/skills/%d" % sid, author_token,
                {"contentMd": md("D5校验技能%s" % stamp, "1.2.0", "MINOR")})
    check("次版本递增也可保存 200", s == 200 and b.get("version") == "1.2.0", (s, str(b)[:200]))

    # ---- rejected 重提：同版本仍应放行（防回归） ----
    s, c2 = call("POST", "/api/v1/skills", author_token, {"contentMd": md("D5驳回技能%s" % stamp, "2.0.0", "R1")})
    sid2 = c2["id"]
    s, b = call("POST", "/api/v1/admin/skills/%d/review" % sid2, admin_token,
                {"action": "reject", "reason": "D5 用例驳回"})
    check("驳回 200", s == 200 and b.get("status") == "rejected", str(b)[:200])

    s, b = call("PUT", "/api/v1/skills/%d" % sid2, author_token,
                {"contentMd": md("D5驳回技能%s" % stamp, "2.0.0", "R2 已补充说明")})
    check("rejected 同版本重提 200（不受递增限制）",
          s == 200 and b.get("status") == "pending", (s, str(b)[:200]))

    # ---- 格式校验不受影响 ----
    s, b = call("PUT", "/api/v1/skills/%d" % sid, author_token, {"contentMd": "没有 frontmatter"})
    check("格式错误仍 400 SKILL_FORMAT_ERROR",
          s == 400 and code_of(b) == "SKILL_FORMAT_ERROR", (s, str(b)[:200]))

    return finish()


def finish():
    print("\n通过 %d 项，失败 %d 项" % (PASSED, len(FAILED)))
    for f in FAILED:
        print("  - " + f)
    return 0 if not FAILED else 1


if __name__ == "__main__":
    sys.exit(main())
