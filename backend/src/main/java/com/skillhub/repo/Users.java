package com.skillhub.repo;

import com.skillhub.util.Sql;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class Users {

    public record Row(long id, String email, String nickname, String passwordHash, String avatarColor,
                      String role, String status, int failedAttempts, String lockedUntil,
                      String nicknameUpdatedAt, String createdAt,
                      boolean hasAvatar, String avatarUpdatedAt, boolean contactable) {
    }

    public record AdminRow(long id, String email, String nickname, String avatarColor, String role,
                           String status, String passwordHash, String createdAt, long skillCount,
                           long resolvedReportCount, long pendingReportCount) {
    }

    private static final RowMapper<Row> MAPPER = (rs, i) -> new Row(
            rs.getLong("id"),
            rs.getString("email"),
            rs.getString("nickname"),
            rs.getString("password_hash"),
            rs.getString("avatar_color"),
            rs.getString("role"),
            rs.getString("status"),
            rs.getInt("failed_attempts"),
            rs.getString("locked_until"),
            rs.getString("nickname_updated_at"),
            rs.getString("created_at"),
            rs.getBoolean("has_avatar"),
            rs.getString("avatar_updated_at"),
            rs.getBoolean("contactable"));

    /** 显式列 + 计算标记：base64 大字段只走 findAvatarData，不拖进常用查询。 */
    private static final String SELECT = """
            SELECT id, email, nickname, password_hash, avatar_color, role, status,
                   failed_attempts, locked_until, nickname_updated_at, created_at,
                   avatar_updated_at, contactable, (avatar_data IS NOT NULL) AS has_avatar
            FROM users
            """;

    private static final RowMapper<AdminRow> ADMIN_MAPPER = (rs, i) -> new AdminRow(
            rs.getLong("id"),
            rs.getString("email"),
            rs.getString("nickname"),
            rs.getString("avatar_color"),
            rs.getString("role"),
            rs.getString("status"),
            rs.getString("password_hash"),
            rs.getString("created_at"),
            rs.getLong("skill_count"),
            rs.getLong("resolved_report_count"),
            rs.getLong("pending_report_count"));

    private static final String ADMIN_SELECT = """
            SELECT u.id, u.email, u.nickname, u.avatar_color, u.role, u.status,
                   u.password_hash, u.created_at,
                   (SELECT COUNT(*) FROM skills s WHERE s.author_id = u.id AND s.status = 'published')
                       AS skill_count,
                   (SELECT COUNT(DISTINCT r.skill_id) FROM reports r
                    JOIN skills rs ON rs.id = r.skill_id
                    WHERE rs.author_id = u.id AND r.status = 'resolved')
                       AS resolved_report_count,
                   (SELECT COUNT(*) FROM reports r
                    JOIN skills rs ON rs.id = r.skill_id
                    WHERE rs.author_id = u.id AND r.status = 'pending')
                       AS pending_report_count
            FROM users u
            """;

    private final JdbcTemplate jdbc;

    public Users(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Row> findById(long id) {
        List<Row> rows = jdbc.query(SELECT + " WHERE id = ?", MAPPER, id);
        return rows.stream().findFirst();
    }

    public Optional<Row> findByEmail(String email) {
        List<Row> rows = jdbc.query(SELECT + " WHERE email = ?", MAPPER, email);
        return rows.stream().findFirst();
    }

    public Optional<Row> findByNickname(String nickname) {
        List<Row> rows = jdbc.query(SELECT + " WHERE nickname = ?", MAPPER, nickname);
        return rows.stream().findFirst();
    }

    public long insert(String email, String nickname, String passwordHash, String avatarColor, String createdAt) {
        return Sql.insert(jdbc,
                "INSERT INTO users (email, nickname, password_hash, avatar_color, role, status, created_at) "
                        + "VALUES (?, ?, ?, ?, 'user', 'active', ?)",
                email, nickname, passwordHash, avatarColor, createdAt);
    }

    public void updateNickname(long id, String nickname, String at) {
        jdbc.update("UPDATE users SET nickname = ?, nickname_updated_at = ? WHERE id = ?", nickname, at, id);
    }

    public void updateAvatar(long id, String base64, String at) {
        jdbc.update("UPDATE users SET avatar_data = ?, avatar_updated_at = ? WHERE id = ?", base64, at, id);
    }

    /** base64 大字段独立读取，避免常用查询拖带。 */
    public Optional<String> findAvatarData(long id) {
        List<String> rows = jdbc.query(
                "SELECT avatar_data FROM users WHERE id = ? AND avatar_data IS NOT NULL",
                (rs, i) -> rs.getString(1), id);
        return rows.stream().findFirst();
    }

    public void updatePasswordHash(long id, String hash) {
        jdbc.update("UPDATE users SET password_hash = ?, failed_attempts = 0, locked_until = NULL WHERE id = ?",
                hash, id);
    }

    public void updateStatus(long id, String status) {
        jdbc.update("UPDATE users SET status = ? WHERE id = ?", status, id);
    }

    /** 作者是否允许其他登录用户查看邮箱；只影响联系入口，不影响账号状态。 */
    public void updateContactable(long id, boolean contactable) {
        jdbc.update("UPDATE users SET contactable = ? WHERE id = ?", contactable, id);
    }

    public void setRole(long id, String role) {
        jdbc.update("UPDATE users SET role = ? WHERE id = ?", role, id);
    }

    public void recordFailure(long id, int failedAttempts, String lockedUntil) {
        jdbc.update("UPDATE users SET failed_attempts = ?, locked_until = ? WHERE id = ?",
                failedAttempts, lockedUntil, id);
    }

    public void clearFailures(long id) {
        jdbc.update("UPDATE users SET failed_attempts = 0, locked_until = NULL WHERE id = ?", id);
    }

    /** 已通过审核的技能数（被下架的不算），用于判断是否「信任作者」。 */
    public long countPublishedSkills(long authorId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM skills WHERE author_id = ? AND status = 'published'", Long.class, authorId);
        return count == null ? 0 : count;
    }

    public List<AdminRow> page(int offset, int limit) {
        return jdbc.query(ADMIN_SELECT + " ORDER BY u.created_at DESC, u.id DESC LIMIT ? OFFSET ?",
                ADMIN_MAPPER, limit, offset);
    }

    public Optional<AdminRow> findAdminRow(long id) {
        List<AdminRow> rows = jdbc.query(ADMIN_SELECT + " WHERE  u.id = ?", ADMIN_MAPPER, id);
        return rows.stream().findFirst();
    }

    public long countAll() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM users", Long.class);
        return count == null ? 0 : count;
    }
}
