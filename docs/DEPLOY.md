# SkillHub 部署指南（生产上线）

> 2026-11-20 部署前安全整改后的上线步骤。后端 Java 17 + Spring Boot 3.2.5 + MySQL 8。

## 0. 本次整改改了什么（默认值变化，先读）

| 项 | 旧默认 | 新默认 | 影响 |
| --- | --- | --- | --- |
| `DEV_MODE` | true | **false** | 验证码不再走接口返回；本地联调要显式设 true（用 `start-dev.ps1`） |
| `DB_PASSWORD` | skillhub2026 | **无默认，必填** | 不设环境变量启动直接失败 |
| `CODE_PEPPER` | skillhub-dev-pepper | 空（生产必填） | 生产务必注入随机长字符串 |
| `PORT` | 8000 | 8080 | 与客户端默认地址一致 |
| springdoc 文档页 | 开 | **关** | `/swagger-ui.html`、`/v3/api-docs` 默认 404 |
| `/health` | 固定返回 ok | **探测数据库** | 数据库挂了返回 503，可直接做探活 |
| 客户端默认地址 | 写死 127.0.0.1 | 构建参数注入 | 发布包用 `-PbackendUrl=` 指定服务器地址 |
| `sql/init.sql` | 写死弱密码 | CHANGE_ME 占位符 | 执行前必须替换 |

## 1. 服务器准备

- JDK 17、MySQL 8
- 把 `backend/sql/init.sql` 中两处 `CHANGE_ME_STRONG_PASSWORD` 替换为强密码后执行：
  `mysql -u root -p < init.sql`
- 应用与 MySQL 不同机时：改 init.sql 里账号 host 为应用服务器 IP，`DB_URL` 开启 SSL
  （`useSSL=true&requireSSL=true`，去掉 `allowPublicKeyRetrieval`），MySQL 端口只对应用服务器开放
- 复制 `backend/prod.env.example` 为 `backend/prod.env`，填写全部必填项：
  - `DB_PASSWORD`：与 init.sql 一致
  - `CODE_PEPPER`：`openssl rand -hex 32` 生成
  - `SMTP_*`：真实发信邮箱（不配则注册/验证码登录/找回密码不可用）
- **不要迁移本地开发库**：里面有 Admin12345 等弱密码演示账号。生产保持 `SEED_ENABLED=false`；
  管理员账号上线后单独创建并设强密码

## 2. 构建与启动

```bash
# 构建（Maven ≥ 3.6.3，本机可用 IDE 自带 3.9.6）
cd backend
mvn package          # 先跑测试；全绿后产物在 target/skillhub-backend.jar

# Windows 服务器
.\start-prod.ps1     # 自动加载 prod.env 并校验必填项

# Linux 服务器（推荐 systemd）
# /etc/systemd/system/skillhub.service
#   [Service]
#   EnvironmentFile=/opt/skillhub/prod.env
#   ExecStart=/usr/bin/java -jar /opt/skillhub/skillhub-backend.jar
#   Restart=on-failure
# 日志：LOG_FILE 落盘或 journalctl 收集
```

启动后验证：`curl http://127.0.0.1:8080/health` 应返回 `{"ok":true,...,"db":"ok"}`。

## 3. HTTPS 反向代理（必须）

客户端密码与令牌目前走 HTTP 明文。用 Nginx 反代 + 证书：

```nginx
server {
    listen 443 ssl;
    server_name 你的域名;
    ssl_certificate     /etc/nginx/cert.pem;
    ssl_certificate_key /etc/nginx/key.pem;

    # 按 IP 限流，防撞库/刷接口
    limit_req_zone $binary_remote_addr zone=api:10m rate=20r/s;

    location / {
        limit_req zone=api burst=40 nodelay;
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

- 8080 端口不要对公网开放，只允许 Nginx 本机访问
- 上线后把客户端 Manifest 的 `usesCleartextTraffic` 改为 false（确认全部走 https 后）

## 4. Android 发布包

```powershell
cd D:\an\dsh-data\skill-project\android-env
# 默认地址在打包时注入（debug 不传参数仍是 127.0.0.1，配合 adb reverse 联调）
.\build.cmd "assembleRelease -PbackendUrl=https://你的域名" skillhub
```

- release 签名已配置：keystore/alias/口令见 `deploy/RELEASE-KEY.txt`，构建 `assembleRelease` 时自动签名（需 `keystore.properties`）。
- 1.0.2 起 release 固定使用构建时注入的 `-PbackendUrl`，忽略 SharedPreferences 里的旧覆盖值；debug 包仍可在设置页临时改地址。
- 1.0.5 起管理员设置页增加“人员管理”，可查看全部用户并封禁/解封；举报详情增加“作者风控”，按不同技能去重统计 resolved 举报，满 3 次可快捷封禁。
- 1.0.6 起被封禁账号的旧 token 请求受保护接口会返回 403 `ACCOUNT_BANNED`，客户端清票后进入专用提示页；页面显示管理员邮箱 `2630307115@qq.com`，支持复制，登录/验证码/重置密码失败提示也统一带该邮箱。
- 1.0.7 起详情页新增“联系作者”（仅登录、已上架、非作者、作者开启允许联系时显示），设置页新增“允许联系”开关和“联系管理员”；后端新增 `users.contactable` 字段与 `GET /api/v1/skills/{id}/author-contact`、`GET /api/v1/support/contact`、`PATCH /api/v1/users/me/contactable`。已有库升级需执行一次 `ALTER TABLE users ADD COLUMN contactable TINYINT(1) NOT NULL DEFAULT 1`。

## 5. 上线后检查（15 分钟观察期）

- `/health` 持续 200；错误日志无异常堆栈
- 真机走一遍：注册（收真实验证码邮件）→ 登录 → 发布 → 审核
- 确认 `/v3/api-docs` 返回 404（文档已关）
- 确认验证码接口响应里 **没有** debugCode 字段

## 6. 回滚

- 每次发布保留上一版 jar（按 git tag 命名，如 skillhub-backend-v3.jar）
- 回滚 = 换回旧 jar 重启；schema.sql 幂等且只加不减，数据库无需回滚
- 出问题先看 `/health` 的 db 字段和日志，再决定回滚还是修复