package com.skillhub.web;

import java.util.List;

/**
 * 所有响应体 DTO。字段一律 camelCase，时间是 UTC ISO8601（毫秒 + Z）。
 * 注意：对外 DTO 永不包含 email，只有 Me / AdminUser 例外。
 */
public final class Dtos {

    private Dtos() {
    }

    public record PublicUser(long id, String nickname, String avatarColor) {
    }

    public record Me(long id, String email, String nickname, String avatarColor, String role,
                     String status, boolean hasPassword, String createdAt,
                     String nicknameUpdatedAt, String canRenameAt) {
    }

    public record AdminUser(long id, String email, String nickname, String avatarColor, String role,
                            String status, boolean hasPassword, String createdAt, long skillCount) {
    }

    public record Auth(String token, String tokenType, String expiresAt, Me user) {
        public Auth(String token, String expiresAt, Me user) {
            this(token, "Bearer", expiresAt, user);
        }
    }

    public record SendCode(boolean sent, int expiresIn, int retryAfter, String debugCode) {
    }

    public record SkillSummary(long id, String name, String description, List<String> tags, String version,
                               String status, PublicUser author, long useCount, String createdAt,
                               String updatedAt, boolean favorited, Long reportCount) {
    }

    public record SkillDetail(long id, String name, String description, List<String> tags, String version,
                              String status, PublicUser author, long useCount, String createdAt,
                              String updatedAt, boolean favorited, Long reportCount,
                              String contentMd, String rejectReason) {

        public static SkillDetail from(SkillSummary summary, String contentMd, String rejectReason) {
            return new SkillDetail(summary.id(), summary.name(), summary.description(), summary.tags(),
                    summary.version(), summary.status(), summary.author(), summary.useCount(),
                    summary.createdAt(), summary.updatedAt(), summary.favorited(), summary.reportCount(),
                    contentMd, rejectReason);
        }
    }

    public record SkillAdminDetail(long id, String name, String description, List<String> tags, String version,
                                   String status, PublicUser author, long useCount, String createdAt,
                                   String updatedAt, boolean favorited, Long reportCount,
                                   String contentMd, String rejectReason, String takedownReason,
                                   long authorId) {

        public static SkillAdminDetail from(SkillDetail detail, String takedownReason, long authorId) {
            return new SkillAdminDetail(detail.id(), detail.name(), detail.description(), detail.tags(),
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

    public record TagItem(String tag, long count) {
    }

    public record EnumItem(String value, String label) {
    }

    public record Ok(boolean ok) {
        public Ok() {
            this(true);
        }
    }
}
