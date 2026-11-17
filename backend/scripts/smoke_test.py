#!/usr/bin/env python3
"""SkillHub 后端端到端冒烟测试（仅标准库）。

用法：
  1) 先重置数据库（本地测试会清库）：mysql -u root -p < sql/reset.sql
  2) 启动服务：java -jar target/skillhub-backend.jar --server.port=8011
     且设置 SEED_ENABLED=true（会自动建管理员 admin@skillhub.local / Admin12345 和普通用户 demo@skillhub.local / Demo12345）
  3) python scripts/smoke_test.py [BASE_URL]

默认 BASE_URL = http://127.0.0.1:8011
"""

import json
import sys
import time
import urllib.error
import urllib.request

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8011"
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
            raw = resp.read().decode("utf-8")
            headers = dict(resp.headers)
            status = resp.status
    except urllib.error.HTTPError as err:
        raw = err.read().decode("utf-8")
        headers = dict(err.headers)
        status = err.code
    try:
        parsed = json.loads(raw) if raw else None
    except json.JSONDecodeError:
        parsed = raw
    return status, headers, parsed


def check(name, condition, extra=""):
    global PASSED
    if condition:
        PASSED += 1
        print("  ok   " + name)
    else:
        FAILED.append(name)
        print("  FAIL " + name + ("  -> " + str(extra) if extra else ""))


def err_code(body):
    if isinstance(body, dict) and isinstance(body.get("error"), dict):
        return body["error"].get("code")
    return None


def request_code(email, scene):
    status, _, body = call("POST", "/api/v1/auth/code", body={"email": email, "scene": scene})
    return status, body


def send_code(email, scene):
    """验证码有 60 秒发送间隔，测试里遇到 429 就等过去再发。"""
    status, body = request_code(email, scene)
    if status == 429 and err_code(body) == "CODE_TOO_FREQUENT":
        time.sleep(body["error"]["details"]["retryAfter"] + 1)
        status, body = request_code(email, scene)
    return status, body


def register(email, nickname):
    status, body = request_code(email, "register")
    assert status == 200, (status, body)
    code = body["debugCode"]
    return call("POST", "/api/v1/auth/register",
                body={"email": email, "code": code, "nickname": nickname})


def login_password(email, password):
    return call("POST", "/api/v1/auth/login/password", body={"email": email, "password": password})


SKILL = """---
name: 冒烟测试技能
description: 用于端到端验证的技能
tags: [测试, 冒烟]
version: 1.0.0
---

# 步骤
1. 运行脚本
2. 看结果
"""


