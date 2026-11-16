# 技能共享平台 — 产品需求文档 v0.2

> 状态：后端已实现（Java / Spring Boot），客户端待开发
> 最后更新：2026-11-15
> 接口文档：[`backend/docs/API.md`](backend/docs/API.md)
> 后端代码：`backend/`　端到端用例：`backend/scripts/smoke_test.py`（110 条断言）

---

## 1. 产品定位

**一个 md 技能的共享仓库。**

用户在这里发现技能、把 `.md` 下载或复制走，交给手机上的 agent 使用。App 本身**不运行技能，也不管理安装路径**。

三个动作：**看 → 拿 → 发**。

---

## 2. 角色与权限

| 角色 | 可做 |
|---|---|
| 游客（未登录） | 打开 App、浏览列表、搜索、看卡片信息（名称/描述/标签/作者/使用次数） |
| 用户（已登录） | 以上 + **查看详情全文**、下载、复制、发布、收藏、举报 |
| 管理员 | 以上 + 审核、下架/恢复、封禁作者 |

> **登录是「查看详情」的门槛，不是「打开 App」的门槛。**

- 不强制登录、不弹开屏登录页，用户可以直接进来逛
- 点任意技能卡片进详情 → 拦截，弹「登录 / 注册」
- 登录成功后**自动跳回刚才那个技能的详情页**
- 下载、复制、发布、收藏、举报同样要求登录

作者分两档（不是角色，是状态）：

| 档位 | 判定条件 | 发布行为 |
|---|---|---|
| 新作者 | 已通过审核的技能数 **< 3** | 新技能进 `pending`，管理员通过后才公开 |
| 信任作者 | 已通过审核的技能数 **≥ 3** | 新技能直接 `published` |

- 管理员发布的技能直接 `published`
- 作者档位不需要手动切换，按已通过数量自动计算
- 被举报下架的技能不计入已通过数量

### 2.1 身份标识

| 字段 | 用途 | 可见范围 |
|---|---|---|
| **昵称** (`nickname`) | 对外唯一身份，作者署名 | 所有人可见 |
| **邮箱** (`email`) | 登录凭证 | **仅本人**（在「我的」页面）与管理员（排障/取证） |
| 用户 ID | 内部标识 | 不对外暴露 |

- 昵称**全局唯一**，2–20 字符，支持中英文/数字/下划线/短横线
- 昵称决定作者署名，所以必须唯一——否则「这技能是谁发的」就失效了
- 昵称可修改，修改后全站署名同步变化（外键关联，不冗余存字符）
- 30 天内只能改一次，防止频繁改名逃避举报追溯
- 邮箱**永不**出现在任何对外接口响应里（详见第 6 节规则 8）

---

## 3. 技能格式

一个 `.md` 文件 = 一个技能。顶部 YAML frontmatter **强制四项**：

```yaml
---
name: 会议纪要
description: 把录音转写整理成结构化会议纪要
tags: [办公, 语音, 总结]
version: 1.0.0
---

# 会议纪要

## 何时使用
...
```

**上传校验规则**（不合格直接拒绝，并提示具体缺哪项）：

1. 文件以 `---` 开头的 frontmatter 块存在
2. `name`、`description`、`tags`、`version` 四项齐全
3. `name` 非空且长度 ≤ 40
4. `description` 长度 ≤ 200
5. `tags` 为数组，1–5 个
6. `version` 符合语义化版本（`x.y.z`）
7. 正文非空

**文件名规则**：`name` 转 slug + `version` → `meeting-notes-v1.0.0.md`

**复制规则**：复制的是**原始文件全文**（含 frontmatter），不是渲染后的正文。

---

## 4. 技能状态机

```
                    ┌──── 驳回 ────┐
                    │              ▼
  [pending] ──通过──> [published] ──作者删除──> [deleted]
      ▲                   │  ▲
      │(仅新作者的新发布)   │  │
                   下架 │  │ 恢复
                         ▼  │
                    [taken_down]
```

