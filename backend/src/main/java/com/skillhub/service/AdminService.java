package com.skillhub.service;

import com.skillhub.auth.CurrentUser;
import com.skillhub.repo.Audits;
import com.skillhub.repo.Reports;
import com.skillhub.repo.Skills;
import com.skillhub.repo.Users;
import com.skillhub.util.Paging;
import com.skillhub.util.Times;
import com.skillhub.web.ApiException;
import com.skillhub.web.Dtos;
import com.skillhub.web.PageDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 管理端：审核、下架 / 恢复、举报处理、用户封禁、审计日志。
 * 每个写操作都会落一条 audit_logs。
 */
@Service
public class AdminService {

    /** 作者被不同技能举报成立达到该次数后，管理员可直接封禁。 */
    public static final int BAN_THRESHOLD = 3;

    private final Skills skills;
    private final Reports reports;
    private final Users users;
    private final Audits audits;
    private final Assembler assembler;
    private final SkillService skillService;

    public AdminService(Skills skills, Reports reports, Users users, Audits audits, Assembler assembler,
                        SkillService skillService) {
        this.skills = skills;
        this.reports = reports;
        this.users = users;
        this.audits = audits;
        this.assembler = assembler;
        this.skillService = skillService;
    }

    public PageDto<Dtos.SkillSummary> pendingSkills(int page, int pageSize) {
        Paging paging = Paging.of(page, pageSize);
        Skills.Page result = skills.byStatus("pending", paging.offset(), paging.pageSize());
        List<Dtos.SkillSummary> items = result.items().stream()
                .map(row -> assembler.summary(row, false))
                .toList();
        return PageDto.of(items, result.total(), paging.page(), paging.pageSize(), paging.offset());
    }

    public PageDto<Dtos.SkillSummary> takenDownSkills(int page, int pageSize) {
        Paging paging = Paging.of(page, pageSize);
        Skills.Page result = skills.byStatus("taken_down", paging.offset(), paging.pageSize());
        List<Dtos.SkillSummary> items = result.items().stream()
                .map(row -> assembler.summary(row, false))
                .toList();
        return PageDto.of(items, result.total(), paging.page(), paging.pageSize(), paging.offset());
    }

    /** 审核：通过 / 驳回（驳回必须填原因）。 */
    @Transactional
    public Dtos.SkillAdminDetail review(long skillId, CurrentUser admin, String action, String reason) {
        Skills.Row row = skillService.mustFind(skillId);
        if (!"pending".equals(row.status())) {
            throw ApiException.conflict("NOT_PENDING", "该技能不在待审核状态");
        }
        String now = Times.now();
        if ("approve".equals(action)) {
            skills.updateStatus(skillId, "published", null, null, now);
            audits.log(admin.id(), "skill.approve", "skill", skillId, null, now);
        } else {
            if (reason == null || reason.isBlank()) {
                throw ApiException.badRequest("REASON_REQUIRED", "驳回必须填写原因");
            }
            skills.updateStatus(skillId, "rejected", reason.trim(), null, now);
            audits.log(admin.id(), "skill.reject", "skill", skillId, reason.trim(), now);
        }
        return adminDetail(skillId, admin);
    }

    /** 下架：同时把该技能所有待处理举报结案。 */
    @Transactional
    public Dtos.SkillAdminDetail takedown(long skillId, CurrentUser admin, String reason) {
        Skills.Row row = skillService.mustFind(skillId);
        if (!"published".equals(row.status())) {
            throw ApiException.conflict("NOT_PUBLISHED", "只有已上架的技能可以下架");
        }
        if (reason == null || reason.isBlank()) {
            throw ApiException.badRequest("REASON_REQUIRED", "下架必须填写原因");
        }
        String now = Times.now();
        skills.updateStatus(skillId, "taken_down", null, reason.trim(), now);
        reports.resolvePendingForSkill(skillId, admin.id(), "resolved", now);
        audits.log(admin.id(), "skill.takedown", "skill", skillId, reason.trim(), now);
        return adminDetail(skillId, admin);
    }

    @Transactional
    public Dtos.SkillAdminDetail restore(long skillId, CurrentUser admin) {
        Skills.Row row = skillService.mustFind(skillId);
        if (!"taken_down".equals(row.status())) {
            throw ApiException.conflict("NOT_TAKEN_DOWN", "该技能当前不是下架状态");
        }
        String now = Times.now();
        skills.updateStatus(skillId, "published", row.rejectReason(), null, now);
        skills.clearReportCount(skillId);
        audits.log(admin.id(), "skill.restore", "skill", skillId, null, now);
        return adminDetail(skillId, admin);
    }

    public Dtos.SkillAdminDetail adminDetail(long skillId, CurrentUser admin) {
        Skills.Row row = skillService.mustFind(skillId);
        return assembler.adminDetail(row, skills.isFavorited(admin.id(), skillId));
    }

    // ---------------------------------------------------------------- 举报

