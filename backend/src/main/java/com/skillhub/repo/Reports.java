package com.skillhub.repo;

import com.skillhub.util.Sql;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class Reports {

    /** 单条举报（管理端查看某技能的举报明细）。 */
    public record ItemRow(long id, long skillId, long reporterId, String reason, String detail, String status,
                          String handledAt, String createdAt, String reporterNickname, String reporterAvatarColor,
                          boolean reporterHasAvatar, String reporterAvatarUpdatedAt,
                          String skillName, String skillStatus, String authorNickname) {
    }

    /** 按技能聚合后的一行（举报列表页）。 */
    public record GroupRow(long skillId, String skillName, String skillStatus, String authorNickname,
                           long pendingCount, String latestAt) {
    }

    public record Page<T>(List<T> items, long total) {
    }

    private static final RowMapper<ItemRow> ITEM_MAPPER = (rs, i) -> new ItemRow(
            rs.getLong("id"),
            rs.getLong("skill_id"),
            rs.getLong("reporter_id"),
            rs.getString("reason"),
            rs.getString("detail"),
            rs.getString("status"),
            rs.getString("handled_at"),
            rs.getString("created_at"),
            rs.getString("reporter_nickname"),
            rs.getString("reporter_avatar_color"),
            rs.getBoolean("reporter_has_avatar"),
            rs.getString("reporter_avatar_updated_at"),
            rs.getString("skill_name"),
            rs.getString("skill_status"),
            rs.getString("author_nickname"));

    private static final RowMapper<GroupRow> GROUP_MAPPER = (rs, i) -> new GroupRow(
            rs.getLong("skill_id"),
            rs.getString("skill_name"),
            rs.getString("skill_status"),
            rs.getString("author_nickname"),
            rs.getLong("pending_count"),
            rs.getString("latest_at"));

    private final JdbcTemplate jdbc;

    public Reports(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long insert(long skillId, long reporterId, String reason, String detail, String createdAt) {
        return Sql.insert(jdbc,
                "INSERT INTO reports (skill_id, reporter_id, reason, detail, created_at) VALUES (?, ?, ?, ?, ?)",
                skillId, reporterId, reason, detail, createdAt);
    }

    public Optional<ItemRow> findByReporter(long reporterId, long skillId) {
        List<ItemRow> rows = jdbc.query("""
                        SELECT r.*, ru.nickname AS reporter_nickname, ru.avatar_color AS reporter_avatar_color,
                               (ru.avatar_data IS NOT NULL) AS reporter_has_avatar,
                               ru.avatar_updated_at AS reporter_avatar_updated_at,
                               s.name AS skill_name, s.status AS skill_status, au.nickname AS author_nickname
                        FROM reports r
                        JOIN users ru ON ru.id = r.reporter_id
                        JOIN skills s ON s.id = r.skill_id
                        JOIN users au ON au.id = s.author_id
                        WHERE r.reporter_id = ? AND r.skill_id = ?
                        """, ITEM_MAPPER, reporterId, skillId);
        return rows.stream().findFirst();
    }

    public List<ItemRow> bySkill(long skillId) {
        return jdbc.query("""
                        SELECT r.*, ru.nickname AS reporter_nickname, ru.avatar_color AS reporter_avatar_color,
                               (ru.avatar_data IS NOT NULL) AS reporter_has_avatar,
                               ru.avatar_updated_at AS reporter_avatar_updated_at,
                               s.name AS skill_name, s.status AS skill_status, au.nickname AS author_nickname
                        FROM reports r
                        JOIN users ru ON ru.id = r.reporter_id
                        JOIN skills s ON s.id = r.skill_id
                        JOIN users au ON au.id = s.author_id
                        WHERE r.skill_id = ?
                        ORDER BY r.created_at DESC, r.id DESC
                        """, ITEM_MAPPER, skillId);
    }

    /** 举报列表页：按技能聚合，被举报次数多的排前面。 */
    public Page<GroupRow> groups(int offset, int limit) {
        Long total = jdbc.queryForObject("SELECT COUNT(DISTINCT skill_id) FROM reports WHERE status = 'pending'",
                Long.class);
        List<GroupRow> items = jdbc.query("""
                        SELECT s.id AS skill_id, s.name AS skill_name, s.status AS skill_status,
                               u.nickname AS author_nickname,
                               COUNT(*) AS pending_count, MAX(r.created_at) AS latest_at
                        FROM reports r
                        JOIN skills s ON s.id = r.skill_id
                        JOIN users u ON u.id = s.author_id
                        WHERE r.status = 'pending'
                        GROUP BY s.id, s.name, s.status, u.nickname
                        ORDER BY pending_count DESC, latest_at DESC
                        LIMIT ? OFFSET ?
                        """, GROUP_MAPPER, limit, offset);
        return new Page<>(items, total == null ? 0 : total);
    }

    /** 聚合行里展示「举报原因」标签用：skillId -> 原因集合。 */
    public Map<Long, List<String>> pendingReasons(Collection<Long> skillIds) {
        if (skillIds.isEmpty()) {
            return Map.of();
        }
        String placeholders = String.join(",", Collections.nCopies(skillIds.size(), "?"));
        List<Object> args = new ArrayList<>(skillIds);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT skill_id, reason FROM reports WHERE status = 'pending' AND skill_id IN (" + placeholders + ")",
                args.toArray());
        Map<Long, List<String>> result = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            long skillId = ((Number) row.get("skill_id")).longValue();
            result.computeIfAbsent(skillId, k -> new ArrayList<>()).add((String) row.get("reason"));
        }
        return result;
    }

    /** 举报被处理（技能下架或举报被忽略）后，把该技能所有待处理举报置为终态。 */
    public void resolvePendingForSkill(long skillId, long adminId, String status, String at) {
        jdbc.update("UPDATE reports SET status = ?, handled_by = ?, handled_at = ? WHERE skill_id = ? AND status = 'pending'",
                status, adminId, at, skillId);
    }

    public long countPendingForSkill(long skillId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM reports WHERE skill_id = ? AND status = 'pending'", Long.class, skillId);
        return count == null ? 0 : count;
    }

}
