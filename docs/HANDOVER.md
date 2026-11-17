# 交接 / 继续开发指南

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
2. **管理端剩余两块**：后端已有 `GET /admin/users`、`POST /admin/users/{id}/status`、`GET /admin/audit-logs`，前端还没做页面（用户封禁 / 操作日志）。
3. **Markdown 增强**：目前支持标题/段落/列表/引用/代码块/粗体/行内代码，**没有表格、图片、链接**。技能内容里出现表格会退化成纯文本。
4. **发布页体积**：编辑器是纯 `EditText`，长文档（>50KB）滚动会卡，可以考虑分片渲染或预览模式。
5. **构建优化**：还没配 release 签名、没开 R8、APK 没瘦身（现在 6.9 MB 全 debug）。
6. **测试**：目前零单测/零 UI 测试，登录与发布这两条链路值得补。
7. `PRD.md` 里 Android 客户端仍标着「⬜ 待开发」，完工后记得更新。

## 5. 未提交的改动（下次开工先看这里）

`git status` 现在有 4 项改动，**都还没 commit**（远端停在 `0575597`）：

| 文件 | 内容 |
| --- | --- |
| `DetailActivity.kt` | 修「下载 md」右端被裁：底栏三个子项写死宽度加起来 326dp > 屏宽可用 320dp，改成 wrap_content + 内边距 |
| `md/Markdown.kt` | 修行内加粗：原来只加 span 不去掉 `**`，正文里会露出星号 |
| `docs/IMPLEMENTATION.md` | 7.1 变更记录（含「透明顶栏试过又回退」） |
| `docs/shots/detail.png` | 最新详情页截图 |

数据层：`docs/seed-demo.sql`（2026-11-18 由 mysqldump 重新生成，13 条 published + 4 条 pending）；演示账号见 `docs/ACCOUNTS.md`（5 个账号，密码都是 `Xxxx12345` 形式）。
