package com.skillhub.config;

import com.skillhub.auth.AuthInterceptor;
import com.skillhub.auth.CurrentUserArgumentResolver;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final AppProperties props;

    public WebConfig(AuthInterceptor authInterceptor, AppProperties props) {
        this.authInterceptor = authInterceptor;
        this.props = props;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor).addPathPatterns("/api/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver());
    }

    /**
     * 版本更新：/download/** 直接映射到磁盘目录，不需要登录、不经过 /api/v1。
     * 目录里放 version.json 与安装包；留空则不注册，接口返回 404。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String dir = props.downloadDir();
        if (dir == null || dir.isBlank()) return;
        String location = dir.startsWith("file:") || dir.startsWith("classpath:")
                ? dir
                : "file:" + (dir.endsWith("/") ? dir : dir + "/");
        registry.addResourceHandler("/download/**")
                .addResourceLocations(location)
                .setCachePeriod(0);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String configured = props.corsOrigins() == null ? "*" : props.corsOrigins().trim();
        var mapping = registry.addMapping("/**")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .maxAge(3600);
        if (configured.contains("*")) {
            mapping.allowedOriginPatterns("*");
        } else {
            mapping.allowedOrigins(Arrays.stream(configured.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toArray(String[]::new));
        }
    }
}
