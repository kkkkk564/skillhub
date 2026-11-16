# SkillHub Android 客户端 · 视觉与交互设计方案 v1.0

> 依据：`PRD.md`（v0.2）、`backend/docs/API.md`、参考图 `1.jpg`
> 样张（Pillow 绘制，非运行时资源）：`docs/design/screen-feed.png`、`screen-detail.png`、`screen-publish.png`、`screen-mine.png`、`design-sheet.png`
> 生成器：`docs/design/mockup.py`（360×800dp，S=3）

---

## 0. 一句话结论

**沿用参考图的「浅灰底 + 白色大圆角卡片 + 超粗大标题 + 悬浮胶囊底栏」这一套骨架，把「通知」的语义换成「技能」**：胶囊只放 **发现 / 我的** 两个目的地，把参考图右下那个绿色 `+` 变成 **发布** 入口——这样既 1:1 保住参考图的视觉重心，又正好覆盖 PRD 要求的三个一级目的地。

---

## 1. 从参考图继承什么 / 改造什么

| 继承 | 改造 | 理由 |
|---|---|---|
| 浅灰 `#F4F5F7` 底 + 纯白卡片、无描边 | 卡片间距 11dp（原图更松） | 中文列表信息密度更高 |
| 18dp 圆角、几乎无投影（1dp 极淡） | — | 靠白/灰对比分隔，不用阴影堆层次 |
| 30sp 超粗左对齐大标题 | 页内标题降到 26sp | 详情页标题不应与一级标题同级 |
| 右侧 42dp 浅灰圆形图标按钮 | 从 3 个收到 2–3 个，按页面需要 | — |
| 悬浮白色胶囊底栏（2 项 + 11sp 文字） | 180×58dp，**水平居中**、距底 20dp | 第 3 个目的地用 FAB 承载 |
| 右下圆形 FAB | 58dp、距右 20dp / 距底 20dp，与居中胶囊留 12dp 间隙（不重叠）；语义 = 发布技能；底色主色靛蓝 `#4F46E5` | 参考图是绿色「新建通知」；绿留给「已上架」状态语义 |
| 卡片内「图标 + 标题 + 日期 → 分割线 → 正文」 | 图标 = 技能名首字着色方块；日期 = 相对时间（**不做红点**，列表保持干净） | 不引入图片加载库 |
| 卡片正文 2–4 行、省略号 | 固定最多 3 行 | 与描述长度匹配 |

---

## 2. Design Tokens

### 颜色

| Token | 值 | 用途 |
|---|---|---|
| `bg` | `#F4F5F7` | 页面底色 |
| `card` | `#FFFFFF` | 卡片、胶囊底栏 |
| `text` | `#14161A` | 主文本、大标题 |
| `text2` | `#6B7280` | 次要文本、作者名 |
| `text3` | `#9CA3AF` | 时间、计数、占位 |
| `line` | `#EDEFF2` | 0.5dp 分割线 |
| `soft` | `#F1F2F5` | 圆形图标按钮底、未选中 chip |
| `primary` | `#4F46E5`（靛蓝） | 主按钮、FAB、选中态、链接 |
| `primaryDark` | `#4338CA` | 按下态 |
| `primarySoft` | `#EEF0FF` | 主色浅底（如「获取验证码」按钮底） |
| `track` | `#E8EAEE` | 分段控件轨道 |
| `chipBg` | `#EBEDF1` | 页底色上的标签 chip 底 |
| `danger` | `#EF4444` | 举报、未读点、驳回 |
| `warn` | `#F59E0B` | 待审核、格式提示条 |
| `skill-*` | 10 色板（同 `backend/.../Avatars.java`） | 技能方块 / 头像色，按名字哈希取 |

状态徽章（浅底 + 深字）：
`已上架` `#E8F8EE`/`#16794A` · `待审核` `#FDF3E1`/`#B4740B` · `未通过` `#FDECEA`/`#B42318` · `已下架` `#EFF1F4`/`#4B5563`

### 字体（sp）

| 角色 | 字号 / 粗细 |
|---|---|
| 一级页面大标题 | 30 / 800 |
| 详情页技能名 | 26 / 700 |
| 卡片标题 | 16 / 600 |
| 正文 | 14.5 / 400，行高 22dp |
| 辅助（作者、计数、时间） | 12 / 400 |
| 徽章、chip | 10.5–11.5 / 500 |
| 底部导航文字 | 11 / 500 |

