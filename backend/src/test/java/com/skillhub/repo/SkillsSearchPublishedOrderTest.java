package com.skillhub.repo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;

import javax.sql.DataSource;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 发现页列表（sort=new）必须按更新时间倒序，而不是创建时间。 */
class SkillsSearchPublishedOrderTest {

    private JdbcTemplate jdbc;
    private Skills skills;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:skillhub_order;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        ds.setDriverClassName("org.h2.Driver");
        new ResourceDatabasePopulator(new ClassPathResource("test-schema.sql")).execute(ds);
        jdbc = new JdbcTemplate(ds);
        skills = new Skills(jdbc);
        jdbc.update("DELETE FROM skills");
        jdbc.update("DELETE FROM users");
        jdbc.update("INSERT INTO users (id, email, nickname, created_at) VALUES (1, 'a@b.c', '作者', '2026-01-01T00:00:00.000Z')");
    }

    private void insertSkill(long id, String name, String createdAt, String updatedAt) {
        jdbc.update("INSERT INTO skills (id, author_id, name, description, content_md, version, status, created_at, updated_at) "
                        + "VALUES (?, 1, ?, '描述', '# 内容', '1.0.0', 'published', ?, ?)",
                id, name, createdAt, updatedAt);
    }

    @Test
    void newListOrdersByUpdatedAtDescEvenWhenCreatedAtOrderDiffers() {
        // 老技能刚更新、新技能从未更新：按更新时间排应老技能在前
        insertSkill(1, "老技能刚更新", "2026-11-01T00:00:00.000Z", "2026-11-19T08:00:00.000Z");
        insertSkill(2, "新技能未更新", "2026-11-18T00:00:00.000Z", "2026-11-18T00:00:00.000Z");

        Skills.Page page = skills.searchPublished(null, false, "new", 0, 20);

        assertEquals(List.of(1L, 2L), page.items().stream().map(Skills.Row::id).toList());
    }
}