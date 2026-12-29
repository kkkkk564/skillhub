package com.skillhub.service;

import com.skillhub.auth.CurrentUser;
import com.skillhub.config.AppProperties;
import com.skillhub.repo.Skills;
import com.skillhub.repo.Users;
import com.skillhub.util.Paging;
import com.skillhub.util.Times;
import com.skillhub.web.ApiException;
import com.skillhub.web.Dtos;
import com.skillhub.web.PageDto;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 「我的」：资料、昵称、我发布的、我收藏的。
 */
@Service
public class UserService {

    private final Users users;
    private final Skills skills;
    private final Assembler assembler;
    private final AppProperties props;

    public UserService(Users users, Skills skills, Assembler assembler, AppProperties props) {
        this.users = users;
        this.skills = skills;
        this.assembler = assembler;
        this.props = props;
    }

    public Dtos.Me me(CurrentUser me) {
        return assembler.me(requireUser(me.id()));
    }

    /** 允许联系开关；只作用于作者技能页的邮箱联系入口。 */
    public Dtos.Me updateContactable(CurrentUser me, Boolean enabled) {
        if (enabled == null) {
            throw ApiException.badRequest("CONTACTABLE_REQUIRED", "缺少 enabled 参数");
        }
        users.updateContactable(me.id(), enabled);
        return assembler.me(requireUser(me.id()));
    }

    public Dtos.Me updateNickname(CurrentUser me, String nicknameRaw) {        String nickname = nicknameRaw == null ? "" : nicknameRaw.trim();
        Users.Row user = requireUser(me.id());
        if (nickname.equals(user.nickname())) {
            return assembler.me(user);
        }
        users.findByNickname(nickname).ifPresent(other -> {
            if (other.id() != user.id()) {
                throw ApiException.conflict("NICKNAME_TAKEN", "昵称已被占用，换一个试试");
            }
        });
        if (!me.isAdmin() && user.nicknameUpdatedAt() != null) {
            String nextAllowed = Times.of(Times.parse(user.nicknameUpdatedAt())
                    .plusSeconds(props.nicknameCooldownDays() * 86_400L));
            if (nextAllowed.compareTo(Times.now()) > 0) {
                throw ApiException.conflict("NICKNAME_COOLDOWN", "昵称 30 天内只能修改一次",
                        Map.of("canRenameAt", nextAllowed));
            }
        }
        users.updateNickname(user.id(), nickname, Times.now());
        return assembler.me(requireUser(user.id()));
    }

    public PageDto<Dtos.SkillSummary> mySkills(CurrentUser me, String status, int page, int pageSize) {
        Paging paging = Paging.of(page, pageSize);
        Skills.Page result = skills.byAuthor(me.id(), status, paging.offset(), paging.pageSize());
        Set<Long> favorites = skills.favoritedIds(me.id(), result.items().stream().map(Skills.Row::id).toList());
        List<Dtos.SkillSummary> items = result.items().stream()
                .map(row -> assembler.summary(row, favorites.contains(row.id())))
                .toList();
        return PageDto.of(items, result.total(), paging.page(), paging.pageSize(), paging.offset());
    }

    public PageDto<Dtos.SkillSummary> myFavorites(CurrentUser me, int page, int pageSize) {
        Paging paging = Paging.of(page, pageSize);
        Skills.Page result = skills.favorites(me.id(), paging.offset(), paging.pageSize());
        List<Dtos.SkillSummary> items = result.items().stream()
                .map(row -> assembler.summary(row, true))
                .toList();
        return PageDto.of(items, result.total(), paging.page(), paging.pageSize(), paging.offset());
    }

    public record Avatar(byte[] bytes, String mime) {
    }

    private static final int AVATAR_MAX_BYTES = 200 * 1024;

    /** 上传头像：base64 的 JPEG/PNG，解码后 ≤200KB；成功后返回最新 Me。 */
    public Dtos.Me updateAvatar(CurrentUser me, String imageBase64) {
        if (imageBase64 == null || imageBase64.isBlank()) {
            throw ApiException.badRequest("AVATAR_INVALID", "头像不能为空");
        }
        byte[] bytes;
        try {
            bytes = java.util.Base64.getDecoder().decode(imageBase64.trim());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("AVATAR_INVALID", "头像数据格式不正确");
        }
        if (bytes.length > AVATAR_MAX_BYTES) {
            throw ApiException.badRequest("AVATAR_TOO_LARGE", "头像图片不能超过 200KB");
        }
        String mime = mimeOf(bytes);
        if (mime == null) {
            throw ApiException.badRequest("AVATAR_INVALID", "仅支持 JPEG 或 PNG 图片");
        }
        users.updateAvatar(me.id(), imageBase64.trim(), Times.now());
        return assembler.me(requireUser(me.id()));
    }

    /** 公开读头像字节；未上传过返回 404。 */
    public Avatar avatar(long id) {
        String base64 = users.findAvatarData(id)
                .orElseThrow(() -> ApiException.notFound("AVATAR_NOT_FOUND", "该用户还没有头像"));
        byte[] bytes = java.util.Base64.getDecoder().decode(base64);
        String mime = mimeOf(bytes);
        if (mime == null) {
            throw ApiException.notFound("AVATAR_NOT_FOUND", "该用户还没有头像");
        }
        return new Avatar(bytes, mime);
    }

    private static String mimeOf(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 4 && (b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47) {
            return "image/png";
        }
        return null;
    }

    private Users.Row requireUser(long id) {
        return users.findById(id).orElseThrow(() -> ApiException.unauthorized("登录已失效，请重新登录"));
    }
}
