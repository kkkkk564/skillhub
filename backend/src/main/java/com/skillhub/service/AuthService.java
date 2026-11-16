package com.skillhub.service;

import com.skillhub.auth.CurrentUser;
import com.skillhub.auth.PasswordHasher;
import com.skillhub.auth.TokenService;
import com.skillhub.config.AppProperties;
import com.skillhub.repo.EmailCodes;
import com.skillhub.repo.Users;
import com.skillhub.security.Avatars;
import com.skillhub.security.Codes;
import com.skillhub.util.Times;
import com.skillhub.web.ApiException;
import com.skillhub.web.Dtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;

/**
 * 注册 / 验证码登录 / 密码登录 / 改密 / 重置密码。
 */
@Service
public class AuthService {

    private final Users users;
    private final EmailCodes codes;
    private final TokenService tokens;
    private final MailService mail;
    private final AppProperties props;
    private final Assembler assembler;

    public AuthService(Users users, EmailCodes codes, TokenService tokens, MailService mail,
                       AppProperties props, Assembler assembler) {
        this.users = users;
        this.codes = codes;
        this.tokens = tokens;
        this.mail = mail;
        this.props = props;
        this.assembler = assembler;
    }

    /** 发送验证码。scene = register / login / reset。 */
    public Dtos.SendCode sendCode(String emailRaw, String scene) {
        String email = Codes.normalizeEmail(emailRaw);
        Optional<Users.Row> existing = users.findByEmail(email);

        if ("register".equals(scene) && existing.isPresent()) {
            throw ApiException.conflict("EMAIL_TAKEN", "该邮箱已注册，请直接登录");
        }
        if (("login".equals(scene) || "reset".equals(scene)) && existing.isEmpty()) {
            throw ApiException.notFound("ACCOUNT_NOT_FOUND", "该邮箱还没有账号，请先注册");
        }
        existing.ifPresent(row -> {
            if ("banned".equals(row.status())) {
                throw ApiException.forbidden("ACCOUNT_BANNED", "账号已被封禁");
            }
        });

        // 同一邮箱 60 秒内只能发一次
        Optional<EmailCodes.Row> last = codes.latestForEmail(email);
        if (last.isPresent()) {
            long elapsed = Times.secondsSince(last.get().createdAt());
            if (elapsed < props.codeIntervalSeconds()) {
                long retryAfter = props.codeIntervalSeconds() - elapsed;
                throw ApiException.tooMany("CODE_TOO_FREQUENT", "验证码发送太频繁，请稍后再试",
                        Map.of("retryAfter", retryAfter));
            }
        }

        // 同一邮箱每天最多 10 封
        String dayStart = Times.of(Instant.now().truncatedTo(ChronoUnit.DAYS));
        if (codes.countCreatedSince(email, dayStart) >= props.codeDailyLimit()) {
            throw ApiException.tooMany("CODE_DAILY_LIMIT", "今天验证码发送次数已达上限，请明天再试");
        }

        String code = Codes.newCode();
        String now = Times.now();
        // 先作废旧码，再插入新码（否则新码会被一起作废）
        codes.invalidatePrevious(email, scene, now);
        codes.insert(email, Codes.hash(props.codePepper(), email, code), scene,
                Times.plusMinutes(props.codeTtlMinutes()), now);

        boolean mailed = mail.sendCode(email, code, scene);
        // 开发模式没有 SMTP，验证码直接放在响应里，对客户端来说同样算「已下发」
        boolean sent = mailed || props.devMode();
        return new Dtos.SendCode(sent, props.codeTtlMinutes() * 60, props.codeIntervalSeconds(),
                props.devMode() ? code : null);
    }

    @Transactional
    public Dtos.Auth register(String emailRaw, String code, String nicknameRaw) {
        String email = Codes.normalizeEmail(emailRaw);
        String nickname = nicknameRaw == null ? "" : nicknameRaw.trim();

        if (users.findByEmail(email).isPresent()) {
            throw ApiException.conflict("EMAIL_TAKEN", "该邮箱已注册，请直接登录");
        }
        if (users.findByNickname(nickname).isPresent()) {
            throw ApiException.conflict("NICKNAME_TAKEN", "昵称已被占用，换一个试试");
        }

        EmailCodes.Row row = requireCode(email, "register", code);
        codes.markUsed(row.id(), Times.now());

        long id = users.insert(email, nickname, null, Avatars.colorFor(nickname), Times.now());
        Users.Row created = users.findById(id)
                .orElseThrow(() -> ApiException.conflict("EMAIL_TAKEN", "注册失败，请重试"));
        return issue(created);
    }

