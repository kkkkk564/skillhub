package com.skillhub.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 枚举字典。客户端用它渲染下拉框、状态标签和筛选条件，避免在 Android 里硬编码中文。
 */
@RestController
@RequestMapping("/api/v1/meta")
public class MetaController {

    public record EnumGroup(String label, List<Dtos.EnumItem> values) {
    }

    @GetMapping("/enums")
    public Map<String, EnumGroup> enums() {
        Map<String, EnumGroup> map = new LinkedHashMap<>();
        map.put("skill_status", new EnumGroup("技能状态", List.of(
                new Dtos.EnumItem("pending", "待审核"),
                new Dtos.EnumItem("published", "已上架"),
                new Dtos.EnumItem("taken_down", "已下架"),
                new Dtos.EnumItem("rejected", "未通过"),
                new Dtos.EnumItem("deleted", "已删除")
        )));
        map.put("report_reason", new EnumGroup("举报原因", List.of(
                new Dtos.EnumItem("illegal", "违法违规"),
                new Dtos.EnumItem("porn", "色情低俗"),
                new Dtos.EnumItem("violence", "暴力血腥"),
                new Dtos.EnumItem("fraud", "诈骗诱导"),
                new Dtos.EnumItem("copyright", "侵权盗用"),
                new Dtos.EnumItem("other", "其他")
        )));
        map.put("report_status", new EnumGroup("举报处理状态", List.of(
                new Dtos.EnumItem("pending", "待处理"),
                new Dtos.EnumItem("resolved", "已处理"),
                new Dtos.EnumItem("dismissed", "已忽略")
        )));
        map.put("user_role", new EnumGroup("用户角色", List.of(
                new Dtos.EnumItem("user", "普通用户"),
                new Dtos.EnumItem("admin", "管理员")
        )));
        map.put("user_status", new EnumGroup("账号状态", List.of(
                new Dtos.EnumItem("active", "正常"),
                new Dtos.EnumItem("banned", "已封禁")
        )));
        map.put("review_action", new EnumGroup("审核动作", List.of(
                new Dtos.EnumItem("approve", "通过"),
                new Dtos.EnumItem("reject", "驳回")
        )));
        map.put("report_action", new EnumGroup("举报处理动作", List.of(
                new Dtos.EnumItem("dismiss", "忽略举报"),
                new Dtos.EnumItem("takedown", "下架技能")
        )));
        map.put("user_action", new EnumGroup("账号处罚动作", List.of(
                new Dtos.EnumItem("ban", "封禁"),
                new Dtos.EnumItem("unban", "解封")
        )));
        return map;
    }
}
