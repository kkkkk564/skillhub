package com.skillhub.web;

import com.skillhub.auth.Auth;
import com.skillhub.auth.CurrentUser;
import com.skillhub.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理端接口。全部要求 role = admin，写操作都会落 audit_logs。
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/skills/pending")
    public PageDto<Dtos.SkillSummary> pending(@Auth CurrentUser me,
                                              @RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "20") int pageSize) {
        requireAdmin(me);
        return adminService.pendingSkills(page, pageSize);
    }

    @GetMapping("/skills/taken-down")
    public PageDto<Dtos.SkillSummary> takenDown(@Auth CurrentUser me,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int pageSize) {
        requireAdmin(me);
        return adminService.takenDownSkills(page, pageSize);
    }

    /** 审核页 / 下架页需要的完整详情（含正文与下架原因）。 */
    @GetMapping("/skills/{id}")
    public Dtos.SkillAdminDetail skillDetail(@PathVariable long id, @Auth CurrentUser me) {
        requireAdmin(me);
        return adminService.adminDetail(id, me);
    }

    /** 审核：{"action":"approve"} 或 {"action":"reject","reason":"..."}。 */
    @PostMapping("/skills/{id}/review")
    public Dtos.SkillAdminDetail review(@PathVariable long id, @Auth CurrentUser me,
                                        @Valid @RequestBody Requests.ReviewRequest body) {
        requireAdmin(me);
        return adminService.review(id, me, body.action(), body.reason());
    }

    @PostMapping("/skills/{id}/takedown")
    public Dtos.SkillAdminDetail takedown(@PathVariable long id, @Auth CurrentUser me,
                                          @Valid @RequestBody Requests.TakedownRequest body) {
        requireAdmin(me);
        return adminService.takedown(id, me, body.reason());
    }

    @PostMapping("/skills/{id}/restore")
    public Dtos.SkillAdminDetail restore(@PathVariable long id, @Auth CurrentUser me) {
        requireAdmin(me);
        return adminService.restore(id, me);
    }

    /** 举报列表：按技能聚合，被举报次数多的在前。 */
    @GetMapping("/reports")
    public PageDto<Dtos.ReportGroup> reports(@Auth CurrentUser me,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "20") int pageSize) {
        requireAdmin(me);
        return adminService.reportGroups(page, pageSize);
    }

    /** 某个技能的全部举报明细。 */
    @GetMapping("/reports/{skillId}")
    public Map<String, Object> reportDetail(@PathVariable long skillId, @Auth CurrentUser me) {
        requireAdmin(me);
        List<Dtos.ReportItem> items = adminService.reportsOfSkill(skillId);
        return Map.of("skill", adminService.reportSkillDetail(skillId, me), "reports", items);
    }

    /** 处理举报：{"action":"dismiss"} 全部忽略，或 {"action":"takedown","reason":"..."} 下架。 */
    @PostMapping("/reports/{skillId}/handle")
    public Dtos.SkillAdminDetail handleReports(@PathVariable long skillId, @Auth CurrentUser me,
                                               @Valid @RequestBody Requests.ReportHandleRequest body) {
        requireAdmin(me);
        return adminService.handleReports(skillId, me, body.action(), body.reason());
    }

    @GetMapping("/users")
    public PageDto<Dtos.AdminUser> users(@Auth CurrentUser me,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "20") int pageSize) {
        requireAdmin(me);
        return adminService.listUsers(page, pageSize);
    }

    /** 用户资料弹窗：含举报统计、封禁阈值和 canBan。 */
    @GetMapping("/users/{id}")
    public Dtos.AdminUserDetail user(@PathVariable long id, @Auth CurrentUser me) {
        requireAdmin(me);
        return adminService.getUser(id, me);
    }

    /** 封禁 / 解封：{"action":"ban","reason":"..."} 或 {"action":"unban"}。 */
    @PostMapping("/users/{id}/status")
    public Dtos.AdminUser setUserStatus(@PathVariable long id, @Auth CurrentUser me,
                                        @Valid @RequestBody Requests.BanRequest body) {
        requireAdmin(me);
        return adminService.setUserStatus(id, me, body.action(), body.reason());
    }

    @GetMapping("/audit-logs")
    public PageDto<Dtos.AuditItem> auditLogs(@Auth CurrentUser me,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "20") int pageSize) {
        requireAdmin(me);
        return adminService.auditLogs(page, pageSize);
    }

    private void requireAdmin(CurrentUser me) {
        if (me == null) {
            throw ApiException.unauthorized("请先登录");
        }
        if (!me.isAdmin()) {
            throw ApiException.forbidden("ADMIN_ONLY", "需要管理员权限");
        }
    }
}
