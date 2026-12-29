# SkillHub 仓库协作约定

## 配置与凭据

- API Key、令牌、密码、验证码哈希用盐和签名私钥由运行环境提供。源码、文档、测试样例、提交信息和日志中只使用变量名或占位符。
- 后端沿用环境变量和本机 `backend/prod.env`，可提交的模板是 `backend/prod.env.example`。Android 发布签名沿用本机 `keystore.properties` 和密钥库。GitHub Actions 需要凭据时，从 GitHub Secrets 注入使用它的步骤。
- 排查凭据时仅记录文件路径、类型和跟踪状态，避免打印匹配行、环境变量值或含凭据的 diff。对提交过的凭据通知维护者撤销或轮换。修改当前文件和忽略规则都无法清除历史记录。

## 截图与临时工作

- 新的 Agent 工作统一使用仓库根目录的 `.agent-work/<任务名>/`，按需创建。浏览器调试截图、页面快照、录屏、临时日志、草稿、一次性验证脚本及输出均放在这里。已有工具使用的 `test-output/` 和 `ui-design-runs/` 继续按原规则忽略。
- README 配图、产品素材、设计对照图、测试基准截图和用户要求交付的图片保存在对应项目目录。仓库的 `design/`、`docs/design/`、`docs/shots/` 已有设计资料和历史真机截图。用途不明的文件保留并列给维护者确认。

## 提交前检查

1. 运行 `git status`，区分本次改动和已有工作。检查文件内容时使用脱敏输出。
2. 使用 `git add -- <明确的文件路径>` 逐项暂存。运行 `git diff --staged --stat` 并再次查看 `git status`，逐个确认待提交文件属于本次任务。
3. 修改忽略规则时，用 `git check-ignore -v -- <路径>` 检查本地配置及临时产物，用 `git check-ignore --no-index -q -- <路径>` 检查示例或已跟踪资产是否会被忽略。用 `git ls-files -- <路径>` 核对实际跟踪状态。新增规则不会取消已有跟踪。
