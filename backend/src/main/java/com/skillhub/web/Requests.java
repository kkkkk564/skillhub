package com.skillhub.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 所有请求体。校验失败的字段会以 422 VALIDATION_ERROR 返回，
 * details 里逐条给出 location 与 message。
 */
public final class Requests {

    private Requests() {
    }

    public static final String EMAIL_REGEX = "^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$";
    public static final String EMAIL_MESSAGE = "邮箱格式不正确";
    public static final String NICKNAME_REGEX = "^\\S{2,20}$";
    public static final String NICKNAME_MESSAGE = "昵称需为 2-20 个字符且不能包含空格";
    public static final String PASSWORD_MESSAGE = "密码长度需为 8-72 位";

    public record SendCode(
            @NotBlank(message = "邮箱不能为空")
            @Pattern(regexp = EMAIL_REGEX, message = EMAIL_MESSAGE) String email,
            @NotBlank(message = "scene 不能为空")
            @Pattern(regexp = "register|login|reset", message = "scene 只能是 register/login/reset") String scene) {
    }

    public record Register(
            @NotBlank(message = "邮箱不能为空")
            @Pattern(regexp = EMAIL_REGEX, message = EMAIL_MESSAGE) String email,
            @NotBlank(message = "验证码不能为空")
            @Size(min = 4, max = 8, message = "验证码格式不正确") String code,
            @NotBlank(message = "昵称不能为空")
            @Pattern(regexp = NICKNAME_REGEX, message = NICKNAME_MESSAGE) String nickname) {
    }

    public record LoginCode(
            @NotBlank(message = "邮箱不能为空")
            @Pattern(regexp = EMAIL_REGEX, message = EMAIL_MESSAGE) String email,
            @NotBlank(message = "验证码不能为空")
            @Size(min = 4, max = 8, message = "验证码格式不正确") String code) {
    }

    public record LoginPassword(
            @NotBlank(message = "邮箱不能为空")
            @Pattern(regexp = EMAIL_REGEX, message = EMAIL_MESSAGE) String email,
            @NotBlank(message = "密码不能为空") String password) {
    }

    public record ResetPassword(
            @NotBlank(message = "邮箱不能为空")
            @Pattern(regexp = EMAIL_REGEX, message = EMAIL_MESSAGE) String email,
            @NotBlank(message = "验证码不能为空")
            @Size(min = 4, max = 8, message = "验证码格式不正确") String code,
            @NotBlank(message = "新密码不能为空")
            @Size(min = 8, max = 72, message = PASSWORD_MESSAGE) String newPassword) {
    }

    public record SetPassword(
            @NotBlank(message = "新密码不能为空")
            @Size(min = 8, max = 72, message = PASSWORD_MESSAGE) String newPassword,
            String oldPassword) {
    }

    public record UpdateProfile(
            @NotBlank(message = "昵称不能为空")
            @Pattern(regexp = NICKNAME_REGEX, message = NICKNAME_MESSAGE) String nickname) {
    }

    /** 允许联系开关；缺字段由服务层返回 400。 */
    public record Contactable(Boolean enabled) {
    }

    /** 头像上传：base64 的 JPEG/PNG；空/非法/超大小由服务层返回 400。 */
    public record UpdateAvatar(String imageBase64) {
    }

    public record SkillWrite(
            @NotBlank(message = "contentMd 不能为空") String contentMd) {
    }

    public record ReportRequest(
            @NotNull(message = "举报原因不能为空")
            @Pattern(regexp = "illegal|porn|violence|fraud|copyright|other",
                    message = "举报原因不合法") String reason,
            @Size(max = 500, message = "说明最多 500 字") String detail) {
    }

    /** reason 是否必填由业务层判断（驳回/下架都必须给出原因），统一返回 400 REASON_REQUIRED。 */
    public record ReviewRequest(
            @NotBlank(message = "action 不能为空")
            @Pattern(regexp = "approve|reject", message = "action 只能是 approve/reject") String action,
            @Size(max = 200, message = "原因最多 200 字") String reason) {
    }

    public record TakedownRequest(
            @Size(max = 200, message = "原因最多 200 字") String reason) {
    }

    public record ReportHandleRequest(
            @NotBlank(message = "action 不能为空")
            @Pattern(regexp = "dismiss|takedown", message = "action 只能是 dismiss/takedown") String action,
            @Size(max = 200, message = "原因最多 200 字") String reason) {
    }

    public record BanRequest(
            @NotBlank(message = "action 不能为空")
            @Pattern(regexp = "ban|unban", message = "action 只能是 ban/unban") String action,
            @Size(max = 200, message = "原因最多 200 字") String reason) {
    }

    /** 公告：标题 1-60 字、正文 1-1000 字；空白由服务层 trim 后二次校验。图片可选（base64）。 */
    public record AnnouncementWrite(
            @NotBlank(message = "标题不能为空")
            @Size(max = 60, message = "标题最多 60 字") String title,
            @NotBlank(message = "公告内容不能为空")
            @Size(max = 1000, message = "公告内容最多 1000 字") String content,
            @Size(max = 900_000, message = "配图不能超过 660KB") String imageBase64) {
    }
}
