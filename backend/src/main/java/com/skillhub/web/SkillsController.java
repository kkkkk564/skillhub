package com.skillhub.web;

import com.skillhub.auth.Auth;
import com.skillhub.auth.CurrentUser;
import com.skillhub.service.SkillService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/skills")
public class SkillsController {

    private final SkillService skillService;

    public SkillsController(SkillService skillService) {
        this.skillService = skillService;
    }

    /** 列表 / 搜索。游客也能调用，但看不到 contentMd，也搜不到正文。 */
    @GetMapping
    public PageDto<Dtos.SkillSummary> list(@Auth(required = false) CurrentUser me,
                                           @RequestParam(required = false) String q,
                                           @RequestParam(required = false) String tag,
                                           @RequestParam(defaultValue = "new") String sort,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "20") int pageSize) {
        return skillService.list(q, tag, sort, page, pageSize, me);
    }

    /** 全部标签及使用次数，供筛选栏使用。 */
    @GetMapping("/tags")
    public List<Dtos.TagItem> tags() {
        return skillService.tags();
    }

    /** 详情。未登录返回 401，客户端拦截后跳登录。 */
    @GetMapping("/{id}")
    public Dtos.SkillDetail detail(@PathVariable long id, @Auth(required = false) CurrentUser me) {
        return skillService.detail(id, me);
    }

    /** 发布。新作者进 pending，信任作者 / 管理员直接 published。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.SkillDetail create(@Auth CurrentUser me, @Valid @RequestBody Requests.SkillWrite body) {
        return skillService.create(me, body.contentMd());
    }

    /** 编辑。新作者编辑后会重新进入待审核。 */
    @PutMapping("/{id}")
    public Dtos.SkillDetail update(@PathVariable long id, @Auth CurrentUser me,
                                   @Valid @RequestBody Requests.SkillWrite body) {
        return skillService.update(id, me, body.contentMd());
    }

    @DeleteMapping("/{id}")
    public Dtos.Ok delete(@PathVariable long id, @Auth CurrentUser me) {
        skillService.delete(id, me);
        return new Dtos.Ok();
    }

    /** 下载：返回原始 Markdown 全文（含 frontmatter），文件名 {slug}-v{version}.md。 */
    @GetMapping("/{id}/raw")
    public ResponseEntity<byte[]> raw(@PathVariable long id, @Auth CurrentUser me) {
        String content = skillService.rawContent(id, me);
        String filename = skillService.downloadFilename(id);
        String ascii = filename.replaceAll("[^\\x20-\\x7E]", "_");
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType("text/markdown; charset=utf-8"))
                .body(content.getBytes(StandardCharsets.UTF_8));
    }

    /** 记一次「使用」。同一用户对同一技能只计一次。 */
    @PostMapping("/{id}/use")
    public Dtos.SkillSummary use(@PathVariable long id, @Auth CurrentUser me) {
        return skillService.use(id, me);
    }

    @PostMapping("/{id}/favorite")
    public Dtos.Ok favorite(@PathVariable long id, @Auth CurrentUser me) {
        skillService.favorite(id, me);
        return new Dtos.Ok();
    }

    @DeleteMapping("/{id}/favorite")
    public Dtos.Ok unfavorite(@PathVariable long id, @Auth CurrentUser me) {
        skillService.unfavorite(id, me);
        return new Dtos.Ok();
    }

    /** 举报。同一用户对同一技能只能举报一次。 */
    @PostMapping("/{id}/report")
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.ReportItem report(@PathVariable long id, @Auth CurrentUser me,
                                  @Valid @RequestBody Requests.ReportRequest body) {
        return skillService.report(id, me, body.reason(), body.detail());
    }
}
