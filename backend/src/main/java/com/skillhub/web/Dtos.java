package com.skillhub.web;

import java.util.List;

/**
 * 所有响应体 DTO。字段一律 camelCase，时间是 UTC ISO8601（毫秒 + Z）。
 * 注意：对外 DTO 永不包含 email，只有 Me / AdminUser 例外。
 */
public final class Dtos {

    private Dtos() {
    }

    public record PublicUser(long id, String nickname, String avatarColor, String avatarUrl) {
    }

    public record Me(long id, String email, String nickname, String avatarColor, String role,
                     String status, boolean hasPassword, String createdAt,
                     String nicknameUpdatedAt, String canRenameAt, String avatarUrl,
                     boolean contactable) {
    }

    public record AdminUser(long id, String email, String nickname, String avatarColor, String role,
                            String status, boolean hasPassword, String createdAt, long skillCount,
                            long resolvedReportCount, long pendingReportCount) {
    }

    /** 人员管理弹窗 / 举报详情作者风控用；canBan 由后端统一计算，客户端不重复判权限。 */
    public record AdminUserDetail(long id, String email, String nickname, String avatarColor, String role,
                                  String status, boolean hasPassword, String createdAt, long skillCount,
                                  long resolvedReportCount, long pendingReportCount,
                                  int banThreshold, boolean canBan) {
    }

    public record Auth(String token, String tokenType, String expiresAt, Me user) {
        public Auth(String token, String expiresAt, Me user) {
            this(token, "Bearer", expiresAt, user);
        }
    }

    public record SendCode(boolean sent, int expiresIn, int retryAfter, String debugCode) {
    }

    public record SkillSummary(long id, String name, String description, String version,
                               String status, PublicUser author, long useCount, String createdAt,
                               String updatedAt, boolean favorited, Long reportCount) {
    }

    public record SkillDetail(long id, String name, String description, String version,
                              String status, PublicUser author, long useCount, String createdAt,
                              String updatedAt, boolean favorited, Long reportCount,
                              String contentMd, String rejectReason, boolean authorContactable) {

        public static SkillDetail from(SkillSummary summary, String contentMd, String rejectReason,
                                       boolean authorContactable) {
            return new SkillDetail(summary.id(), summary.name(), summary.description(),
                    summary.version(), summary.status(), summary.author(), summary.useCount(),
                    summary.createdAt(), summary.updatedAt(), summary.favorited(), summary.reportCount(),
                    contentMd, rejectReason, authorContactable);
        }
    }

    /** 作者主动点击「联系作者」后才按需返回；不进入列表/详情等通用接口。 */
    public record AuthorContact(String nickname, String email) {
    }

    /** 设置页「联系管理员」按需返回。 */
    public record SupportContact(String email) {
    }

    public record SkillAdminDetail(long id, String name, String description, String version,
                                   String status, PublicUser author, long useCount, String createdAt,
                                   String updatedAt, boolean favorited, Long reportCount,
                                   String contentMd, String rejectReason, String takedownReason,
                                   long authorId) {

        public static SkillAdminDetail from(SkillDetail detail, String takedownReason, long authorId) {
            return new SkillAdminDetail(detail.id(), detail.name(), detail.description(),
                    detail.version(), detail.status(), detail.author(), detail.useCount(),
                    detail.createdAt(), detail.updatedAt(), detail.favorited(), detail.reportCount(),
                    detail.contentMd(), detail.rejectReason(), takedownReason, authorId);
        }
    }

    public record ReportItem(long id, long skillId, String reason, String detail, String status,
                             String createdAt, String handledAt, PublicUser reporter,
                             String skillName, String skillStatus, String authorNickname) {
    }

    public record ReportGroup(long skillId, String skillName, String skillStatus, String authorNickname,
                              long pendingCount, List<String> reasons, String latestAt) {
    }

    public record AuditItem(long id, String action, String targetType, long targetId, String note,
                            String createdAt, long adminId, String adminNickname) {
    }

    /** 公告：发现页弹窗读取；发布者只暴露昵称，不暴露邮箱。 */
    public record Announcement(long id, String title, String content, String authorNickname, String createdAt,
                               String imageUrl) {
    }

    public record EnumItem(String value, String label) {
    }

    public record Ok(boolean ok) {
        public Ok() {
            this(true);
        }
    }
}
