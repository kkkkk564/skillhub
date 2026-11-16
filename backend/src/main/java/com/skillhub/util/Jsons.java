package com.skillhub.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * 极简 JSON 工具，只用于 tags 列（存 JSON 数组文本）。
 */
public final class Jsons {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    private Jsons() {
    }

    public static String writeTags(List<String> tags) {
        try {
            return MAPPER.writeValueAsString(tags);
        } catch (Exception ex) {
            throw new IllegalStateException("tags 序列化失败", ex);
        }
    }

    public static List<String> readTags(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return MAPPER.readValue(json, STRING_LIST);
        } catch (Exception ex) {
            return List.of();
        }
    }
}
