package com.skillhub.skill;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 技能 Markdown 解析与校验。
 *
 * 格式：
 * <pre>
 * ---
 * name: 周报生成器
 * description: 把零散记录整理成周报
 * tags: [写作, 效率]
 * version: 1.0.0
 * ---
 *
 * 正文...
 * </pre>
 */
public final class SkillFile {

    public static final List<String> REQUIRED_FIELDS = List.of("name", "description", "tags", "version");
    public static final int MAX_NAME_LENGTH = 40;
    public static final int MAX_DESCRIPTION_LENGTH = 200;
    public static final int MIN_TAGS = 1;
    public static final int MAX_TAGS = 5;

    private static final Pattern VERSION = Pattern.compile("^\\d+\\.\\d+\\.\\d+$");

    private SkillFile() {
    }

    private static Yaml yaml() {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setAllowUnicode(true);
        options.setIndent(2);
        return new Yaml(options);
    }

    public record Parsed(Map<String, Object> meta, String body) {
    }

    public record Validated(String name, String description, List<String> tags, String version,
                            String body, Map<String, Object> meta) {
    }

    /** 拆出 frontmatter 与正文，不做业务校验。 */
    public static Parsed parse(String text) {
        if (text == null) {
            throw new SkillFormatException("内容不能为空", "contentMd");
        }
        String content = text.startsWith("\uFEFF") ? text.substring(1) : text;
        content = content.replace("\r\n", "\n").replace('\r', '\n');
        if (!content.startsWith("---")) {
            throw new SkillFormatException("技能内容必须以 frontmatter 开头（第一行写 ---）", "frontmatter");
        }
        int firstLineEnd = content.indexOf('\n');
        if (firstLineEnd < 0 || !content.substring(0, firstLineEnd).trim().equals("---")) {
            throw new SkillFormatException("frontmatter 起始行必须是单独的 ---", "frontmatter");
        }
        int closing = content.indexOf("\n---", firstLineEnd);
        if (closing < 0) {
            throw new SkillFormatException("frontmatter 没有闭合（缺少第二行 ---）", "frontmatter");
        }
        String head = content.substring(firstLineEnd + 1, closing + 1);
        String body = content.substring(closing + 4);
        if (body.startsWith("\n")) {
            body = body.substring(1);
        }

        Object loaded;
        try {
            loaded = yaml().load(head);
        } catch (RuntimeException ex) {
            throw new SkillFormatException("frontmatter 不是合法的 YAML：" + oneLine(ex.getMessage()), "frontmatter");
        }
        if (!(loaded instanceof Map<?, ?> raw)) {
            throw new SkillFormatException("frontmatter 必须是键值对", "frontmatter");
        }
        Map<String, Object> meta = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : raw.entrySet()) {
            meta.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return new Parsed(meta, body);
    }

    /** 业务校验，返回归一化后的四个必填字段。 */
    public static Validated validate(Parsed parsed) {
        Map<String, Object> meta = parsed.meta();
        for (String field : REQUIRED_FIELDS) {
            if (!meta.containsKey(field) || meta.get(field) == null) {
                throw new SkillFormatException("frontmatter 缺少必填字段：" + field, field);
            }
        }

        String name = String.valueOf(meta.get("name")).trim();
        if (name.isEmpty()) {
            throw new SkillFormatException("name 不能为空", "name");
        }
        if (name.codePointCount(0, name.length()) > MAX_NAME_LENGTH) {
            throw new SkillFormatException("name 不能超过 " + MAX_NAME_LENGTH + " 个字符", "name");
        }

        String description = String.valueOf(meta.get("description")).trim();
        if (description.isEmpty()) {
            throw new SkillFormatException("description 不能为空", "description");
        }
        if (description.codePointCount(0, description.length()) > MAX_DESCRIPTION_LENGTH) {
            throw new SkillFormatException("description 不能超过 " + MAX_DESCRIPTION_LENGTH + " 个字符", "description");
        }

        Object rawTags = meta.get("tags");
        List<String> tags = new ArrayList<>();
        if (rawTags instanceof List<?> list) {
            LinkedHashSet<String> unique = new LinkedHashSet<>();
            for (Object item : list) {
                String tag = String.valueOf(item).trim();
                if (!tag.isEmpty()) {
                    unique.add(tag);
                }
            }
            tags.addAll(unique);
        } else {
            throw new SkillFormatException("tags 必须是数组，例如 [写作, 效率]", "tags");
        }
        if (tags.size() < MIN_TAGS || tags.size() > MAX_TAGS) {
            throw new SkillFormatException("tags 数量需为 " + MIN_TAGS + "-" + MAX_TAGS + " 个", "tags");
        }
        for (String tag : tags) {
            if (tag.codePointCount(0, tag.length()) > 20) {
                throw new SkillFormatException("单个 tag 不能超过 20 个字符：" + tag, "tags");
            }
        }

        String versionRaw = String.valueOf(meta.get("version")).trim();
        if (!VERSION.matcher(versionRaw).matches()) {
            throw new SkillFormatException("version 必须是 x.y.z 形式，例如 1.0.0", "version");
        }

        String body = parsed.body().strip();
        if (body.isEmpty()) {
            throw new SkillFormatException("正文不能为空", "body");
        }

        return new Validated(name, description, List.copyOf(tags), versionRaw, body, meta);
    }

    /** 重新生成全文：四个必填键置顶，其余键原样保留。 */
    public static String render(Validated validated) {
        Map<String, Object> normalized = new LinkedHashMap<>();
        normalized.put("name", validated.name());
        normalized.put("description", validated.description());
        normalized.put("tags", validated.tags());
        normalized.put("version", validated.version());
        for (Map.Entry<String, Object> entry : validated.meta().entrySet()) {
            if (!REQUIRED_FIELDS.contains(entry.getKey())) {
                normalized.put(entry.getKey(), entry.getValue());
            }
        }
        String head = yaml().dump(normalized);
        if (!head.endsWith("\n")) {
            head = head + "\n";
        }
        return "---\n" + head + "---\n\n" + validated.body() + "\n";
    }

    /** 解析 + 校验 + 归一化，一次性拿到可直接入库的字段。 */
    public static Validated parseAndValidate(String text) {
        return validate(parse(text));
    }

    /** 下载文件名：{slug}-v{version}.md */
    public static String downloadFilename(String name, String version) {
        return slugify(name) + "-v" + version + ".md";
    }

    public static String slugify(String name) {
        String lower = name == null ? "" : name.toLowerCase();
        String slug = lower.replaceAll("[^\\p{IsAlphabetic}\\p{IsDigit}]+", "-")
                .replaceAll("^-+|-+$", "");
        if (slug.isEmpty()) {
            return "skill";
        }
        return slug.length() > 50 ? slug.substring(0, 50) : slug;
    }

    private static String oneLine(String message) {
        return message == null ? "" : message.replace('\n', ' ').trim();
    }
}
