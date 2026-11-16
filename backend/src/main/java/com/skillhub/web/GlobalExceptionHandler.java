package com.skillhub.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 所有异常 -> 统一错误结构。客户端只认 error.code。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record ErrorBody(String code, String message,
                            @JsonInclude(JsonInclude.Include.NON_NULL) Object details) {
    }

    public record Envelope(ErrorBody error) {
    }

    private static ResponseEntity<Envelope> build(HttpStatus status, String code, String message, Object details) {
        return ResponseEntity.status(status).body(new Envelope(new ErrorBody(code, message, details)));
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Envelope> handleApi(ApiException ex) {
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), ex.getDetails());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Envelope> handleValidation(MethodArgumentNotValidException ex) {
        List<Map<String, String>> errors = new ArrayList<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.add(Map.of(
                    "location", error.getField(),
                    "message", error.getDefaultMessage() == null ? "参数不合法" : error.getDefaultMessage()
            ));
        }
        return build(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_ERROR", "请求参数不合法", errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Envelope> handleMethodValidation(HandlerMethodValidationException ex) {
        return build(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_ERROR", "请求参数不合法", null);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Envelope> handleBadRequest(Exception ex) {
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "请求体或参数格式不正确", null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Envelope> handleNotFound(NoResourceFoundException ex) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", "接口不存在", null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Envelope> handleUnexpected(Exception ex) {
        log.error("未处理异常", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "服务器内部错误", null);
    }
}
