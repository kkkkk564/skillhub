package com.skillhub.web;

import org.springframework.http.HttpStatus;

/**
 * 业务异常。抛出后由 GlobalExceptionHandler 统一转成
 * {"error":{"code":...,"message":...,"details":...}} 结构。
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Object details;

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null);
    }

    public ApiException(HttpStatus status, String code, String message, Object details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Object getDetails() {
        return details;
    }

    public static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static ApiException unauthorized(String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }

    /** 账号已被管理员封禁；所有入口共用同一条含联系方式的提示。 */
    public static ApiException accountBanned() {
        return new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_BANNED",
                "账号已被封禁，请联系管理员 2630307115@qq.com");
    }

    public static ApiException forbidden(String code, String message) {
        return new ApiException(HttpStatus.FORBIDDEN, code, message);
    }

    public static ApiException notFound(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }

    public static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    public static ApiException conflict(String code, String message, Object details) {
        return new ApiException(HttpStatus.CONFLICT, code, message, details);
    }

    public static ApiException tooMany(String code, String message) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, code, message);
    }

    public static ApiException tooMany(String code, String message, Object details) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, code, message, details);
    }

    public static ApiException locked(String code, String message, Object details) {
        return new ApiException(HttpStatus.LOCKED, code, message, details);
    }
}