    /** 举报列表：按技能聚合。 */
    public PageDto<Dtos.ReportGroup> reportGroups(int page, int pageSize) {
        Paging paging = Paging.of(page, pageSize);
        Reports.Page<Reports.GroupRow> result = reports.groups(paging.offset(), paging.pageSize());
        List<Long> ids = new ArrayList<>();
        for (Reports.GroupRow row : result.items()) {
            ids.add(row.skillId());
        }
        Map<Long, List<String>> reasons = reports.pendingReasons(ids);
        List<Dtos.ReportGroup> items = result.items().stream()
                .map(row -> assembler.reportGroup(row, reasons.getOrDefault(row.skillId(), List.of())))
                .toList();
        return PageDto.of(items, result.total(), paging.page(), paging.pageSize(), paging.offset());
    }

    public Dtos.SkillAdminDetail reportSkillDetail(long skillId, CurrentUser admin) {
        return adminDetail(skillId, admin);
    }

    public List<Dtos.ReportItem> reportsOfSkill(long skillId) {
        skillService.mustFind(skillId);
        return reports.bySkill(skillId).stream().map(assembler::reportItem).toList();
    }

    /** 处理某技能的举报：dismiss = 全部忽略；takedown = 直接下架。 */
    @Transactional
    public Dtos.SkillAdminDetail handleReports(long skillId, CurrentUser admin, String action, String reason) {
        Skills.Row row = skillService.mustFind(skillId);
        if (reports.countPendingForSkill(skillId) == 0) {
            throw ApiException.conflict("NOT_PENDING", "该技能没有待处理的举报");
        }
        String now = Times.now();
        if ("takedown".equals(action)) {
            if (!"published".equals(row.status())) {
                throw ApiException.conflict("NOT_PUBLISHED", "只有已上架的技能可以下架");
            }
            if (reason == null || reason.isBlank()) {
                throw ApiException.badRequest("REASON_REQUIRED", "下架必须填写原因");
            }
            skills.updateStatus(skillId, "taken_down", null, reason.trim(), now);
            reports.resolvePendingForSkill(skillId, admin.id(), "resolved", now);
            audits.log(admin.id(), "report.takedown", "skill", skillId, reason.trim(), now);
        } else {
            reports.resolvePendingForSkill(skillId, admin.id(), "dismissed", now);
            skills.clearReportCount(skillId);
            audits.log(admin.id(), "report.dismiss", "skill", skillId,
                    reason == null || reason.isBlank() ? null : reason.trim(), now);
        }
        return adminDetail(skillId, admin);
    }

    // ---------------------------------------------------------------- 用户

    public PageDto<Dtos.AdminUser> listUsers(int page, int pageSize) {
        Paging paging = Paging.of(page, pageSize);
        List<Dtos.AdminUser> items = users.page(paging.offset(), paging.pageSize()).stream()
                .map(assembler::adminUser)
                .toList();
        return PageDto.of(items, users.countAll(), paging.page(), paging.pageSize(), paging.offset());
    }

    /** 用户资料弹窗：返回举报统计和 canBan，客户端不自行判断权限。 */
    public Dtos.AdminUserDetail getUser(long userId, CurrentUser admin) {
        Users.AdminRow row = users.findAdminRow(userId)
                .orElseThrow(() -> ApiException.notFound("NOT_FOUND", "用户不存在"));
        // 人员管理里管理员可以手工封禁任意正常普通用户；3 次举报门槛只约束举报详情页的快捷封禁。
        boolean canBan = userId != admin.id()
                && !"admin".equals(row.role())
                && !"banned".equals(row.status());
        return assembler.adminUserDetail(row, BAN_THRESHOLD, canBan);
    }

    @Transactional
    public Dtos.AdminUser setUserStatus(long userId, CurrentUser admin, String action, String reason) {
        if (userId == admin.id()) {
            throw ApiException.badRequest("CANNOT_BAN_SELF", "不能封禁自己");
        }
        Users.Row target = users.findById(userId)
                .orElseThrow(() -> ApiException.notFound("NOT_FOUND", "用户不存在"));
        String now = Times.now();
        if ("ban".equals(action)) {
            if ("admin".equals(target.role())) {
                throw ApiException.forbidden("ADMIN_ONLY", "不能封禁管理员");
            }
            if (reason == null || reason.isBlank()) {
                throw ApiException.badRequest("REASON_REQUIRED", "封禁必须填写原因");
            }
            if ("banned".equals(target.status())) {
                throw ApiException.conflict("ALREADY_BANNED", "该用户已被封禁");
            }
            users.updateStatus(userId, "banned");
            audits.log(admin.id(), "user.ban", "user", userId, reason.trim(), now);
        } else {
            if (!"banned".equals(target.status())) {
                throw ApiException.conflict("NOT_BANNED", "该用户未被封禁");
            }
            users.updateStatus(userId, "active");
            audits.log(admin.id(), "user.unban", "user", userId, reason == null ? null : reason.trim(), now);
        }
        Users.AdminRow updated = users.findAdminRow(userId)
                .orElseThrow(() -> ApiException.notFound("NOT_FOUND", "用户不存在"));
        return assembler.adminUser(updated);
    }

    // ---------------------------------------------------------------- 审计

    public PageDto<Dtos.AuditItem> auditLogs(int page, int pageSize) {
        Paging paging = Paging.of(page, pageSize);
        Audits.Page result = audits.page(paging.offset(), paging.pageSize());
        List<Dtos.AuditItem> items = result.items().stream().map(assembler::auditItem).toList();
        return PageDto.of(items, result.total(), paging.page(), paging.pageSize(), paging.offset());
    }
}