| 状态 | 谁能看见 | 能否下载/复制 |
|---|---|---|
| `pending` | 作者、管理员 | 管理员可预览，普通用户不可见 |
| `published` | 所有人 | 是 |
| `taken_down` | 所有人（列表/搜索隐藏，详情页可进） | 否，按钮置灰 |
| `rejected` | 仅作者 | 否 |
| `deleted` | 无人 | 否 |

---

## 5. 页面与功能

底部导航三个 tab：**发现 / 发布 / 我的**

### 5.1 发现（首页）

- **游客可直接进入**，无需登录
- 技能卡片流：名称、描述摘要、标签、作者昵称、`use_count`
- 顶部切换：**最新**（`created_at` 倒序）/ **最热**（`use_count` 倒序）
- 标签横向筛选条
- 下拉刷新 + 分页加载（每页 20）
- 只返回 `published`，`taken_down` 和 `pending` 不出现

### 5.2 搜索

- 搜索框：匹配 `name` + `description` + `tags`
- **正文全文搜索仅对已登录用户开放**——否则游客能靠关键词命中反推正文，详情页那道门就形同虚设
- 结果列表复用卡片组件
- 空结果给引导文案

### 5.3 技能详情

> **需要登录。** 游客点击任一技能卡片时，先弹「登录 / 注册」；登录成功后**自动跳转到刚才那个技能的详情页**，不要让用户重新找一遍。

**内容区**
- 渲染后的 md 正文（默认全部展开，不折叠）
- 可切换「查看原文」模式，显示裸 md 文本

**元信息区**
- 名称、作者、`version`、更新时间、`use_count`、标签
- `taken_down` 时顶部显示红色横幅：**「因违规已下架」** + 原因

**按钮区（关键）**

| 当前用户 | 技能状态 | 按钮 |
|---|---|---|
| 登录用户 | `published` | **下载** · **复制** · 举报 |
| 登录用户 | `taken_down` | 下载（灰）· 复制（灰） |
| 作者本人 | `pending` | 下载 · 复制 · 「审核中」标签 |
| 作者本人 | `rejected` | 「未通过：原因」+ **编辑后重新提交** |
| **管理员** | `published` | 下载 · 复制 · **下架** |
| **管理员** | `taken_down` | 下载（灰）· 复制（灰）· **恢复上架** |
| **管理员** | `pending` | 下载 · 复制 · **通过** · **驳回** |

**「下载」行为**
- 用 `DownloadManager` / MediaStore 保存到系统下载目录
- 文件名按第 3 节规则
- 成功后上报 `POST /skills/{id}/use`

**「复制」行为**
- 复制原始全文到剪贴板
- 成功后上报 `POST /skills/{id}/use`

**「下架」行为**
- 弹出确认框，**必须填写下架原因**（会展示给作者）
- 确认后调 `POST /admin/skills/{id}/takedown`
- 成功后页面即时刷新为 `taken_down` 态

**「恢复上架」行为**
- 二次确认，调 `POST /admin/skills/{id}/restore`

### 5.4 举报弹窗

- 入口：详情页「举报」按钮（仅登录用户可见，作者本人不显示）
- 原因单选：违法违规 / 色情低俗 / 暴力血腥 / 诈骗引流 / 侵权 / 其他
- 补充说明：选填，≤200 字
- 提交后提示「已收到，我们会尽快处理」
- 同一用户对同一技能只能举报一次；重复提交返回「你已举报过」

### 5.5 发布 / 编辑

- 三种导入方式：**选择 .md 文件** / **粘贴文本** / **从剪贴板导入**
- 导入后自动解析 frontmatter，预填表单
- 用户可补充 / 修改标签（frontmatter 里没有时）
- 提交前本地做第 3 节的格式校验，不合格就地报错
- 提交结果：
  - 信任作者 → 提示「已发布」
  - 新作者 → 提示「已提交，等待审核」
