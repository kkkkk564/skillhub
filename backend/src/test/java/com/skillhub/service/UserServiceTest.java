package com.skillhub.service;

import com.skillhub.auth.CurrentUser;
import com.skillhub.config.AppProperties;
import com.skillhub.repo.Skills;
import com.skillhub.repo.Users;
import com.skillhub.util.Times;
import com.skillhub.web.ApiException;
import com.skillhub.web.Dtos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 昵称冷却：普通用户 30 天内只能改一次，管理员不受限。 */
class UserServiceTest {

    private JdbcTemplate jdbc;
    private UserService service;

    private static final CurrentUser ADMIN =
            new CurrentUser(1, "admin@b.c", "管理员", "#5B8DEF", "admin", "active");
    private static final CurrentUser USER =
            new CurrentUser(2, "u@b.c", "用户", "#5B8DEF", "user", "active");

    /** 刚改过名，普通用户 30 天内不能再改。 */
    private static final String RECENTLY_RENAMED = Times.now();

    @BeforeEach
    void setUp() {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:user_service;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        ds.setDriverClassName("org.h2.Driver");
        new ResourceDatabasePopulator(new ClassPathResource("test-schema.sql")).execute(ds);
        jdbc = new JdbcTemplate(ds);
        jdbc.update("DELETE FROM skills");
        jdbc.update("DELETE FROM users");
        jdbc.update("INSERT INTO users (id, email, nickname, role, created_at, nickname_updated_at) "
                + "VALUES (1, 'admin@b.c', '管理员', 'admin', '2026-01-01T00:00:00.000Z', ?)",
                RECENTLY_RENAMED);
        jdbc.update("INSERT INTO users (id, email, nickname, role, created_at, nickname_updated_at) "
                + "VALUES (2, 'u@b.c', '用户', 'user', '2026-01-01T00:00:00.000Z', ?)",
                RECENTLY_RENAMED);

        AppProperties props = new AppProperties(true, 7, 5, 60, 10, 5, 5, 15, 30, 3, "pepper", "*", "",
                new AppProperties.Smtp("localhost", 25, "", "", "", false),
                new AppProperties.Seed(false));
        service = new UserService(new Users(jdbc), new Skills(jdbc), new Assembler(props), props);
    }

    @Test
    void adminCanRenameDespiteCooldown() {
        Dtos.Me updated = service.updateNickname(ADMIN, "超级管理员");

        assertEquals("超级管理员", updated.nickname());
        assertEquals("超级管理员",
                jdbc.queryForObject("SELECT nickname FROM users WHERE id = 1", String.class));
        assertTrue(updated.canRenameAt().compareTo(Times.now()) <= 0,
                "管理员不应再返回未来的可改名时间");
    }

    @Test
    void normalUserIsStillBlockedByCooldown() {
        ApiException e = assertThrows(ApiException.class,
                () -> service.updateNickname(USER, "新昵称"));

        assertEquals("NICKNAME_COOLDOWN", e.getCode());
        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        assertNotNull(e.getDetails());
        assertEquals("用户",
                jdbc.queryForObject("SELECT nickname FROM users WHERE id = 2", String.class));
    }
}
