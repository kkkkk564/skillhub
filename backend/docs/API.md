# SkillHub 后端接口文档

面向 Android 客户端的完整接口说明。后端为 Java 17 + Spring Boot 3.2.5 + MySQL 8，所有接口前缀 `/api/v1`。

- 版本：v1（2026-11-15）
- 在线调试：`http://<host>:8000/swagger-ui/index.html`
- OpenAPI 描述：`http://<host>:8000/v3/api-docs`（离线副本：`backend/docs/openapi.json`）
- 端到端用例：`backend/scripts/smoke_test.py`（110 条断言，覆盖本文档全部流程）

---

## 0. 快速开始

### 0.1 启动后端

数据库用本机 MySQL 8。首次部署先建库建账号（一次即可，需要 root）：

```bash
# 在仓库外复制并填写 init.sql，仅执行私有副本。
mysql -u root -p < "/path/to/private/init.sql"
```

然后编译启动：

```bash
cd backend
mvn -B -DskipTests package
java -jar target/skillhub-backend.jar --server.port=8000
```

表结构由应用启动时的 `schema.sql` 自动创建（可重复执行），不需要手工建表。
默认连 `jdbc:mysql://127.0.0.1:3306/skillhub`，账号 `skillhub`，密码由 `DB_PASSWORD` 注入。