### 尺寸

- 页边距 18dp；卡片内边距 16dp；卡片间距 11dp；区块间距 12dp
- 圆角：卡片 18，胶囊底栏 29，chip 12（高 24）/ 16（高 32），输入框 14，弹窗 22
- 投影：卡片 `(0,2) blur7 alpha5%`；底栏 `(0,3) blur8 alpha8%`；FAB `(0,4) blur10 alpha28%`
- 触控最小 48dp；圆形图标按钮 42dp（视觉）+ 48dp（点击区）

### 动效

- 页面进出：水平滑动 240ms（详情/发布/登录）
- 列表卡片入场：无（避免滚动卡顿）
- 徽章/红点变化：alpha 120ms
- FAB 点击：scale 0.94 → 1，140ms

---

## 3. 页面地图

| # | 页面 | 承载方式 | 数据来源 | 登录 |
|---|---|---|---|---|
| 1 | 发现（列表） | MainActivity / 面板 A | `GET /skills`、`GET /skills/tags` | 否 |
| 2 | 搜索（覆盖层） | MainActivity / 覆盖 | `GET /skills?q=` | 否 |
| 3 | 技能详情 | DetailActivity | `GET /skills/{id}` | **是** |
| 4 | 举报（底部弹窗） | DetailActivity | `POST /skills/{id}/report` | 是 |
| 5 | 发布 / 编辑 | PublishActivity | `POST /skills`、`PUT /skills/{id}` | 是 |
| 6 | 我的 | MainActivity / 面板 B | `GET /users/me`、`/users/me/skills`、`/users/me/favorites` | 是 |
| 7 | 登录 / 注册 / 找回 | LoginActivity | `/auth/*` | — |
| 8 | 设置（昵称/密码/退出） | SettingsActivity | `PATCH /users/me`、`/auth/password` | 是 |
| 9 | 审核列表 | AdminActivity | `GET /admin/skills/pending` | 管理员 |
| 10 | 审核详情 | AdminDetailActivity | `/admin/skills/{id}`、`/review` | 管理员 |
| 11 | 举报列表（按技能聚合） | AdminActivity | `GET /admin/reports` | 管理员 |
| 12 | 举报详情 / 处理 | AdminDetailActivity | `/admin/reports/{skillId}`、`/handle` | 管理员 |

游客可以浏览 1、2（元信息），点进详情时弹「登录后查看正文」。

---

## 4. 逐页说明

### 4.1 发现

- 顶部：`发现`（30sp/800）+ 右侧 2 个圆形按钮：**搜索**、**更多**（更多 = 刷新列表 / 我的技能与收藏 / 设置）。**没有排序入口**：列表固定按最新排序
- ~~标签横滑 chip~~：2026-11-16 需求变更已下线，列表直接跟在标题下
- 卡片（见 §5.1）：首字方块图标、技能名、`v1.2.0`、右侧相对时间、分割线、描述 3 行、底部右侧 `作者 · N 次使用`
- 交互：触底自动加载下一页（`hasMore`）；刷新 = 顶部下拉或点「更多 → 刷新」
- 空态：`还没有技能` + 副文案 `点右下角 + 发布第一个`
- 错误态：列表顶部插入一条错误卡（`重试`），不清空已有数据

### 4.2 搜索

- 点搜索 → 大标题行替换成输入行（返回箭头 + `TextField` + 清除按钮），下方历史（本地最多 10 条）+ 热门标签
- 输入 400ms 防抖请求 `GET /skills?q=`；结果复用发现页卡片样式
- 无结果：`没有找到相关技能，换个关键词试试`

### 4.3 详情

- 顶部：返回 / 收藏（实心星=已收藏）/ 更多
- 标题 26sp → 作者行（12dp 圆点头像 + 昵称 + `· 更新于 2 天前` + 右侧 `128 次使用`）→ 正文卡片
- 正文卡：Markdown 渲染（§6.5）
- 底部悬浮操作条（白胶囊 64dp）：`复制`（写剪贴板并提示）、`举报`、右侧主色按钮 `下载 md`（`GET /skills/{id}/raw`，取 `Content-Disposition` 的 `filename*` 写入 `Download/SkillHub/` 并弹「已保存到…」）
- 「更多」菜单按身份分支：作者本人 → `编辑`/`删除`；管理员 → `下架`（填原因）/`恢复`；其他人 → `举报`
- `useCount` 在「下载 md」成功后 +1（调 `POST /skills/{id}/use`）
- 未通过/已下架状态：正文卡上方加一条彩色提示条（`未通过：正文太简单` / `已下架：涉嫌侵权`）

