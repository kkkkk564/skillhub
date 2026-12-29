package com.skillhub.service;

import com.skillhub.auth.CurrentUser;
import com.skillhub.repo.Announcements;
import com.skillhub.repo.Audits;
import com.skillhub.util.Paging;
import com.skillhub.util.Times;
import com.skillhub.web.ApiException;
import com.skillhub.web.Dtos;
import com.skillhub.web.PageDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Base64;
import java.util.List;

/**
 * 公告：所有用户可读，只有管理员能写；全站只保留最新一条。
 * 发布即覆盖旧公告（同一事务内先清空再插入），读取只返回最新一条；
 * 发布落一条 audit_logs。标题/正文在控制器已按长度校验，这里再做一次 trim 后的空值兜底。
 */
@Service
public class AnnouncementService {

    /** 配图解码后的大小上限；客户端压到 ~300KB，留出余量给未压缩的大图。 */
    private static final int IMAGE_MAX_BYTES = 660 * 1024;

    private final Announcements announcements;
    private final Audits audits;
    private final Assembler assembler;

    public AnnouncementService(Announcements announcements, Audits audits, Assembler assembler) {
        this.announcements = announcements;
        this.audits = audits;
        this.assembler = assembler;
    }

    /**
     * 公告只保留最新一条：第一页返回它，第二页起为空。
     * page/pageSize 保留只是为了兼容旧版客户端的请求参数。
     */
    public PageDto<Dtos.Announcement> list(int page, int pageSize) {
        Paging p = Paging.of(page, pageSize);
        Announcements.Row row = announcements.latest().orElse(null);
        List<Dtos.Announcement> items = (row == null || p.page() > 1)
                ? List.of()
                : List.of(assembler.announcement(row));
        long total = row == null ? 0 : 1;
        return PageDto.of(items, total, p.page(), p.pageSize(), p.offset());
    }

    @Transactional
    public Dtos.Announcement publish(CurrentUser me, String title, String content, String imageBase64) {
        if (me == null || !me.isAdmin()) {
            throw ApiException.forbidden("ADMIN_ONLY", "需要管理员权限");
        }
        String t = title == null ? "" : title.strip();
        String c = content == null ? "" : content.strip();
        if (t.isEmpty()) {
            throw ApiException.badRequest("VALIDATION_ERROR", "标题不能为空");
        }
        if (c.isEmpty()) {
            throw ApiException.badRequest("VALIDATION_ERROR", "公告内容不能为空");
        }
        String img = imageBase64 == null ? "" : imageBase64.strip();
        String imgMime = null;
        String imgAt = null;
        if (!img.isEmpty()) {
            byte[] bytes = decodeImage(img);
            imgMime = mimeOf(bytes);
            if (imgMime == null) {
                throw ApiException.badRequest("IMAGE_INVALID", "仅支持 JPEG、PNG 或 WebP 图片");
            }
            imgAt = Times.now();
        }
        String now = Times.now();
        // 「覆盖」旧公告：先清空再插入。两步在同一事务里，
        // 插入失败会整体回滚，不会出现旧公告已删、新公告没发出去的情况。
        announcements.deleteAll();
        long id = announcements.insert(me.id(), t, c, now, img.isEmpty() ? null : img, imgMime, imgAt);
        audits.log(me.id(), "announcement.create", "announcement", id, img.isEmpty() ? t : t + "（含配图）", now);
        return new Dtos.Announcement(id, t, c, me.nickname(), now,
                Assembler.announcementImageUrl(id, imgAt));
    }

    /** 公开读配图；没有配图或数据损坏按 404 处理。 */
    public Avatar image(long id) {
        Announcements.Image row = announcements.image(id)
                .orElseThrow(() -> ApiException.notFound("IMAGE_NOT_FOUND", "这条公告没有配图"));
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(row.base64());
        } catch (IllegalArgumentException e) {
            throw ApiException.notFound("IMAGE_NOT_FOUND", "这条公告没有配图");
        }
        String mime = row.mime() == null ? mimeOf(bytes) : row.mime();
        if (mime == null) {
            throw ApiException.notFound("IMAGE_NOT_FOUND", "这条公告没有配图");
        }
        return new Avatar(bytes, mime);
    }

    public record Avatar(byte[] bytes, String mime) {
    }

    private static byte[] decodeImage(String base64) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("IMAGE_INVALID", "图片数据格式不正确");
        }
        if (bytes.length > IMAGE_MAX_BYTES) {
            throw ApiException.badRequest("IMAGE_TOO_LARGE", "配图不能超过 660KB，请换一张");
        }
        return bytes;
    }

    /** 只看魔术字节，够用且不引入图片库依赖。 */
    private static String mimeOf(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 4 && (b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47) {
            return "image/png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
