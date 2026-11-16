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
