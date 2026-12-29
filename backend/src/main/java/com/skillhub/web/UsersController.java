package com.skillhub.web;

import com.skillhub.auth.Auth;
import com.skillhub.auth.CurrentUser;
import com.skillhub.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UsersController {

    private final UserService userService;

    public UsersController(UserService userService) {
        this.userService = userService;
    }

    /** 当前用户资料（唯一会返回 email 的接口之一）。 */
    @GetMapping("/me")
    public Dtos.Me me(@Auth CurrentUser me) {
        return userService.me(me);
    }

    /** 修改昵称（30 天冷却）。 */
    @PatchMapping("/me")
    public Dtos.Me updateProfile(@Auth CurrentUser me, @Valid @RequestBody Requests.UpdateProfile body) {
        return userService.updateNickname(me, body.nickname());
    }

    /** 允许联系开关：关闭后详情页隐藏邮件按钮，作者邮箱接口也拒绝返回。 */
    @PatchMapping("/me/contactable")
    public Dtos.Me updateContactable(@Auth CurrentUser me, @RequestBody Requests.Contactable body) {
        return userService.updateContactable(me, body.enabled());
    }

    /** 上传头像（base64 JPEG/PNG，≤200KB）。 */
    @PostMapping("/me/avatar")
    public Dtos.Me updateAvatar(@Auth CurrentUser me, @RequestBody Requests.UpdateAvatar body) {
        return userService.updateAvatar(me, body.imageBase64());
    }

    /** 公开读头像；URL 带 v 版本参数，可长缓存。 */
    @GetMapping("/{id}/avatar")
    public ResponseEntity<byte[]> avatar(@PathVariable long id) {
        UserService.Avatar avatar = userService.avatar(id);
        return ResponseEntity.ok()
                .header("Cache-Control", "public, max-age=86400")
                .header("Content-Type", avatar.mime())
                .body(avatar.bytes());
    }

    /** 我发布的技能；status 可选：pending / published / taken_down / rejected。 */
    @GetMapping("/me/skills")
    public PageDto<Dtos.SkillSummary> mySkills(@Auth CurrentUser me,
                                              @RequestParam(required = false) String status,
                                              @RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "20") int pageSize) {
        return userService.mySkills(me, status, page, pageSize);
    }

    /** 我收藏的技能。 */
    @GetMapping("/me/favorites")
    public PageDto<Dtos.SkillSummary> myFavorites(@Auth CurrentUser me,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int pageSize) {
        return userService.myFavorites(me, page, pageSize);
    }
}
