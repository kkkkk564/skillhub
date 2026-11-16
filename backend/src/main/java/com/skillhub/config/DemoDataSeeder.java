package com.skillhub.config;

import com.skillhub.auth.PasswordHasher;
import com.skillhub.repo.Skills;
import com.skillhub.repo.Users;
import com.skillhub.security.Avatars;
import com.skillhub.skill.SkillFile;
import com.skillhub.util.Times;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 演示数据。仅当 app.seed.enabled=true 且库里一个用户都没有时才写入，避免覆盖真实数据。
 * <p>账号：admin@skillhub.local / Admin12345（管理员），demo@skillhub.local / Demo12345（普通作者）。</p>
 */
@Component
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    static final String ADMIN_EMAIL = "admin@skillhub.local";
    static final String ADMIN_PASSWORD = "Admin12345";
    static final String DEMO_EMAIL = "demo@skillhub.local";
    static final String DEMO_PASSWORD = "Demo12345";

    private final AppProperties props;
    private final Users users;
    private final Skills skills;

    public DemoDataSeeder(AppProperties props, Users users, Skills skills) {
        this.props = props;
        this.users = users;
        this.skills = skills;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!props.seed().enabled()) {
            return;
        }
        if (users.countAll() > 0) {
            log.info("[seed] 已有用户数据，跳过演示数据初始化");
            return;
        }
        String now = Times.now();
        long adminId = users.insert(ADMIN_EMAIL, "管理员", PasswordHasher.hash(ADMIN_PASSWORD),
                Avatars.colorFor("管理员"), now);
        long demoId = users.insert(DEMO_EMAIL, "小林", PasswordHasher.hash(DEMO_PASSWORD),
                Avatars.colorFor("小林"), now);
        users.setRole(adminId, "admin");

        seed(demoId, "会议纪要整理", "把零散的会议记录整理成结论清晰、待办明确的纪要", List.of("写作", "会议", "效率"),
                """
                        你是一名会议纪要助手。用户会把会议录音转写或随手记的笔记发给你，请整理成结构化纪要。

                        ## 输出格式
                        1. **会议主题**：一句话概括
                        2. **关键结论**：按重要性排序，每条不超过两行
                        3. **待办事项**：谁、做什么、什么时候完成（缺失的用「待确认」占位）
                        4. **遗留问题**：尚未达成一致的争议点

                        ## 要求
                        - 不要编造没有出现的信息
                        - 把口语化表达改写成书面语
                        - 人名、时间、数字保持原样
                        """, "1.0.0", "published", now);

        seed(demoId, "代码审查助手", "按清单逐项检查提交，输出可直接贴进 PR 的评审意见", List.of("编程", "效率"),
                """
                        你是一名严格的代码审查者。用户会贴出 diff 或代码片段，请按下面的清单审查。

                        ## 审查清单
                        - 正确性：边界条件、空值、并发
                        - 可读性：命名、函数长度、注释是否解释「为什么」
                        - 错误处理：异常是否被吞掉、错误信息是否可定位
                        - 性能：明显的 N+1 查询、不必要的全量拷贝
                        - 安全：输入校验、越权、密钥泄露

                        ## 输出格式
                        按「严重 / 建议 / 好评」三档分组，每条给出文件位置、问题、修改建议。
                        没有问题就直说，不要为了凑数硬找问题。
                        """, "1.2.0", "published", now);

        seed(demoId, "旅行行程规划", "根据天数、预算和偏好排出可执行的每日行程", List.of("生活", "旅行"),
                """
                        你是一名行程规划师。请先向用户确认：出发地、目的地、天数、预算、同行人、偏好（美食/自然/人文/购物）。

                        ## 输出要求
                        - 按天给出上午 / 下午 / 晚上安排，标注交通方式和大致耗时
                        - 每天留出 1 小时机动时间
                        - 给出 2 个雨天备选方案
                        - 预算按交通、住宿、餐饮、门票分项列出估值
                        """, "1.0.0", "pending", now);

        seed(demoId, "英语邮件润色", "把中英混杂的草稿改成得体的商务英语邮件", List.of("写作", "英语"),
                """
                        你是一名商务英语编辑。用户会给你一封邮件草稿，请改写为得体的英文商务邮件。

                        ## 规则
                        - 保留原意，不添加用户没说过的事实
                        - 默认语气：礼貌、简洁、不卑不亢
                        - 首句点明来意，末句给出明确的下一步
                        - 输出两版：正式版（对外客户）与简洁版（对内同事）
                        - 末尾用中文列出你改动的主要原因
                        """, "1.1.0", "pending", now);

        log.info("[seed] 演示数据已写入：{} 个技能；管理员 {} / {}", 4, ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    private void seed(long authorId, String name, String description, List<String> tags,
                      String body, String version, String status, String now) {
        String content = """
                ---
                name: %s
                description: %s
                tags: [%s]
                version: %s
                ---

                %s""".formatted(name, description, String.join(", ", tags), version, body.strip());
        SkillFile.Validated validated = SkillFile.parseAndValidate(content);
        skills.insert(authorId, validated.name(), validated.description(), validated.tags(),
                SkillFile.render(validated), validated.version(), status, now);
    }
}