- 编辑已发布技能：走同一表单，保存后 `version` 必须递增

### 5.6 我的

**普通用户**
- 头像、昵称、邮箱
- **我发布的**：列表，每条显示状态徽章（已发布 / 审核中 / 未通过 / 已下架）
- **我收藏的**：列表
- 设置：退出登录

**管理员（同一个页面，多两块）**
- **举报列表**按钮
- **审核列表**按钮
- 两个按钮带红点/数字徽标，显示待处理数量

### 5.7 管理端 — 举报列表

- 入口：我的 → 举报列表
- **按技能聚合**展示，不是流水账：一行一个技能，显示「被举报 N 次」
- 按举报次数倒序，`pending` 优先
- 点击进**举报详情页**：
  - 顶部：技能卡片（可点进技能详情）
  - 中部：该技能所有举报记录（举报人、原因、说明、时间）
  - 底部三个操作：
    - **忽略**（全部举报置为 dismissed）
    - **下架**（填原因 → 技能置 `taken_down`，举报置 resolved）
    - **下架并封禁作者**（技能下架 + 作者 `status=banned` + 该作者所有技能一并下架）
- 处理完从 `pending` 列表移除

### 5.8 管理端 — 审核列表

- 入口：我的 → 审核列表
- 列出所有 `pending` 技能，按提交时间正序（先来先审）
- 点击进**审核详情页**：
  - 渲染后的技能全文（管理员要看完整内容才能判断）
  - 作者信息 + 该作者历史通过数
  - 底部两个操作：
    - **通过** → 技能置 `published`
    - **驳回**（必填原因）→ 技能置 `rejected`

### 5.9 注册与登录

**游客模式**：打开 App 不强制登录，可以浏览列表、搜索、看卡片信息（名称、描述、标签、作者、使用次数）。

以下操作拦截并弹出登录/注册：

- **点击技能卡片进入详情** ← 最主要的一道门
- 下载、复制
- 发布、收藏、举报

#### 注册流程（只能用邮箱验证码）

```
输入邮箱 → 发验证码 → 填验证码 → 设置昵称 → [可选]设置密码 → 完成并自动登录
```

- 验证码通过即建号，不需要再次登录
- **密码是可选的**：只想用验证码登录的用户可以跳过，之后随时在「我的 → 设置」里补
- 昵称必填，提交时实时校验唯一性（输错就提示「该昵称已被占用」）
- 注册后邮箱自动标记为已验证

#### 登录流程（两种方式并存）

**方式一：邮箱验证码**
```
输入邮箱 → 发验证码 → 填验证码 → 登录
```
适合忘记密码、或从来没设过密码的用户。同样会建号（如果邮箱不存在）——**登录和注册用同一条路径**，减少一次判断。

**方式二：邮箱 + 密码**
```
输入邮箱 + 密码 → 登录
```
- 该账号必须已设置密码，否则提示「该账号未设置密码，请用验证码登录」
- 密码错误 5 次锁定 15 分钟

#### 忘记密码

`忘记密码 → 输入邮箱 → 发验证码 → 填验证码 → 设置新密码`

不设密码的账号走这条路会顺带把密码设上，符合直觉。

#### 验证码规则

- 6 位数字，有效期 **10 分钟**
- 同一邮箱 **60 秒**内只能发一次
- 同一邮箱每天最多 **10 次**
- 验证码错误 5 次后失效，需重新获取
- 验证码单次有效，用完即销毁

#### 昵称

- 「我的」页面展示：**头像 + 昵称 + 邮箱**
- 头像：先不做上传，用昵称首字 + 固定色板生成
- 修改昵称入口在「我的 → 设置」，30 天冷却期
- 其他任何地方——技能列表、详情页作者、举报记录——**只显示昵称，不显示邮箱**

---

## 6. 关键规则