可选环境变量（括号内为默认值）：

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `PORT` | `8000` | 监听端口 |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3306/skillhub?…` | JDBC 连接串（含 `createDatabaseIfNotExist=true`） |
| `DB_USER` | `skillhub` | 数据库账号 |
| `DB_PASSWORD` | 无默认值 | 数据库密码 |
| `DEV_MODE` | `true` | 为 `true` 时验证码响应返回 `debugCode`，且视为已发送 |
| `SEED_ENABLED` | `false` | 为 `true` 且库为空时写入演示数据 |
| `SMTP_HOST` / `SMTP_PORT` / `SMTP_USER` / `SMTP_PASSWORD` / `SMTP_FROM` / `SMTP_SSL` | 空 / 465 / 空 / 空 / 空 / true | 不配则验证码只打日志 |
| `CORS_ORIGINS` | `*` | 逗号分隔 |
| `TOKEN_TTL_DAYS` | `30` | 登录有效期 |
| `TRUSTED_AUTHOR_THRESHOLD` | `3` | 信任作者阈值 |

演示数据（`SEED_ENABLED=true` 时）：

| 角色 | 邮箱 | 昵称 |
| --- | --- | --- |
| 管理员 | `admin@skillhub.local` | 管理员 |
| 普通用户 | `demo@skillhub.local` | 小林 |

演示技能：2 条已上架、2 条待审核（后两条用来试审核流程）。

### 0.2 Android 端建议的 BaseURL

```
模拟器访问宿主机：http://10.0.2.2:8000/
真机同一局域网：http://<电脑IP>:8000/
```

---

## 1. 通用约定

### 1.1 命名、时间、空值

- **字段一律 camelCase**（例如 `contentMd`、`avatarColor`、`useCount`）。
- **时间为 UTC ISO8601 带毫秒和 Z**：`2026-11-15T02:47:28.123Z`。Android 端用 `Instant.parse(...)` + 本地时区格式化。
- **可空字段会显式输出 `null`**（服务端未开启 non-null 序列化），例如 `reportCount`、`nicknameUpdatedAt`、`rejectReason`、`debugCode`。Kotlin data class 请声明为可空类型。
- 请求体编码：`application/json; charset=utf-8`。

### 1.2 鉴权

登录成功后拿到 `token`，之后所有需要登录的接口都要带：

```
Authorization: Bearer <token>
```

- token 是不透明随机串，服务端存 `sessions` 表，30 天有效（响应 `expiresAt`）。
- **没有 refresh token**。过期后按 401 处理：清本地 token → 弹出登录。
- 退出登录调用 `POST /auth/logout`，服务端立即失效该 token。

### 1.3 成功响应

直接返回数据体，不套 `{code,data}` 外壳。列表统一为分页结构：

```json
{
  "items": [],
  "total": 0,
  "page": 1,
  "pageSize": 20,
  "hasMore": false
}
```

### 1.4 错误响应

所有错误都是这个结构，客户端**只认 `error.code`**：

```json
{
  "error": {
    "code": "NICKNAME_COOLDOWN",
    "message": "昵称 30 天内只能修改一次",
    "details": { "canRenameAt": "2026-12-15T02:47:28.123Z" }
  }
}
```

- `message` 是可以直接展示给用户的中文。
- `details` 视情况出现：限流带 `retryAfter`，表单校验带 `[{location,message}]`，冷却带 `canRenameAt`，锁定带 `lockedUntil` / `retryAfter`，密码失败带 `remainingAttempts`，格式错误带 `{field}`。

### 1.5 HTTP 状态码约定

| 状态 | 含义 |
| --- | --- |
| 200 | 成功 |
| 201 | 创建成功（注册、发布、举报） |
| 400 | 业务参数不合法（验证码、密码、举报内容、审核原因、技能格式） |
| 401 | 未登录 / token 失效 / 密码错误 |
| 403 | 已登录但无权限（非管理员、非作者、账号封禁） |
| 404 | 资源不存在或对当前用户不可见 |
| 409 | 冲突（重名、重复举报、状态不允许当前操作） |
| 422 | 字段校验失败（格式、长度、枚举值） |
| 423 | 账号因密码错误次数过多被锁定 |
| 429 | 发送验证码过于频繁 / 当日超限 |
| 500 | 服务器内部错误 |

---

## 2. 错误码总表

| code | HTTP | 含义 | 客户端处理建议 |
| --- | --- | --- | --- |
| `VALIDATION_ERROR` | 422 | 字段校验失败 | 按 `details[].location` 标红表单项 |
| `BAD_REQUEST` | 400 | 请求体/参数格式错误 | 检查 JSON 与 query 类型 |
| `NOT_FOUND` | 404 | 接口路径不存在 | 开发期问题 |
| `UNAUTHORIZED` | 401 | 未登录或 token 失效 | 清 token → 登录页 |
| `ADMIN_ONLY` | 403 | 需要管理员权限 | 隐藏管理入口 |
| `NOT_AUTHOR` | 403 | 不是作者本人 | 隐藏编辑/删除按钮 |
| `ACCOUNT_BANNED` | 403 | 账号已被封禁 | 提示联系管理员 |
| `ACCOUNT_NOT_FOUND` | 404 | 邮箱未注册（登录/重置时） | 引导去注册 |
| `ACCOUNT_LOCKED` | 423 | 密码错误次数过多被锁 | 展示解锁时间（`details.lockedUntil`） |
| `INVALID_CREDENTIALS` | 400 / 401 | 密码错误 | 提示剩余次数 `details.remainingAttempts` |
| `PASSWORD_NOT_SET` | 400 | 该账号没设密码却用密码登录 | 引导用验证码登录 |
| `OLD_PASSWORD_REQUIRED` | 400 | 修改密码未带原密码 | 弹出原密码输入框 |
| `EMAIL_TAKEN` | 409 | 邮箱已注册 | 引导去登录 |
| `NICKNAME_TAKEN` | 409 | 昵称已被占用 | 提示换一个 |
| `NICKNAME_COOLDOWN` | 409 | 昵称 30 天冷却中 | 展示可改名时间 |
| `CODE_NOT_FOUND` | 400 | 没有可用验证码（未发送或已用过） | 提示重新获取 |
| `CODE_INVALID` | 400 | 验证码错误 | 提示输错 |
| `CODE_EXPIRED` | 400 | 验证码过期 | 提示重新获取 |
| `CODE_TOO_FREQUENT` | 429 | 60 秒内重复发送 | 按 `details.retryAfter` 倒计时 |
| `CODE_DAILY_LIMIT` | 429 | 当日发送超过 10 次 | 提示明天再试 |
| `SKILL_NOT_FOUND` | 404 | 技能不存在/不可见/已删除 | 返回列表 |
| `SKILL_UNAVAILABLE` | 409 | 技能当前状态不允许该操作（如被驳回不能下载） | 置灰按钮 |
| `SKILL_TAKEN_DOWN` | 409 | 技能已下架 | 置灰按钮，展示下架原因 |
| `SKILL_FORMAT_ERROR` | 400 | Markdown frontmatter 不合规 | 用 `details.field` 定位 |
| `VERSION_MUST_INCREASE` | 409 | 编辑已上架技能但 version 没变大 | 提示改大版本号（`details.currentVersion` 是当前版本） |
| `ALREADY_REPORTED` | 409 | 已经举报过该技能 | 提示已举报 |
| `CANNOT_REPORT_SELF` | 400 | 不能举报自己的技能 | 隐藏举报按钮 |
| `REPORT_DETAIL_REQUIRED` | 400 | 选「其他」但没填说明 | 聚焦说明输入框 |
| `NOT_PENDING` | 409 | 该技能不在待审核状态 | 刷新列表 |
| `NOT_PUBLISHED` | 409 | 该技能不是已上架状态 | 刷新列表 |
| `NOT_TAKEN_DOWN` | 409 | 该技能不是已下架状态 | 刷新列表 |
| `REASON_REQUIRED` | 400 | 驳回/下架必须填原因 | 聚焦原因输入框 |
| `CANNOT_BAN_SELF` | 400 | 管理员不能封禁自己 | 隐藏自己的封禁按钮 |
| `INTERNAL_ERROR` | 500 | 服务器异常 | 通用失败提示 |

---

## 3. 枚举字典

`GET /api/v1/meta/enums` 一次拿全，客户端建议启动时缓存：

```json
{
  "skill_status": {
    "label": "技能状态",
    "values": [
      { "value": "pending", "label": "待审核" },
      { "value": "published", "label": "已上架" },
      { "value": "taken_down", "label": "已下架" },
      { "value": "rejected", "label": "未通过" },
      { "value": "deleted", "label": "已删除" }
    ]
  },
  "report_reason": { "label": "举报原因", "values": [] },
  "report_status": { "label": "举报处理状态", "values": [] },
  "user_role": { "label": "用户角色", "values": [] },
  "user_status": { "label": "账号状态", "values": [] },
  "review_action": { "label": "审核动作", "values": [] },
  "report_action": { "label": "举报处理动作", "values": [] },
  "user_action": { "label": "账号处罚动作", "values": [] }
}
```

固定取值：

| 枚举 | 取值 |
| --- | --- |
| skill_status | `pending` `published` `taken_down` `rejected` `deleted` |
| report_reason | `illegal`(违法违规) `porn`(色情低俗) `violence`(暴力血腥) `fraud`(诈骗诱导) `copyright`(侵权盗用) `other`(其他) |
| report_status | `pending` `resolved` `dismissed` |
| user_role | `user` `admin` |
| user_status | `active` `banned` |
| review_action | `approve` `reject` |
| report_action | `dismiss` `takedown` |
| user_action | `ban` `unban` |

---

## 4. 接口明细

> 标记说明：**游客** = 不需要 token；**登录** = 需要 token；**管理员** = 需要 `role=admin`。

### 4.1 认证

#### 4.1.1 发送验证码

```
POST /api/v1/auth/code        游客
```

```json
{ "email": "user@example.com", "scene": "register" }
```

- `scene`：`register` 注册 / `login` 登录 / `reset` 重置密码。
- `register` 时邮箱已注册 → 409 `EMAIL_TAKEN`；`login`/`reset` 时邮箱不存在 → 404 `ACCOUNT_NOT_FOUND`；账号被封禁 → 403 `ACCOUNT_BANNED`。
- 同一邮箱 **60 秒**内只能发一次，**每天最多 10 次**。

200：

```json
{ "sent": true, "expiresIn": 600, "retryAfter": 60, "debugCode": "482913" }
```

- `expiresIn`：验证码有效期（秒）。
- `retryAfter`：下次可发送的间隔（秒）。
- `debugCode`：**仅 `DEV_MODE=true` 时返回**，生产环境为 `null`。

#### 4.1.2 注册

```
POST /api/v1/auth/register    游客
```

```json
{ "email": "user@example.com", "code": "482913", "nickname": "小林" }
```

- 昵称 2–20 字符、不能含空格、全局唯一。
- 注册不需要密码；`hasPassword=false`，之后可在「我的」里设置。
- 注册成功直接返回 token，视为已登录。

201：

```json
{
  "token": "nK50BnHYp7bVI7aBlHm15SuBOhgDe0pIprYjmqd7ssE",
  "tokenType": "Bearer",
  "expiresAt": "2026-12-15T02:47:28.123Z",
  "user": {
    "id": 3,
    "email": "user@example.com",
    "nickname": "小林",
    "avatarColor": "#F2C94C",
    "role": "user",
    "status": "active",
    "hasPassword": false,
    "createdAt": "2026-11-15T02:47:28.123Z",
    "nicknameUpdatedAt": null,
    "canRenameAt": "2026-11-15T02:47:28.123Z"
  }
}
```

错误：400 `CODE_INVALID` / `CODE_EXPIRED` / `CODE_NOT_FOUND`，409 `EMAIL_TAKEN` / `NICKNAME_TAKEN`。

#### 4.1.3 验证码登录

```
POST /api/v1/auth/login/code  游客
```

```json
{ "email": "user@example.com", "code": "482913" }
```

200：同「注册」的 `Auth` 结构。错误：404 `ACCOUNT_NOT_FOUND`（没有这个账号，客户端引导去注册）、403 `ACCOUNT_BANNED`、400 `CODE_INVALID`。

#### 4.1.4 密码登录

```
POST /api/v1/auth/login/password  游客
```

```json
{ "email": "user@example.com", "password": "<password>" }
```

- 没设过密码 → 400 `PASSWORD_NOT_SET`（提示改用验证码登录）。
- 密码错误 → 401 `INVALID_CREDENTIALS`，`details.remainingAttempts` 为剩余次数。
- 连续错 **5 次**锁 **15 分钟** → 423 `ACCOUNT_LOCKED`，`details` 含 `lockedUntil`、`retryAfter`。

#### 4.1.5 退出登录

```
POST /api/v1/auth/logout      登录
```

200：`{ "ok": true }`。客户端同时清本地 token。

#### 4.1.6 设置 / 修改密码

```
POST /api/v1/auth/password    登录
```

首次设置：

```json
{ "newPassword": "<newPassword>" }
```

已设过密码再改（必须带原密码）：

```json
{ "newPassword": "<newPassword>", "oldPassword": "<oldPassword>" }
```

- 密码 8–72 位，不强制大小写/符号组合。
- 缺少原密码 → 400 `OLD_PASSWORD_REQUIRED`；原密码错 → 400 `INVALID_CREDENTIALS`。

200：返回 `Me`（`hasPassword=true`）。

#### 4.1.7 忘记密码（验证码重置）

```
POST /api/v1/auth/password/reset   游客
```

```json
{ "email": "user@example.com", "code": "482913", "newPassword": "<newPassword>" }
```

200：返回 `Me`。成功后该账号**所有旧 token 失效**，客户端需重新登录。

### 4.2 用户

#### 4.2.1 我的资料

```
GET /api/v1/users/me          登录
```

> 这是**唯一**返回自己 `email` 的常规接口；其他任何地方的用户信息都是 `PublicUser`（`id/nickname/avatarColor`）。

```json
{
  "id": 3,
  "email": "user@example.com",
  "nickname": "小林",
  "avatarColor": "#F2C94C",
  "role": "user",
  "status": "active",
  "hasPassword": true,
  "createdAt": "2026-11-01T08:00:00.000Z",
  "nicknameUpdatedAt": "2026-11-10T08:00:00.000Z",
  "canRenameAt": "2026-12-10T08:00:00.000Z",
  "avatarUrl": "/api/v1/users/3/avatar?v=2026-11-19T10:00:00.000Z"
}
```

- `canRenameAt`：下次可改昵称的时间。`<= now` 时「我的」页面才允许点修改；管理员不受冷却限制，该值为注册时间（已过期）。
- `avatarUrl`：上传过头像时为公开读地址（带 `v` 版本参数，换头像即换 URL）；未上传为 `null`，客户端回退字母色块。
- `role == "admin"` 时客户端显示「审核列表」「举报列表」入口。

#### 4.2.2 修改昵称

```
PATCH /api/v1/users/me        登录
```

```json
{ "nickname": "新昵称" }
```

- 30 天内只能改一次 → 409 `NICKNAME_COOLDOWN`（`details.canRenameAt`）；管理员不受此限制。
- 重名 → 409 `NICKNAME_TAKEN`；2–20 字符且无空格，否则 422。

200：返回更新后的 `Me`。

#### 4.2.2a 上传头像

```
POST /api/v1/users/me/avatar      登录
```

```json
{ "imageBase64": "<base64 的 JPEG/PNG>" }
```

- 解码后 ≤200KB，否则 400 `AVATAR_TOO_LARGE`；空 / 非法 base64 / 非 JPEG/PNG 魔数 → 400 `AVATAR_INVALID`。
- 200：返回更新后的 `Me`（`avatarUrl` 带新的 `v` 参数）。

```
GET /api/v1/users/{id}/avatar     游客也可调用
```

- 200：图片字节，`Content-Type: image/jpeg|image/png`，`Cache-Control: public, max-age=86400`。
- 未上传过 → 404 `AVATAR_NOT_FOUND`。

#### 4.2.3 我发布的技能

```
GET /api/v1/users/me/skills?status=&page=1&pageSize=20   登录
```

- `status` 可选：`pending` / `published` / `taken_down` / `rejected`；不传返回全部（`deleted` 不出现）。
- 返回分页 `SkillSummary`。作者看自己的技能不受上架状态限制。

#### 4.2.4 我收藏的技能

```
GET /api/v1/users/me/favorites?page=1&pageSize=20   登录
```

按收藏时间倒序返回分页 `SkillSummary`。

### 4.3 技能

#### 4.3.1 列表 / 搜索

```
GET /api/v1/skills?q=&sort=new&page=1&pageSize=20   游客也可调用
```

| 参数 | 说明 |
| --- | --- |
| `q` | 关键词，匹配名称、描述；**登录后额外匹配正文** |
| `sort` | `new`（默认，按更新时间倒序） / `hot`（按使用次数） |
| `page` | 从 1 开始 |
| `pageSize` | 1–50，默认 20，超过按 50 处理 |

> **重要**：游客搜索结果**不包含正文匹配**，这是登录墙的一部分；不要把「搜索」当成绕过登录看全文的办法。
> 列表只返回 `published`；每条**不含 `contentMd`**。

200：

```json
{
  "items": [
    {
      "id": 2,
      "name": "代码审查助手",
      "description": "按清单逐项检查提交，输出可直接贴进 PR 的评审意见",
      "version": "1.2.0",
      "status": "published",
      "author": { "id": 2, "nickname": "小林", "avatarColor": "#F2994A" },
      "useCount": 12,
      "createdAt": "2026-11-14T18:51:46.508Z",
      "updatedAt": "2026-11-14T18:51:46.508Z",
      "favorited": false,
      "reportCount": null
    }
  ],
  "total": 2,
  "page": 1,
  "pageSize": 20,
  "hasMore": false
}
```

- `favorited`：当前用户是否已收藏；游客恒为 `false`。
- `reportCount`：待处理举报数，为 0 时是 `null`。

#### 4.3.2 技能详情

```
GET /api/v1/skills/{id}       登录
```

- **未登录直接 401**（不是返回脱敏详情）——这是「游客点进详情才要求登录」的服务端依据。
- 只有作者和管理员能看 `pending` / `rejected` / `taken_down` 的详情；其他人 404。

200：

```json
{
  "id": 2,
  "name": "代码审查助手",
  "description": "按清单逐项检查提交，输出可直接贴进 PR 的评审意见",
  "version": "1.2.0",
  "status": "published",
  "author": { "id": 2, "nickname": "小林", "avatarColor": "#F2994A" },
  "useCount": 12,
  "createdAt": "2026-11-14T18:51:46.508Z",
  "updatedAt": "2026-11-14T18:51:46.508Z",
  "favorited": true,
  "reportCount": null,
  "contentMd": "---\nname: 代码审查助手\n...",
  "rejectReason": null
}
```

- `contentMd`：**完整原始 Markdown，含 frontmatter**。这就是要复制/交给 agent 的内容。
- `rejectReason`：仅 `rejected` 状态有值。

#### 4.3.3 发布技能

```
POST /api/v1/skills           登录
```

```json
{
  "contentMd": "---\nname: 会议纪要整理\ndescription: 把零散记录整理成结论清晰的纪要\nversion: 1.0.0\n---\n\n你是一名会议纪要助手……\n"
}
```

- 请求体只有一个字段 `contentMd`（完整 md，含 frontmatter）。服务端解析 frontmatter、校验、重新渲染后存储。
- 前端可以先本地预览解析结果，但**以服务端校验为准**。
- 作者分档：已通过审核技能数 **< 3** = 新作者 → `pending`；**≥ 3** = 信任作者 → 直接 `published`；管理员发布 → 直接 `published`。

201：返回 `SkillDetail`（含 `status`，客户端据此提示「已提交，等待审核」或「已发布」）。

错误：400 `SKILL_FORMAT_ERROR`（`details.field` 指出哪个字段不合规）。

#### 4.3.4 编辑技能

```
PUT /api/v1/skills/{id}       登录（仅作者本人）
```

```json
{ "contentMd": "---\nname: ...\n---\n\n新版正文\n" }
```

- 非作者 → 403 `NOT_AUTHOR`；已下架 → 409 `SKILL_TAKEN_DOWN`。
- **管理员也不能编辑他人技能**：管理权限只包含审核 / 下架 / 恢复 / 封禁，改内容仍归作者。
- 编辑后状态：作者是信任作者或管理员 → `published`；新作者 → 回到 `pending` 并清空 `rejectReason`。
- **编辑已上架（`published`）技能时 `version` 必须递增**，否则 409 `VERSION_MUST_INCREASE`（`details.currentVersion` 为当前版本）。待审核 / 驳回后重提不受此限，可保持同版本。

200：返回 `SkillDetail`。

错误：

| 情况 | 状态 | code |
| --- | --- | --- |
| 非作者 | 403 | `NOT_AUTHOR` |
| 技能已下架 | 409 | `SKILL_TAKEN_DOWN` |
| 技能不存在/已删除 | 404 | `SKILL_NOT_FOUND` |
| frontmatter 不合规 | 400 | `SKILL_FORMAT_ERROR` |
| 已上架技能 version 未递增 | 409 | `VERSION_MUST_INCREASE` |

#### 4.3.5 删除技能

```
DELETE /api/v1/skills/{id}    登录（仅作者本人）
```

- 非作者 → 403 `NOT_AUTHOR`（管理员同样不能删除他人技能，违规内容走下架）。
- 200：`{ "ok": true }`。软删除，之后详情返回 404。已下载到手机的 md 无法回收。

#### 4.3.6 下载（原始 Markdown）

```
GET /api/v1/skills/{id}/raw   登录
```

- 成功返回 **`200 text/markdown; charset=utf-8`**，body 为原始全文（UTF-8 字节）。
- 响应头：

```
Content-Disposition: attachment; filename="hui-yi-ji-yao-zheng-li-v1.0.0.md"; filename*=UTF-8''...
```

- 文件名规则：`{name 的 slug}-v{version}.md`，纯中文名会被 slug 成 `skill`，建议以 `filename*` 为准，取不到就自己用 `name` + `version` 拼。
- Android 建议用 OkHttp 直接取 `body.byteStream()` 写 `MediaStore.Downloads`，**不要**让 Retrofit 按 JSON 解析。

错误：

| 情况 | 状态 | code |
| --- | --- | --- |
| 未登录 | 401 | `UNAUTHORIZED` |
| 不可见（别人的 pending/下架技能） | 404 | `SKILL_NOT_FOUND` |
| 已下架（作者/管理员可见原因） | 409 | `SKILL_TAKEN_DOWN` |
| 被驳回（作者自己） | 409 | `SKILL_UNAVAILABLE` |

> 待审核的技能，作者本人可以下载（对应按钮矩阵里的「下载 · 复制 · 审核中」）；被驳回的不能。

#### 4.3.7 记一次使用

```
POST /api/v1/skills/{id}/use   登录
```

- 「下载」或「复制」成功后调用，用于热门排序。
- 同一用户对同一技能只计一次（服务端去重）。
- 只有 `published` 可调用 → 否则 409 `SKILL_UNAVAILABLE`。

200：返回更新后的 `SkillSummary`（`useCount` 已含本次）。

#### 4.3.8 收藏 / 取消收藏

```
POST   /api/v1/skills/{id}/favorite    登录
DELETE /api/v1/skills/{id}/favorite    登录
```

200：`{ "ok": true }`。只有 `published` 可收藏；重复收藏幂等，不会报错。

#### 4.3.9 举报

```
POST /api/v1/skills/{id}/report   登录
```

```json
{ "reason": "other", "detail": "正文里有诱导下载的链接" }
```

- `reason`：`illegal` / `porn` / `violence` / `fraud` / `copyright` / `other`。
- 选 `other` 时 `detail` **必填**，否则 400 `REPORT_DETAIL_REQUIRED`。
- 同一用户对同一技能只能举报一次 → 409 `ALREADY_REPORTED`。
- 不能举报自己的技能 → 400 `CANNOT_REPORT_SELF`（客户端直接隐藏举报按钮）。
- 只有 `published` 可举报 → 否则 409 `SKILL_UNAVAILABLE`。

201：

```json
{
  "id": 7,
  "skillId": 2,
  "reason": "other",
  "detail": "正文里有诱导下载的链接",
  "status": "pending",
  "createdAt": "2026-11-15T02:47:28.123Z",
  "handledAt": null,
  "reporter": { "id": 3, "nickname": "小林", "avatarColor": "#F2C94C" },
  "skillName": "代码审查助手",
  "skillStatus": "published",
  "authorNickname": "小林"
}
```

### 4.4 管理端

> 全部要求 `role=admin`，否则 403 `ADMIN_ONLY`。所有写操作都会写审计日志。

#### 4.4.1 待审核列表

```
GET /api/v1/admin/skills/pending?page=1&pageSize=20   管理员
```

按提交时间**正序**（先来先审）返回分页 `SkillSummary`。

#### 4.4.2 已下架列表

```
GET /api/v1/admin/skills/taken-down?page=1&pageSize=20   管理员
```

#### 4.4.3 管理端详情

```
GET /api/v1/admin/skills/{id}   管理员
```

返回 `SkillAdminDetail`：在 `SkillDetail` 基础上多 `takedownReason`、`authorId`。审核前用它看全文。

#### 4.4.4 审核

```
POST /api/v1/admin/skills/{id}/review   管理员
```

通过：

```json
{ "action": "approve" }
```

驳回：

```json
{ "action": "reject", "reason": "正文太简单，缺少可执行步骤" }
```

- 只有 `pending` 可操作 → 否则 409 `NOT_PENDING`。
- 驳回必须填 `reason` → 否则 400 `REASON_REQUIRED`。

200：返回 `SkillAdminDetail`。

#### 4.4.5 下架

```
POST /api/v1/admin/skills/{id}/takedown   管理员
```

```json
{ "reason": "被多次举报含违规内容" }
```

- 只有 `published` 可下架 → 否则 409 `NOT_PUBLISHED`；`reason` 必填 → 400 `REASON_REQUIRED`。
- 下架时该技能所有 `pending` 举报自动结清为 `resolved`，`reportCount` 清零。

200：返回 `SkillAdminDetail`（`status = taken_down`）。

#### 4.4.6 恢复上架

```
POST /api/v1/admin/skills/{id}/restore   管理员
```

- 只有 `taken_down` 可恢复 → 否则 409 `NOT_TAKEN_DOWN`；恢复时清空 `reportCount` 与下架原因。

200：返回 `SkillAdminDetail`（`status = published`）。

#### 4.4.7 举报列表（按技能聚合）

```
GET /api/v1/admin/reports?page=1&pageSize=20   管理员
```

按待处理举报数倒序、最新举报时间倒序：

```json
{
  "items": [
    {
      "skillId": 2,
      "skillName": "代码审查助手",
      "skillStatus": "published",
      "authorNickname": "小林",
      "pendingCount": 3,
      "reasons": ["porn", "other"],
      "latestAt": "2026-11-15T02:47:28.123Z"
    }
  ],
  "total": 1,
  "page": 1,
  "pageSize": 20,
  "hasMore": false
}
```

- 只统计 `pending` 状态的举报；`reasons` 是去重后的原因列表。

#### 4.4.8 某技能的举报明细

```
GET /api/v1/admin/reports/{skillId}   管理员
```

```json
{
  "skill": { "...": "SkillAdminDetail" },
  "reports": [ { "...": "ReportItem" } ]
}
```

#### 4.4.9 处理举报

```
POST /api/v1/admin/reports/{skillId}/handle   管理员
```

忽略全部：

```json
{ "action": "dismiss" }
```

下架技能：

```json
{ "action": "takedown", "reason": "确认违规" }
```

- `dismiss`：该技能所有待处理举报置为 `dismissed`，`reportCount` 清零，技能保持上架。
- `takedown`：走下架流程（举报置 `resolved`，技能 `taken_down`），`reason` 必填。

200：返回 `SkillAdminDetail`。

#### 4.4.10 用户列表

```
GET /api/v1/admin/users?page=1&pageSize=20   管理员
```

```json
{
  "items": [
    {
      "id": 3,
      "email": "user@example.com",
      "nickname": "小林",
      "avatarColor": "#F2C94C",
      "role": "user",
      "status": "active",
      "hasPassword": true,
      "createdAt": "2026-11-01T08:00:00.000Z",
      "skillCount": 4
    }
  ],
  "total": 1,
  "page": 1,
  "pageSize": 20,
  "hasMore": false
}
```

- 按注册时间倒序；`skillCount` 为该用户已上架的技能数。

#### 4.4.11 封禁 / 解封

```
POST /api/v1/admin/users/{id}/status   管理员
```

```json
{ "action": "ban", "reason": "多次发布违规技能" }
```

```json
{ "action": "unban" }
```

- 封禁自己 → 400 `CANNOT_BAN_SELF`；不能封禁其他管理员 → 403 `ADMIN_ONLY`。
- 封禁后该用户所有 token 立即失效（`GET /users/me` 返回 401）；解封后需重新登录。

200：返回 `AdminUser`。

#### 4.4.12 审计日志

```
GET /api/v1/admin/audit-logs?page=1&pageSize=20   管理员
```

```json
{
  "items": [
    {
      "id": 12,
      "action": "skill.takedown",
      "targetType": "skill",
      "targetId": 2,
      "note": "被多次举报含违规内容",
      "createdAt": "2026-11-15T02:47:28.123Z",
      "adminId": 1,
      "adminNickname": "管理员"
    }
  ],
  "total": 1,
  "page": 1,
  "pageSize": 20,
  "hasMore": false
}
```

`action` 取值：`skill.approve` `skill.reject` `skill.takedown` `skill.restore` `report.takedown` `report.dismiss` `user.ban` `user.unban` `announcement.create`；`targetType` 为 `skill`、`user` 或 `announcement`。

### 4.5 公告

#### 4.5.1 公告列表

```
GET /api/v1/announcements?page=1&pageSize=20   游客
```

```json
{
  "items": [
    {
      "id": 1,
      "title": "2.2.0 上线：公告功能",
      "content": "「发现」页右上角新增公告按钮，点开即可查看管理员发布的最新公告。",
      "authorNickname": "管理",
      "createdAt": "2026-11-21T18:27:38.193Z",
      "imageUrl": "/api/v1/announcements/1/image?v=2026-11-22T09:01:09.464Z"
    }
  ],
  "total": 1,
  "page": 1,
  "pageSize": 20,
  "hasMore": false
}
```

全站只保留最新一条公告：`items` 最多 1 条，`total` 为 0 或 1；作者注销后 `authorNickname` 返回「已注销用户」。空库返回 `items: []`，不是 404。`page` / `pageSize` 仅为兼容旧客户端保留：`page` 大于 1 时返回空 `items`，`total` 仍为 1。

`imageUrl` 是可选的配图地址：公告没配图时为 `null`；配图后返回 `/api/v1/announcements/{id}/image?v={更新时间戳}`，客户端直接拼 `baseUrl` 加载。

#### 4.5.2 发布公告

```
POST /api/v1/announcements   管理员
```

```json
{ "title": "2.2.0 上线：公告功能", "content": "本次更新……", "imageBase64": "/9j/4AAQSkZJRgABAQ…" }
```

- 发布即覆盖：服务端在同一事务内先删除旧公告再插入新公告，全站始终只有一条；返回的 `id` 是新公告 id（递增），旧公告及其配图不再可访问。
- `title` 必填、≤60 字；`content` 必填、≤1000 字；不合法返回 `422 VALIDATION_ERROR`。
- `imageBase64` 选填：base64 编码的 JPEG / PNG / WebP。base64 字符串长度 ≤900,000 字符（请求校验，超限返回 `422 VALIDATION_ERROR`）；解码后必须 ≤660KB，超过返回 `400 IMAGE_TOO_LARGE`「配图不能超过 660KB，请换一张」；格式不认识返回 `400 IMAGE_INVALID`「仅支持 JPEG、PNG 或 WebP 图片」。
- 非管理员 `403 ADMIN_ONLY`，未登录 `401 UNAUTHORIZED`。
- 成功返回 `201` 与新建的 `Announcement`（含 `imageUrl`，无图时为 `null`），同时写入一条 `announcement.create` 审计日志；带图时审计备注追加「（含配图）」。

#### 4.5.3 公告配图

```
GET /api/v1/announcements/{id}/image   游客
```

- 返回图片原始字节，`Content-Type` 为 `image/jpeg`、`image/png` 或 `image/webp`，`Cache-Control: public, max-age=86400`。
- 公告不存在或没有配图返回 `404 NOT_FOUND`。
- 与头像一样以 base64 存在 `announcements.image_data`，`image_mime` 记录格式、`image_updated_at` 用于缓存版本查询参数。

### 4.6 元信息

#### 4.6.1 枚举字典

```
GET /api/v1/meta/enums   游客
```

见第 3 节。

#### 4.6.2 健康检查

```
GET /health   游客
```

```json
{ "ok": true, "status": "ok", "version": "1.0.0" }
```

---

## 5. 数据结构

### PublicUser

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | long | 用户 id |
| `nickname` | string | 昵称（对外唯一展示名） |
| `avatarColor` | string | 头像底色，`#RRGGBB`；客户端取昵称首字居中显示 |
| `avatarUrl` | string? | 上传过头像时的公开读地址（带 `v` 版本参数）；否则 `null`，回退字母色块 |

