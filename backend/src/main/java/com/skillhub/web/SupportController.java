package com.skillhub.web;

import com.skillhub.auth.Auth;
import com.skillhub.auth.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 设置页「联系管理员」：管理员邮箱走配置，不在客户端硬编码。
 * 需要登录，避免匿名接口被爬。
 */
@RestController
@RequestMapping("/api/v1/support")
public class SupportController {

    private final String adminEmail;

    public SupportController(@Value("${app.admin-contact-email:2630307115@qq.com}") String adminEmail) {
        this.adminEmail = adminEmail == null ? "" : adminEmail.trim();
    }

    @GetMapping("/contact")
    public Dtos.SupportContact contact(@Auth CurrentUser me) {
        return new Dtos.SupportContact(adminEmail);
    }
}
