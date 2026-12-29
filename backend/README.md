# SkillHub 后端

md 技能共享平台的 API 服务。Java 17 + Spring Boot 3.2.5 + MySQL 8（JdbcTemplate 原生 SQL，无 ORM）。

Android 端请看 **[docs/API.md](docs/API.md)**（38 个接口 / 32 个业务路径、错误码表、DTO 字段、客户端流程）。

---

## 环境要求

| 组件 | 版本 | 本机路径 |
| --- | --- | --- |
| JDK | 17+ | `D:\an2\Installation Package\JDK` |
| Maven | 3.5+（3.5.0 实测可用） | `D:\an2\Document\apache-maven-3.5.0-bin\apache-maven-3.5.0\bin\mvn.cmd` |
| MySQL | 8.0（8.0.26 实测可用） | `D:\an2\Installation Package\mysql-8.0.26-winx64` |

表结构由应用启动时的 `schema.sql` 自动创建（可重复执行），只需先建库和账号。

---

## 首次初始化数据库

用 root 执行一次（建库 + 应用专用账号，只给 `skillhub` 库的权限）：

```bash
mysql -u root -p < sql/init.sql
```

默认账号：`skillhub / skillhub2026`，库 `skillhub`（`utf8mb4` / `utf8mb4_0900_ai_ci`）。
换库名或账号时，改 `application.yml` 的 `spring.datasource.*` 或设环境变量 `DB_URL` / `DB_USER` / `DB_PASSWORD`。

---

## 构建与启动

```bash
cd backend

# 构建（约 5s，生成 target/skillhub-backend.jar）
mvn -B -DskipTests package

# 启动
java -jar target/skillhub-backend.jar --server.port=8000
```

带演示数据启动（库为空时写入 2 个账号 + 4 条技能）：

```bash
SEED_ENABLED=true java -jar target/skillhub-backend.jar --server.port=8000
```

Windows 可以用现成的脚本（读 `DB_USER` / `DB_PASSWORD` 环境变量，默认连本机 `skillhub` 库）：

```powershell
$env:SEED_ENABLED="true"
.\run.cmd 8000
```

启动后：

- 健康检查 <http://127.0.0.1:8000/health>
- Swagger UI <http://127.0.0.1:8000/swagger-ui/index.html>
- OpenAPI JSON <http://127.0.0.1:8000/v3/api-docs>
- 枚举字典 <http://127.0.0.1:8000/api/v1/meta/enums>

> **Windows 提醒**：重新 `mvn package` 前先结束正在运行的 `java` 进程，否则 jar 被占用会构建失败。

---

## 配置