> 任何面向其他用户的 DTO 都**不含 email**。

### Me

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | long | 用户 id |
| `email` | string | 仅本人可见 |
| `nickname` | string | 昵称 |
| `avatarColor` | string | 头像色 |
| `avatarUrl` | string? | 头像公开读地址（带 `v` 版本参数）；未上传为 `null` |
| `role` | string | `user` / `admin` |
| `status` | string | `active` / `banned` |
| `hasPassword` | boolean | 是否已设置密码 |
| `createdAt` | string | 注册时间 |
| `nicknameUpdatedAt` | string? | 上次改名时间，从未改过为 `null` |
| `canRenameAt` | string | 下次可改名时间；管理员为注册时间（已过期，不受冷却限制） |

### Auth

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `token` | string | Bearer token |
| `tokenType` | string | 固定 `Bearer` |
| `expiresAt` | string | 过期时间 |
| `user` | Me | 本人资料 |

### SkillSummary

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | long | 技能 id |
| `name` | string | 名称（≤40） |
| `description` | string | 简介（≤200） |
| `version` | string | 语义化版本 `x.y.z` |
| `status` | string | 见 skill_status |
| `author` | PublicUser | 作者 |
| `useCount` | long | 使用次数 |
| `createdAt` / `updatedAt` | string | 时间 |
| `favorited` | boolean | 当前用户是否收藏 |
| `reportCount` | long? | 待处理举报数，0 → `null` |

