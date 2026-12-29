# SkillHub — 技能共享平台（后端 + Android 客户端）

把「技能」写成一份 Markdown 文件（带 YAML 头部元信息）发出来，别人浏览、下载、拿走用。
只做 **看 → 拿 → 发** 三件事，不运行技能。

- 后端：Java 17 + Spring Boot 3.2.5 + MySQL 8，已完成
- Android 客户端：Kotlin + 原生 View（无 Compose、无三方库），本仓库新增
- 产品需求：见 [`PRD.md`](PRD.md)

> **当前进度 / 新会话接手：先读 [`PROJECT_STATUS.md`](PROJECT_STATUS.md)。**
> 生产环境、账号与密钥位置、部署/回滚命令、已知问题都集中在那里。
> 生产交付物在 `deploy/`（已 gitignore，含 APK/密钥/截图，不要提交）。

## 目录结构

```
PROJECT_STATUS.md            当前状态 / 接手指南（优先读）
backend/                     Spring Boot 后端
  src/main/java/…            业务代码
  docs/API.md                完整接口契约（1092 行，含错误码表）
  sql/init.sql               建库建表
  target/                    构建产物（已 .gitignore）

android-env/                 构建脚本与 Android 工程
  build.cmd / install.cmd    编译 / 装机脚本（Windows）
  project/skillhub/          ★ Android 客户端源码
  project/hello/             空模板工程（脚手架参考）
  gradle-home/ gradle-8.14.3/   本机工具链与依赖缓存，已 .gitignore

docs/
  README.md                  文档总索引
  design/DESIGN.md           视觉与交互设计规格（Design Tokens、12 页地图）
  design/dark-theme/         深色主题方案、原型与真机截图
  design/publish-template/   模板一键插入方案、原型与真机截图
  design/interaction/        点击动效、液态玻璃方案与 HTML 原型
  testing/                   功能测试报告
  design/*.png               基础设计样张（Pillow 生成，mockup.py 可重跑）
  shots/*.png                历史真机截图
  IMPLEMENTATION.md          实现说明：页面↔接口映射、缺陷复盘、已知限制
  DEPLOY.md                  生产部署步骤
  HANDOVER.md                历史交接与重启步骤
  ACCOUNTS.md                演示账号
  seed-demo.sql              演示数据（13 条已上架 + 4 条待审核）

deploy/                      生产交付物（已 .gitignore，含 APK/密钥/截图）
```

## 跑起来

### 1. 后端

```powershell
# 本地开发一键启动（自动设 DEV_MODE=true 与本地数据库账号）
.\backend\start-dev.ps1
```

> 2026-11-20 安全整改后：`DEV_MODE` 默认 false、`DB_PASSWORD` 无默认值，裸 `java -jar` 会启动失败，
> 本地请用 `start-dev.ps1`；生产部署见 [`docs/DEPLOY.md`](docs/DEPLOY.md)（`start-prod.ps1` + `prod.env`）。
> `backend/run.cmd` 是 LF 换行且默认端口 8000，在 `cmd.exe` 下会被错行解析，别用。
> 首次构建：`cd backend; mvn package -DskipTests`（Maven ≥ 3.6.3）。

数据库初始化：`mysql -u root -p < backend/sql/init.sql`。

### 2. Android 客户端

```bash
cd android-env/project/skillhub
# local.properties 里写 sdk.dir=<你的 SDK 路径>
../../build.cmd assembleDebug skillhub
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

客户端默认连 `http://127.0.0.1:8080`，真机调试用 USB 隧道：

```bash
adb reverse tcp:8080 tcp:8080
```

> 真机联调注意：`adb reverse` 依赖存活的 adb server，adb server 重启或 DSH 会话结束后映射会丢失。若 App 提示网络错误、但 `http://127.0.0.1:8080/health` 正常，先执行 `adb reverse --list`；为空就补 `adb reverse tcp:8080 tcp:8080`。详见 `docs/HANDOVER.md` 第 6 节。

> 近期版本：2.0.0 深色主题；2.1.0 发布页模板一键插入；2.1.1 深色系统栏与胶囊磨砂修复；2.1.2 修复切主题后底部选中胶囊错位；2.1.3 深色底部导航配色改版（方案 B）；2.2.0 发现页公告（查看 / 管理员发布）；2.3.0 版本更新检查 + 公告未读红点；2.4.0 公告配图（单图 / 16:9 / 全屏查看）；2.5.0 公告只保留最新一条（发布即覆盖）；2.6.0 详情页 Markdown 增强（GFM 表格、代码高亮与复制、行内链接与排版）；2.7.0 代码块内置 JetBrains Mono + 修复管理员改名被冷却误拦。完整版本记录见 [`PROJECT_STATUS.md`](PROJECT_STATUS.md)。

### 3. 演示账号

| 账号 | 密码 | 说明 |
| --- | --- | --- |
| `admin@skillhub.local` | `Admin12345` | 管理员，能进管理端（审核 / 举报 / 下架） |
| `demo@skillhub.local` | `Demo12345` | 小林，老作者，7 条已上架 + 3 条待审核 |
| `zhangwei@skillhub.local` | `Zhang12345` | 张伟，3 条已上架 |
| `linshu@skillhub.local` | `Lin12345` | 林舒，0 条作品 + 4 条收藏 |
| `chenmo@skillhub.local` | `Chen12345` | 陈默，1 条待审核 + 2 条收藏 |

开发模式（`DEV_MODE=true`）下请求验证码会直接返回 `debugCode`，登录页会自动填入。

## 生产环境

- 后端：`http://47.107.157.158:8080`（2026-12-27 迁移到新服务器），`/health` 正常。
- Android：`deploy/SkillHub-2.8.0-release.apk`（2.8.0，内置新服务器地址；旧版 2.7.0 及更早版本已无法连接新服务器，需安装此包覆盖升级）。
- 服务器、部署、备份、账号位置：见 [`PROJECT_STATUS.md`](PROJECT_STATUS.md) 和 `deploy/交付说明.md`。

## 设计要点

- 浅灰底 `#F4F5F7` + 纯白 18dp 圆角卡片，不用阴影，靠 1dp `#E2E5EB` 描边分层
- 主色靛蓝 `#4F46E5`（绿色留给「已上架 / 成功」状态）
- 底部悬浮 180×58dp 白色胶囊导航（发现 / 我的）+ 58dp 靛蓝 FAB（发布）
- 顶栏 30sp 超粗标题 + 42dp 圆形图标按钮；⋮ 是下拉浮层（PopupWindow），不是弹窗
- 弹窗统一走自研 `ui/Dialog.kt`（22dp 圆角、危险操作红色胶囊）

详见 [`docs/design/DESIGN.md`](docs/design/DESIGN.md)。

## 已知限制

- 带输入框的高弹窗在键盘弹起时底部按钮会被遮挡（先按返回键收键盘再提交）
- Markdown 渲染支持标题 / 列表 / 引用 / 代码块 / 行内粗体与代码，不支持表格和图片
- 管理端暂无独立审计日志页面；封禁/解封会写入 `audit_logs`，人员管理首版不做搜索和筛选
