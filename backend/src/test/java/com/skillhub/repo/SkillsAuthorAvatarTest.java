package com.skillhub.repo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 发现/搜索列表 join 作者时须带「是否有头像」标记，供 DTO 组装 avatarUrl。 */
class SkillsAuthorAvatarTest {

    private JdbcTemplate jdbc;
    private Skills skills;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:skills_author_avatar;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        ds.setDriverClassName("org.h2.Driver");
        new ResourceDatabasePopulator(new ClassPathResource("test-schema.sql")).execute(ds);
        jdbc = new JdbcTemplate(ds);
        skills = new Skills(jdbc);
        jdbc.update("DELETE FROM skills");
        jdbc.update("DELETE FROM users");
        jdbc.update("INSERT INTO users (id, email, nickname, created_at) VALUES (1, 'a@b.c', '有头像', '2026-01-01T00:00:00.000Z')");
        jdbc.update("INSERT INTO users (id, email, nickname, created_at) VALUES (2, 'd@e.f', '没头像', '2026-01-01T00:00:00.000Z')");
        jdbc.update("UPDATE users SET avatar_data = 'aGVsbG8=', avatar_updated_at = '2026-11-19T10:00:00.000Z' WHERE id = 1");
        jdbc.update("INSERT INTO skills (id, author_id, name, description, content_md, version, status, created_at, updated_at) "
                + "VALUES (10, 1, '甲', '描述', '# 内容', '1.0.0', 'published', '2026-11-01T00:00:00.000Z', '2026-11-01T00:00:00.000Z')");
        jdbc.update("INSERT INTO skills (id, author_id, name, description, content_md, version, status, created_at, updated_at) "
                + "VALUES (11, 2, '乙', '描述', '# 内容', '1.0.0', 'published', '2026-11-02T00:00:00.000Z', '2026-11-02T00:00:00.000Z')");
    }

    @Test
    void listCarriesAuthorHasAvatarFlag() {
        Skills.Page page = skills.searchPublished(null, false, "new", 0, 20);

        assertEquals(2, page.items().size());
        for (Skills.Row row : page.items()) {
            if (row.id() == 10L) {
                assertEquals(true, row.authorHasAvatar());
            } else {
                assertEquals(false, row.authorHasAvatar());
            }
        }
    }
}