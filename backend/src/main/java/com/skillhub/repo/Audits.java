package com.skillhub.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class Audits {

    public record Row(long id, long adminId, String action, String targetType, long targetId, String note,
                      String createdAt, String adminNickname) {
    }

    public record Page(List<Row> items, long total) {
    }

    private static final RowMapper<Row> MAPPER = (rs, i) -> new Row(
            rs.getLong("id"),
            rs.getLong("admin_id"),
            rs.getString("action"),
            rs.getString("target_type"),
            rs.getLong("target_id"),
            rs.getString("note"),
            rs.getString("created_at"),
            rs.getString("admin_nickname"));

    private final JdbcTemplate jdbc;

    public Audits(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void log(long adminId, String action, String targetType, long targetId, String note, String createdAt) {
        jdbc.update("INSERT INTO audit_logs (admin_id, action, target_type, target_id, note, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                adminId, action, targetType, targetId, note, createdAt);
    }

    public Page page(int offset, int limit) {
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs", Long.class);
        List<Row> items = jdbc.query("""
                        SELECT a.*, u.nickname AS admin_nickname
                        FROM audit_logs a LEFT JOIN users u ON u.id = a.admin_id
                        ORDER BY a.created_at DESC, a.id DESC
                        LIMIT ? OFFSET ?
                        """, MAPPER, limit, offset);
        return new Page(items, total == null ? 0 : total);
    }
}
