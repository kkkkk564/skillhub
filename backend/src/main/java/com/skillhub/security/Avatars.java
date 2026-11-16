package com.skillhub.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 头像占位：昵称首字 + 固定 10 色板（按昵称哈希取色，同名同色）。
 */
public final class Avatars {

    private static final String[] PALETTE = {
            "#5B8DEF", "#F2994A", "#27AE60", "#EB5757", "#9B51E0",
            "#2D9CDB", "#F2C94C", "#219653", "#E07A5F", "#6C6CE5"
    };

    private Avatars() {
    }

    public static String colorFor(String nickname) {
        byte[] digest;
        try {
            digest = MessageDigest.getInstance("SHA-256")
                    .digest((nickname == null ? "" : nickname).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            return PALETTE[0];
        }
        return PALETTE[Math.floorMod(digest[0], PALETTE.length)];
    }
}
