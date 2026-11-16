package com.skillhub.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 全部可调参数，对应 application.yml 里的 app.* 节点。
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        boolean devMode,
        int tokenTtlDays,
        int codeTtlMinutes,
        int codeIntervalSeconds,
        int codeDailyLimit,
        int codeMaxAttempts,
        int passwordMaxFails,
        int passwordLockMinutes,
        int nicknameCooldownDays,
        int trustedAuthorThreshold,
        String codePepper,
        String corsOrigins,
        Smtp smtp,
        Seed seed
) {
    public static final int PASSWORD_MIN_LENGTH = 8;
    public static final int PASSWORD_MAX_LENGTH = 72;
    public static final int NICKNAME_MIN_LENGTH = 2;
    public static final int NICKNAME_MAX_LENGTH = 20;
    public static final int PAGE_MAX_SIZE = 50;

    public record Smtp(String host, int port, String username, String password, String from, boolean ssl) {
    }

    public record Seed(boolean enabled) {
    }
}
