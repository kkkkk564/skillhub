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
        /** 版本更新用的静态目录（version.json 与 APK），空表示不开放 /download/**。 */
        String downloadDir,
        Smtp smtp,
        Seed seed
) {
    public static final int PAGE_MAX_SIZE = 50;

    public record Smtp(String host, int port, String username, String password, String from, boolean ssl) {
    }

    public record Seed(boolean enabled) {
    }
}
