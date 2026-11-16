package com.skillhub.util;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * 时间工具。全项目只存「UTC、毫秒、Z 结尾」的定长字符串，
 * 这样数据库里可以直接按字符串排序和比较（MySQL 下存 VARCHAR(32)，避开时区换算）。
 */
public final class Times {

    private Times() {
    }

    private static final java.time.format.DateTimeFormatter FMT =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
                    .withZone(java.time.ZoneOffset.UTC);

    public static String now() {
        return FMT.format(Instant.now());
    }

    public static String of(Instant instant) {
        return FMT.format(instant);
    }

    public static String plusSeconds(long seconds) {
        return of(Instant.now().plusSeconds(seconds));
    }

    public static String plusMinutes(long minutes) {
        return of(Instant.now().plus(minutes, ChronoUnit.MINUTES));
    }

    public static String plusDays(long days) {
        return of(Instant.now().plus(days, ChronoUnit.DAYS));
    }

    public static Instant parse(String value) {
        return Instant.parse(value);
    }

    /** value 距离现在过去了多少秒；未来时间返回负数。 */
    public static long secondsSince(String value) {
        return Duration.between(parse(value), Instant.now()).getSeconds();
    }

    public static long secondsUntil(String value) {
        return -secondsSince(value);
    }
}
