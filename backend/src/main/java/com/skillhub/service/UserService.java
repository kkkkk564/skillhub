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

    public Dtos.Me updateNickname(CurrentUser me, String nicknameRaw) {
        String nickname = nicknameRaw == null ? "" : nicknameRaw.trim();
        Users.Row user = requireUser(me.id());
        if (nickname.equals(user.nickname())) {
            return assembler.me(user);
        }
        users.findByNickname(nickname).ifPresent(other -> {
            if (other.id() != user.id()) {
                throw ApiException.conflict("NICKNAME_TAKEN", "昵称已被占用，换一个试试");
            }
        });
        if (user.nicknameUpdatedAt() != null) {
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

    private Users.Row requireUser(long id) {
        return users.findById(id).orElseThrow(() -> ApiException.unauthorized("登录已失效，请重新登录"));
    }
}