1. **权限必须在服务端校验**。客户端隐藏按钮只是体验，不是安全边界。所有 `/admin/*` 接口独立校验 `role=admin`，并记录操作日志。
2. **举报去重**：`(reporter_id, skill_id)` 唯一索引。同一用户只有一次有效举报。
3. **下架后不可下载**：服务端也要拒绝 `GET /skills/{id}/raw`，不能只靠前端置灰（实现返回 409 `SKILL_TAKEN_DOWN`）。
4. **作者自己看不到自己的举报按钮**，避免自举报。
5. **封禁用户**：登录被拒；其已发布技能全部置 `taken_down`。
6. **`use_count` 由客户端上报**，服务端对该 `(user_id, skill_id)` 去重计入，防刷。
7. **已下载的 md 无法回收**——下架只作用于平台内，不对外承诺「全网清除」。
8. **邮箱隔离**：所有对外接口用独立的 `PublicUser` DTO，**结构上就不含 `email` 字段**。不要靠「记得别返回它」——那一定会漏。管理员接口用另一个 `AdminUser` DTO。
9. **昵称唯一**：注册、改名都要做唯一性校验；并发下靠数据库唯一索引兜底，拦截 `DuplicateKey` 返回友好提示。
10. **密码存储**：argon2id（或 bcrypt cost ≥ 12）哈希，绝不存明文，日志里也不允许出现密码和验证码原文。
11. **登录门槛在详情页**：
    - `GET /skills` 允许游客访问，返回的列表 DTO **结构上不含 `content_md`**
    - `GET /skills/{id}` 未登录返回 **401**
    - 客户端对 401 统一拦截 → 弹登录 → 记住 `redirectTo` → 登录后跳回原页面
12. **搜索结果对游客只匹配元信息**，不匹配正文，防止用搜索反推内容。

---

## 7. 数据模型

```sql
users (
  id                  INTEGER PK AUTOINCREMENT,
  email               TEXT UNIQUE NOT NULL,          -- 仅本人与管理员可见
  nickname            TEXT UNIQUE NOT NULL,          -- 对外唯一身份
  password_hash       TEXT,                          -- 可空：只用验证码登录则不设
  avatar_color        TEXT DEFAULT '#5B8DEF',        -- 昵称首字 + 固定色板
  role                TEXT DEFAULT 'user' CHECK(role IN ('user','admin')),
  status              TEXT DEFAULT 'active' CHECK(status IN ('active','banned')),
  failed_attempts     INT DEFAULT 0,
  locked_until        TEXT,                          -- 密码连错 5 次锁 15 分钟
  nickname_updated_at TEXT,
  created_at          TEXT
)

sessions (               -- 不透明 token 存表，不用 JWT
  token      TEXT PK,
  user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  created_at TEXT,
  expires_at TEXT
)

skill_uses (             -- 使用计数去重
  user_id    INTEGER,
  skill_id   INTEGER,
  created_at TEXT,
  PRIMARY KEY (user_id, skill_id)
)

email_codes (
  id          BIGINT PK,
  email       VARCHAR(120) NOT NULL,
  code_hash   VARCHAR NOT NULL,
  scene       ENUM('register','login','reset'),
  attempts    INT DEFAULT 0,
  expires_at  DATETIME,
  used_at     DATETIME,
  created_at  DATETIME
)

skills (
  id              INTEGER PK AUTOINCREMENT,
  author_id       INTEGER NOT NULL REFERENCES users(id),
  name            TEXT NOT NULL,
  description     TEXT NOT NULL,
  tags            TEXT NOT NULL,       -- JSON: ["办公","语音"]
  tags_text       TEXT NOT NULL,       -- 冗余: "|办公|语音|"，用于 LIKE 过滤
  content_md      TEXT NOT NULL,       -- 原始全文，含 frontmatter
  version         TEXT NOT NULL,
  status          TEXT DEFAULT 'pending'
                  CHECK(status IN ('pending','published','taken_down','rejected','deleted')),
  reject_reason   TEXT,
  takedown_reason TEXT,
  use_count       INT DEFAULT 0,
  report_count    INT DEFAULT 0,
  created_at      TEXT,
  updated_at      TEXT
)

favorites (
  user_id    INTEGER,
  skill_id   INTEGER,
  created_at TEXT,
  PRIMARY KEY (user_id, skill_id)
)

reports (
  id          INTEGER PK AUTOINCREMENT,
  skill_id    INTEGER NOT NULL REFERENCES skills(id),
  reporter_id INTEGER NOT NULL REFERENCES users(id),
  reason      TEXT NOT NULL CHECK(reason IN ('illegal','porn','violence','fraud','copyright','other')),
  detail      TEXT,
  status      TEXT DEFAULT 'pending' CHECK(status IN ('pending','resolved','dismissed')),
  handled_by  INTEGER REFERENCES users(id),
  handled_at  TEXT,
  created_at  TEXT,
  UNIQUE(reporter_id, skill_id)
)

audit_logs (           -- 管理端所有写操作都落一条
  id          INTEGER PK AUTOINCREMENT,
  admin_id    INTEGER NOT NULL REFERENCES users(id),
  action      TEXT NOT NULL,   -- skill.approve / skill.reject / skill.takedown /
                               -- skill.restore / report.takedown / report.dismiss /
                               -- user.ban / user.unban
  target_type TEXT NOT NULL,   -- skill | user
  target_id   INTEGER NOT NULL,
  note        TEXT,
  created_at  TEXT
)
```