### 4.4 举报弹窗

- 底部弹窗，标题 `举报「代码审查助手」`，6 个原因单选（违法违规 / 色情低俗 / 暴力血腥 / 诈骗诱导 / 侵权盗用 / 其他）
- 选「其他」展开文本域（≤200 字，右下角计数）
- 主按钮 `提交举报`；成功后 toast + 关闭，同一技能不重复提交（按钮禁用）

### 4.5 发布 / 编辑

- **单一大文本编辑器**，不做分字段表单——因为后端只收 `contentMd`，元信息从 YAML 头部解析
- 顶部：返回 / 右上「预览」圆形按钮（跳到只读详情样式预览）
- 黄色提示条：`头部缺少 name / description / tags 会发布失败`、`版本号不写默认 1.0.0，标签最多 5 个`
- 编辑器卡：左上 `Markdown 正文`、右上实时字数；主体等宽 12.5sp，行高 21dp；长按/选中用系统菜单
- 底栏：左 `已保存草稿 · 20:24`（本地自动存，3s 防抖），右主色 `发布` / `保存`
- 提交后按返回的 `status` 分流：
  - `published` → `已上架`
  - `pending` → `已提交审核，通过后自动上架`（新作者 <3 条已通过时走这条）
- `SKILL_FORMAT_ERROR`：顶部红条显示 `message`，并把 `details.field` 对应行滚动到可见位置
- 编辑态额外提供 `版本号` 提示（后端按内容自动推进）

### 4.6 我的

- 资料卡：56dp 圆头像（色块 + 昵称首字）、昵称、邮箱、`信任作者` 徽章（已通过 ≥3）、右侧设置齿轮
- 管理员可见两张数字卡：`审核列表 N`（warn 圆标）、`举报列表 N`（danger 圆标）
- 分段控件 `我发布的 N` / `我收藏的 N`（分段样式：灰底 + 白色滑块）
- 行卡片：方块图标 + 技能名 + 版本 + 右下状态徽章 + 副行（`128 次使用` / `提交于 3 小时前` / `未通过原因`）；点击 → 已上架/已下架进详情，待审核/未通过进「我的技能详情」（含驳回原因）
- 空态：`还没有发布过技能` / `还没有收藏`

### 4.7 登录 / 注册 / 找回

- 单页三态，顶部返回 + 大标题（`登录` / `注册` / `重置密码`）
- 登录：`验证码登录` / `密码登录` 分段切换；邮箱 + 输入框 + `获取验证码`（60s 倒计时，来自 `retryAfter`）
- 注册：邮箱、验证码、昵称（含实时校验提示）
- 重置：邮箱 + 验证码 + 新密码
- `DEV_MODE` 下 `debugCode` 直接回填输入框并提示「调试验证码已自动填入」
- `ACCOUNT_LOCKED`（423）：红条 + `账号已锁定，请 12 分钟后重试`，**不跳页**
- `INVALID_CREDENTIALS`：密码框下 `密码错误，还可尝试 4 次`

### 4.8 管理端

- 入口在「我的」页两张数字卡，仅 `role == "admin"`
- **审核列表**：`审核` 大标题 + 返回；卡片 = 技能名、作者、`提交于 X`、描述 3 行；点击进审核详情
- **审核详情**：完整元信息 + 正文卡；底部两按钮 `驳回`（灰）/ `通过`（绿）；驳回弹原因输入（必填，≤200）
- **举报列表**：卡片 = 技能名、作者、右侧 `3 条待处理`红标、原因 chips（去重）、`最新 2 小时前`；点击进举报详情
- **举报详情**：顶部技能摘要 → 举报条目列表（原因 + 详情 + 举报人 + 时间）→ 底部 `忽略举报`（灰）/ `下架技能`（红，需填原因）

### 4.9 通用状态

- 骨架屏：列表首次加载显示 3 张灰卡（无 shimmer，避免额外动画开销）
- 错误：`Snackbar` 白色胶囊 + 深色文字，贴底栏上方 12dp；网络错误统一文案 `网络不太好，稍后再试`
- 401：清 token → 弹登录 → 登录成功后回到原页面重放原请求
- 空态插画：不用位图，用一个大号浅色几何图标（`#E5E7EB`）+ 两行文字

