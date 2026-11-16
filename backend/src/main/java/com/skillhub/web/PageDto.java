package com.skillhub.web;

import java.util.List;

/**
 * 列表响应。items + 分页信息，客户端用 hasMore 判断是否继续加载。
 */
public record PageDto<T>(List<T> items, long total, int page, int pageSize, boolean hasMore) {

    public static <T> PageDto<T> of(List<T> items, long total, int page, int pageSize, int offset) {
        return new PageDto<>(items, total, page, pageSize, offset + items.size() < total);
    }
}
