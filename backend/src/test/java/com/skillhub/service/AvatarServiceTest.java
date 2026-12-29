package com.skillhub.service;

import com.skillhub.auth.CurrentUser;
import com.skillhub.config.AppProperties;
import com.skillhub.repo.Skills;
import com.skillhub.repo.Users;
import com.skillhub.web.ApiException;
import com.skillhub.web.Dtos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 上传校验（空/非法 base64/坏魔数/超 200KB）与 avatarUrl 组装、公开读字节往返。 */
class AvatarServiceTest {

    private JdbcTemplate jdbc;
    private UserService service;
    private byte[] jpeg;

    private static final CurrentUser ME =
            new CurrentUser(1, "a@b.c", "作者", "#5B8DEF", "user", "active");

    @BeforeEach
    void setUp() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:avatar_service;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        ds.setDriverClassName("org.h2.Driver");
        new ResourceDatabasePopulator(new ClassPathResource("test-schema.sql")).execute(ds);
        jdbc = new JdbcTemplate(ds);
        jdbc.update("DELETE FROM skills");
        jdbc.update("DELETE FROM users");
        jdbc.update("INSERT INTO users (id, email, nickname, created_at) VALUES (1, 'a@b.c', '作者', '2026-01-01T00:00:00.000Z')");
        AppProperties props = new AppProperties(true, 7, 5, 60, 10, 5, 5, 15, 30, 3, "pepper", "*", "",
                new AppProperties.Smtp("localhost", 25, "", "", "", false),
                new AppProperties.Seed(false));
        service = new UserService(new Users(jdbc), new Skills(jdbc), new Assembler(props), props);

        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", out);
        jpeg = out.toByteArray();
    }

    private ApiException expect400(String base64) {
        ApiException ex = assertThrows(ApiException.class, () -> service.updateAvatar(ME, base64));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        return ex;
    }

    @Test
    void rejectsEmptyInvalidMagicAndOversize() {
        assertEquals("AVATAR_INVALID", expect400(null).getCode());
        assertEquals("AVATAR_INVALID", expect400("").getCode());
        assertEquals("AVATAR_INVALID", expect400("!!!not-base64!!!").getCode());
        // 合法 base64 但不是 JPEG/PNG 魔数
        assertEquals("AVATAR_INVALID",
                expect400(Base64.getEncoder().encodeToString("hello world, not an image".getBytes())).getCode());
        // 魔数正确但解码后超过 200KB
        byte[] big = new byte[200 * 1024 + 1];
        big[0] = (byte) 0xFF; big[1] = (byte) 0xD8; big[2] = (byte) 0xFF;
        assertEquals("AVATAR_TOO_LARGE", expect400(Base64.getEncoder().encodeToString(big)).getCode());
    }

    @Test
    void uploadReturnsMeWithVersionedAvatarUrlAndBytesRoundTrip() {
        assertNull(service.me(ME).avatarUrl());

        String base64 = Base64.getEncoder().encodeToString(jpeg);
        Dtos.Me me = service.updateAvatar(ME, base64);

        assertTrue(me.avatarUrl().startsWith("/api/v1/users/1/avatar?v="), me.avatarUrl());
        UserService.Avatar avatar = service.avatar(1);
        assertEquals("image/jpeg", avatar.mime());
        assertArrayEquals(jpeg, avatar.bytes());
    }

    @Test
    void avatarOfUserWithoutUploadIs404() {
        ApiException ex = assertThrows(ApiException.class, () -> service.avatar(1));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }
}