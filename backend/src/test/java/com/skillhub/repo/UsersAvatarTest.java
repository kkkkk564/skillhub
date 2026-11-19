package com.skillhub.repo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 头像 base64 独立读写；常用查询只带 hasAvatar 标记，不拖大字段。 */
class UsersAvatarTest {

    private JdbcTemplate jdbc;
    private Users users;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:users_avatar;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        ds.setDriverClassName("org.h2.Driver");
        new ResourceDatabasePopulator(new ClassPathResource("test-schema.sql")).execute(ds);
        jdbc = new JdbcTemplate(ds);
        users = new Users(jdbc);
        jdbc.update("DELETE FROM skills");
        jdbc.update("DELETE FROM users");
        jdbc.update("INSERT INTO users (id, email, nickname, created_at) VALUES (1, 'a@b.c', '作者', '2026-01-01T00:00:00.000Z')");
    }

    @Test
    void avatarRoundTripAndHasAvatarFlag() {
        assertFalse(users.findById(1).orElseThrow().hasAvatar());
        assertTrue(users.findAvatarData(1).isEmpty());

        users.updateAvatar(1, "aGVsbG8=", "2026-11-19T10:00:00.000Z");

        assertEquals("aGVsbG8=", users.findAvatarData(1).orElseThrow());
        Users.Row row = users.findById(1).orElseThrow();
        assertTrue(row.hasAvatar());
        assertEquals("2026-11-19T10:00:00.000Z", row.avatarUpdatedAt());
    }
}