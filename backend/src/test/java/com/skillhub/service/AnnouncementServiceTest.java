package com.skillhub.service;

import com.skillhub.auth.CurrentUser;
import com.skillhub.config.AppProperties;
import com.skillhub.repo.Announcements;
import com.skillhub.repo.Audits;
import com.skillhub.web.ApiException;
import com.skillhub.web.Dtos;
import com.skillhub.web.PageDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 公告「只保留最新一条」：发布覆盖旧公告、读取只返回一条、失败不丢旧公告。 */
class AnnouncementServiceTest {

    private JdbcTemplate jdbc;
    private AnnouncementService service;

    private static final CurrentUser ADMIN =
            new CurrentUser(1, "admin@b.c", "管理员", "#5B8DEF", "admin", "active");
    private static final CurrentUser USER =
            new CurrentUser(2, "u@b.c", "用户", "#5B8DEF", "user", "active");

    /** 只要求魔数正确，服务端不做完整解码。 */
    private static final byte[] PNG = {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0
    };

    @BeforeEach
    void setUp() {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:announcement_service;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        ds.setDriverClassName("org.h2.Driver");
        new ResourceDatabasePopulator(new ClassPathResource("test-schema.sql")).execute(ds);
        jdbc = new JdbcTemplate(ds);
        jdbc.update("DELETE FROM audit_logs");
        jdbc.update("DELETE FROM announcements");
        jdbc.update("DELETE FROM skills");
        jdbc.update("DELETE FROM users");
        jdbc.update("INSERT INTO users (id, email, nickname, role, created_at) "
                + "VALUES (1, 'admin@b.c', '管理员', 'admin', '2026-01-01T00:00:00.000Z')");
        jdbc.update("INSERT INTO users (id, email, nickname, role, created_at) "
                + "VALUES (2, 'u@b.c', '用户', 'user', '2026-01-01T00:00:00.000Z')");

        AppProperties props = new AppProperties(true, 7, 5, 60, 10, 5, 5, 15, 30, 3, "pepper", "*", "",
                new AppProperties.Smtp("localhost", 25, "", "", "", false),
                new AppProperties.Seed(false));
        service = new AnnouncementService(new Announcements(jdbc), new Audits(jdbc), new Assembler(props));
    }

    private long count() {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM announcements", Long.class);
        return n == null ? 0 : n;
    }

    @Test
    void publishReplacesOldAnnouncementAndListReturnsOnlyLatest() {
        Dtos.Announcement first = service.publish(ADMIN, "第一条", "旧公告", null);
        Dtos.Announcement second = service.publish(ADMIN, "第二条", "新公告", null);

        assertTrue(second.id() > first.id(), "新公告 id 必须递增，旧客户端的未读红点才能正常工作");
        assertEquals(1, count(), "发布新公告后旧公告必须从库里消失");

        PageDto<Dtos.Announcement> page = service.list(1, 20);
        assertEquals(1, page.total());
        assertEquals(1, page.items().size());
        assertEquals("第二条", page.items().get(0).title());
        assertEquals(second.id(), page.items().get(0).id());

        assertTrue(service.list(2, 20).items().isEmpty(), "公告只有一条，第二页必须为空");
        assertEquals(2L, jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs", Long.class));
    }

    @Test
    void publishWithImageReplacesOldImageAndImageIsReadable() {
        Dtos.Announcement first = service.publish(ADMIN, "带图", "旧图", Base64.getEncoder().encodeToString(PNG));
        AnnouncementService.Avatar avatar = service.image(first.id());
        assertArrayEquals(PNG, avatar.bytes());
        assertEquals("image/png", avatar.mime());

        Dtos.Announcement second = service.publish(ADMIN, "不带图", "新公告", null);
        assertNull(second.imageUrl());
        ApiException ex = assertThrows(ApiException.class, () -> service.image(first.id()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertEquals("IMAGE_NOT_FOUND", ex.getCode());
    }

    @Test
    void invalidImageDoesNotDeleteExistingAnnouncement() {
        service.publish(ADMIN, "保留的公告", "旧内容", null);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.publish(ADMIN, "坏图", "不该覆盖", "!!!not-base64!!!"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("IMAGE_INVALID", ex.getCode());

        assertEquals(1, count());
        assertEquals("保留的公告", service.list(1, 20).items().get(0).title());

        // 合法 base64 但魔数不是 JPEG/PNG/WebP，同样不能覆盖
        String notImage = Base64.getEncoder().encodeToString("hello".getBytes());
        ApiException bad = assertThrows(ApiException.class,
                () -> service.publish(ADMIN, "坏图", "不该覆盖", notImage));
        assertEquals("IMAGE_INVALID", bad.getCode());
        assertEquals("保留的公告", service.list(1, 20).items().get(0).title());
    }

    @Test
    void emptyDatabaseReturnsEmptyList() {
        PageDto<Dtos.Announcement> page = service.list(1, 20);
        assertEquals(0, page.total());
        assertTrue(page.items().isEmpty());
    }

    @Test
    void nonAdminCannotPublish() {
        ApiException ex = assertThrows(ApiException.class,
                () -> service.publish(USER, "越权", "内容", null));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("ADMIN_ONLY", ex.getCode());
        assertEquals(0, count());
    }
}
