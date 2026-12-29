# 详情页「联系作者」+ 设置页「允许联系 / 联系管理员」设计

> 状态：**已确认并实施（1.0.7）；后端已部署，Android 已真机验收。**
> 目标版本：1.0.7

## 1. 需求与已确认决策

在技能详情页右上角增加「联系作者」入口；点击显示作者邮箱，可复制后在邮箱 App 中与作者技术交流。

已确认：

- 顶栏使用**邮件图标**，不用文字胶囊；
- **去掉**「用邮件 App 打开」按钮，只保留复制；
- 设置页增加「允许联系」开关，用户可自行开启/关闭；
- 设置页增加「联系管理员」，点击弹出管理员邮箱，同样可复制；
- 「允许联系」默认开启，用户可随时关闭；
- 已按此设计改代码、部署、真机验收。

## 2. 页面与状态

### 2.1 详情页顶栏

- 顶栏：左侧返回；右侧依次 `邮件`、`收藏`、`更多`，都是 42dp 圆形浅灰按钮。
- 邮件按钮只在以下条件全部满足时显示：
  - 已登录（详情页本身已要求登录）；
  - 技能 `published`；
  - 当前用户不是作者本人；
  - 作者开启了「允许联系」。
- 作者未开启时，不显示邮件按钮，顶栏回到 `收藏 / 更多` 两个按钮，不出现空位。
- 点击邮件按钮按需请求作者邮箱，不把邮箱放进通用 `SkillDetail`。

### 2.2 联系作者卡

- 宽 320dp，圆角 22dp，遮罩居中。
- 头部：紫色信封、标题「联系作者」、副标题「技术交流 · 请勿发送营销内容」、右上角关闭。
- 作者行：头像、昵称、「来自《技能名》」。
- 邮箱块：浅灰底，标签「作者邮箱」，邮箱 15sp 加粗，右侧复制图标；整块可点复制。
- 主按钮「复制邮箱」；复制成功后按钮变「✓ 邮箱已复制」，停留 1.5 秒后恢复。
- 底部隐私说明：邮箱由作者注册时提供，仅用于技术交流；请勿骚扰或用于营销。
- **没有**「用邮件 App 打开」入口。

### 2.3 设置页

设置页新增两个区域，管理员额外的「管理」区域保留：

```
[头像卡]
[昵称 / 修改密码]

隐私
[允许联系                        ●—]
  开启后其他登录用户可在你的技能页看到邮箱

管理（仅管理员）
[人员管理                     >]

帮助
[联系管理员                   >]
  账号、举报或使用问题

[退出登录]
SkillHub Android v1.0.7
```

- 「允许联系」是开关行，不是跳转行：
  - 开启：紫色开关；副标题“开启后其他登录用户可在你的技能页看到邮箱”；
  - 关闭：灰色开关；副标题“已关闭：详情页不会显示邮件按钮”；
  - 切换立即调用接口；成功后 toast「已开启/已关闭联系」；失败回滚开关并 toast 错误。
- 默认值 **开启**（已确认）：否则新功能上线后作者默认都不可被联系；作者可随时关闭。
- 「联系管理员」点击打开管理员邮箱卡；所有登录用户可见，管理员本人也可见。
- 管理员设置页仍保留「人员管理」；普通用户不显示该区域。

### 2.4 联系管理员卡

- 复用联系卡组件，标题「联系管理员」，副标题「账号、举报与使用问题」。
- 身份行：蓝色「管」头像、`SkillHub 管理员`、`负责账号与内容审核`。
- 邮箱：`2630307115@qq.com`，标签「管理员邮箱」，可复制。
- 底部说明「邮箱用于账号、举报与使用问题；请勿发送营销内容」。
- 没有技能来源行，也没有「用邮件 App 打开」。

## 3. 后端设计

### 3.1 数据与权限

- `users` 新增 `contactable TINYINT(1) NOT NULL DEFAULT 1`；已有生产库执行一次：
  ```sql
  ALTER TABLE users ADD COLUMN contactable TINYINT(1) NOT NULL DEFAULT 1;
  ```
  `schema.sql` 的建表语句同步加字段；新库直接带上。
- `contactable` 只表示“是否允许其他登录用户查看邮箱”，不代表邮箱本身可见。
- `Me` / `AdminUser` 可返回 `contactable`；通用 `PublicUser`、`SkillSummary` 不返回邮箱。
- `SkillDetail` 增加布尔字段 `authorContactable`（不返回邮箱），用于详情页决定是否显示邮件按钮。
- 作者本人、管理员、封禁用户等边界：
  - 作者本人：客户端不显示按钮；接口再返回 `CANNOT_CONTACT_SELF`。
  - 作者已封禁：`404 AUTHOR_UNAVAILABLE`。
  - 技能未上架：`403 SKILL_NOT_PUBLISHED`。
  - 作者关闭允许联系：`403 CONTACT_DISABLED`。

