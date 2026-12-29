package com.skillhub.service;

import com.skillhub.auth.CurrentUser;
import com.skillhub.config.AppProperties;
import com.skillhub.repo.Reports;
import com.skillhub.repo.Skills;
import com.skillhub.repo.Users;
import com.skillhub.skill.SkillFile;
import com.skillhub.skill.SkillFormatException;
import com.skillhub.util.Paging;
import com.skillhub.util.Times;
import com.skillhub.web.ApiException;
import com.skillhub.web.Dtos;
import com.skillhub.web.PageDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 技能的读、写、下载、使用、收藏、举报。
 */
@Service
public class SkillService {

    private final Skills skills;
    private final Users users;
    private final Reports reports;
    private final Assembler assembler;
    private final AppProperties props;

    public SkillService(Skills skills, Users users, Reports reports, Assembler assembler, AppProperties props) {
        this.skills = skills;
        this.users = users;
        this.reports = reports;
        this.assembler = assembler;
        this.props = props;
    }

    // ---------------------------------------------------------------- 列表

    /** 首页 / 搜索。游客可访问，但游客只能搜元信息，登录后才搜正文。 */
    public PageDto<Dtos.SkillSummary> list(String q, String sort, int page, int pageSize,
                                           CurrentUser viewer) {
        Paging paging = Paging.of(page, pageSize);
        boolean searchContent = viewer != null;
        String normalizedSort = "hot".equalsIgnoreCase(sort) ? "hot" : "new";
        Skills.Page result = skills.searchPublished(q, searchContent, normalizedSort,
                paging.offset(), paging.pageSize());
        Set<Long> favorites = favoritedIds(viewer, result.items());
        List<Dtos.SkillSummary> items = result.items().stream()
                .map(row -> assembler.summary(row, favorites.contains(row.id())))
                .toList();
        return PageDto.of(items, result.total(), paging.page(), paging.pageSize(), paging.offset());
    }

    // ---------------------------------------------------------------- 详情

    public Dtos.SkillDetail detail(long id, CurrentUser viewer) {
        if (viewer == null) {
            throw ApiException.unauthorized("查看技能详情需要登录");
        }
        Skills.Row row = mustFind(id);
        assertReadable(row, viewer);
        return assembler.detail(row, skills.isFavorited(viewer.id(), id),
                authorContactable(row.authorId()));
    }

    /**
     * 作者主动点击「联系作者」后才返回邮箱。
     * 邮箱不进入详情/列表；未上架、作者本人、作者关闭允许联系均拒绝。
     */
    public Dtos.AuthorContact authorContact(long id, CurrentUser me) {
        if (me == null) {
            throw ApiException.unauthorized("查看作者邮箱需要登录");
        }
        Skills.Row row = mustFind(id);
        if (!"published".equals(row.status())) {
            throw ApiException.forbidden("SKILL_NOT_PUBLISHED", "该技能未上架，暂不可联系作者");
        }
        if (me.id() == row.authorId()) {
            throw ApiException.badRequest("CANNOT_CONTACT_SELF", "不能联系自己");
        }
        Users.Row author = users.findById(row.authorId())
                .orElseThrow(() -> ApiException.notFound("AUTHOR_UNAVAILABLE", "作者暂不可联系"));
        if (!"active".equals(author.status())) {
            throw ApiException.notFound("AUTHOR_UNAVAILABLE", "作者暂不可联系");
        }
        if (!author.contactable()) {
            throw ApiException.forbidden("CONTACT_DISABLED", "作者暂未开放邮箱联系");
        }
        return new Dtos.AuthorContact(author.nickname(), author.email() == null ? "" : author.email());
    }

