package com.skillhub.util;

import com.skillhub.config.AppProperties;

/**
 * 分页参数归一化：page 从 1 开始，pageSize 限制在 1..50。
 */
public record Paging(int page, int pageSize, int offset) {

    public static Paging of(int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 20 : Math.min(pageSize, AppProperties.PAGE_MAX_SIZE);
        return new Paging(safePage, safeSize, (safePage - 1) * safeSize);
    }
}