---

## 5. 组件规格

### 5.1 SkillCard

```
[16dp pad]
[32dp 方块] 8dp  技能名 16/600 ── 6dp ── v1.2.0 10.5/text3      …… 2天前 12/text3
[──────────────── 0.5dp line, 上下各 11dp ────────────────]
描述 14.5/400/22dp 最多 3 行，超长省略
                                          作者 · 128 次使用 11.5/text3
[16dp pad]
```

### 5.2 其它

- `StatusBadge`：高 18dp、圆角 9、10.5sp、浅底深字
- `Chip`：高 24dp、圆角 12、11.5sp、未选 `#F1F2F5`/`text2`，选中 `#14161A`/白
- `Segmented`：高 40dp、槽 `#E9EBEF`、白色滑块圆角 9、13sp
- `NavPill`：180×58dp、白、圆角 29、两槽各 90dp、图标 23dp + 11sp 文字；水平居中、距底 20dp
- `Fab`：58dp、`primary`、白色 `+` 25dp、距右 20dp / 距底 20dp；与居中 `NavPill`（180×58）留 12dp 间隙，不重叠
- `DropdownMenu`（顶栏 ⋮ 点开）：锚在按钮下方、右边缘内缩 12dp 的浮层，宽 168–260dp（按最长文案测量，夹取）、纯白、圆角 20、**无阴影**（PopupWindow 阴影按矩形轮廓投影，圆角外会露方形灰影），改用 1dp `#E2E5EB` 描边勾边；行高 50dp、15.5sp、左内边距 20dp；无遮罩（背景不动）；开：从右上角 `0.94→1` 缩放 + `-10dp→0` 下滑 + 淡入，190ms `DecelerateInterpolator`；选中项先 110ms 上滑淡出再关。
- `Dlg`（居中弹窗）：白、圆角 22、宽 `min(屏宽−52dp, 344dp)`、32% 暗化；标题 17.5sp 粗、正文 14.5sp；列表行 52dp / 单选行 46dp（20dp 自绘圆圈）；按钮栏右对齐，主按钮实心胶囊高 44 / 最小宽 88 / 圆角 22，危险动作（删除/退出/下架/驳回）用 `danger`。
- `BottomActionBar`：全宽 −36dp、高 64dp、白、圆角 20、1dp `hairline` 描边、内容距边 12–24dp
- **全局不用 `elevation`**：本机把 elevation 阴影按矩形轮廓投影，圆角外会露方角灰影；需要分离时一律加 1dp `#E2E5EB` 描边

---

## 6. 技术方案

### 6.1 结构

单 module `app`，Kotlin，`minSdk 24 / compileSdk 34 / targetSdk 34`，AGP 8.13.2 + Kotlin 2.2.21，沿用 `android-env` 现有工具链（含三条中文路径必需的 `gradle.properties`）。

```
com.skillhub.app
├─ MainActivity          // 发现 + 我的 两个面板 + NavPill + Fab
├─ DetailActivity
├─ PublishActivity
├─ LoginActivity
├─ SettingsActivity
├─ AdminActivity         // 审核列表 / 举报列表（Tab）
├─ AdminDetailActivity
├─ ui/                   // 自定义 View：NavPill、Fab、SkillCardView、Badge、Chip、Skeleton
├─ net/                  // ApiClient、ApiResult、ApiException
├─ model/                // 与 API DTO 一一对应的 data class（字段可空性严格按 API.md）
├─ store/                // SessionStore（token/me）、DraftStore、SearchHistory
└─ md/                   // Markdown 子集 → SpannableStringBuilder
```

**不用 Fragment**：MainActivity 内用两个常驻面板（`FrameLayout` + `View.setVisibility`）切 tab，切回保留滚动位置；其余页面用独立 Activity，返回栈交给系统。

### 6.2 依赖（全部已在 `android-env\gradle-home` 缓存内，可离线构建）

| 依赖 | 版本 | 用途 |
|---|---|---|
| `androidx.core:core-ktx` | 1.13.1 | 基础 |
| `androidx.appcompat:appcompat` | 1.7.0 | 主题、AppCompatActivity |
| `androidx.activity:activity-ktx` | 1.9.3 | `by viewModels`（可选） |
| `androidx.recyclerview:recyclerview` | 1.3.2 | 列表 |
| `androidx.constraintlayout:constraintlayout` | 2.2.1 | 布局 |
| `com.google.android.material:material` | 1.12.0 | `MaterialCardView`、`BottomSheetDialog`、`Snackbar`、`TextInputLayout` |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | 1.6.4 | 异步 |