    public Dtos.Auth loginByCode(String emailRaw, String code) {
        String email = Codes.normalizeEmail(emailRaw);
        Users.Row user = users.findByEmail(email)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND", "该邮箱还没有账号，请先注册"));
        if ("banned".equals(user.status())) {
            throw ApiException.forbidden("ACCOUNT_BANNED", "账号已被封禁");
        }
        EmailCodes.Row row = requireCode(email, "login", code);
        codes.markUsed(row.id(), Times.now());
        users.clearFailures(user.id());
        return issue(user);
    }

    public Dtos.Auth loginByPassword(String emailRaw, String password) {
        String email = Codes.normalizeEmail(emailRaw);
        Users.Row user = users.findByEmail(email)
                .orElseThrow(() -> ApiException.unauthorized("邮箱或密码不正确"));
        if ("banned".equals(user.status())) {
            throw ApiException.forbidden("ACCOUNT_BANNED", "账号已被封禁");
        }
        if (user.lockedUntil() != null && user.lockedUntil().compareTo(Times.now()) > 0) {
            throw ApiException.locked("ACCOUNT_LOCKED", "密码错误次数过多，账号已临时锁定",
                    Map.of("lockedUntil", user.lockedUntil(), "retryAfter", Times.secondsUntil(user.lockedUntil())));
        }
        if (user.passwordHash() == null) {
            throw ApiException.badRequest("PASSWORD_NOT_SET", "该账号未设置密码，请用验证码登录");
        }
        if (!PasswordHasher.verify(password, user.passwordHash())) {
            int failed = user.failedAttempts() + 1;
            if (failed >= props.passwordMaxFails()) {
                String lockedUntil = Times.plusMinutes(props.passwordLockMinutes());
                users.recordFailure(user.id(), failed, lockedUntil);
                throw ApiException.locked("ACCOUNT_LOCKED", "密码错误次数过多，账号已临时锁定",
                        Map.of("lockedUntil", lockedUntil, "retryAfter", props.passwordLockMinutes() * 60L));
            }
            users.recordFailure(user.id(), failed, null);
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                    "邮箱或密码不正确", Map.of("remainingAttempts", props.passwordMaxFails() - failed));
        }
        users.clearFailures(user.id());
        return issue(user);
    }

    public void logout(String token) {
        tokens.revoke(token);
    }

    /** 设置或修改密码。已有密码时必须提供原密码。 */
    public Dtos.Me setPassword(CurrentUser me, String newPassword, String oldPassword) {
        Users.Row user = users.findById(me.id()).orElseThrow(() -> ApiException.unauthorized("请先登录"));
        if (user.passwordHash() != null) {
            if (oldPassword == null || oldPassword.isBlank()) {
                throw ApiException.badRequest("OLD_PASSWORD_REQUIRED", "修改密码需要先填写原密码");
            }
            if (!PasswordHasher.verify(oldPassword, user.passwordHash())) {
                throw ApiException.badRequest("INVALID_CREDENTIALS", "原密码不正确");
            }
        }
        users.updatePasswordHash(user.id(), PasswordHasher.hash(newPassword));
        Users.Row updated = users.findById(user.id()).orElse(user);
        return assembler.me(updated);
    }

    /** 忘记密码：验证码校验通过后直接重置，并踢掉所有旧会话。 */
    public Dtos.Me resetPassword(String emailRaw, String code, String newPassword) {
        String email = Codes.normalizeEmail(emailRaw);
        Users.Row user = users.findByEmail(email)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND", "该邮箱还没有账号，请先注册"));
        if ("banned".equals(user.status())) {
            throw ApiException.forbidden("ACCOUNT_BANNED", "账号已被封禁");
        }
        EmailCodes.Row row = requireCode(email, "reset", code);
        codes.markUsed(row.id(), Times.now());
        users.updatePasswordHash(user.id(), PasswordHasher.hash(newPassword));
        tokens.revokeAll(user.id());
        return assembler.me(users.findById(user.id()).orElse(user));
    }

    private EmailCodes.Row requireCode(String email, String scene, String code) {
        EmailCodes.Row row = codes.latestActive(email, scene)
                .orElseThrow(() -> ApiException.badRequest("CODE_NOT_FOUND", "请先获取验证码"));
        if (row.attempts() >= props.codeMaxAttempts()) {
            throw ApiException.badRequest("CODE_INVALID", "验证码错误次数过多，请重新获取");
        }
        if (row.expiresAt().compareTo(Times.now()) <= 0) {
            throw ApiException.badRequest("CODE_EXPIRED", "验证码已过期，请重新获取");
        }
        String expected = Codes.hash(props.codePepper(), email, code == null ? "" : code.trim());
        if (!expected.equals(row.codeHash())) {
            codes.incrementAttempts(row.id());
            throw ApiException.badRequest("CODE_INVALID", "验证码不正确");
        }
        return row;
    }

    private Dtos.Auth issue(Users.Row user) {
        TokenService.Issued issued = tokens.issue(user.id());
        return new Dtos.Auth(issued.token(), issued.expiresAt(), assembler.me(user));
    }
}
