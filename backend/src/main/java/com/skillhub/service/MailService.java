package com.skillhub.service;

import com.skillhub.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;

import java.util.Properties;

/**
 * 发送验证码邮件。未配置 SMTP 时只打印到日志（开发模式），接口照常返回成功，
 * 客户端在 devMode 下可直接从响应的 debugCode 拿到验证码。
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final AppProperties props;

    public MailService(AppProperties props) {
        this.props = props;
    }

    public boolean sendCode(String email, String code, String scene) {
        AppProperties.Smtp smtp = props.smtp();
        boolean configured = smtp != null && smtp.host() != null && !smtp.host().isBlank();
        if (!configured) {
            log.info("[mail:dev] to={} scene={} code={}", email, scene, code);
            return false;
        }
        try {
            JavaMailSenderImpl sender = new JavaMailSenderImpl();
            sender.setHost(smtp.host());
            sender.setPort(smtp.port() > 0 ? smtp.port() : 465);
            sender.setDefaultEncoding("UTF-8");
            boolean hasUser = smtp.username() != null && !smtp.username().isBlank();
            if (hasUser) {
                sender.setUsername(smtp.username());
                sender.setPassword(smtp.password());
            }
            Properties mailProps = sender.getJavaMailProperties();
            mailProps.put("mail.transport.protocol", "smtp");
            mailProps.put("mail.smtp.auth", String.valueOf(hasUser));
            mailProps.put("mail.smtp.ssl.enable", String.valueOf(smtp.ssl()));
            mailProps.put("mail.smtp.connectiontimeout", "5000");
            mailProps.put("mail.smtp.timeout", "5000");
            mailProps.put("mail.smtp.writetimeout", "5000");

            SimpleMailMessage message = new SimpleMailMessage();
            String from = smtp.from() == null || smtp.from().isBlank() ? smtp.username() : smtp.from();
            if (from != null && !from.isBlank()) {
                message.setFrom(from);
            }
            message.setTo(email);
            message.setSubject("【技能共享】验证码 " + code);
            message.setText("""
                    你的验证码是：%s

                    场景：%s
                    有效期：%d 分钟。请勿把验证码告诉他人。

                    如果不是你本人操作，忽略本邮件即可。
                    """.formatted(code, sceneLabel(scene), props.codeTtlMinutes()));
            sender.send(message);
            return true;
        } catch (Exception ex) {
            log.warn("验证码邮件发送失败 to={} scene={}：{}", email, scene, ex.getMessage());
            return false;
        }
    }

    private static String sceneLabel(String scene) {
        return switch (scene) {
            case "register" -> "注册";
            case "login" -> "登录";
            case "reset" -> "重置密码";
            default -> scene;
        };
    }
}
