# SkillHub Android 客户端 · 实现说明

> 版本 v1.0.0 · 2026-11-15 · 真机（OPPO PHQ110 / Android 14）实测通过
> 设计文档见 [DESIGN.md](design/DESIGN.md)，设计样张见 [design-sheet.png](design/design-sheet.png)

---

## 1. 交付物

| 类型 | 路径 |
|---|---|
| 源码工程 | `android-env/project/skillhub/`（独立 Gradle 工程，不动 hello 模板） |
| 可直接安装的 APK | `android-env/project/skillhub/app/build/outputs/apk/debug/app-debug.apk`（约 6.0 MB） |
| 设计规格 | `docs/design/DESIGN.md` |
| 设计样张（Pillow 生成，1080×2400） | `docs/design/screen-feed.png`、`screen-detail.png`、`screen-publish.png`、`screen-mine.png`、`design-sheet.png` |
| 真机截图（1080×2412） | `docs/shots/`（feed / detail / publish / mine / settings / login / search / admin-list / admin-detail / admin-reports / admin-report-detail / dialog-menu / dialog-confirm / dialog-report / dialog-logout / dialog-input / dialog-preview / dialog-reason / dropdown / dropdown-detail） |

---

## 2. 跑起来（4 步）

```powershell
# 1) 起后端（8080）。不要用 backend\run.cmd —— 它是 LF 换行，cmd.exe 会解析错行；
#    且它默认端口是 8000。
cd D:\an\dsh-data\skill-project
$env:DB_USER='skillhub'; $env:DB_PASSWORD='skillhub2026'
java -jar backend\target\skillhub-backend.jar --server.port=8080

# 2) 让手机能访问电脑的 8080
D:\Androidsdk\platform-tools\adb.exe reverse tcp:8080 tcp:8080

# 3) 装 App
adb install -r android-env\project\skillhub\app\build\outputs\apk\debug\app-debug.apk

# 4) 重新构建（改代码后）
cd android-env; .\build.cmd assembleDebug skillhub
```

App 内默认后端地址是 `http://127.0.0.1:8080`，可在 **我的 → 齿轮 → 后端地址** 改成局域网 IP（换 WiFi 时不用重装）。

**演示账号**

| 账号 | 密码 | 身份 |
|---|---|---|
| `admin@skillhub.local` | `Admin12345` | 管理员（可见管理端） |
| `demo@skillhub.local` | `Demo12345` | 普通作者「小林」 |

后端 `DEV_MODE=true` 时 `POST /auth/code` 会返回 `debugCode`，登录页**自动填入验证码**——输入邮箱后直接点登录即可，不用去收邮件。

---

## 3. 页面清单与接口映射

| 页面 | 关键交互 | 接口 |
|---|---|---|
| **发现**（一级） | 固定按最新排序（无排序入口）、滚动到底自动翻页、顶栏刷新 | `GET /skills?sort=new` |
| **搜索** | 350ms 防抖搜索、最近搜索历史、清空 | `GET /skills?q=` |
| **详情** | Markdown 渲染、收藏、复制全文、下载 md、举报、作者可编辑/删除、管理员可下架 | `GET /skills/{id}`、`POST\|DELETE /favorite`、`POST /use`、`GET /{id}/raw`、`POST /{id}/report`、`DELETE /{id}` |
| **发布 / 编辑**（FAB） | 整篇 md 编辑器（front matter 带 name/description/version）、草稿自动保存、本地解析预览 | `POST /skills`、`PUT /skills/{id}` |
| **登录 / 注册 / 忘记密码** | 验证码登录 / 密码登录分段切换、60s 倒计时、debugCode 自动填 | `POST /auth/code`、`/auth/login/code`、`/auth/login/password`、`/auth/register`、`/auth/password/reset` |
| **我的**（一级） | 头像昵称邮箱、管理员统计卡（待审核/举报数）、我发布的 / 我收藏的 | `GET /users/me`、`/users/me/skills`、`/users/me/favorites` |
| **设置** | 改昵称（含冷却提示）、改密码、改后端地址、退出登录 | `PATCH /users/me`、`POST /auth/password`、`POST /auth/logout` |
| **管理端列表** | 三 tab：待审核 / 已下架 / 举报，点卡片进详情 | `GET /admin/skills/pending`、`/admin/skills/taken-down`、`/admin/reports` |
| **管理端详情** | 通过 / 驳回（填原因）/ 下架（填原因）/ 恢复上架 / 忽略举报 | `POST /admin/skills/{id}/review`、`/takedown`、`/restore`、`/admin/reports/{skillId}/handle` |

