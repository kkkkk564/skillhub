# SkillHub · 技能共享平台

SkillHub 让用户把可复用的工作方法写成 Markdown 文件，发布后供其他人浏览、复制和下载。例如，一份「会议纪要整理」技能可以同时保存版本号、输入要求和输出范例，下载后仍是一份可编辑的文档。[查看这份技能的原文](skills/meeting-minutes.md)

**Android 客户端**使用 Kotlin 和原生 View 编写，负责编辑、预览和保存文件。**后端**使用 Java 17、Spring Boot 和 MySQL 8，负责校验内容、判定发布权限、记录审核结果和提供下载。

## 一份技能如何从草稿变成下载文件

下图取自三个实际页面，以新作者首次发布为例。截图中的技能分别展示各步骤的界面。

| 作者发布 | 管理员审核 | 用户下载 |
| --- | --- | --- |
| <img src="docs/shots/publish.png" width="220" alt="发布页，上方提示必填字段，下方是 Markdown 编辑器和发布按钮"> | <img src="docs/shots/admin-detail.png" width="220" alt="旅行行程规划的待审核详情，底部可选驳回或通过审核"> | <img src="docs/shots/detail.png" width="220" alt="周报生成器的详情页，底部右侧是下载 md 按钮"> |
| 作者填写名称、简介和正文，点击「发布」。服务端校验文件，新作者的提交进入待审核队列。 | 管理员阅读正文后通过审核，技能随即上架。驳回时须填写原因，作者可修改后重新提交。 | 用户在发现页找到已上架技能，登录后从详情页点击「下载 md」，保存带名称、版本号和正文的文件。 |

## 个人职责

我维护 SkillHub 仓库，参与 Android 发布页的迭代和回归测试。一个具体问题是，用户清空编辑器退出后，再次进入发布页，旧草稿会重新出现。我在同一次提交中更新了退出时的保存逻辑，并补上重新进入页面的测试，同时覆盖保留非空草稿和清理纯空白草稿的情况。[修复提交](https://github.com/kkkkk564/skillhub/commit/85bf0d917eaa519c576f48ab92f0b820914497a0) · [草稿回归测试](android-env/project/skillhub/app/src/test/java/com/skillhub/app/PublishDraftTest.kt)

## 技术实现与验证

| 问题 | 实现 | 对应测试 |
| --- | --- | --- |
| 哪些内容需要人工审核？ | 后端按作者当前已上架的作品数判定。普通作者默认满 3 条后可直接发布，管理员也可直发。审核时，状态变更和审计日志在同一事务内写入。[发布判定](backend/src/main/java/com/skillhub/service/SkillService.java#L131) · [审核事务](backend/src/main/java/com/skillhub/service/AdminService.java#L66) | [接口回归：作者分级、驳回、重提和通过](backend/scripts/audit_full.py) |
| 更新已上架内容，与修改被驳回的稿件有什么区别？ | 已上架技能更新时，服务端要求版本号递增；被驳回的稿件允许保留原版本号重提。[版本检查](backend/src/main/java/com/skillhub/service/SkillService.java#L141) | [接口回归：同版本、版本回退及驳回后重提](backend/scripts/verify_d5.py) |
| 手机上看到的内容与下载文件有何区别？ | 详情页把标题、表格和代码块渲染成原生控件。下载接口返回带 YAML 元信息的 Markdown，并在响应头中提供支持中文的文件名。[原生渲染](android-env/project/skillhub/app/src/main/java/com/skillhub/app/md/Markdown.kt) · [下载接口](backend/src/main/java/com/skillhub/web/SkillsController.java#L79) | [渲染测试](android-env/project/skillhub/app/src/test/java/com/skillhub/app/md/MdRenderTest.kt) · [下载响应头与正文断言](backend/scripts/audit_full.py#L270) |

## 本地验证

从仓库根目录运行以下命令。后端测试需要 JDK 17 和 Maven；Android 测试需要 JDK 17、Gradle 8.14.3，并配置 Android SDK 34。

```sh
mvn -f backend/pom.xml test
gradle -p android-env/project/skillhub :app:testDebugUnitTest
```

要在手机上走通上述流程，请先配置 MySQL 和后端环境变量，再启动本地服务。Android 调试版默认连接 `127.0.0.1:8080`，USB 真机可用 `adb reverse tcp:8080 tcp:8080` 转发到开发机。[后端启动说明](backend/README.md) · [Android 构建说明](android-env/README.md) · [API 契约](backend/docs/API.md)
