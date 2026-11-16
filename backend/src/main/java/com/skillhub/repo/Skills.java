package com.skillhub.repo;

import com.skillhub.util.Jsons;
import com.skillhub.util.Sql;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class Skills {

    public record Row(long id, long authorId, String name, String description, String tagsJson, String tagsText,
                      String contentMd, String version, String status, String rejectReason, String takedownReason,
                      long useCount, long reportCount, String createdAt, String updatedAt,
                      String authorNickname, String authorAvatarColor) {

        public List<String> tags() {
            return Jsons.readTags(tagsJson);
        }
    }

    public record Page(List<Row> items, long total) {
    }

    public record TagCount(String tag, long count) {
    }

    private static final String SELECT = """
            SELECT s.*, u.nickname AS author_nickname, u.avatar_color AS author_avatar_color
            FROM skills s JOIN users u ON u.id = s.author_id
            """;

    private static final RowMapper<Row> MAPPER = (rs, i) -> new Row(
            rs.getLong("id"),
            rs.getLong("author_id"),
            rs.getString("name"),
            rs.getString("description"),
            rs.getString("tags"),
            rs.getString("tags_text"),
            rs.getString("content_md"),
            rs.getString("version"),
            rs.getString("status"),
            rs.getString("reject_reason"),
            rs.getString("takedown_reason"),
            rs.getLong("use_count"),
            rs.getLong("report_count"),
            rs.getString("created_at"),
            rs.getString("updated_at"),
            rs.getString("author_nickname"),
            rs.getString("author_avatar_color"));

    private final JdbcTemplate jdbc;

    public Skills(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Row> findById(long id) {
        List<Row> rows = jdbc.query(SELECT + " WHERE s.id = ? AND s.status <> 'deleted'", MAPPER, id);
        return rows.stream().findFirst();
    }

    /** 首页 / 搜索：只返回 published。q 为空则不过滤关键词。 */
    public Page searchPublished(String q, String tag, boolean searchContent, String sort, int offset, int limit) {
        StringBuilder where = new StringBuilder(" WHERE s.status = 'published'");
        List<Object> args = new java.util.ArrayList<>();
        if (q != null && !q.isBlank()) {
            String like = "%" + escapeLike(q.trim()) + "%";
            // MySQL 的 LIKE 默认转义符就是反斜杠，不需要 ESCAPE 子句
            where.append(" AND (s.name LIKE ? OR s.description LIKE ?")
                    .append(" OR s.tags_text LIKE ?");
            args.add(like);
            args.add(like);
            args.add(like);
            if (searchContent) {
                where.append(" OR s.content_md LIKE ?");
                args.add(like);
            }
            where.append(")");
        }
        if (tag != null && !tag.isBlank()) {
            where.append(" AND s.tags_text LIKE ?");
            args.add("%|" + escapeLike(tag.trim()) + "|%");
        }
        String order = "hot".equals(sort)
                ? " ORDER BY s.use_count DESC, s.created_at DESC, s.id DESC"
                : " ORDER BY s.created_at DESC, s.id DESC";

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM skills s" + where, Long.class, args.toArray());
        List<Object> pageArgs = new java.util.ArrayList<>(args);
        pageArgs.add(limit);
        pageArgs.add(offset);
        List<Row> items = jdbc.query(SELECT + where + order + " LIMIT ? OFFSET ?", MAPPER, pageArgs.toArray());
        return new Page(items, total == null ? 0 : total);
    }

    public Page byStatus(String status, int offset, int limit) {
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM skills WHERE status = ?", Long.class, status);
        List<Row> items = jdbc.query(SELECT + " WHERE s.status = ? ORDER BY s.created_at ASC, s.id ASC LIMIT ? OFFSET ?",
                MAPPER, status, limit, offset);
        return new Page(items, total == null ? 0 : total);
    }

    public Page byAuthor(long authorId, String status, int offset, int limit) {
        boolean filter = status != null && !status.isBlank();
        Long total = filter
                ? jdbc.queryForObject("SELECT COUNT(*) FROM skills WHERE author_id = ? AND status = ?",
                Long.class, authorId, status)
                : jdbc.queryForObject("SELECT COUNT(*) FROM skills WHERE author_id = ? AND status <> 'deleted'",
                Long.class, authorId);
        List<Row> items = filter
                ? jdbc.query(SELECT + " WHERE s.author_id = ? AND s.status = ? ORDER BY s.updated_at DESC LIMIT ? OFFSET ?",
                MAPPER, authorId, status, limit, offset)
                : jdbc.query(SELECT + " WHERE s.author_id = ? AND s.status <> 'deleted' ORDER BY s.updated_at DESC LIMIT ? OFFSET ?",
                MAPPER, authorId, limit, offset);
        return new Page(items, total == null ? 0 : total);
    }

    public Page favorites(long userId, int offset, int limit) {
        Long total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM favorites f JOIN skills s ON s.id = f.skill_id "
                        + "WHERE f.user_id = ? AND s.status <> 'deleted'", Long.class, userId);
        List<Row> items = jdbc.query(SELECT
                        + " JOIN favorites f ON f.skill_id = s.id "
                        + "WHERE f.user_id = ? AND s.status <> 'deleted' "
                        + "ORDER BY f.created_at DESC, s.id DESC LIMIT ? OFFSET ?",
                MAPPER, userId, limit, offset);
        return new Page(items, total == null ? 0 : total);
    }

    public long insert(long authorId, String name, String description, List<String> tags, String contentMd,
                       String version, String status, String createdAt) {
        return Sql.insert(jdbc, """
                        INSERT INTO skills (author_id, name, description, tags, tags_text, content_md, version,
                                            status, created_at, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                authorId, name, description, Jsons.writeTags(tags), tagsToText(tags), contentMd, version,
                status, createdAt, createdAt);
    }

    public void updateContent(long id, String name, String description, List<String> tags, String contentMd,
                              String version, String status, String rejectReason, String updatedAt) {
        jdbc.update("""
                        UPDATE skills SET name = ?, description = ?, tags = ?, tags_text = ?, content_md = ?,
                                          version = ?, status = ?, reject_reason = ?, updated_at = ?
                        WHERE id = ?
                        """,
                name, description, Jsons.writeTags(tags), tagsToText(tags), contentMd, version, status,
                rejectReason, updatedAt, id);
    }

    public void updateStatus(long id, String status, String rejectReason, String takedownReason, String updatedAt) {
        jdbc.update("UPDATE skills SET status = ?, reject_reason = ?, takedown_reason = ?, updated_at = ? WHERE id = ?",
                status, rejectReason, takedownReason, updatedAt, id);
    }

    public void bumpUseCount(long id) {
        jdbc.update("UPDATE skills SET use_count = use_count + 1 WHERE id = ?", id);
    }

    public void addReportCount(long id, int delta) {
        jdbc.update("UPDATE skills SET report_count = GREATEST(report_count + ?, 0) WHERE id = ?", delta, id);
    }

    public void clearReportCount(long id) {
        jdbc.update("UPDATE skills SET report_count = 0 WHERE id = ?", id);
    }

    /** 同一用户对同一技能只计一次使用；返回 true 表示这次是新增。 */
    public boolean markUsed(long userId, long skillId, String at) {
        int changed = jdbc.update(
                "INSERT IGNORE INTO skill_uses (user_id, skill_id, created_at) VALUES (?, ?, ?)",
                userId, skillId, at);
        return changed > 0;
    }

    public boolean addFavorite(long userId, long skillId, String at) {
        int changed = jdbc.update(
                "INSERT IGNORE INTO favorites (user_id, skill_id, created_at) VALUES (?, ?, ?)",
                userId, skillId, at);
        return changed > 0;
    }

    public void removeFavorite(long userId, long skillId) {
        jdbc.update("DELETE FROM favorites WHERE user_id = ? AND skill_id = ?", userId, skillId);
    }

    public boolean isFavorited(long userId, long skillId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM favorites WHERE user_id = ? AND skill_id = ?", Long.class, userId, skillId);
        return count != null && count > 0;
    }

    public java.util.Set<Long> favoritedIds(long userId, Collection<Long> skillIds) {
        if (userId <= 0 || skillIds.isEmpty()) {
            return java.util.Set.of();
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(skillIds.size(), "?"));
        List<Object> args = new java.util.ArrayList<>();
        args.add(userId);
        args.addAll(skillIds);
        List<Long> ids = jdbc.query("SELECT skill_id FROM favorites WHERE user_id = ? AND skill_id IN ("
                        + placeholders + ")",
                (rs, i) -> rs.getLong(1), args.toArray());
        return new java.util.HashSet<>(ids);
    }

    /** 已发布技能的全部 tag 及出现次数，按次数倒序。 */
    public List<TagCount> publishedTags() {
        List<String> rows = jdbc.queryForList("SELECT tags_text FROM skills WHERE status = 'published'", String.class);
        Map<String, Long> counts = new HashMap<>();
        for (String text : rows) {
            for (String tag : splitTagsText(text)) {
                counts.merge(tag, 1L, Long::sum);
            }
        }
        return counts.entrySet().stream()
                .sorted((a, b) -> {
                    int byCount = Long.compare(b.getValue(), a.getValue());
                    return byCount != 0 ? byCount : a.getKey().compareTo(b.getKey());
                })
                .map(e -> new TagCount(e.getKey(), e.getValue()))
                .toList();
    }

    /** 软删除：保留行，状态置 deleted，所有对外查询都会过滤掉。 */
    public void softDelete(long id, String updatedAt) {
        jdbc.update("UPDATE skills SET status = 'deleted', updated_at = ? WHERE id = ?", updatedAt, id);
    }

    public long countByStatus(String status) {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM skills WHERE status = ?", Long.class, status);
        return count == null ? 0 : count;
    }

    public static String tagsToText(List<String> tags) {
        StringBuilder sb = new StringBuilder("|");
        for (String tag : tags) {
            sb.append(tag).append('|');
        }
        return sb.toString();
    }

    private static List<String> splitTagsText(String text) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        if (text != null) {
            for (String part : text.split("\\|")) {
                if (!part.isBlank()) {
                    result.put(part.trim(), Boolean.TRUE);
                }
            }
        }
        return List.copyOf(result.keySet());
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
