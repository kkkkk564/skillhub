package com.skillhub.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Optional;

/**
 * 公告：全站只保留最新一条。
 * 发布时在同一事务里先清空旧公告、再插入新的；读取永远只取最新一条。
 * 配图以 base64 存在同一行。
 */
@Repository
public class Announcements {

    public record Row(long id, String title, String content, String authorNickname, String createdAt,
                      String imageUpdatedAt) {
    }

    /** 配图字节 + mime；读接口用。 */
    public record Image(String base64, String mime) {
    }

    private static final RowMapper<Row> MAPPER = (rs, i) -> new Row(
            rs.getLong("id"),
            rs.getString("title"),
            rs.getString("content"),
            rs.getString("author_nickname"),
            rs.getString("created_at"),
            rs.getString("image_updated_at"));

    private final JdbcTemplate jdbc;

    public Announcements(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 发布一条公告。imageBase64/imageMime 可为 null（不配图）；
     * imageUpdatedAt 仅在带图时写入，客户端据此拼 ?v= 破缓存。
     */
    public long insert(long authorId, String title, String content, String createdAt,
                       String imageBase64, String imageMime, String imageUpdatedAt) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO announcements (author_id, title, content, created_at, "
                            + "image_data, image_mime, image_updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, authorId);
            ps.setString(2, title);
            ps.setString(3, content);
            ps.setString(4, createdAt);
            ps.setString(5, imageBase64);
            ps.setString(6, imageMime);
            ps.setString(7, imageUpdatedAt);
            return ps;
        }, keys);
        Number id = keys.getKey();
        return id == null ? 0 : id.longValue();
    }

    /**
     * 清空所有公告。公告是「覆盖」语义：新公告发布后旧公告不保留。
     * 返回删除行数，仅用于测试/日志。
     */
    public int deleteAll() {
        return jdbc.update("DELETE FROM announcements");
    }

    /** 最新一条公告；空库返回 empty。 */
    public Optional<Row> latest() {
        return jdbc.query("""
                        SELECT a.id, a.title, a.content, a.created_at, a.image_updated_at,
                               COALESCE(u.nickname, '已注销用户') AS author_nickname
                        FROM announcements a LEFT JOIN users u ON u.id = a.author_id
                        ORDER BY a.created_at DESC, a.id DESC
                        LIMIT 1
                        """, MAPPER)
                .stream().findFirst();
    }

    /** 读配图；没有配图时返回空。 */
    public Optional<Image> image(long id) {
        return jdbc.query("SELECT image_data, image_mime FROM announcements "
                                + "WHERE id = ? AND image_data IS NOT NULL",
                        (rs, i) -> new Image(rs.getString("image_data"), rs.getString("image_mime")), id)
                .stream().findFirst();
    }
}
