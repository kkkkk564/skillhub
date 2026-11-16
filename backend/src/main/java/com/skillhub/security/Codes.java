package com.skillhub.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

/**
 * 邮箱验证码：6 位数字，库里只存加盐哈希。
 */
public final class Codes {

    private static final SecureRandom RANDOM = new SecureRandom();

    private Codes() {
    }

    public static String newCode() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    /** sha256("{pepper}:{email}:{code}") 的十六进制。 */
    public static String hash(String pepper, String email, String code) {
        String raw = (pepper == null ? "" : pepper) + ":" + email + ":" + code;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("当前 JDK 不支持 SHA-256", ex);
        }
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
