package com.skillhub.web;

import com.skillhub.auth.Auth;
import com.skillhub.auth.CurrentUser;
import com.skillhub.service.AnnouncementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公告：读取不需要登录（发现页所有用户可见），发布仅管理员。
 */
@RestController
@RequestMapping("/api/v1/announcements")
public class AnnouncementController {

    private final AnnouncementService announcementService;

    public AnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @GetMapping
    public PageDto<Dtos.Announcement> list(@RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "20") int pageSize) {
        return announcementService.list(page, pageSize);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.Announcement publish(@Auth CurrentUser me, @Valid @RequestBody Requests.AnnouncementWrite body) {
        return announcementService.publish(me, body.title(), body.content(), body.imageBase64());
    }

    /** 公开读配图；URL 带 ?v= 版本参数，可长缓存。无图 404。 */
    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable long id) {
        AnnouncementService.Avatar image = announcementService.image(id);
        return ResponseEntity.ok()
                .header("Cache-Control", "public, max-age=86400")
                .header("Content-Type", image.mime())
                .body(image.bytes());
    }
}
