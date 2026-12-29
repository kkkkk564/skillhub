package com.skillhub.auth;

import com.skillhub.config.AppProperties;
import com.skillhub.util.Times;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

/**
 * 会话令牌：32 字节随机串（base64url），存 sessions 表，服务端可随时吊销。
 */
@Service
public class TokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final AppProperties props;

    public TokenService(JdbcTemplate jdbc, AppProperties props) {
        this.jdbc = jdbc;
        this.props = props;
    }

    public record Issued(String token, String expiresAt) {
    }

    public Issued issue(long userId) {
        String token = newToken();
        String now = Times.now();
        String expiresAt = Times.plusDays(props.tokenTtlDays());
        jdbc.update("INSERT INTO sessions (token, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)",
                token, userId, now, expiresAt);
        // 顺手清掉该用户已过期的会话，避免表无限增长
        jdbc.update("DELETE FROM sessions WHERE user_id = ? AND expires_at < ?", userId, now);
        return new Issued(token, expiresAt);
    }

    /** 解析 token；过期、用户被封禁或不存在都返回 empty。 */
    public Optional<CurrentUser> resolve(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        List<CurrentUser> rows = jdbc.query("""
                        SELECT u.id, u.email, u.nickname, u.avatar_color, u.role, u.status, s.expires_at
                        FROM sessions s JOIN users u ON u.id = s.user_id
                        WHERE s.token = ?
                        """,
                (rs, i) -> new CurrentUser(rs.getLong("id"), rs.getString("email"),
                        rs.getString("nickname"), rs.getString("avatar_color"),
                        rs.getString("role"), rs.getString("status")),
                token);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        String expiresAt = jdbc.queryForObject("SELECT expires_at FROM sessions WHERE token = ?", String.class, token);
        if (expiresAt == null || expiresAt.compareTo(Times.now()) <= 0) {
            jdbc.update("DELETE FROM sessions WHERE token = ?", token);
            return Optional.empty();
        }
        CurrentUser user = rows.get(0);
        if (!"active".equals(user.status())) {
            return Optional.empty();
        }
        return Optional.of(user);
    }

    public void revoke(String token) {
        if (token != null && !token.isBlank()) {
            jdbc.update("DELETE FROM sessions WHERE token = ?", token);
        }
    }

    /** 是否为仍然有效、但账号已被封禁的 token；用于给出可识别的封禁提示。 */
    public boolean isBanned(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        Integer count = jdbc.queryForObject("""
                        SELECT COUNT(*)
                        FROM sessions s JOIN users u ON u.id = s.user_id
                        WHERE s.token = ? AND s.expires_at > ? AND u.status = 'banned'
                        """,
                Integer.class, token, Times.now());
        return count != null && count > 0;
    }

    public void revokeAll(long userId) {
        jdbc.update("DELETE FROM sessions WHERE user_id = ?", userId);
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
