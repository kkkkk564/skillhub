# SkillHub · 技能共享平台

SkillHub 让用户把可复用的工作方法写成 Markdown 文件，发布后供其他人浏览、复制和下载。例如，一份「会议纪要整理」技能可以同时保存版本号、输入要求和输出范例，下载后仍是一份可编辑的文档。[查看这份技能的原文](skills/meeting-minutes.md)

**开发方式（Vibe Coding）**：这是我一个人用编程 Agent 开发的项目。我负责确定产品要解决的问题、向 Agent 提出修改要求，并决定哪些成果进入仓库。Android 客户端（Kotlin / 原生 View）、后端（Java 17 / Spring Boot / MySQL 8）和回归测试都通过 Agent 开发。下面用一个发布缺陷和一次界面调整，展示我如何判断一轮迭代是否完成。

## 一份技能如何从草稿变成下载文件

下图取自三个实际页面，以新作者首次发布为例。截图中的技能分别展示各步骤的界面。

| 作者发布 | 管理员审核 | 用户下载 |
| --- | --- | --- |
| <img src="docs/shots/publish.png" width="220" alt="发布页，上方提示必填字段，下方是 Markdown 编辑器和发布按钮"> | <img src="docs/shots/admin-detail.png" width="220" alt="旅行行程规划的待审核详情，底部可选驳回或通过审核"> | <img src="docs/shots/detail.png" width="220" alt="周报生成器的详情页，底部右侧是下载 md 按钮"> |
| 作者填写名称、简介和正文，点击「发布」。服务端校验文件，新作者的提交进入待审核队列。 | 管理员阅读正文后通过审核，技能随即上架。驳回时须填写原因，作者可修改后重新提交。 | 用户在发现页找到已上架技能，登录后从详情页点击「下载 md」，保存带名称、版本号和正文的文件。 |

## 我如何用 Agent 迭代

### 发布规则：同一个版本号，什么时候该放行？

需求规定，修改已上架的技能必须提高版本号。初测时，在手机上编辑正文、保留原版本号，页面却提示保存成功；直接调用更新接口也返回了 200。这个现象把修改范围明确到了两端：编辑器需要给作者就地提示，服务端也需要独立校验版本。[产品需求](PRD.md?plain=1#L195) · [缺陷记录与复测结果](docs/testing/SkillHub安卓客户端功能测试报告.md?plain=1#L172)

验收还要覆盖一个例外：被驳回的稿件仍在修改中，作者应当能沿用原版本重提。回归脚本检查四种结果：已上架作品使用相同或更低的版本号时，接口返回 409；提高版本号后可以保存；被驳回的稿件使用原版本号也能重新提交。[客户端提交逻辑](android-env/project/skillhub/app/src/main/java/com/skillhub/app/PublishActivity.kt#L420) · [服务端版本检查](backend/src/main/java/com/skillhub/service/SkillService.java#L156) · [回归用例](backend/scripts/verify_d5.py#L86)

### 界面取舍：深色模式下，怎样一眼看出选中了哪一项？

旧版底栏和内容卡片颜色接近，选中项也是深底配深色图标。这次迭代把范围限定在配色上，保留导航尺寸和切换动效。三个候选方案与旧版并排比较后，最终采用近白色选中底和深色图标。用设计色值计算，选中项对比度从 2.72∶1 提高到 14.45∶1；仓库还保留了同一区域的真机前后对照，可以直接看出差异。[候选方案](design/dark-nav/preview/compare-nav-zoom.png) · [选型依据与计算口径](design/dark-nav/设计方案.md) · [真机对照](design/dark-nav/real/compare-real.png)

我也给后续 Agent 留下了交付约定：调试截图和一次性脚本写入临时目录，产品截图留在项目里，提交前逐项核对文件。[仓库协作约定](AGENTS.md)

## 技术实现与验证

| 问题 | 实现 | 对应测试 |
| --- | --- | --- |
| 哪些内容需要人工审核？ | 后端按作者当前已上架的作品数判定。普通作者默认满 3 条后可直接发布，管理员也可直发。审核时，状态变更和审计日志在同一事务内写入。[发布判定](backend/src/main/java/com/skillhub/service/SkillService.java#L131) · [审核事务](backend/src/main/java/com/skillhub/service/AdminService.java#L66) | [接口回归：作者分级、驳回、重提和通过](backend/scripts/audit_full.py) |
| 草稿清空后，为什么再次打开页面还会出现旧内容？ | 退出发布页时，非空正文写入草稿，空白正文清除旧记录。测试会重新打开页面，检查清空的内容是否再次出现。[草稿保存与清理](android-env/project/skillhub/app/src/main/java/com/skillhub/app/PublishActivity.kt#L265) | [草稿生命周期测试](android-env/project/skillhub/app/src/test/java/com/skillhub/app/PublishDraftTest.kt) · [修复提交](https://github.com/kkkkk564/skillhub/commit/85bf0d917eaa519c576f48ab92f0b820914497a0) |
| 手机上看到的内容与下载文件有何区别？ | 详情页把标题、表格和代码块渲染成原生控件。下载接口返回带 YAML 元信息的 Markdown，并在响应头中提供支持中文的文件名。[原生渲染](android-env/project/skillhub/app/src/main/java/com/skillhub/app/md/Markdown.kt) · [下载接口](backend/src/main/java/com/skillhub/web/SkillsController.java#L79) | [渲染测试](android-env/project/skillhub/app/src/test/java/com/skillhub/app/md/MdRenderTest.kt) · [下载响应头与正文断言](backend/scripts/audit_full.py#L270) |

## 本地验证

从仓库根目录运行以下命令。后端测试需要 JDK 17 和 Maven；Android 测试需要 JDK 17、Gradle 8.14.3，并配置 Android SDK 34。

```sh
mvn -f backend/pom.xml test
gradle -p android-env/project/skillhub :app:testDebugUnitTest
```

要在手机上走通上述流程，请先配置 MySQL 和后端环境变量，再启动本地服务。Android 调试版默认连接 `127.0.0.1:8080`，USB 真机可用 `adb reverse tcp:8080 tcp:8080` 转发到开发机。[后端启动说明](backend/README.md) · [Android 构建说明](android-env/README.md) · [API 契约](backend/docs/API.md)
