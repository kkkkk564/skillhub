package com.skillhub.auth;

import com.skillhub.web.ApiException;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * 把拦截器解析出的 CurrentUser 注入 Controller 参数。
 * controller 方法签名写 {@code @Auth CurrentUser me} 即可；{@code @Auth(required = false)} 允许游客。
 */
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return CurrentUser.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Object banned = webRequest.getAttribute(AuthInterceptor.BANNED_ATTR, RequestAttributes.SCOPE_REQUEST);
        if (Boolean.TRUE.equals(banned)) {
            // token 本身有效，但账号已被封禁：给出可识别的错误，客户端展示封禁页。
            throw ApiException.accountBanned();
        }
        Object attribute = webRequest.getAttribute(AuthInterceptor.USER_ATTR, RequestAttributes.SCOPE_REQUEST);
        CurrentUser user = attribute instanceof CurrentUser cu ? cu : null;
        Auth annotation = parameter.getParameterAnnotation(Auth.class);
        boolean required = annotation == null || annotation.required();
        if (user == null && required) {
            throw ApiException.unauthorized("请先登录");
        }
        return user;
    }
}