### 3.2 新接口

#### 读取/更新自己的联系开关

```http
GET /api/v1/users/me
Authorization: Bearer <token>
```

`Me` 增加：

```json
{ "contactable": true }
```

```http
PATCH /api/v1/users/me/contactable
Authorization: Bearer <token>
Content-Type: application/json

{ "enabled": false }
```

响应：

```json
{ "contactable": false }
```

规则：登录用户只能改自己；字段缺失按 400；更新后写一条轻量审计（可选）。

#### 获取作者邮箱

```http
GET /api/v1/skills/{id}/author-contact
Authorization: Bearer <token>
```

成功：

```json
{
  "nickname": "DJ",
  "email": "2013044615@qq.com"
}
```

错误：

| 场景 | HTTP / code |
|---|---|
| 未登录 | `401 UNAUTHORIZED` |
| 技能不存在 | `404 NOT_FOUND` |
| 技能未上架 | `403 SKILL_NOT_PUBLISHED` |
| 查看者是作者 | `400 CANNOT_CONTACT_SELF` |
| 作者关闭允许联系 | `403 CONTACT_DISABLED` |
| 作者账号封禁 | `404 AUTHOR_UNAVAILABLE` |
| 邮箱为空 | `200` + `email: ""`，客户端显示“作者未留下可联系邮箱” |

实现：`SkillService.authorContact(skillId, me)` 查 `skills JOIN users`；只返回 `nickname`、`email`；响应 `Cache-Control: no-store`；不写日志、埋点。

#### 管理员邮箱

```http
GET /api/v1/support/contact
Authorization: Bearer <token>
```

```json
{ "email": "2630307115@qq.com" }
```

- 从配置 `app.admin-contact-email` 读取，默认 `2630307115@qq.com`；
- 不在客户端硬编码，后台可改；
- 需要登录，避免公开接口被爬。

## 4. 安全与隐私

- 邮箱不进入 `SkillDetail` / feed / 搜索结果，只在用户主动点击后按需返回。
- 接口 `no-store`，不写日志。
- 作者可关闭 `contactable`；关闭后详情页不显示邮件按钮，接口也拒绝。
- 首版只对登录用户开放；详情页本身已登录门槛，游客态不做。
- 可选限流：同一用户每小时 30 次作者邮箱请求，超限 429；首版可后置到 1.0.8。
- 管理员邮箱属于公开支持渠道，可出现在设置页和封禁提示页；作者邮箱属于个人数据，默认仅登录用户按需查看。

## 5. 边界与异常

- 网络失败：`onApiError` 提示，不弹空卡。
- 401：清票跳登录，不显示技术细节。
- 作者在打开详情后关闭允许联系：点击返回 `CONTACT_DISABLED`，toast「作者暂未开放邮箱联系」，可刷新详情隐藏按钮。
- 作者邮箱为空：弹卡但显示「作者未留下可联系邮箱」，复制按钮禁用。
- 邮箱过长：单行省略，复制仍是完整值。
- 未上架/已删除：详情页不可达或按钮隐藏；接口仍做校验。
- 复制：系统剪贴板 + toast；Android 13 系统提示与 App toast 可能同时出现，属正常。
- 联系管理员接口失败：toast「管理员邮箱获取失败，请稍后重试」；不阻塞设置页其他操作。

## 6. 实施记录（已完成）

1. 后端：`users.contactable` 已加列；`Me.contactable`、`SkillDetail.authorContactable`、`PATCH /api/v1/users/me/contactable`、`GET /api/v1/skills/{id}/author-contact`、`GET /api/v1/support/contact` 已实现并部署。
2. Android：`Me` / `SkillDetail` 模型补字段；详情页顶栏邮件按钮、联系作者卡、设置页“隐私/帮助”分组、允许联系开关、联系管理员卡已实现；版本 1.0.7，release 已装到 OPPO PHQ110。
3. 验证：作者可联系、作者关闭、作者本人、未上架、复制反馈、管理员卡、开关切换均已验证；测试数据已清理。
4. 文档：`deploy/交付说明.md`、`PROJECT_STATUS.md`、`README.md`、`docs/DEPLOY.md` 已同步 1.0.7。

## 7. 已确认参数

1. “允许联系”默认开启。
2. 首版不加每小时限流；后续如担心抓取，在 1.0.8 加 429 限流。
3. 版本号 1.0.7。

## 8. 设计文件

- `0-topbar.png`：顶栏入口与作者本人状态
- `1-detail-entry.png`：详情页完整效果
- `2-contact-dialog.png`：联系作者卡（无“用邮件 App 打开”）
- `3-copied.png`：复制成功态
- `5-settings.png`：设置页（允许联系开启、联系管理员）
- `6-admin-contact.png`：联系管理员卡
- `7-settings-off.png`：允许联系关闭态
- `render_mockups.py`：Pillow 渲染脚本
