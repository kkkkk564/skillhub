package com.skillhub.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 解析 Authorization: Bearer &lt;token&gt;，把 CurrentUser 放进请求属性。
 * 这里不拒绝请求：是否需要登录由 @Auth 决定，游客接口才能真正匿名可访问。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String USER_ATTR = "skillhub.currentUser";
    /** 携带的 token 仍有效，但对应账号已被封禁。 */
    public static final String BANNED_ATTR = "skillhub.bannedToken";

    private final TokenService tokens;

    public AuthInterceptor(TokenService tokens) {
        this.tokens = tokens;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String token = bearerToken(request);
        if (token != null) {
            var user = tokens.resolve(token);
            if (user.isPresent()) {
                request.setAttribute(USER_ATTR, user.get());
            } else if (tokens.isBanned(token)) {
                request.setAttribute(BANNED_ATTR, Boolean.TRUE);
            }
        }
        return true;
    }

    public static String bearerToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null) {
            return null;
        }
        String value = header.trim();
        if (value.length() < 8 || !value.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        String token = value.substring(7).trim();
        return token.isEmpty() ? null : token;
    }
}