**不引入**：Compose、OkHttp/Retrofit、Gson（用系统 `org.json`）、Coil/Glide（无图片）、Markwon（自写渲染器）、`swiperefreshlayout`（未缓存，改为滚动到顶再下拉时自绘指示器 + 「刷新」入口）。

### 6.3 网络层

- `HttpURLConnection` + `org.json`，`Dispatchers.IO`，超时 10s
- `suspend fun request(method, path, body: JSONObject?): JSONObject`，统一解析：
  - 2xx → `JSONObject`
  - 其它 → 抛 `ApiException(code, message, details)`（`message` 已是中文，直接展示）
- 自动带 `Authorization: Bearer <token>`；401 抛 `Unauthorized` 由 UI 层统一处理
- Base URL 存在 SharedPreferences，默认 `http://10.0.2.2:8080`（模拟器），设置页可改成局域网 IP
- `AndroidManifest` 开 `android:usesCleartextTraffic="true"`（后端是 http）

### 6.4 状态与存储

- `SessionStore`：`token`、`me`（JSON 字符串）、`expiresAt`；启动时校验过期
- `DraftStore`：发布草稿（正文 + 编辑中的技能 id）
- 列表分页：`page` / `hasMore` 挂在每个列表的 controller 上，滚动到底部触发

### 6.5 Markdown 渲染子集

`md/Markdown.kt` → `SpannableStringBuilder`：

| 语法 | 渲染 |
|---|---|
| `#`~`####` | 17 / 15.5 / 14.5sp 粗体，段前 8dp |
| `- ` / `* ` | `•` + 悬挂缩进 14dp |
| `1. ` | 序号原样 + 缩进 |
| `**x**` | `StyleSpan(BOLD)` |
| `` `x` `` | 等宽 + `#F1F2F5` 背景 |
| ` ``` ` 代码块 | 等宽 12.5sp + 灰底圆角块，横向可滚 |
| `> ` | 左侧 3dp 竖条 + text2 |
| `---` | 1dp 分割线 |
| 表格 | 降级为等宽纯文本 |

### 6.6 图标

手写 16 个 `VectorDrawable`（search / sort / more / back / star / copy / flag / download / plus / compass / person / gear / eye / info / check / close），24×24 viewport，`tint` 用 `colorStateList`。不依赖 material-icons 字体（未缓存）。

---

## 7. 交付分期

| 期 | 内容 | 验收 |
|---|---|---|
| **P0** | 工程骨架、主题/tokens、`ApiClient`、发现列表（真实数据 + 标签筛选 + 分页）、详情页 + Markdown 渲染、登录/注册、NavPill + Fab | 演示账号能登录、能刷出 4 条种子技能、能看正文 |
| **P1** | 发布/编辑 + 草稿、我的（我发布的/我收藏的）、收藏与取消、下载 md、复制 | 端到端跑通「看 → 拿 → 发」 |
| **P2** | 举报弹窗、管理端 4 页（审核列表/详情、举报列表/详情） | 用 `admin@skillhub.local` 走完审核与下架 |
| **P3** | 骨架屏、空态、错误重试、动效、设置页 | 视觉与参考图一致，弱网可用 |

每期结束跑 `android-env\build.cmd assembleDebug skillhub` 保证可编译；有可用设备时 `install.cmd` 装机自测。

---

## 8. 风险与待定

1. **无法目视验证**：`adb` 显示手机 `unauthorized`（未点「允许 USB 调试」），当前也没有 AVD。可选项：① 用户授权 USB 调试后装真机；② 我用 `system-images;android-36` 建一个 AVD 跑模拟器截图自检。**需要你选一个。**
2. **中文路径**：`gradle.properties` 三条必须保留，否则 AGP/Kotlin 会挂。
3. **无下拉刷新组件**：`swiperefreshlayout` 未缓存，v1 用「滚动到顶继续下拉」自绘 + 「更多 → 刷新」保底。
4. **明文 HTTP**：仅调试用；上生产需 HTTPS + 域名。
5. **管理端与用户端同包**：靠 `role` 控制入口；不做单独的管理 App。
