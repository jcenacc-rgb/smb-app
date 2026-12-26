package com.example

import com.example.data.model.SubjectKeyV2027
import com.example.data.model.SubjectKeyV2027.ExamSlot
import com.example.data.model.SubjectKeyV2027.MarkComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubjectKeyV2027Test {

    @Test
    fun `migration gate is strictly OFF for 2026 and ON for 2027 plus`() {
        assertEquals(2027, SubjectKeyV2027.SUBJECT_MIGRATION_ACTIVE_YEAR)
        assertFalse(SubjectKeyV2027.isMigrationActiveForYear(2025))
        assertFalse(SubjectKeyV2027.isMigrationActiveForYear(2026))
        assertFalse(SubjectKeyV2027.isMigrationActiveForYear(2026L))
        assertTrue(SubjectKeyV2027.isMigrationActiveForYear(2027))
        assertTrue(SubjectKeyV2027.isMigrationActiveForYear(2027L))
        assertTrue(SubjectKeyV2027.isMigrationActiveForYear(2028))
    }

    @Test
    fun `canonical catalog enforces exact class and year scoping`() {
        val cls1Codes2027 = SubjectKeyV2027.catalogForClass(1, 2027).map { it.code }.toSet()
        assertEquals(setOf("ban", "eng", "mth", "hlt", "rel", "art", "int"), cls1Codes2027)

        val cls2Codes2027 = SubjectKeyV2027.catalogForClass("Class 2", 2027).map { it.code }.toSet()
        assertEquals(setOf("ban", "eng", "mth", "hlt", "rel", "art", "int"), cls2Codes2027)

        val cls3Codes2027 = SubjectKeyV2027.catalogForClass(3, 2027).map { it.code }.toSet()
        assertEquals(setOf("ban", "eng", "mth", "hlt", "rel", "art", "sci", "bgs"), cls3Codes2027)

        val cls4Codes2026 = SubjectKeyV2027.catalogForClass(4, 2026).map { it.code }.toSet()
        assertFalse("spt" in cls4Codes2026)
        assertFalse("cul" in cls4Codes2026)

        val cls4Codes2027 = SubjectKeyV2027.catalogForClass(4, 2027).map { it.code }.toSet()
        assertEquals(setOf("ban", "eng", "mth", "hlt", "rel", "art", "sci", "bgs", "spt", "cul"), cls4Codes2027)

        val cls5Codes2027 = SubjectKeyV2027.catalogForClass(5, 2027).map { it.code }.toSet()
        assertEquals(setOf("ban", "eng", "mth", "hlt", "rel", "art", "sci", "bgs"), cls5Codes2027)
    }

    @Test
    fun `key builder and parser follow immutable contract`() {
        assertEquals("4_e1_ban", SubjectKeyV2027.buildKey(4, ExamSlot.E1, "ban"))
        assertEquals("4_e2_spt_c", SubjectKeyV2027.buildKey(4, ExamSlot.E2, "spt", MarkComponent.CONTINUOUS))
        assertEquals("4_e3_cul_s", SubjectKeyV2027.buildKey(4, ExamSlot.E3, "cul", MarkComponent.SUMMATIVE))
        assertEquals("2_e1_int", SubjectKeyV2027.buildKey(2, ExamSlot.E1, "int"))

        // Invalid combinations rejected
        assertNull(SubjectKeyV2027.buildKey(3, ExamSlot.E1, "int"))
        assertNull(SubjectKeyV2027.buildKey(2, ExamSlot.E1, "sci"))
        assertNull(SubjectKeyV2027.buildKey(5, ExamSlot.E1, "spt"))
        assertNull(SubjectKeyV2027.buildKey(4, ExamSlot.E1, "spt", academicYear = 2026))
        assertNull(SubjectKeyV2027.buildKey(4, ExamSlot.E1, "cul", academicYear = 2026))
        assertNull(SubjectKeyV2027.buildKey(0, ExamSlot.E1, "ban"))

        val parsed = SubjectKeyV2027.parseKey("4_e2_spt_c")
        assertNotNull(parsed)
        assertEquals(4, parsed?.classNumber)
        assertEquals(ExamSlot.E2, parsed?.examSlot)
        assertEquals("spt", parsed?.code)
        assertEquals(MarkComponent.CONTINUOUS, parsed?.component)

        assertFalse(SubjectKeyV2027.isValidKey("exam_1__es_abc"))
        assertFalse(SubjectKeyV2027.isValidKey("3_e1_int"))
        assertFalse(SubjectKeyV2027.isValidKey("4_e4_ban"))
    }

    @Test
    fun `dual read stays legacy-only in 2026 and falls back safely in 2027`() {
        val marks = mapOf(
            "exam_1__es_ban" to "82",
            "4_e1_ban" to "91",
            "exam_1__es_eng_old" to "74",
            "exam_1__es_eng__cont" to "28"
        )

        // 2026 strictly ignores canonical key and reads legacy key only
        val read2026 = SubjectKeyV2027.readMarkWithFallback(
            examResults = marks,
            academicYear = 2026,
            classLevel = "Class 4",
            examId = "exam_1",
            legacySubjectId = "es_ban",
            canonicalCodeOrName = "বাংলা"
        )
        assertEquals("82", read2026)

        // 2027 reads canonical key first
        val read2027Primary = SubjectKeyV2027.readMarkWithFallback(
            examResults = marks,
            academicYear = 2027,
            classLevel = "Class 4",
            examId = "exam_1",
            legacySubjectId = "es_ban",
            canonicalCodeOrName = "বাংলা"
        )
        assertEquals("91", read2027Primary)

        // 2027 falls back to legacy alias when canonical key is absent
        val read2027AliasFallback = SubjectKeyV2027.readMarkWithFallback(
            examResults = marks,
            academicYear = 2027,
            classLevel = "Class 4",
            examId = "exam_1",
            legacySubjectId = "es_eng",
            legacyAliasIds = listOf("es_eng_old"),
            canonicalCodeOrName = "English"
        )
        assertEquals("74", read2027AliasFallback)

        // Component-level fallback in 2027
        val read2027ContFallback = SubjectKeyV2027.readMarkWithFallback(
            examResults = marks,
            academicYear = 2027,
            classLevel = "Class 4",
            examId = "exam_1",
            legacySubjectId = "es_eng",
            canonicalCodeOrName = "English",
            component = MarkComponent.CONTINUOUS
        )
        assertEquals("28", read2027ContFallback)
    }

    @Test
    fun `backup labels include human readable names and immutable codes`() {
        assertEquals("খেলাধুলা [spt]", SubjectKeyV2027.entryByCode("spt")?.backupLabel(true))
        assertEquals("সংস্কৃতি [cul]", SubjectKeyV2027.entryByCode("cul")?.backupLabel(true))
        assertEquals(
            "শ্রেণি 4 • ১ম প্রান্তিক • খেলাধুলা (ধারাবাহিক) [4_e1_spt_c]",
            SubjectKeyV2027.formatBackupLabelForKey("4_e1_spt_c", isBangla = true)
        )
        assertEquals(
            "Class 4 • Term 3 • Culture (Summative) [4_e3_cul_s]",
            SubjectKeyV2027.formatBackupLabelForKey("4_e3_cul_s", isBangla = false)
        )
        // Legacy key passes through untouched
        assertEquals("exam_1__es_abc", SubjectKeyV2027.formatBackupLabelForKey("exam_1__es_abc"))
    }
}