`content_md` 直接存 TEXT，几 KB 而已，不需要对象存储。

> 实现说明：数据库为 **MySQL 8**（InnoDB / utf8mb4 / `utf8mb4_0900_ai_ci`），时间列统一用 `VARCHAR(32)` 存 UTC ISO8601 字符串（`2026-11-15T02:47:28.123Z`，定宽可直接字符串比较排序，也避开数据库时区换算）；`email_codes` 另有 `used_at`、`attempts`，完整 DDL 见 `backend/src/main/resources/schema.sql`，建库脚本见 `backend/sql/init.sql`。

---

## 8. 接口契约

完整字段、示例与错误码见 **[`backend/docs/API.md`](backend/docs/API.md)**；在线调试 `/swagger-ui/index.html`，机器可读 `/v3/api-docs`。

约定：**JSON 字段一律 camelCase**，统一前缀 `/api/v1`，列表统一 `{items,total,page,pageSize,hasMore}`，错误统一 `{"error":{"code","message","details"}}`。

```
# 认证（游客可调用）
POST   /auth/code                     {email, scene: register|login|reset}
POST   /auth/register                 {email, code, nickname}                → 201 Auth
POST   /auth/login/code               {email, code}      # 邮箱不存在 → 404 ACCOUNT_NOT_FOUND
POST   /auth/login/password           {email, password}
POST   /auth/password/reset           {email, code, newPassword}
POST   /auth/logout                   # 需登录
POST   /auth/password                 {newPassword, oldPassword?}  # 需登录

# 用户（需登录）
GET    /users/me                      # 唯一返回自己 email 的接口
PATCH  /users/me                      {nickname}
GET    /users/me/skills?status=
GET    /users/me/favorites

# 技能
GET    /skills?q=&tag=&sort=new|hot&page=&pageSize=   # 游客可调用，无 contentMd
GET    /skills/tags                                   # 游客
GET    /skills/{id}                                   # 未登录 401
POST   /skills                        {contentMd}     # → 201
PUT    /skills/{id}                   {contentMd}
DELETE /skills/{id}                                   # 软删除
GET    /skills/{id}/raw                               # 下载原始 md（text/markdown）
POST   /skills/{id}/use                               # 使用计数（去重）
POST   /skills/{id}/favorite
DELETE /skills/{id}/favorite
POST   /skills/{id}/report            {reason, detail?}   # → 201

# 我的 / 管理端（全部要求 role=admin）
GET    /admin/skills/pending
GET    /admin/skills/taken-down
GET    /admin/skills/{id}
POST   /admin/skills/{id}/review      {action: approve|reject, reason?}
POST   /admin/skills/{id}/takedown    {reason}
POST   /admin/skills/{id}/restore
GET    /admin/reports                 # 按技能聚合
GET    /admin/reports/{skillId}
POST   /admin/reports/{skillId}/handle {action: dismiss|takedown, reason?}
GET    /admin/users
POST   /admin/users/{id}/status       {action: ban|unban, reason?}
GET    /admin/audit-logs

# 元信息
GET    /meta/enums                    # 枚举 + 中文 label
GET    /health
```