导航只有 **发现 / 我的** 两项（悬浮白胶囊），**发布** 用右下主色 FAB 承载 —— 正好覆盖 PRD 的三个一级目的地。

---

## 4. 设计还原

参考图（安卓「通知」页）的骨架被 1:1 保留：

| 参考图元素 | 本项目 |
|---|---|
| 浅灰 `#F4F5F7` 底 + 纯白卡片、无描边无阴影 | 同 |
| 18dp 大圆角卡片、间距 11dp | 同 |
| 左侧 30sp 超粗大标题 | 同（详情/发布等页内标题降到 26sp） |
| 右侧 42dp 浅灰圆形图标按钮 | 发现页 2 个（搜索/更多），详情页 3 个（返回/收藏/更多） |
| 卡片 = 图标 + 标题 + 日期 → 细分割线 → 正文 | 技能名首字色块 + 技能名 + `v1.2.0` + 相对时间 → 分割线 → 描述 3 行 → 「作者 · N 次使用」 |
| 底部悬浮白色胶囊（图标 + 11sp 文字） | 「发现 / 我的」 |
| 右下绿色圆形 FAB | 改 58dp、主色靛蓝 `#4F46E5` 的 `+` = 发布；与居中胶囊（180×58）留 12dp 间隙 |

**品牌色为什么是靛蓝 `#4F46E5`**：绿色 `#22C55E` 已经被「已上架 / 成功」状态语义占用了，主色再用绿会和状态徽章打架；靛蓝是开发者工具类产品的常见主色，和 10 色头像板里的 `#6C6CE5` 同族但不冲突。

状态徽章：`已上架` 绿底绿字 · `待审核` 琥珀 · `未通过` / `已下架` 红/灰。

---

## 5. 技术选型（零新增第三方依赖）

Gradle 缓存里只有 `core-ktx / appcompat / material / recyclerview / constraintlayout / lifecycle-runtime-ktx 2.6.2 / kotlinx-coroutines 1.6.4`——**没有 Compose、没有 OkHttp、没有 Gson、没有 Markwon**。所以：

- **纯 View + 代码建界面**：`ui/UI.kt`（dp、色板、`tv()`、`lp()`、圆角背景）、`ui/Icons.kt`（24×24 网格手绘矢量图标，含搜索/排序/更多/返回/收藏/复制/举报/下载/齿轮/眼睛等 21 个）、`ui/Widgets.kt`（`SkillCardView`、`NavPill`、FAB、chip、徽章、头像、技能首字方块）。
- **网络**：`net/Api.kt` 用 `HttpURLConnection` + `org.json`，统一解析 `{"error":{code,message,details}}` 成 `ApiException`；`details` 保留给倒计时（`retryAfter`）、剩余次数（`remainingAttempts`）、冷却时间（`canRenameAt`）用。
- **Markdown 渲染**：`md/Markdown.kt` 自写子集——标题 1–4 级、无序/有序列表、引用、代码块、分割线、行内 `**粗体**` 与 `` `code` ``；并先 `stripFrontMatter()` 剥掉 YAML 头部再渲染。
- **本地状态**：`store/Session.kt`（SharedPreferences）存 token / me / 后端地址 / 草稿 / 搜索历史，外加一个「首页需要刷新」标记。
- **协程**：`lifecycleScope.launch` + 主线程回调，无 ViewModel、无 Flow。

`gradle.properties` 里那三行（`android.overridePathCheck`、`-Dfile.encoding=UTF-8`、`kotlin.compiler.execution.strategy=in-process`）是中文路径必需的，别删。

---

## 6. 真机实测通过的链路

