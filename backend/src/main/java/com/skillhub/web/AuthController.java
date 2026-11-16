package com.skillhub.web;

import com.skillhub.auth.Auth;
import com.skillhub.auth.AuthInterceptor;
import com.skillhub.auth.CurrentUser;
import com.skillhub.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 发送验证码。scene = register / login / reset。 */
    @PostMapping("/code")
    public Dtos.SendCode sendCode(@Valid @RequestBody Requests.SendCode body) {
        return authService.sendCode(body.email(), body.scene());
    }

    /** 注册：邮箱 + 验证码 + 昵称，成功即登录。 */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.Auth register(@Valid @RequestBody Requests.Register body) {
        return authService.register(body.email(), body.code(), body.nickname());
    }

    /** 验证码登录。 */
    @PostMapping("/login/code")
    public Dtos.Auth loginByCode(@Valid @RequestBody Requests.LoginCode body) {
        return authService.loginByCode(body.email(), body.code());
    }

    /** 邮箱 + 密码登录。 */
    @PostMapping("/login/password")
    public Dtos.Auth loginByPassword(@Valid @RequestBody Requests.LoginPassword body) {
        return authService.loginByPassword(body.email(), body.password());
    }

    /** 退出登录（吊销当前 token）。 */
    @PostMapping("/logout")
    public Dtos.Ok logout(HttpServletRequest request) {
        authService.logout(AuthInterceptor.bearerToken(request));
        return new Dtos.Ok();
    }

    /** 设置 / 修改密码。已有密码时必须传 oldPassword。 */
    @PostMapping("/password")
    public Dtos.Me setPassword(@Auth CurrentUser me, @Valid @RequestBody Requests.SetPassword body) {
        return authService.setPassword(me, body.newPassword(), body.oldPassword());
    }

    /** 忘记密码：验证码重置，成功后所有旧会话失效。 */
    @PostMapping("/password/reset")
    public Dtos.Me resetPassword(@Valid @RequestBody Requests.ResetPassword body) {
        return authService.resetPassword(body.email(), body.code(), body.newPassword());
    }
}