    /** 下载 / 复制用的原始全文。 */
    public String rawContent(long id, CurrentUser viewer) {
        if (viewer == null) {
            throw ApiException.unauthorized("下载技能需要登录");
        }
        Skills.Row row = mustFind(id);
        boolean owner = viewer.id() == row.authorId();
        boolean admin = viewer.isAdmin();

        if ("taken_down".equals(row.status())) {
            if (!owner && !admin) {
                throw ApiException.notFound("SKILL_NOT_FOUND", "技能不存在");
            }
            throw ApiException.conflict("SKILL_TAKEN_DOWN", "该技能已被下架，无法下载");
        }
        if (!"published".equals(row.status())) {
            if (!owner && !admin) {
                throw ApiException.notFound("SKILL_NOT_FOUND", "技能不存在");
            }
            if ("rejected".equals(row.status())) {
                // 被驳回的技能只用于作者修改重提，不提供下载（PRD 按钮矩阵）
                throw ApiException.conflict("SKILL_UNAVAILABLE", "该技能被驳回，修改后重新提交才能下载");
            }
        }
        return row.contentMd();
    }

    public String downloadFilename(long id) {
        Skills.Row row = mustFind(id);
        return SkillFile.downloadFilename(row.name(), row.version());
    }

    // ---------------------------------------------------------------- 发布 / 编辑 / 删除

    @Transactional
    public Dtos.SkillDetail create(CurrentUser me, String contentMd) {
        SkillFile.Validated validated = validate(contentMd);
        boolean direct = me.isAdmin() || isTrustedAuthor(me.id());
        String status = direct ? "published" : "pending";
        long id = skills.insert(me.id(), validated.name(), validated.description(),
                SkillFile.render(validated), validated.version(), status, Times.now());
        return detail(id, me);
    }

    @Transactional
    public Dtos.SkillDetail update(long id, CurrentUser me, String contentMd) {
        Skills.Row row = mustFind(id);
        // 编辑权只属于作者本人：管理员只有审核 / 下架 / 恢复，不能改他人内容
        if (me.id() != row.authorId()) {
            throw ApiException.forbidden("NOT_AUTHOR", "只有作者本人可以编辑");
        }
        if ("taken_down".equals(row.status())) {
            throw ApiException.conflict("SKILL_TAKEN_DOWN", "该技能已被下架，无法编辑");
        }
        if ("deleted".equals(row.status())) {
            throw ApiException.notFound("SKILL_NOT_FOUND", "技能不存在");
        }
        SkillFile.Validated validated = validate(contentMd);
        // PRD §5.5：编辑已上架技能时 version 必须递增（待审核 / 驳回重提不受此限）
        if ("published".equals(row.status()) && !isVersionGreater(validated.version(), row.version())) {
            throw ApiException.conflict("VERSION_MUST_INCREASE",
                    "技能已上架（当前 v" + row.version() + "），保存前请把 version 改大",
                    Map.of("currentVersion", row.version()));
        }
        boolean direct = me.isAdmin() || isTrustedAuthor(row.authorId());
        String status = direct ? "published" : "pending";
        // 重新编辑后进入待审核，清空上一次的驳回原因
        skills.updateContent(id, validated.name(), validated.description(),
                SkillFile.render(validated), validated.version(), status, null, Times.now());
        return detail(id, me);
    }

    public void delete(long id, CurrentUser me) {
        Skills.Row row = mustFind(id);
        // 删除同样是作者专属操作；管理员处理违规内容走下架 / 恢复
        if (me.id() != row.authorId()) {
            throw ApiException.forbidden("NOT_AUTHOR", "只有作者本人可以删除");
        }
        skills.softDelete(id, Times.now());
    }

    // ---------------------------------------------------------------- 使用 / 收藏

    @Transactional
    public Dtos.SkillSummary use(long id, CurrentUser me) {
        Skills.Row row = mustFind(id);
        if (!"published".equals(row.status())) {
            throw ApiException.conflict("SKILL_UNAVAILABLE", "该技能当前不可用");
        }
        boolean firstTime = skills.markUsed(me.id(), id, Times.now());
        if (firstTime) {
            skills.bumpUseCount(id);
        }
        Skills.Row updated = mustFind(id);
        return assembler.summary(updated, skills.isFavorited(me.id(), id));
    }

    public void favorite(long id, CurrentUser me) {
        Skills.Row row = mustFind(id);
        if (!"published".equals(row.status())) {
            throw ApiException.conflict("SKILL_UNAVAILABLE", "只有已上架的技能可以收藏");
        }
        skills.addFavorite(me.id(), id, Times.now());
    }

