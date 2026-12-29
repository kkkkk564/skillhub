package com.skillhub.service;

import com.skillhub.config.AppProperties;
import com.skillhub.repo.Announcements;
import com.skillhub.repo.Audits;
import com.skillhub.repo.Reports;
import com.skillhub.repo.Skills;
import com.skillhub.repo.Users;
import com.skillhub.util.Times;
import com.skillhub.web.Dtos;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 数据库行 -> 响应 DTO。所有对外输出都从这里过一遍，保证不会漏字段或多字段。
 */
@Component
public class Assembler {

    private final AppProperties props;

    public Assembler(AppProperties props) {
        this.props = props;
    }

    public Dtos.PublicUser publicUser(long id, String nickname, String avatarColor,
                                      boolean hasAvatar, String avatarUpdatedAt) {
        return new Dtos.PublicUser(id, nickname, avatarColor, avatarUrl(id, hasAvatar, avatarUpdatedAt));
    }

    /** 有头像：公开读地址 + 更新时间版本参数（换头像自然换缓存 key）；无头像：null。 */
    public static String avatarUrl(long id, boolean hasAvatar, String avatarUpdatedAt) {
        return hasAvatar ? "/api/v1/users/" + id + "/avatar?v=" + avatarUpdatedAt : null;
    }

    /** 公告配图：有图才给地址，带更新时间做缓存版本；无图返回 null。 */
    public static String announcementImageUrl(long id, String imageUpdatedAt) {
        return imageUpdatedAt == null || imageUpdatedAt.isBlank()
                ? null
                : "/api/v1/announcements/" + id + "/image?v=" + imageUpdatedAt;
    }

    public Dtos.Announcement announcement(Announcements.Row row) {
        return new Dtos.Announcement(row.id(), row.title(), row.content(), row.authorNickname(),
                row.createdAt(), announcementImageUrl(row.id(), row.imageUpdatedAt()));
    }

    public Dtos.Me me(Users.Row row) {
        String canRenameAt = "admin".equals(row.role()) || row.nicknameUpdatedAt() == null
                ? row.createdAt()
                : Times.of(Times.parse(row.nicknameUpdatedAt())
                        .plusSeconds(props.nicknameCooldownDays() * 86_400L));
        return new Dtos.Me(row.id(), row.email(), row.nickname(), row.avatarColor(), row.role(), row.status(),
                row.passwordHash() != null, row.createdAt(), row.nicknameUpdatedAt(), canRenameAt,
                avatarUrl(row.id(), row.hasAvatar(), row.avatarUpdatedAt()), row.contactable());
    }

    public Dtos.AdminUser adminUser(Users.AdminRow row) {
        return new Dtos.AdminUser(row.id(), row.email(), row.nickname(), row.avatarColor(), row.role(),
                row.status(), row.passwordHash() != null, row.createdAt(), row.skillCount(),
                row.resolvedReportCount(), row.pendingReportCount());
    }

    public Dtos.AdminUserDetail adminUserDetail(Users.AdminRow row, int banThreshold, boolean canBan) {
        return new Dtos.AdminUserDetail(row.id(), row.email(), row.nickname(), row.avatarColor(), row.role(),
                row.status(), row.passwordHash() != null, row.createdAt(), row.skillCount(),
                row.resolvedReportCount(), row.pendingReportCount(), banThreshold, canBan);
    }

    public Dtos.SkillSummary summary(Skills.Row row, boolean favorited) {
        return new Dtos.SkillSummary(row.id(), row.name(), row.description(), row.version(),
                row.status(), publicUser(row.authorId(), row.authorNickname(), row.authorAvatarColor(),
                        row.authorHasAvatar(), row.authorAvatarUpdatedAt()),
                row.useCount(), row.createdAt(), row.updatedAt(), favorited,
                row.reportCount() > 0 ? row.reportCount() : null);
    }

    public Dtos.SkillDetail detail(Skills.Row row, boolean favorited) {
        return detail(row, favorited, false);
    }

    public Dtos.SkillDetail detail(Skills.Row row, boolean favorited, boolean authorContactable) {
        Dtos.SkillSummary summary = summary(row, favorited);
        return Dtos.SkillDetail.from(summary, row.contentMd(), row.rejectReason(), authorContactable);
    }

    public Dtos.SkillAdminDetail adminDetail(Skills.Row row, boolean favorited) {
        Dtos.SkillDetail detail = detail(row, favorited);
        return Dtos.SkillAdminDetail.from(detail, row.takedownReason(), row.authorId());
    }

    public Dtos.ReportItem reportItem(Reports.ItemRow row) {
        return new Dtos.ReportItem(row.id(), row.skillId(), row.reason(), row.detail(), row.status(),
                row.createdAt(), row.handledAt(),
                publicUser(row.reporterId(), row.reporterNickname(), row.reporterAvatarColor(),
                        row.reporterHasAvatar(), row.reporterAvatarUpdatedAt()),
                row.skillName(), row.skillStatus(), row.authorNickname());
    }

    public Dtos.ReportGroup reportGroup(Reports.GroupRow row, List<String> reasons) {
        return new Dtos.ReportGroup(row.skillId(), row.skillName(), row.skillStatus(), row.authorNickname(),
                row.pendingCount(), reasons == null ? List.of() : reasons, row.latestAt());
    }

    public Dtos.AuditItem auditItem(Audits.Row row) {
        return new Dtos.AuditItem(row.id(), row.action(), row.targetType(), row.targetId(), row.note(),
                row.createdAt(), row.adminId(), row.adminNickname());
    }
}