全部可用环境变量覆盖（默认值见 `application.yml`）：

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `PORT` | `8000` | 监听端口 |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3306/skillhub?…` | JDBC 连接串（含 `createDatabaseIfNotExist=true`） |
| `DB_USER` | `skillhub` | 数据库账号 |
| `DB_PASSWORD` | `skillhub2026` | 数据库密码 |
| `DEV_MODE` | `true` | `true` 时验证码响应返回 `debugCode`，且视为发送成功 |
| `SEED_ENABLED` | `false` | `true` 且 `users` 为空时写入演示数据 |
| `SMTP_HOST` / `SMTP_PORT` / `SMTP_USER` / `SMTP_PASSWORD` / `SMTP_FROM` / `SMTP_SSL` | 空 / 465 / 空 / 空 / 空 / `true` | 不配则验证码只打日志 |
| `CORS_ORIGINS` | `*` | 逗号分隔 |
| `TOKEN_TTL_DAYS` | `30` | 登录有效期 |
| `CODE_TTL_MINUTES` | `10` | 验证码有效期 |
| `CODE_INTERVAL_SECONDS` | `60` | 同邮箱发送间隔 |
| `CODE_DAILY_LIMIT` | `10` | 同邮箱每日上限 |
| `CODE_MAX_ATTEMPTS` | `5` | 验证码最多试错次数 |
| `PASSWORD_MAX_FAILS` | `5` | 密码连续错误锁定阈值 |
| `PASSWORD_LOCK_MINUTES` | `15` | 锁定时长 |
| `NICKNAME_COOLDOWN_DAYS` | `30` | 昵称改名冷却（管理员不受限） |
| `TRUSTED_AUTHOR_THRESHOLD` | `3` | 信任作者阈值（已上架技能数） |
| `CODE_PEPPER` | `skillhub-dev-pepper` | 验证码哈希用盐，**生产必须改** |
| `DOWNLOAD_DIR` | `static` | APK 等安装包目录，映射到 `GET /download/**`（空值不注册；生产为 `/opt/skillhub/static`） |

**生产部署务必**：`DEV_MODE=false`、`SEED_ENABLED=false`、自定义 `CODE_PEPPER`、配置 SMTP、`CORS_ORIGINS` 收敛到实际域名。

---

## 演示账号

`SEED_ENABLED=true` 且数据库为空时创建：

| 角色 | 邮箱 | 密码 | 昵称 |
| --- | --- | --- | --- |
| 管理员 | `admin@skillhub.local` | `Admin12345` | 管理员 |
| 普通用户 | `demo@skillhub.local` | `Demo12345` | 小林 |

技能：会议纪要整理 v1.0.0（已上架）、代码审查助手 v1.2.0（已上架）、旅行行程规划 v1.0.0（待审核）、英语邮件润色 v1.1.0（待审核）。

---

## 测试

端到端冒烟脚本，纯 Python 标准库（无需 pip 安装），覆盖 110 条断言：

```bash
# 1) 清库（本地测试，会删掉 skillhub 库）
mysql -u root -p < sql/reset.sql

# 2) 起一个干净的测试实例（应用会自动重建 8 张表 + 演示数据）
SEED_ENABLED=true java -jar target/skillhub-backend.jar --server.port=8011

# 3) 另开终端跑用例
python scripts/smoke_test.py http://127.0.0.1:8011
```

输出 `通过 110 项，失败 0 项` 即通过。脚本自带注册随机邮箱，可反复执行；断言依赖演示账号，务必开启 `SEED_ENABLED`。

### 交付前审计（文档 ↔ 实现一致性）

`scripts/audit_full.py` 是纯标准库的核对脚本，检查 **文档与实现是否一致**，不是重复跑功能：

| 组 | 检查内容 |
| --- | --- |
| A | `docs/API.md` 列出的接口 ↔ `/v3/api-docs` 实际注册的接口，双向无差（`/health` 不计入） |
| B | 文档错误码表 ↔ 源码里所有 `ApiException` 抛出的 code，双向无差 |
| C | `GET /api/v1/meta/enums` ↔ 文档「固定取值」表（每组都要有中文 label） |
| D | 文档 DTO 字段表 ↔ 真实响应 JSON 的 key 集合（含 `SkillDetail`/`SkillAdminDetail` 的继承字段） |
| E | PRD 关键行为：作者两档、驳回重提、下架/恢复、下载头、去重计数、游客搜索限制、权限、密码锁定、验证码日限 |

```bash
# 建议用独立库跑，避免污染演示数据
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS skillhub_verify DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci; GRANT ALL PRIVILEGES ON skillhub_verify.* TO 'skillhub'@'localhost';"
SEED_ENABLED=true CODE_INTERVAL_SECONDS=1 CODE_DAILY_LIMIT=3 \
  DB_URL='jdbc:mysql://127.0.0.1:3306/skillhub_verify?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true' \
  java -jar target/skillhub-backend.jar --server.port=8011

python scripts/audit_full.py http://127.0.0.1:8011
```

当前基线：**91 项全绿**（35 个接口 / 30 个业务路径 + `/health`、33 个错误码、8 组枚举、8 个 DTO）。2.2.0 新增公告接口与 `Announcement` DTO 后需重跑确认新基线。注意 `CODE_INTERVAL_SECONDS=1` 与 `CODE_DAILY_LIMIT=3` 只在测试实例上这么调小，生产请用默认值。

PowerShell 下中文输出乱码时先：

```powershell
[Console]::OutputEncoding = [Text.Encoding]::UTF8
$env:PYTHONIOENCODING='utf-8'
```

---

## 目录结构

```
backend/
├── pom.xml
├── run.cmd                          Windows 启动脚本
├── sql/init.sql                     建库 + 应用账号（root 执行一次）
├── sql/reset.sql                    清库重建（本地测试）
├── scripts/smoke_test.py            端到端用例（110 断言）
├── scripts/audit_full.py            交付前审计（文档 ↔ 实现，91 项）
├── docs/API.md                      Android 接口文档
├── docs/openapi.json                OpenAPI 描述
└── src/main/
    ├── resources/
    │   ├── application.yml
    │   └── schema.sql               8 张表 + 索引（MySQL 8 方言）
    └── java/com/skillhub/
        ├── SkillHubApplication.java
        ├── config/                  AppProperties、WebConfig、DemoDataSeeder
        ├── auth/                    Auth 注解、CurrentUser、拦截器、参数解析器、TokenService、PasswordHasher
        ├── security/                Codes（验证码哈希）、Avatars（头像色）
        ├── skill/                   SkillFile（frontmatter 解析/校验/渲染）
        ├── repo/                    Users、EmailCodes、Skills、Reports、Audits（JdbcTemplate）
        ├── service/                 Auth、User、Skill、Admin、Assembler、Mail
        ├── web/                     控制器、DTO、请求体、异常处理、分页
        └── util/                    Times、Jsons、Paging、Sql（自增主键）
```

---

## 设计要点

- **无 ORM**：`JdbcTemplate` + 手写 SQL，SQL 全在 `repo/` 里，便于剖析和改方言。
- **自增主键**：`util/Sql.insert` 用 `GeneratedKeyHolder` 取回 id。**不要写 `SELECT LAST_INSERT_ID()`**——连接来自 Hikari 池，第二条语句可能落到另一个连接上，拿到的 id 会错。
- **MySQL 方言要点**：计数下限用 `GREATEST(x, 0)`（`MAX` 在 MySQL 是聚合函数）；插入去重用 `INSERT IGNORE`；`LIKE` 默认转义符就是反斜杠，不用写 `ESCAPE`。
- **不透明 token**：随机串存 `sessions` 表，可即时吊销（登出、改密、封禁），不用 JWT。
- **密码**：PBKDF2-HMAC-SHA256，390000 次迭代，`algorithm$iterations$saltHex$hashHex`，常量时间比较。
- **时间**：统一 UTC ISO8601 毫秒 Z 字符串存 `VARCHAR(32)`，定宽可直接按字符串比较排序，避开 MySQL 时区换算。
- **邮箱隔离**：对外 DTO `PublicUser` 结构上不含 `email`，只有 `GET /users/me` 与管理员接口返回邮箱。
- **状态机**：`pending → published → taken_down`，`pending → rejected`，删除为软删 `deleted`。
- **信任作者**：已上架技能数 ≥ 3 时发布直接 `published`，否则进 `pending`；管理员发布直接上架。
- **中文搜索**：`LIKE` 匹配（不用 MySQL 全文索引，`ngram` 分词对短词不友好）；游客只搜名称/描述/标签，登录后才搜正文。