### SkillDetail

`SkillSummary` 全部字段，外加：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `contentMd` | string | 完整原始 md（含 frontmatter） |
| `rejectReason` | string? | 驳回原因，仅 `rejected` |

### SkillAdminDetail

`SkillDetail` 全部字段，外加：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `takedownReason` | string? | 下架原因 |
| `authorId` | long | 作者 id（便于管理员跳转封禁） |

### Announcement

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | long | 公告 id |
| `title` | string | 标题，≤60 字 |
| `content` | string | 正文（纯文本，换行保留），≤1000 字 |
| `authorNickname` | string | 发布者昵称，注销后为「已注销用户」 |
| `createdAt` | string | 发布时间（UTC ISO 毫秒 Z） |
| `imageUrl` | string? | 配图地址（相对路径，带 `?v=` 版本参数）；无配图为 `null` |

### ReportItem

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | long | 举报 id |
| `skillId` | long | 技能 id |
| `reason` | string | 举报原因 |
| `detail` | string? | 补充说明 |
| `status` | string | `pending` / `resolved` / `dismissed` |
| `createdAt` | string | 举报时间 |
| `handledAt` | string? | 处理时间 |
| `reporter` | PublicUser | 举报人 |
| `skillName` / `skillStatus` / `authorNickname` | string | 冗余方便列表展示 |

