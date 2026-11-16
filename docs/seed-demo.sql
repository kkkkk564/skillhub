INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (2,'周报生成器','把一周的提交记录和待办整理成一份能直接发出去的周报，写清进展、风险与下周计划。','["效率","写作"]','|效率|写作|','---
name: 周报生成器
description: 把一周的提交记录和待办整理成一份能直接发出去的周报，写清进展、风险与下周计划。
tags: [效率写作]
version: 1.3.0
---

## 什么时候用
每到周五下午，手上散着一堆提交记录和聊天记录，不确定该怎么写。

## 怎么做
1. 先按项目分组，每组列出做了什么、结果是什么
2. 单独写风险：哪些事卡住了、需要谁拍板
3. 下周计划只写三件最重要的事','1.3.0','published',128,0,'2026-11-16T13:10:52.901Z','2026-11-16T13:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (1,'SQL 慢查询优化','读执行计划，给出索引建议和改写方案，并解释慢在哪一步。','["编程","效率"]','|编程|效率|','---
name: SQL 慢查询优化
description: 读执行计划，给出索引建议和改写方案，并解释慢在哪一步。
tags: [编程效率]
version: 2.0.1
---

## 输入
执行计划（EXPLAIN 结果）和表结构

## 输出
- 慢在哪一步：全表扫描、回表还是临时表
- 索引怎么加，为什么这么加
- 改写后的 SQL','2.0.1','published',96,0,'2026-11-16T10:10:52.901Z','2026-11-16T10:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (2,'小红书种草文案','把产品卖点改写成小红书风格的笔记，含标题、正文和话题标签。','["写作","电商"]','|写作|电商|','---
name: 小红书种草文案
description: 把产品卖点改写成小红书风格的笔记，含标题、正文和话题标签。
tags: [写作电商]
version: 1.0.0
---

## 输出格式
标题三选一，带一点情绪；正文分三段：痛点、体验、结论；末尾给 5 个话题。

## 注意
不写功效承诺，不用极限词。','1.0.0','published',214,0,'2026-11-15T17:10:52.901Z','2026-11-15T17:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (1,'面试题生成器','按岗位 JD 出十道递进难度的面试题，附参考答案与评分点。','["招聘","写作"]','|招聘|写作|','---
name: 面试题生成器
description: 按岗位 JD 出十道递进难度的面试题，附参考答案与评分点。
tags: [招聘写作]
version: 1.1.0
---

## 怎么做
先读 JD 提取三个核心能力，再按 3 易 5 中 2 难分配。
每题给：考察点、及格线答案、加分答案。','1.1.0','published',73,0,'2026-11-15T13:10:52.901Z','2026-11-15T13:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (2,'合同风险审查','逐条标出合同中对你不利的条款，给出替代表述和谈判建议。','["法务","效率"]','|法务|效率|','---
name: 合同风险审查
description: 逐条标出合同中对你不利的条款，给出替代表述和谈判建议。
tags: [法务效率]
version: 1.0.2
---

## 关注点
付款节点、违约责任、单方解约权、知识产权归属、争议解决地。

## 输出
表格：条款原文 / 风险 / 建议改法 / 谈判优先级','1.0.2','published',41,0,'2026-11-14T15:10:52.901Z','2026-11-14T15:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (2,'简历逐句润色','把经历改写成有数字、有影响力的表达，控制在一页以内。','["招聘","写作"]','|招聘|写作|','---
name: 简历逐句润色
description: 把经历改写成有数字、有影响力的表达，控制在一页以内。
tags: [招聘写作]
version: 1.4.0
---

## 原则
动词开头、结果可量化、删掉形容词。

## 例子
差：负责了后台系统的开发
好：重构订单查询，P99 从 1.2s 降到 180ms','1.4.0','published',305,0,'2026-11-13T15:10:52.901Z','2026-11-13T15:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (1,'需求拆解成用户故事','一句话需求拆成用户故事、验收标准和边界情况清单。','["产品","效率"]','|产品|效率|','---
name: 需求拆解成用户故事
description: 一句话需求拆成用户故事、验收标准和边界情况清单。
tags: [产品效率]
version: 1.0.0
---

## 输出
- 角色 / 目标 / 价值 三段式用户故事
- 每条故事给 2 到 4 条验收标准
- 单列不做的边界：空态、超时、权限不足','1.0.0','published',58,0,'2026-11-12T15:10:52.901Z','2026-11-12T15:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (2,'数据看板异常解读','指标突变时给出可能原因、需要补充的数据和下一步验证动作。','["数据","分析"]','|数据|分析|','---
name: 数据看板异常解读
description: 指标突变时给出可能原因、需要补充的数据和下一步验证动作。
tags: [数据分析]
version: 0.9.0
---

## 思路
先区分真变化还是口径变化，再分内部原因和外部原因。
每条原因都要给一个可以立刻验证的动作。','0.9.0','published',19,0,'2026-11-10T15:10:52.901Z','2026-11-10T15:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (1,'邮件回复助手','根据上下文写一封简短、得体、带明确行动项的回复邮件。','["写作","英语"]','|写作|英语|','---
name: 邮件回复助手
description: 根据上下文写一封简短、得体、带明确行动项的回复邮件。
tags: [写作英语]
version: 1.2.1
---

## 结构
先给对方结论，再给理由，最后给下一步和时间点。
中文和英文各给一版。','1.2.1','published',167,0,'2026-11-08T15:10:52.901Z','2026-11-08T15:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (2,'单元测试补全','为给定类补齐边界与异常路径的单元测试，并说明每条用例守的是什么。','["编程","测试"]','|编程|测试|','---
name: 单元测试补全
description: 为给定类补齐边界与异常路径的单元测试，并说明每条用例守的是什么。
tags: [编程测试]
version: 1.0.0
---

## 覆盖清单
空值、边界值、并发、异常传播、幂等。
每条用例用一行注释写清防的是哪种回归。','1.0.0','published',88,0,'2026-11-05T15:10:52.901Z','2026-11-05T15:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (2,'读书笔记结构化','把划线内容整理成观点、论据、我的判断三层结构。','["写作","效率"]','|写作|效率|','---
name: 读书笔记结构化
description: 把划线内容整理成观点、论据、我的判断三层结构。
tags: [写作效率]
version: 1.0.0
---

## 输出
每章一节，每节不超过五行：作者观点 / 支撑论据 / 我的判断。','1.0.0','published',33,0,'2026-11-03T15:10:52.901Z','2026-11-03T15:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (2,'竞品分析框架','按功能、价格、渠道三轴拆竞品，输出可落地的差异化建议。','["产品","分析"]','|产品|分析|','---
name: 竞品分析框架
tags: [产品]
version: 1.0.0
---

## 三轴
功能覆盖、价格带、渠道触达。','1.0.0','pending',0,0,'2026-11-16T09:10:52.901Z','2026-11-16T09:10:52.901Z');
INSERT INTO skills (author_id,name,description,tags,tags_text,content_md,version,status,use_count,report_count,created_at,updated_at) VALUES (2,'周会主持稿','给 30 分钟周会准备议程、时间盒和会后跟进清单。','["效率","写作"]','|效率|写作|','---
name: 周会主持稿
tags: [效率]
version: 1.0.0
---

## 议程
5 分钟同步、15 分钟议题、10 分钟决策。','1.0.0','pending',0,0,'2026-11-16T06:10:52.901Z','2026-11-16T06:10:52.901Z');
