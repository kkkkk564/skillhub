package com.skillhub.repo;

import com.skillhub.util.Sql;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class EmailCodes {

    public record Row(long id, String email, String codeHash, String scene, int attempts,
                      String expiresAt, String usedAt, String createdAt) {
    }

    private static final RowMapper<Row> MAPPER = (rs, i) -> new Row(
            rs.getLong("id"),
            rs.getString("email"),
            rs.getString("code_hash"),
            rs.getString("scene"),
            rs.getInt("attempts"),
            rs.getString("expires_at"),
            rs.getString("used_at"),
            rs.getString("created_at"));

    private final JdbcTemplate jdbc;

    public EmailCodes(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long insert(String email, String codeHash, String scene, String expiresAt, String createdAt) {
        return Sql.insert(jdbc,
                "INSERT INTO email_codes (email, code_hash, scene, expires_at, created_at) VALUES (?, ?, ?, ?, ?)",
                email, codeHash, scene, expiresAt, createdAt);
    }

    /** 该邮箱最近一条验证码（不区分 scene），用于 60 秒间隔与每日额度判断。 */
    public Optional<Row> latestForEmail(String email) {
        List<Row> rows = jdbc.query(
                "SELECT * FROM email_codes WHERE email = ? ORDER BY id DESC LIMIT 1", MAPPER, email);
        return rows.stream().findFirst();
    }

    /** 该邮箱某场景下最近一条可用验证码。 */
    public Optional<Row> latestActive(String email, String scene) {
        List<Row> rows = jdbc.query(
                "SELECT * FROM email_codes WHERE email = ? AND scene = ? AND used_at IS NULL "
                        + "ORDER BY id DESC LIMIT 1", MAPPER, email, scene);
        return rows.stream().findFirst();
    }

    public long countCreatedSince(String email, String since) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM email_codes WHERE email = ? AND created_at >= ?", Long.class, email, since);
        return count == null ? 0 : count;
    }

    public void incrementAttempts(long id) {
        jdbc.update("UPDATE email_codes SET attempts = attempts + 1 WHERE id = ?", id);
    }

    public void markUsed(long id, String at) {
        jdbc.update("UPDATE email_codes SET used_at = ? WHERE id = ?", at, id);
    }

    /** 同一场景下旧验证码作废，避免多封邮件里的码都能用。 */
    public void invalidatePrevious(String email, String scene, String at) {
        jdbc.update("UPDATE email_codes SET used_at = ? WHERE email = ? AND scene = ? AND used_at IS NULL",
                at, email, scene);
    }
}