    public void unfavorite(long id, CurrentUser me) {
        mustFind(id);
        skills.removeFavorite(me.id(), id);
    }

    // ---------------------------------------------------------------- 举报

    @Transactional
    public Dtos.ReportItem report(long id, CurrentUser me, String reason, String detail) {
        Skills.Row row = mustFind(id);
        if (me.id() == row.authorId()) {
            throw ApiException.badRequest("CANNOT_REPORT_SELF", "不能举报自己的技能");
        }
        if (!"published".equals(row.status())) {
            throw ApiException.conflict("SKILL_UNAVAILABLE", "该技能当前不可举报");
        }
        if ("other".equals(reason) && (detail == null || detail.isBlank())) {
            throw ApiException.badRequest("REPORT_DETAIL_REQUIRED", "选择「其他」时请填写说明");
        }
        if (reports.findByReporter(me.id(), id).isPresent()) {
            throw ApiException.conflict("ALREADY_REPORTED", "你已经举报过这个技能了");
        }
        String now = Times.now();
        reports.insert(id, me.id(), reason, detail, now);
        skills.addReportCount(id, 1);
        Reports.ItemRow item = reports.findByReporter(me.id(), id)
                .orElseThrow(() -> ApiException.notFound("SKILL_NOT_FOUND", "技能不存在"));
        return assembler.reportItem(item);
    }

    // ---------------------------------------------------------------- 内部

    /** 详情页只拿到布尔值，不暴露邮箱；封禁作者也不显示联系入口。 */
    private boolean authorContactable(long authorId) {
        return users.findById(authorId)
                .map(row -> "active".equals(row.status()) && row.contactable())
                .orElse(false);
    }

    public Skills.Row mustFind(long id) {
        return skills.findById(id)
                .orElseThrow(() -> ApiException.notFound("SKILL_NOT_FOUND", "技能不存在"));
    }

    /** 游客 -> 401 已经在前面拦掉；这里处理「已登录但无权看这个状态」。 */
    private void assertReadable(Skills.Row row, CurrentUser viewer) {
        String status = row.status();
        boolean owner = viewer.id() == row.authorId();
        boolean admin = viewer.isAdmin();
        switch (status) {
            case "published" -> {
            }
            case "pending", "rejected", "taken_down" -> {
                if (!owner && !admin) {
                    throw ApiException.notFound("SKILL_NOT_FOUND", "技能不存在");
                }
            }
            default -> throw ApiException.notFound("SKILL_NOT_FOUND", "技能不存在");
        }
    }

    private Set<Long> favoritedIds(CurrentUser viewer, List<Skills.Row> rows) {
        if (viewer == null || rows.isEmpty()) {
            return Set.of();
        }
        return skills.favoritedIds(viewer.id(), rows.stream().map(Skills.Row::id).toList());
    }

    public boolean isTrustedAuthor(long authorId) {
        return users.countPublishedSkills(authorId) >= props.trustedAuthorThreshold();
    }

    private SkillFile.Validated validate(String contentMd) {
        try {
            return SkillFile.parseAndValidate(contentMd);
        } catch (SkillFormatException ex) {
            throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "SKILL_FORMAT_ERROR",
                    ex.getMessage(), ex.getField() == null ? null : Map.of("field", ex.getField()));
        }
    }

    /**
     * 语义化版本比较：candidate 严格大于 current 才返回 true。
     * 两个版本都已在 SkillFile 里校验过 x.y.z 形式，这里按数字段逐位比。
     */
    private boolean isVersionGreater(String candidate, String current) {
        if (current == null || current.isBlank()) {
            return true;
        }
        String[] a = candidate.split("\\.");
        String[] b = current.split("\\.");
        int len = Math.max(a.length, b.length);
        for (int i = 0; i < len; i++) {
            int na = i < a.length ? parsePart(a[i]) : 0;
            int nb = i < b.length ? parsePart(b[i]) : 0;
            if (na != nb) {
                return na > nb;
            }
        }
        return false;
    }

    private int parsePart(String part) {
        try {
            return Integer.parseInt(part.trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
