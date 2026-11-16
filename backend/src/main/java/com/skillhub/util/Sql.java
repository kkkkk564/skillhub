package com.skillhub.util;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;

/**
 * 插入并取回自增主键。
 * <p>
 * MySQL 下必须用 {@link KeyHolder} 而不是 {@code SELECT LAST_INSERT_ID()}：
 * 连接来自 Hikari 连接池，第二条语句可能落到另一个连接上，拿到的 id 就错了。
 */
public final class Sql {

    private Sql() {
    }

    public static long insert(JdbcTemplate jdbc, String sql, Object... args) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                Object value = args[i];
                if (value == null) {
                    ps.setNull(i + 1, Types.VARCHAR);
                } else {
                    ps.setObject(i + 1, value);
                }
            }
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }
}
