package com.skillhub.skill;

/**
 * 技能 Markdown 格式不合法。会被转成 400 SKILL_FORMAT_ERROR，
 * details 里带出具体字段名，客户端可直接高亮该输入框。
 */
public class SkillFormatException extends RuntimeException {

    private final String field;

    public SkillFormatException(String message) {
        this(message, null);
    }

    public SkillFormatException(String message, String field) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