def main():
    print("== 基础 ==")
    status, _, body = call("GET", "/health")
    check("GET /health 200", status == 200 and body.get("status") == "ok", body)

    status, _, body = call("GET", "/api/v1/meta/enums")
    check("GET /meta/enums 200", status == 200, body)
    check("枚举含 5 个技能状态", len(body["skill_status"]["values"]) == 5, body.get("skill_status"))
    check("枚举含中文标签", body["report_reason"]["values"][0]["label"] == "违法违规")

    status, _, body = call("GET", "/api/v1/skills")
    check("游客可看列表 200", status == 200, body)
    check("游客列表只有 published", all(i["status"] == "published" for i in body["items"]), body)
    check("游客列表无 contentMd 字段", all("contentMd" not in i for i in body["items"]))
    check("演示数据已注入", body["total"] >= 2, body.get("total"))
    first_id = body["items"][0]["id"]

    status, _, body = call("GET", "/api/v1/skills/%d" % first_id)
    check("游客看详情 401", status == 401 and err_code(body) == "UNAUTHORIZED", body)

    status, _, body = call("GET", "/api/v1/skills/" + str(first_id) + "/raw")
    check("游客下载 401", status == 401, body)

    status, _, body = call("GET", "/api/v1/skills?q=%E8%BD%AC%E5%86%99")  # 转写（只在正文出现）
    check("游客搜正文关键词 0 结果", status == 200 and body["total"] == 0, body.get("total"))

    status, _, body = call("GET", "/api/v1/skills?q=%E4%BC%9A%E8%AE%AE")  # 会议（出现在 name）
    check("游客搜标题 命中", status == 200 and body["total"] >= 1, body.get("total"))

    print("== 注册 / 登录 ==")
    status, body = request_code("author@test.local", "register")
    check("发送注册验证码 200", status == 200 and body["sent"] is True, body)
    author_code = body.get("debugCode")
    check("dev 模式返回 debugCode", isinstance(body.get("debugCode"), str) and len(body["debugCode"]) == 6, body)
    check("返回重发间隔", body.get("retryAfter") == 60, body)

    status, body = request_code("author@test.local", "register")
    check("60 秒内重发 429", status == 429 and err_code(body) == "CODE_TOO_FREQUENT", body)
    check("限流带 retryAfter", isinstance(body["error"].get("details"), dict), body)

    status, body = request_code("bad-email", "register")
    check("邮箱格式错误 422", status == 422 and err_code(body) == "VALIDATION_ERROR", body)
    check("422 带 details", isinstance(body["error"].get("details"), list), body)

    status, _, body = call("POST", "/api/v1/auth/register",
                           body={"email": "author@test.local", "code": "000000", "nickname": "测试作者"})
    check("错误验证码 400", status == 400 and err_code(body) == "CODE_INVALID", body)

    status, _, body = call("POST", "/api/v1/auth/register",
                           body={"email": "author@test.local", "code": author_code, "nickname": "测试作者"})
    check("注册 201", status == 201, body)
    check("注册返回 token", isinstance(body.get("token"), str) and len(body["token"]) > 20, body)
    check("注册响应是本人资料（含 email）",
          body["user"].get("email") == "author@test.local" and body["user"]["role"] == "user", body["user"])
    author_token = body["token"]
    author_id = body["user"]["id"]

    status, _, body = register("reporter@test.local", "举报人")
    check("第二个用户注册 201", status == 201, body)
    reporter_token = body["token"]
    reporter_id = body["user"]["id"]

    status, body = request_code("author@test.local", "register")
    check("邮箱已注册 409", status == 409 and err_code(body) == "EMAIL_TAKEN", body)

    status, _, body = call("POST", "/api/v1/auth/register",
                           body={"email": "nick@test.local", "code": "123456", "nickname": "测试作者"})
    check("昵称重复被拦（先验码）", status in (400, 409), body)

    status, _, body = call("POST", "/api/v1/auth/login/code", body={"email": "nobody@test.local", "code": "123456"})
    check("未注册邮箱验证码登录 400/404", status in (400, 404), body)

    status, _, body = call("POST", "/api/v1/auth/code", body={"email": "nobody@test.local", "scene": "login"})
    check("未注册邮箱请求登录码 404", status == 404 and err_code(body) == "ACCOUNT_NOT_FOUND", body)

    print("== 我的 / 昵称 ==")
    status, _, body = call("GET", "/api/v1/users/me", author_token)
    check("GET /users/me 200", status == 200, body)
    check("me 返回 email", body.get("email") == "author@test.local", body)
    check("me hasPassword=false", body.get("hasPassword") is False, body)

    status, _, body = call("PATCH", "/api/v1/users/me", author_token, {"nickname": "新昵称"})
    check("改昵称 200", status == 200 and body["nickname"] == "新昵称", body)

    status, _, body = call("PATCH", "/api/v1/users/me", author_token, {"nickname": "再改一次"})
    check("30 天冷却 409", status == 409 and err_code(body) == "NICKNAME_COOLDOWN", body)

    status, _, body = call("PATCH", "/api/v1/users/me", author_token, {"nickname": "x"})
    check("昵称太短 422", status == 422, body)

    status, _, body = call("GET", "/api/v1/users/me/skills", author_token)
    check("我的技能初始为空", status == 200 and body["total"] == 0, body)

    print("== 发布 / 审核 ==")
    status, _, body = call("POST", "/api/v1/skills", author_token, {"contentMd": SKILL})
    check("新作者发布 201", status == 201, body)
    check("新作者进待审核", body.get("status") == "pending", body)
    skill_id = body["id"]

    status, _, body = call("POST", "/api/v1/skills", author_token, {"contentMd": "没有 frontmatter"})
    check("格式错误 400", status == 400 and err_code(body) == "SKILL_FORMAT_ERROR", body)
    check("格式错误带 field", isinstance(body["error"].get("details"), dict), body)

    status, _, body = call("GET", "/api/v1/skills/%d" % skill_id, reporter_token)
    check("别人看 pending 404", status == 404 and err_code(body) == "SKILL_NOT_FOUND", body)

    status, _, body = call("GET", "/api/v1/skills/%d" % skill_id, author_token)
    check("作者看自己的 pending 200", status == 200 and "contentMd" in body, body)

    status, _, raw = call("GET", "/api/v1/skills/%d/raw" % skill_id, author_token)
    check("作者可下载自己的 pending（PRD 按钮矩阵）",
          status == 200 and isinstance(raw, str) and raw.startswith("---"), raw[:40])

    status, _, body = call("PUT", "/api/v1/skills/%d" % skill_id, reporter_token, {"contentMd": SKILL})
    check("非作者编辑 403", status == 403 and err_code(body) == "NOT_AUTHOR", body)

    demo = login_password("demo@skillhub.local", "Demo12345")
    check("演示普通用户密码登录 200", demo[0] == 200, demo[2])
    demo_token = demo[2]["token"]

    admin = login_password("admin@skillhub.local", "Admin12345")
    check("管理员密码登录 200", admin[0] == 200 and admin[2]["user"]["role"] == "admin", admin[2])
    admin_token = admin[2]["token"]
    admin_id = admin[2]["user"]["id"]

    status, _, body = call("PUT", "/api/v1/skills/%d" % skill_id, admin_token, {"contentMd": SKILL})
    check("管理员编辑他人技能 403", status == 403 and err_code(body) == "NOT_AUTHOR", body)

    status, _, body = call("DELETE", "/api/v1/skills/%d" % skill_id, admin_token)
    check("管理员删除他人技能 403", status == 403 and err_code(body) == "NOT_AUTHOR", body)

    status, _, body = call("GET", "/api/v1/admin/skills/pending", reporter_token)
    check("非管理员访问管理端 403", status == 403 and err_code(body) == "ADMIN_ONLY", body)

    status, _, body = call("GET", "/api/v1/admin/skills/pending", admin_token)
    check("待审列表含新技能", status == 200 and any(i["id"] == skill_id for i in body["items"]), body)

    status, _, body = call("POST", "/api/v1/admin/skills/%d/review" % skill_id, admin_token, {"action": "reject"})
    check("驳回缺原因 400", status == 400 and err_code(body) == "REASON_REQUIRED", body)

    status, _, body = call("POST", "/api/v1/admin/skills/%d/review" % skill_id, admin_token,
                           {"action": "reject", "reason": "内容太简单"})
    check("驳回 200", status == 200 and body["status"] == "rejected", body)
    check("驳回原因回显", body.get("rejectReason") == "内容太简单", body)

    status, _, body = call("GET", "/api/v1/skills/%d" % skill_id, author_token)
    check("作者可见驳回原因", body.get("rejectReason") == "内容太简单", body)

    status, _, body = call("GET", "/api/v1/skills/%d/raw" % skill_id, author_token)
    check("驳回后作者也不可下载", status == 409 and err_code(body) == "SKILL_UNAVAILABLE", body)

    status, _, body = call("PUT", "/api/v1/skills/%d" % skill_id, author_token, {"contentMd": SKILL})
    check("编辑后回到待审核", status == 200 and body["status"] == "pending" and body.get("rejectReason") is None, body)

    status, _, body = call("POST", "/api/v1/admin/skills/%d/review" % skill_id, admin_token, {"action": "approve"})
    check("审核通过 200", status == 200 and body["status"] == "published", body)

    status, _, body = call("POST", "/api/v1/admin/skills/%d/review" % skill_id, admin_token, {"action": "approve"})
    check("重复审核 409", status == 409 and err_code(body) == "NOT_PENDING", body)

    print("== 详情 / 下载 / 使用 / 收藏 ==")
    status, headers, body = call("GET", "/api/v1/skills/%d" % skill_id, author_token)
    check("上架后详情有正文", status == 200 and body["contentMd"].startswith("---"), body)

    status, headers, raw = call("GET", "/api/v1/skills/%d/raw" % skill_id, reporter_token)
    check("登录用户下载 200", status == 200, raw)
    disposition = headers.get("Content-Disposition", "")
    check("下载文件名 slug-v版本.md", "filename*=UTF-8''" in disposition and "-v1.0.0.md" in disposition, disposition)
    check("下载内容是完整 md", isinstance(raw, str) and raw.startswith("---") and "冒烟测试技能" in raw, raw[:40])

    status, _, body = call("POST", "/api/v1/skills/%d/use" % skill_id, reporter_token)
    check("记录使用 200", status == 200, body)
    check("useCount 变 1", body["useCount"] == 1, body)
    status, _, body = call("POST", "/api/v1/skills/%d/use" % skill_id, reporter_token)
    check("重复使用不累加", body["useCount"] == 1, body)

    status, _, body = call("POST", "/api/v1/skills/%d/favorite" % skill_id, reporter_token)
    check("收藏 200", status == 200, body)
    status, _, body = call("GET", "/api/v1/users/me/favorites", reporter_token)
    check("收藏列表含该技能", body["total"] == 1 and body["items"][0]["favorited"] is True, body)
    status, _, body = call("DELETE", "/api/v1/skills/%d/favorite" % skill_id, reporter_token)
    check("取消收藏 200", status == 200, body)

    status, _, body = call("GET", "/api/v1/skills?q=%E7%9C%8B%E7%BB%93%E6%9E%9C", author_token)  # 看结果
    check("登录后能搜正文", status == 200 and body["total"] >= 1, body)
    status, _, body = call("GET", "/api/v1/skills?sort=hot")
    check("热门排序可用", status == 200 and body["items"][0]["useCount"] >= 1, body)
    status, _, body = call("GET", "/api/v1/skills/tags")
    check("标签聚合 200", status == 200 and any(t["tag"] == "测试" for t in body), body)

    print("== 举报 ==")
    status, _, body = call("POST", "/api/v1/skills/%d/report" % skill_id, author_token, {"reason": "porn"})
    check("举报自己 400", status == 400 and err_code(body) == "CANNOT_REPORT_SELF", body)

    status, _, body = call("POST", "/api/v1/skills/%d/report" % skill_id, reporter_token, {"reason": "other"})
    check("other 缺说明 400", status == 400 and err_code(body) == "REPORT_DETAIL_REQUIRED", body)

    status, _, body = call("POST", "/api/v1/skills/%d/report" % skill_id, reporter_token, {"reason": "porn"})
    check("举报 201", status == 201 and body["reason"] == "porn", body)

    status, _, body = call("POST", "/api/v1/skills/%d/report" % skill_id, reporter_token, {"reason": "fraud"})
    check("重复举报 409", status == 409 and err_code(body) == "ALREADY_REPORTED", body)

    status, _, body = call("GET", "/api/v1/admin/reports", admin_token)
    check("举报聚合含该技能", status == 200 and body["items"][0]["skillId"] == skill_id, body)
    check("聚合计数为 1", body["items"][0]["pendingCount"] == 1, body)

    status, _, body = call("GET", "/api/v1/admin/reports/%d" % skill_id, admin_token)
    check("举报详情返回 skill + reports", status == 200 and len(body["reports"]) == 1, body)

    status, _, body = call("POST", "/api/v1/admin/skills/%d/takedown" % skill_id, admin_token, {})
    check("下架缺原因 400", status == 400 and err_code(body) == "REASON_REQUIRED", body)

    status, _, body = call("POST", "/api/v1/admin/skills/%d/takedown" % skill_id, admin_token, {"reason": "违规"})
    check("下架 200", status == 200 and body["status"] == "taken_down", body)

    status, _, body = call("GET", "/api/v1/skills?q=%E5%86%92%E7%83%9F")  # 冒烟
    check("下架后列表不可见", body["total"] == 0, body)

    status, _, body = call("GET", "/api/v1/skills/%d" % skill_id, reporter_token)
    check("下架后他人看详情 404", status == 404, body)

    status, _, body = call("GET", "/api/v1/skills/%d/raw" % skill_id, author_token)
    check("下架后作者下载 409", status == 409 and err_code(body) == "SKILL_TAKEN_DOWN", body)

    status, _, body = call("GET", "/api/v1/admin/reports", admin_token)
    check("下架后举报自动结清", body["total"] == 0, body)

    status, _, body = call("POST", "/api/v1/admin/skills/%d/restore" % skill_id, admin_token)
    check("恢复上架 200", status == 200 and body["status"] == "published", body)
    check("恢复后清空举报数", body.get("reportCount") is None, body)

    status, _, body = call("POST", "/api/v1/admin/skills/%d/restore" % skill_id, admin_token)
    check("重复恢复 409", status == 409 and err_code(body) == "NOT_TAKEN_DOWN", body)

    print("== 账号封禁 / 审计 ==")
    status, _, body = call("POST", "/api/v1/admin/users/%d/status" % admin_id, admin_token,
                           {"action": "ban", "reason": "测试封禁自己"})
    check("封禁自己 400", status == 400 and err_code(body) == "CANNOT_BAN_SELF", body)

    status, _, body = call("POST", "/api/v1/admin/users/%d/status" % author_id, admin_token,
                           {"action": "ban", "reason": "测试封禁"})
    check("封禁用户 200", status == 200 and body["status"] == "banned", body)

    status, _, body = call("GET", "/api/v1/users/me", author_token)
    check("封禁后旧 token 失效", status == 401, body)

    status, _, body = call("POST", "/api/v1/admin/users/%d/status" % author_id, admin_token, {"action": "unban"})
    check("解封 200", status == 200 and body["status"] == "active", body)

    status, _, body = call("GET", "/api/v1/admin/audit-logs", admin_token)
    actions = [i["action"] for i in body["items"]]
    check("审计日志有 skill.approve", "skill.approve" in actions, actions)
    check("审计日志有 skill.takedown", "skill.takedown" in actions, actions)
    check("审计日志有 user.ban", "user.ban" in actions, actions)
    check("审计日志带管理员昵称", body["items"][0]["adminNickname"] == "管理员", body["items"][0])

    print("== 密码 ==")
    status, _, body = call("POST", "/api/v1/auth/password", reporter_token, {"newPassword": "Reporter123"})
    check("首次设置密码 200", status == 200 and body["hasPassword"] is True, body)

    status, _, body = login_password("reporter@test.local", "Reporter123")
    check("新密码登录 200", status == 200, body)

    status, _, body = login_password("reporter@test.local", "WrongPass123")
    check("密码错误 401", status == 401 and err_code(body) == "INVALID_CREDENTIALS", body)
    check("失败剩余次数提示", isinstance(body["error"].get("details"), dict), body)

    status, body = send_code("demo@skillhub.local", "reset")
    check("请求重置验证码 200", status == 200, body)
    reset_code = body.get("debugCode")
    status, _, body = call("POST", "/api/v1/auth/password/reset",
                           body={"email": "demo@skillhub.local", "code": reset_code,
                                 "newPassword": "Demo99999"})
    check("验证码重置密码 200", status == 200, body)

    status, _, body = login_password("demo@skillhub.local", "Demo99999")
    check("新密码登录 200（重置后）", status == 200, body)

    status, _, body = login_password("demo@skillhub.local", "Demo12345")
    check("旧密码失效 401", status == 401 and err_code(body) == "INVALID_CREDENTIALS", body)

    print("== 删除 / 登出 ==")
    status, _, body = call("POST", "/api/v1/auth/login/password",
                           body={"email": "author@test.local", "password": "Author123"})
    check("未设密码用密码登录 400", status == 400 and err_code(body) == "PASSWORD_NOT_SET", body)

    status, body = send_code("author@test.local", "login")
    check("请求登录验证码 200", status == 200 and body.get("sent") is True, body)
    status, _, body = call("POST", "/api/v1/auth/login/code",
                           body={"email": "author@test.local", "code": body["debugCode"]})
    check("验证码登录 200", status == 200, body)
    author_token = body["token"]

    status, _, body = call("DELETE", "/api/v1/skills/%d" % skill_id, reporter_token)
    check("非作者删除 403", status == 403, body)

    status, _, body = call("DELETE", "/api/v1/skills/%d" % skill_id, author_token)
    check("作者删除 200", status == 200, body)

    status, _, body = call("GET", "/api/v1/skills/%d" % skill_id, author_token)
    check("删除后 404", status == 404 and err_code(body) == "SKILL_NOT_FOUND", body)

    status, _, body = call("POST", "/api/v1/auth/logout", author_token)
    check("登出 200", status == 200, body)
    status, _, body = call("GET", "/api/v1/users/me", author_token)
    check("登出后 token 失效", status == 401, body)

    status, _, body = call("GET", "/api/v1/skills/999999", admin_token)
    check("不存在的技能 404", status == 404 and err_code(body) == "SKILL_NOT_FOUND", body)

    status, _, body = call("GET", "/api/v1/nope")
    check("未知路径 404", status == 404, body)

    print()
    print("通过 %d 项，失败 %d 项" % (PASSED, len(FAILED)))
    if FAILED:
        for name in FAILED:
            print("  - " + name)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
