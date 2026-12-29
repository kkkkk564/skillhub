# 交接 / 继续开发指南

> **历史文档（2026-11-17）。最新状态、生产部署和接手步骤请先读 [`../PROJECT_STATUS.md`](../PROJECT_STATUS.md)。**

> 更新时间：2026-11-17 01:50。当前进度：Android 客户端 P0+P1+P2 全部页面完成，真机（OPPO PHQ110）自测通过；2026-11-16/17 又做了一轮 UI 精简（去分类标签、去排序、去红点、圆角弹窗、⋮ 下拉浮层、去阴影），并试做过「全屏+透明顶栏」后**按要求整体回退**。

---

## 1. 现在是什么状态

- 工程：`android-env\project\skillhub`（Gradle 8.14.3 + AGP 8.13.2 + Kotlin 2.2.21，compileSdk 34 / minSdk 24）
- 产物：`android-env\project\skillhub\app\build\outputs\apk\debug\app-debug.apk`（约 6.9 MB）
- 已实现页面：发现（列表按最新排序/分页）、搜索、详情（Markdown 渲染、收藏、复制、下载 md、举报）、发布/编辑、我的（我发布的/我收藏的/管理端统计）、登录注册（验证码/密码/找回）、设置（昵称/改密/后端地址/退出）、管理端（待审核/已下架/举报 + 审核详情 + 举报处理）
- 自研 UI 组件：`ui\UI.kt`（颜色/尺寸/文本工具）、`ui\Icons.kt`（矢量图标手绘）、`ui\Widgets.kt`（卡片/胶囊导航/FAB/状态徽章）、`ui\Dialog.kt`（22dp 圆角弹窗）、`ui\Dropdown.kt`（⋮ 下拉浮层）、`md\Markdown.kt`（Markdown 子集渲染）
- 文档：`docs\design\DESIGN.md`（设计规格）、`docs\IMPLEMENTATION.md`（实现说明 + 16 条缺陷表）、`docs\HANDOVER.md`（本文件）
- 截图：`docs\shots\` 下 20 张真机截图（含 8 种弹窗形态、2 处下拉浮层）

## 2. 明天怎么把环境跑起来

```powershell
# ① 后端（backend\run.cmd 是 LF 换行 + 默认 8000，别直接用）
cd D:\an\dsh-data\skill-project
$env:DB_USER='skillhub'; $env:DB_PASSWORD='skillhub2026'
java -jar 'backend\target\skillhub-backend.jar' --server.port=8080

# ② 手机端口反向代理（真机访问 127.0.0.1:8080 靠这条）
D:\Androidsdk\platform-tools\adb.exe reverse tcp:8080 tcp:8080

# ③ 编译 + 装机
cd D:\an\dsh-data\skill-project\android-env
.\build.cmd assembleDebug skillhub
adb install -r project\skillhub\app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.skillhub.app/.MainActivity
```

演示账号：`admin@skillhub.local` / `Admin12345`、`demo@skillhub.local` / `Demo12345`。

## 3. 设备操作备忘（踩过的坑）

- 手机经常自动锁屏：截到 1.9 MB 的纯壁纸就是锁屏。每次操作前先 `input keyevent KEYCODE_WAKEUP` + `wm dismiss-keyguard`。
- `input text` 只能打 ASCII，中文打不进去；`%s` 表示空格，`---` 会被当参数报错。
- 默认输入法是中文输入法，`input text` 会进候选区 → 需要先 `ime disable com.tencent.wetype/.plugin.hld.WxHldService`（跑完记得 `ime enable`）。
- `uiautomator dump` 的底栏节点 y 比实际渲染低约 90px，点底栏用截图目测坐标，别信 dump。

## 4. 接下来可以做的（按优先级）

1. ~~下拉刷新~~ 做过又按需求**回退**（右上角 ⋮ 菜单里已有「刷新列表」）。
2. **管理端剩余一块**：1.0.5 已做用户封禁/解封与人员管理页；`GET /admin/audit-logs` 已有后端接口，前端尚未做独立操作日志页面。
3. **Markdown 增强**：目前支持标题/段落/列表/引用/代码块/粗体/行内代码，**没有表格、图片、链接**。技能内容里出现表格会退化成纯文本。
4. **发布页体积**：编辑器是纯 `EditText`，长文档（>50KB）滚动会卡，可以考虑分片渲染或预览模式。
5. **构建优化**：还没配 release 签名、没开 R8、APK 没瘦身（现在 6.9 MB 全 debug）。
6. **测试**：目前零单测/零 UI 测试，登录与发布这两条链路值得补。
7. `PRD.md` 里 Android 客户端仍标着「⬜ 待开发」，完工后记得更新。

## 5. 当前版本与改动（下次开工先看这里）

v3 已提交并推送：tag `v3`（远端 `origin/main` 已同步）。该段为历史状态；当前工作区是否有未提交改动，以 `git status` 和 `PROJECT_STATUS.md` 为准。

v3 主要改动：

| 文件 | 内容 |
| --- | --- |
| `MainActivity.kt` | 底部「发现 / 我的」双向 fade-through 切换、FAB 进退、预构建「我的」页与绘制缓存优化 |
| `ui/Widgets.kt` | `NavPill` 改为原地渐变选中色，不再点击重建子 View |
| `AdminActivity.kt` | 管理端刷新按钮的旋转 / 压暗 / 淡入动效，含最短展示时间与失败回退 |
| `README.md` / `docs/HANDOVER.md` | 真机 `adb reverse` 失效的排查记录 |

数据层：`docs/seed-demo.sql`（2026-11-18 由 mysqldump 重新生成，13 条 published + 4 条 pending）；演示账号见 `docs/ACCOUNTS.md`（5 个账号，密码都是 `Xxxx12345` 形式）。

## 6. 真机联调：`adb reverse` 会随 adb server 消失（2026-11-18 踩坑）

**现象**：App 一直提示「网络不太好，稍后再试」，「我的」页数据空白；但电脑上 `http://127.0.0.1:8080/health` 正常、MySQL 也正常，很容易误判成接口或登录问题。

**根因**：Android 客户端默认访问 `http://127.0.0.1:8080`，依赖 `adb reverse tcp:8080 tcp:8080` 把手机端口转到电脑。这个映射挂在 adb server 上；DSH 每条命令结束会回收 adb server，映射随之丢失。此时手机访问 `127.0.0.1:8080` 没有监听，所有请求都会失败。

**处理**：
1. 先让 adb server 常驻（不要加 `-a`，避免把 5037 暴露到局域网）：`adb nodaemon server`
2. 另开终端补映射：`adb reverse tcp:8080 tcp:8080`
3. 验证：`adb reverse --list` 必须看到 `UsbFfs tcp:8080 tcp:8080`
4. 重启 App 或刷新页面。

**排查顺序**：先 `adb devices` + `adb reverse --list`，再看 `http://127.0.0.1:8080/health`；不要在 reverse 为空时怀疑后端。

**会再次触发的情况**：USB 重插、adb server 重启、DSH 会话或后台任务结束。