- ✅ 游客浏览列表 → 点卡片被要求登录 → 登录后回到详情
- ✅ 验证码登录（debugCode 自动填入）→ 头像/昵称/邮箱正确
- ✅ 详情页 Markdown 渲染（front matter 已剥离）、收藏、复制、下载 md 到 `Download/`
- ✅ 发布：FAB → 粘贴 md → 发布 → 自动发布成功（管理员直发）→ 返回首页列表**立即出现新技能**
- ✅ 删除：详情页 ⋮ → 删除 → 二次确认 → 返回首页**立即消失**（已用 API 核对 `total` 回到 2）
- ✅ 举报：6 项原因单选 + 补充说明 → 提交 → 管理端「举报列表」计数 0→1 → 聚合卡 → 详情看到举报记录 → 「忽略举报」→ 计数回到 0
- ✅ 管理端：待审核 2 条、审核详情带「驳回 / 通过审核」；举报详情带「忽略举报 / 下架技能」
- ✅ 设置：改昵称（冷却拦截）、改密码、改后端地址、退出登录（二次确认）
- ✅ 搜索：输入即搜、空态「没有找到「xxx」」

---

## 7. 过程中发现并修掉的缺陷

| # | 现象 | 根因 | 修法 |
|---|---|---|---|
| 1 | 首页一直「加载失败」 | `AndroidManifest` 的 `<application>` 漏了 `android:name=".App"`，`Session` 的 `lateinit p` 从未初始化 | 补 `android:name`；`Session.ensureInit(ctx)` 在 `BaseActivity.onCreate` 兜底 |
| 2 | 详情页把 YAML 头部当正文显示 | `contentMd` 带 front matter | `Md.stripFrontMatter()` |
| 3 | 标签 chip 在页底色上看不见 | chip 底色 = 页底色 | 新增 `C.chipBg #EBEDF1` |
| 4 | 分段控件轨道看不见 | 轨道色太接近页底 | 新增 `C.track #E8EAEE` |
| 5 | 点齿轮**崩溃** `IllegalStateException: The specified child already has a parent` | 管理端入口把已 add 的 card 又 add 了一次 | 新建 card 再 add |
| 6 | 设置页两行文字挤在一起 | 行没有固定高度 | `rowItem()` 固定 54dp + 垂直居中 |
| 7 | 齿轮图标像录音键 | 手绘两圆 | 改成 8 齿描边 + 中心圆环 |
| 8 | 我的页「管理员 管理员」重复 | 徽章与种子昵称相同 | 昵称已含「管理员」时不再显示徽章 |
| 9 | 点搜索**崩溃** `ActivityNotFoundException` | 清 manifest 时把 `SearchActivity` 一起删了 | 补声明 |
| 10 | 举报弹窗单选是青绿色（Material 默认） | 用的是 `android.app.AlertDialog`，吃不到主题色 | 全部换成 `androidx.appcompat.app.AlertDialog` + 主题加 `colorAccent` |
| 11 | 发布/删除后回首页列表不刷新 | 没有跨页通知机制 | `Session.markDirty()` + `MainActivity.onResume` 检查 |
| 12 | 底部「— 没有更多了 —」跑到列表顶部 | footer 在 `removeAllViews` 后被重新挂到首位 | 加卡后 `removeView(footer); addView(footer)` |
| 13 | 举报计数为 0 时仍是红色角标（语义像「有 0 条待处理」） | 计数色写死 | 0 时改灰底灰字 |
| 14 | 底部胶囊与 FAB 没对齐、还叠在一起 | 胶囊 208dp 居中、FAB 62dp + 底边距 20dp，两者底边差 20dp 且横向重叠 6dp | 胶囊改 180×58dp 居中、底部 20dp；FAB 改 58dp、右/下各 20dp，横向留 12dp 间隙，底边齐平 |
| 15 | 全部弹窗是 Material 方角样式，与圆角卡片主题不统一 | 用的是 `AlertDialog` 默认圆角/按钮布局 | 新增 `ui\Dialog.kt`（`Dlg`）统一弹窗：22dp 圆角白卡、暗化 32%、标题 17.5sp、行高 46/52dp、主按钮实心胶囊、危险动作用 `C.danger`；12 处调用点全部改用它 |
| 16 | 顶栏 ⋮ 的菜单是居中弹窗，与「锚定在按钮下方」的移动端习惯不符 | 用的是居中 `Dlg` | 新增 `ui\Dropdown.kt`：`PopupWindow` 锚在按钮下方右对齐、无遮罩、开时右上角缩放+下滑+淡入 190ms；发现页与详情页两处改用它。第一版给 `card` 和 `PopupWindow` 都设了 10dp `elevation`，窗口级阴影按**矩形窗口轮廓**投影，圆角外面露出方形灰影 → 两处 elevation 归零，改用 1dp `#E2E5EB` 描边勾边 |
| 17 | 悬浮组件（底部操作条 / 胶囊导航 / FAB）四角有**方形黑影** | 用 `elevation` 做投影；部分机型把阴影按**矩形轮廓**投影，圆角外面就露出方角灰影（`PopupWindow` 的 `elevation` 更是整块矩形） | 全局把 `elevation` 清零（17 处）；需要与内容分离的悬浮件改用 **1dp `C.hairline`(#E2E5EB) 描边**：底部操作条 ×3、胶囊导航 ×1。卡片本身靠白/浅灰底对比，不加描边 |
| 18 | 发现页只能靠顶栏刷新按钮 | 依赖缓存里没有 `swiperefreshlayout` | 曾联网拉 `androidx.swiperefreshlayout:swiperefreshlayout:1.1.0` 做过下拉刷新（`SwipeRefreshLayout` 包列表，指示器取 `C.primary`）；**当天稍后按需求整体回退**：删掉依赖与包装代码，恢复 `panel.addView(feedScroll, …)`，刷新只保留顶栏 ⋮ 里的「刷新列表」。原因：顶栏已有刷新入口，两个入口重复 |

---

## 7.1 变更记录

- **2026-11-18｜彻底移除 tags 字段（后端 + DB + 客户端 + 文档）**：`SkillFile.REQUIRED_FIELDS` 改为 `name/description/version`，删除 tags 的解析与校验、`render()` 不再写 tags 键；`Dtos` 三个技能 DTO 去掉 `tags`、删 `TagItem`；`Skills` 去掉 `tags`/`tags_text` 列映射、映射方法、`TagCount`、`publishedTags()`、`tagsToText()`、`splitTagsText()`，`searchPublished` 去掉 tag 分支（关键词只匹配 name/description/正文）；`insert`/`updateContent` 去掉两列；`SkillService.list` 去掉 tag 参数、删 `tags()`；`SkillsController` 去掉 `tag` 查询参数和 `GET /skills/tags`；`DemoDataSeeder` 不再生成 tags；删除 `util/Jsons.java`；`schema.sql` 删两列并执行 `ALTER TABLE skills DROP COLUMN tags, DROP COLUMN tags_text`；Android 侧 `Models.Skill` 去掉 `tags`、发布页模板/提示/预览去掉 tags。**后台必须用 `mvn -DskipTests package` 重新打包并重启**（旧 jar 会因列不存在而 500）。验证：`POST /skills` 用不含 tags 的 md 返回 201 published，列表/详情 JSON 里已无 `tags` 字段，`GET /skills/tags` 已下线。

- **2026-11-18**：清掉「标签」遗留文案 —— 搜索框占位符改「搜技能名、描述」，管理端空态改「换个筛选条件看看」，发布页提示与预览里中文「标签」改为字段名 `tags`。

- **2026-11-18**：修改/设置密码弹窗增加「再输入一次新密码」二次确认框 —— 校验顺序「长度 ≥ 8 → 两次一致 → 调 `POST /auth/password`」；不一致时清空确认框、把焦点移回去、toast 提示，弹窗保持打开不提交。

- **2026-11-17（深夜）**：① 全部 8 个 Activity 锁竖屏（manifest `screenOrientation="portrait"`）；② 修复「弹窗取消/确定点了没反应」——`ui/Dialog.kt` 的 `currentDialog` 字段声明后从未赋值，`currentDialog?.dismiss()` 一直是空操作；③ 主按钮回调支持否决：校验不通过时调 `dlg.preventDismiss()`，弹窗保持打开（改昵称/改密码已改成这个用法）；④ 排查记录：`adb shell screencap` 返回 0 字节**不是卡死**，而是密码框（`TYPE_TEXT_VARIATION_PASSWORD`）获得焦点时系统禁止截屏。

- **2026-11-17（晚）**：底部胶囊导航「图标 + 文字」整体偏下 5.8dp —— `NavPill` 的每个 cell 写了 `setPadding(0, dp(11), 0, 0)`，把内容压下半个 padding 高度；去掉该内边距后靠 `gravity=CENTER` 真正居中（实测上下留白 32px / 31px）。同时修「下载 md」右端圆角被裁（底栏固定宽度 326dp > 屏宽可用 320dp，改 wrap_content + 内边距）。

- **2026-11-17**：试做过「全屏 + 透明状态栏 + 透明顶栏 + 150dp 渐变」一版，真机调参到 2.4 指数后按用户要求**整体回退**（`git checkout` 恢复 `MainActivity.kt`/`Base.kt`，删除 `ui/Edge.kt`），恢复为「状态栏实色 + 顶栏在列表上方」的原样式。同时保留一个同期修的真 bug：`Md.inline()` 原来只给 `**粗体**` 加 span 却不去掉星号，导致正文显示 `**会议主题**`，已改为 `SpannableStringBuilder` 重建字符串。

- **2026-11-16｜去掉卡片红点**：列表卡片右上角那个「24 小时内新发布」的红点删掉了（`Widgets.kt` 里 `SkillCardView` 的 `Time.isRecent` 分支），卡片只保留相对时间文字。`Context.dot()` 与 `Time.isRecent()` 两个工具函数留着未用。

- **2026-11-16｜去掉排序入口**：发现页固定按最新排序（请求固定带 `sort=new`）。顶栏原本的「最新 / 最热」切换按钮和 ⋮ 菜单里的「恢复默认排序」一并删除，顶栏从 3 个圆形按钮减为 2 个（搜索 / 更多），⋮ 菜单剩 3 项（刷新列表 / 我的技能与收藏 / 设置）。

- **2026-11-16｜取消分类 / 标签体系**：按需求把发现页的「全部 / 编程 / 写作…」标签筛选横条整块删除；卡片、详情页、审核详情里的技能标签 chip 也全部去掉；`GET /skills` 不再带 `tag` 参数。
  ~~注意：后端 `SkillFile.REQUIRED_FIELDS` 仍要求 front matter 里有 `tags` 数组~~ —— 该限制已于 2026-11-18 彻底移除，见下条。
- **2026-11-16｜回退下拉刷新**：顶栏 ⋮ 里已经有「刷新列表」，两个入口重复，按需求把 `SwipeRefreshLayout` 整块移除（代码 + `build.gradle.kts` 依赖），`loadFeed(reset)` 逻辑不变。
- **2026-11-16｜补演示数据**：`docs/seed-demo.sql` 直接往 `skills` 表插了 **11 条 published + 2 条 pending**（作者在 小林/管理员 之间交替，`use_count` 19–305，`created_at` 按 2h / 5h / 22h / 26h / 48h / 72h / 96h / 144h / 192h / 264h / 312h 分散）。这样发现页能同时看到「2 小时前（红点）/ 昨天 / 11-08 / 11-03」几种时间形态，并触发一次分页（10 条/页）。
  重跑：`mysql -u skillhub -pskillhub2026 -D skillhub --default-character-set=utf8mb4 < docs/seed-demo.sql`（先删除同名技能，脚本用纯 INSERT，重复跑会产生重复行）。

---

## 8. 已知限制 / 后续可做

1. **没有下拉刷新控件**（`swiperefreshlayout` 不在离线缓存里），用顶栏刷新按钮替代；要真下拉需要联网拉一次依赖。
2. **无图片、无头像上传**——后端 `avatarColor` 本身就是色块方案，与设计一致。
3. **Markdown 是子集**：表格、嵌套列表、HTML、图片不渲染（技能正文基本用不到）。
4. **空态/错误态较少**：目前只有列表空态与「加载失败，点此重试」，断网时缺离线缓存。
5. **管理端未做用户封禁 / 审计日志页**（接口已有，`/admin/users`、`/admin/audit-logs`）。
6. P3 可做：技能下载到本地库、分享 md、深色模式（配色里已留 `track`/`chipBg` 这类语义色，切换成本不高）。