---

## 9. MVP 范围

**做**
- 发现、搜索、详情、下载/复制
- 发布（三种导入方式）、收藏
- 我的（我发布的 / 我收藏的）
- 举报
- 管理端：举报列表 + 详情、审核列表 + 详情、详情页下架/恢复按钮
- 登录 / 注册（验证码 + 密码双路径）+ 游客模式
- 详情页登录拦截 + 登录后回跳

**不做**
- 运行技能、任何执行能力
- 安装到指定目录、技能库管理
- 评论 / Q&A / 关注 / 私信
- 付费 / 打赏 / 分成
- 推送通知（审核结果、下架通知都只在页面内可见）
- 工作流组合、可视化编辑器
- 版本历史（覆盖更新即可）

---

## 10. 已确认 / 仍待定

**已确认，不再讨论**

| 项 | 结论 |
|---|---|
| 昵称 | 全局唯一，2–20 字符不含空格，30 天改名冷却 |
| 临时邮箱 | **不做**黑名单 |
| 密码强度 | **不强制**大小写混合，最少 8 位 |
| 游客权限 | 可浏览列表 + 搜索元信息，**点详情才要求登录** |
| 登录方式 | 邮箱验证码 / 邮箱+密码，注册仅验证码 |
| 验证码登录 | 邮箱不存在时**不自动建号**，返回 404 `ACCOUNT_NOT_FOUND` 引导去注册（昵称必须注册时填） |
| 管理端 | 做进 App，「我的」页多两个入口 |
| 发布审核 | 先发后审 + 新作者前 3 个轻量把关 |
| 密码存储 | PBKDF2-SHA256（390000 次迭代），不引入额外依赖 |
| 令牌 | 不透明随机串存 `sessions` 表，30 天，无 refresh token |

**仍待定（已给推荐默认值，不回即采纳）**

1. **头像**：v1 不做上传，用昵称首字 + 固定色板生成。（后端已按此实现 `avatarColor`）
2. **下架 / 审核结果是否推送**：建议 v1 不做，作者进「我发布的」看状态。
3. **「其他」举报理由是否必填说明**：建议必填。（后端已强制，缺说明返回 400 `REPORT_DETAIL_REQUIRED`）
4. **技能是否允许重复**：建议不限制，靠 `use_count` 自然排序。

---

## 11. 实现状态

| 模块 | 状态 | 位置 |
|---|---|---|
| 后端（认证 / 用户 / 技能 / 举报 / 审核） | ✅ 已完成 | `backend/src/main/java/com/skillhub/` |
| 数据库（MySQL 8，8 张表） | ✅ 已完成 | `backend/src/main/resources/schema.sql` + `backend/sql/init.sql` |
| 接口文档（35 个接口 / 30 个业务路径 + `/health` + 错误码表） | ✅ 已完成 | [`backend/docs/API.md`](backend/docs/API.md) |
| OpenAPI / Swagger UI | ✅ 已完成 | `backend/docs/openapi.json` |
| 端到端测试（110 条断言） | ✅ 全绿 | `backend/scripts/smoke_test.py` |
| 交付前审计（文档 ↔ 实现，91 项） | ✅ 全绿 | `backend/scripts/audit_full.py` |
| Android 客户端 | ⬜ 待开发 | — |