### ReportGroup

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `skillId` | long | 技能 id |
| `skillName` | string | 技能名 |
| `skillStatus` | string | 技能当前状态 |
| `authorNickname` | string | 作者昵称 |
| `pendingCount` | long | 待处理举报数 |
| `reasons` | string[] | 去重后的举报原因 |
| `latestAt` | string | 最近一次举报时间 |

### AdminUser

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` / `email` / `nickname` / `avatarColor` / `role` / `status` / `hasPassword` / `createdAt` | | 同 Me |
| `skillCount` | long | 已上架技能数 |

### AuditItem

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | long | 日志 id |
| `action` | string | 动作，见 4.4.12 |
| `targetType` | string | `skill` / `user` |
| `targetId` | long | 目标 id |
| `note` | string? | 备注（通常是原因） |
| `createdAt` | string | 时间 |
| `adminId` / `adminNickname` | long / string | 操作人 |

### Page\<T\>

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `items` | T[] | 当前页数据 |
| `total` | long | 总条数 |
| `page` | int | 当前页（从 1 开始） |
| `pageSize` | int | 每页条数（服务端归一后的值） |
| `hasMore` | boolean | 是否还有下一页 |

---

## 6. 客户端关键流程

### 6.1 游客 → 登录

1. 游客可自由调用 `GET /skills`、`GET /meta/enums`，卡片可正常展示。
2. 点进详情 → `GET /skills/{id}` 返回 **401**。
3. 客户端统一拦截 401：记住当前技能 id（`redirectTo`），跳登录/注册页；登录成功后回跳详情。
4. 收藏、举报、下载、发布同样会 401，同一套拦截逻辑。

### 6.2 注册流程

```
输入邮箱 → POST /auth/code(scene=register)
        → 输入 6 位验证码 + 昵称 → POST /auth/register → 已登录
        → （可选）在「我的」里 POST /auth/password 设置密码，可跳过
