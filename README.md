# SkillHub — 技能共享平台（后端 + Android 客户端）

把「技能」写成一份 Markdown 文件（带 YAML 头部元信息）发出来，别人浏览、下载、拿走用。
只做 **看 → 拿 → 发** 三件事，不运行技能。

- 后端：Java 17 + Spring Boot 3.2.5 + MySQL 8，已完成
- Android 客户端：Kotlin + 原生 View（无 Compose、无三方库），本仓库新增
- 产品需求：见 [`PRD.md`](PRD.md)

## 目录结构

```
backend/                     Spring Boot 后端
  src/main/java/…            业务代码
  docs/API.md                完整接口契约（1092 行，含错误码表）
  sql/init.sql               建库建表
  target/                    构建产物（已 .gitignore）

android-env/                 构建脚本与 Android 工程
  build.cmd / install.cmd    编译 / 装机脚本（Windows）
  project/skillhub/          ★ Android 客户端源码
  project/hello/             空模板工程（脚手架参考）
  gradle-home/ gradle-8.14.3/ dist/   本机工具链，1.1GB，已 .gitignore

docs/
  design/DESIGN.md           视觉与交互设计规格（Design Tokens、12 页地图）
  design/*.png               设计样张（Pillow 生成，mockup.py 可重跑）
  shots/*.png                真机截图（25+ 张，逐页验证记录）
  IMPLEMENTATION.md          实现说明：页面↔接口映射、缺陷复盘、已知限制
  HANDOVER.md                交接与重启步骤
  ACCOUNTS.md                演示账号
  seed-demo.sql              演示数据（13 条已上架 + 4 条待审核）
```

## 跑起来

### 1. 后端

```bash
# 环境变量
DB_USER=skillhub
DB_PASSWORD=skillhub2026

java -jar backend/target/skillhub-backend.jar --server.port=8080
```

> `backend/run.cmd` 是 LF 换行且默认端口 8000，在 `cmd.exe` 下会被错行解析；命令行直接用上面的 `java -jar`。
> 首次构建：`cd backend && ./mvnw package -DskipTests`（或 `mvn package`）。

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

App 内「我的 → 设置 → 后端地址」也可以改。

### 3. 演示账号

| 账号 | 密码 | 说明 |
| --- | --- | --- |
| `admin@skillhub.local` | `Admin12345` | 管理员，能进管理端（审核 / 举报 / 下架） |
| `demo@skillhub.local` | `Demo12345` | 小林，老作者，7 条已上架 + 3 条待审核 |
| `zhangwei@skillhub.local` | `Zhang12345` | 张伟，3 条已上架 |
| `linshu@skillhub.local` | `Lin12345` | 林舒，0 条作品 + 4 条收藏 |
| `chenmo@skillhub.local` | `Chen12345` | 陈默，1 条待审核 + 2 条收藏 |

开发模式（`DEV_MODE=true`）下请求验证码会直接返回 `debugCode`，登录页会自动填入。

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
- 管理端未做用户封禁与审计日志页面（后端接口已有）
