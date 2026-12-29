package com.skillhub.app

import com.skillhub.app.skill.SkillTemplates
import com.skillhub.app.skill.SkillValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.0 模板一键插入：内置骨架必须条条合法，光标落点必须与校验器的 body 拆法一致 */
class SkillTemplatesTest {

    @Test
    fun sixTemplatesAllPassValidator() {
        assertEquals(6, SkillTemplates.all.size)
        for (t in SkillTemplates.all) {
            val r = SkillValidator.validate(t.md)
            assertTrue("「${t.name}」没过校验：$r", r is SkillValidator.Result.Ok)
            val ok = r as SkillValidator.Result.Ok
            assertEquals("1.0.0", ok.version)
            assertTrue(ok.name.isNotBlank())
            assertTrue(ok.description.isNotBlank())
            assertTrue(ok.body.isNotBlank())
        }
    }

    @Test
    fun concreteTemplateNamesMatchFrontmatter() {
        // 除「通用技能」（md 里 name 是留给用户改的「我的技能」）外，展示名与 frontmatter 一致
        for (t in SkillTemplates.all.drop(1)) {
            val ok = SkillValidator.validate(t.md) as SkillValidator.Result.Ok
            assertEquals(t.name, ok.name)
        }
    }

    @Test
    fun displayNamesAreUnique() {
        val names = SkillTemplates.all.map { it.name }
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun bodyStartLandsRightAfterFrontmatter() {
        for (t in SkillTemplates.all) {
            val p = SkillTemplates.bodyStart(t.md)
            assertTrue("「${t.name}」落点为 0", p > 0)
            assertTrue(t.md.substring(0, p).contains("version: 1.0.0"))
            assertTrue(t.md.substring(p).trimStart().startsWith("##"))
            // 与校验器拆出的 body 对齐（校验器会再 trim）
            val ok = SkillValidator.validate(t.md) as SkillValidator.Result.Ok
            assertEquals(ok.body, t.md.substring(p).trim())
        }
    }

    @Test
    fun bodyStartWithoutFrontmatterIsZero() {
        assertEquals(0, SkillTemplates.bodyStart("plain text"))
        assertEquals(0, SkillTemplates.bodyStart("---\nname: x\n"))
        assertEquals(0, SkillTemplates.bodyStart(""))
    }
}