```

- 验证码 60 秒倒计时用响应里的 `retryAfter`。
- dev 环境把 `debugCode` 直接填进输入框，方便自测。

### 6.3 发布流程

```
选一个 .md 文件 / 粘贴文本 → 客户端本地粗校验（有 --- 且含四个字段）
→ POST /skills {contentMd}
→ 201 后看 status：
   pending  → 提示「已提交，等待审核」→ 「我的」里显示「审核中」
   published→ 提示「已发布」
→ 400 SKILL_FORMAT_ERROR → 按 details.field 提示用户改哪个字段
```

### 6.4 下载 / 复制

- **复制**：直接用详情里的 `contentMd` 写入剪贴板，然后 `POST /skills/{id}/use`。
- **下载**：
  1. `GET /skills/{id}/raw`，用 OkHttp 拿 `ResponseBody`；
  2. 从 `Content-Disposition` 的 `filename*` 解析文件名（fallback：`name-v版本.md`）；
  3. 写入 `MediaStore.Downloads`（Android 10+ 无需存储权限）；
  4. 成功后 `POST /skills/{id}/use`；
  5. 失败按状态码提示：401 去登录、409 提示「已下架/未通过审核」。
- 服务端已经拒绝下架/驳回状态的下载，**不要只靠按钮置灰**。

### 6.5 管理员入口

- `Me.role == "admin"` 时，「我的」页面顶部展示「审核列表」「举报列表」两个按钮（PRD 第 7 节）。
- 技能详情页在「下载」「复制」旁边追加「下架」；待审核详情追加「通过」「驳回」。
- 下架/驳回都要弹原因输入框，未填会被服务端 400 `REASON_REQUIRED` 拒绝。

### 6.6 401 与 423 的区分

- 401：token 无效/过期/被封禁 → 清 token，跳登录。
- 423：密码错误锁定 → **不要**跳登录页，展示解锁倒计时。

### 6.7 建议的错误提示映射

`error.message` 已经是中文，可直接 Toast；只有以下需要客户端特殊处理：

| code | 特殊处理 |
| --- | --- |
| `CODE_TOO_FREQUENT` | 用 `details.retryAfter` 启动倒计时 |
| `ACCOUNT_LOCKED` | 展示 `details.retryAfter` 分钟倒计时 |
| `INVALID_CREDENTIALS` | 展示 `details.remainingAttempts` 剩余次数 |
| `NICKNAME_COOLDOWN` | 展示 `details.canRenameAt` 到期时间 |
| `SKILL_FORMAT_ERROR` | 按 `details.field` 定位到编辑框 |
| `VALIDATION_ERROR` | 按 `details[].location` 标红表单项 |

---

## 7. 平台规则摘要

| 项目 | 规则 |
| --- | --- |
| 验证码 | 6 位数字，10 分钟有效；同邮箱 60 秒一次、每天 10 次；错 5 次作废 |
| 密码 | 8–72 位，不强制复杂度；连错 5 次锁 15 分钟 |
| 昵称 | 2–20 字符、不含空格、全局唯一；30 天可改一次 |
| token | 30 天，无刷新；登出/重置密码/封禁即失效 |
| 技能格式 | YAML frontmatter 必填 `name` `description` `version`；name ≤40、description ≤200、version `x.y.z`；正文非空 |
| 作者分档 | 已上架技能 < 3 = 新作者（进待审）；≥ 3 = 信任作者（直发） |
| 使用计数 | 每人每技能只计一次 |
| 举报 | 每人每技能一次；「其他」必填说明；下架时自动结清 |
| 列表可见性 | 只有 `published`；下架/待审/驳回不出现在公开列表 |
| 搜索可见性 | 游客只搜名称/描述；登录后才搜正文 |
| 分页 | `page` 从 1 开始，`pageSize` 最大 50 |

---

## 8. 变更记录

| 日期 | 版本 | 说明 |
| --- | --- | --- |
| 2026-11-23 | v1.6 | 公告改为全站只保留最新一条：`POST /api/v1/announcements` 在同一事务内删除旧公告再插入新公告（发布即覆盖，id 递增）；`GET /api/v1/announcements` 最多返回 1 条，`page`/`pageSize` 仅兼容保留。接口数量不变 |
| 2026-11-22 | v1.4 | 新增公告接口：`GET /api/v1/announcements`（游客，倒序分页）与 `POST /api/v1/announcements`（管理员，201，写 `announcement.create` 审计）；新增 `Announcement` DTO；接口 35 → 37、业务路径 30 → 31 |
| 2026-11-22 | v1.5 | 公告支持配图：`Announcement` 增 `imageUrl`；`POST /api/v1/announcements` 接受 `imageBase64`（≤660KB，JPEG/PNG/WebP）；新增 `GET /api/v1/announcements/{id}/image`（游客，带 `Cache-Control`）；接口 37 → 38、业务路径 31 → 32 |
| 2026-11-19 | v1.3 | 修复缺陷 D5：编辑已上架（`published`）技能时服务端比较 semver，version 未递增返回 409 `VERSION_MUST_INCREASE`（含 `details.currentVersion`）；待审核 / 驳回重提仍可用同版本。错误码 33 → 34 |
| 2026-11-15 | v1.2 | 交付前审计通过：本文字段/错误码/枚举与实现逐项比对，91 项全绿（35 个接口 / 30 个业务路径、33 个错误码、8 组枚举、8 个 DTO）；无接口变更 |
| 2026-11-15 | v1.1 | 数据库由 SQLite 切换为 MySQL 8（接口路径、字段、错误码完全不变，110 条用例重跑全绿）；启动方式与 `DB_*` 环境变量见 0.1 |
| 2026-11-15 | v1 | 首版，Java 后端全部接口 + 110 条端到端用例通过 |
