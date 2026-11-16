package com.skillhub.auth;

/**
 * 当前登录用户。由拦截器解析 token 后放进请求属性，再由参数解析器注入 Controller。
 */
public record CurrentUser(long id, String email, String nickname, String avatarColor, String role, String status) {

    public boolean isAdmin() {
        return "admin".equals(role);
    }
}
