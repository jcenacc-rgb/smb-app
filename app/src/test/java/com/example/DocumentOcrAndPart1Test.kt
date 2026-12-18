package com.example

import com.example.data.model.CustomGovtPortal
import com.example.data.model.GovtPortalHelper
import com.example.data.model.ModuleControlSettings
import com.example.data.model.SchoolWorkspace
import com.example.data.model.StudentRecord
import com.example.util.DocumentOcrParser
import com.example.util.ExtractedDocumentFields
import com.example.util.NameMergeAction
import com.example.util.ScanDocumentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentOcrAndPart1Test {

    @Test
    fun `extractFieldsFromOcrText parses birth registration 17 digit BRN dob and names`() {
        val sampleText = """
            Government of the People's Republic of Bangladesh
            Office of the Registrar General, Birth & Death Registration
            Birth Registration No: 2017 1234567 890123
            Date of Issue: 12-03-2020
            Date of Birth: 24 May 2017
            Sex: Female
            Name: NUSRAT JAHAN MIM
            Father's Name: MD KARIM AHMED
            Mother's Name: SALMA BEGUM
        """.trimIndent()

        val extracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = sampleText,
            docType = ScanDocumentType.BIRTH_REG
        )

        assertEquals("20171234567890123", extracted.brn17)
        assertEquals("", extracted.nidNumber)
        assertEquals("24-05-2017", extracted.dobDmy)
        assertEquals("Girl (মেয়ে)", extracted.gender)
        assertEquals("NUSRAT JAHAN MIM", extracted.englishName)
        assertEquals("MD KARIM AHMED", extracted.fatherNameEn)
        assertEquals("SALMA BEGUM", extracted.motherNameEn)
        assertTrue(extracted.hasAnyExtractedField())
    }

    @Test
    fun `extractFieldsFromOcrText parses Form-3 boxed BRN QR payload and multi-line Bangla English names`() {
        val rawLatin = """
            Date of Registration: 10-01-2022
            Form-3
            2|0|1|8|1|9|1|2|3|4|5|6|7|8|9|0|1
            DATE OF BIRTH: 14-08-2018
            Sex: Male
            Name:
            ARAFAT HOSSAIN RAFI
            Father's Name:
            MD JAMAL UDDIN
            Mother's Name:
            ROKEYA KHATUN
        """.trimIndent()
        val rawBangla = """
            জমনি ফরম-৩
            নিবন্ধনের তারিখ: ১০-০১-২০২২
            জন্ম তারিখ: ১৪-০৮-২০১৮
            নিবন্ধিত ব্যক্তির নাম: আরাফাত হোসেন রাফি
            পিতার নাম: মোঃ জামাল উদ্দিন
            মাতার নাম: রোকেয়া খাতুন
        """.trimIndent()

        val extracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = rawLatin,
            docType = ScanDocumentType.BIRTH_REG,
            banglaText = rawBangla,
            barcodePayloads = listOf("https://bdris.gov.bd/br/application/verify?brn=20181912345678901&dob=2018-08-14")
        )

        assertEquals("20181912345678901", extracted.brn17)
        assertEquals("14-08-2018", extracted.dobDmy)
        assertEquals("Boy (ছেলে)", extracted.gender)
        assertEquals("ARAFAT HOSSAIN RAFI", extracted.englishName)
        assertEquals("আরাফাত হোসেন রাফি", extracted.banglaName)
        assertEquals("MD JAMAL UDDIN", extracted.fatherNameEn)
        assertEquals("মোঃ জামাল উদ্দিন", extracted.fatherNameBn)
        assertEquals("ROKEYA KHATUN", extracted.motherNameEn)
        assertEquals("রোকেয়া খাতুন", extracted.motherNameBn)
    }

    @Test
    fun `extractFieldsFromOcrText parses smart NID PDF417 XML and EC Server copy skipping Voter No`() {
        val ecServerCopy = """
            Bangladesh Election Commission
            Voter No: 190123456789
            ভোটার নং: ১৯০১২৩৪৫৬৭৮৯
            NID No: 5501234567
            Last updated: 11-11-2025
            Expiry: 11-11-2035
            Date of Birth: 15 Aug 1985
            Name: MD KARIM AHMED
        """.trimIndent()

        val ecExtracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = ecServerCopy,
            docType = ScanDocumentType.FATHER_NID,
            banglaText = "নাম: মোঃ করিম আহমেদ"
        )
        assertEquals("5501234567", ecExtracted.nidNumber)
        assertEquals("15-08-1985", ecExtracted.dobDmy)
        assertEquals("MD KARIM AHMED", ecExtracted.englishName)
        assertEquals("মোঃ করিম আহমেদ", ecExtracted.banglaName)

        val pdf417Xml = "<pin>8201234567</pin><name>SALMA BEGUM</name><dob>1990-02-09</dob>"
        val pdf417Extracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = "Issue Date: 01-01-2020",
            docType = ScanDocumentType.MOTHER_NID,
            barcodePayloads = listOf(pdf417Xml)
        )
        assertEquals("8201234567", pdf417Extracted.nidNumber)
        assertEquals("09-02-1990", pdf417Extracted.dobDmy)
        assertEquals("SALMA BEGUM", pdf417Extracted.englishName)
    }

    @Test
    fun `extractFieldsFromOcrText parses smart NID and bangla digits while skipping issue date and phone`() {
        val fatherNidText = """
            Bangladesh Election Commission
            National ID Card
            Name: MD KARIM AHMED
            Date of Birth: ১৫ Aug ১৯৮৫
            ID NO: ৫৫০১ ২৩৪৫৬৭
            Mobile: 01712345678
        """.trimIndent()

        val fatherExtracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = fatherNidText,
            docType = ScanDocumentType.FATHER_NID
        )
        assertEquals("5501234567", fatherExtracted.nidNumber)
        assertEquals("", fatherExtracted.brn17)
        assertEquals("15-08-1985", fatherExtracted.dobDmy)
        assertEquals("01712345678", fatherExtracted.mobile11)

        val motherOldNidText = """
            NATIONAL ID CARD
            Name: FATEMA AKTER
            Date of Birth: 1990-02-09
            ID NO: 19902612345678901
        """.trimIndent()
        val motherExtracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = motherOldNidText,
            docType = ScanDocumentType.MOTHER_NID
        )
        assertEquals("19902612345678901", motherExtracted.nidNumber)
        assertEquals("09-02-1990", motherExtracted.dobDmy)
        assertEquals("FATEMA AKTER", motherExtracted.englishName)
    }

    @Test
    fun `extractFieldsFromOcrText normalizes BD mobile number formats`() {
        val mobileSlip = """
            Student Contact Card
            Guardian Mobile: +880 1811-223344
            Date of Birth: 04/07/2016
        """.trimIndent()

        val extracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = mobileSlip,
            docType = ScanDocumentType.MOBILE_GENERAL
        )

        assertEquals("01811223344", extracted.mobile11)
        assertEquals("04-07-2016", extracted.dobDmy)
        assertEquals("", extracted.nidNumber)
    }

    @Test
    fun `smartMergeNameField and evaluateStudentNameMerges preserve unchanged auto-fill missing and flag conflicts`() {
        assertEquals(NameMergeAction.AUTO_FILLED_MISSING, DocumentOcrParser.smartMergeNameField("", "আরাফাত রাফি"))
        assertEquals(NameMergeAction.UNCHANGED, DocumentOcrParser.smartMergeNameField("ARAFAT  RAFI", "arafat rafi"))
        assertEquals(NameMergeAction.CONFLICT_CHANGED, DocumentOcrParser.smartMergeNameField("KARIM UDDIN", "MD KARIM AHMED"))

        val student = StudentRecord(
            id = "stu_merge_1",
            studentNameEn = "NUSRAT JAHAN",
            studentNameBn = "",
            fatherNameEn = "KARIM AHMED",
            motherNameEn = "SALMA BEGUM",
            customValues = mapOf("cf_govt_father_name_bn" to "করিম আহমেদ")
        )
        val brnExtracted = ExtractedDocumentFields(
            docType = ScanDocumentType.BIRTH_REG,
            banglaName = "নুসরাত জাহান",
            englishName = "NUSRAT JAHAN",
            fatherNameEn = "MD KARIM AHMED",
            motherNameBn = "সালমা বেগম"
        )
        val proposals = DocumentOcrParser.evaluateStudentNameMerges(student, brnExtracted, ScanDocumentType.BIRTH_REG)
        assertEquals(NameMergeAction.AUTO_FILLED_MISSING, proposals.first { it.fieldKey == "student_bn" }.action)
        assertEquals(NameMergeAction.UNCHANGED, proposals.first { it.fieldKey == "student_en" }.action)
        assertEquals(NameMergeAction.CONFLICT_CHANGED, proposals.first { it.fieldKey == "father_en" }.action)
        assertEquals(NameMergeAction.AUTO_FILLED_MISSING, proposals.first { it.fieldKey == "mother_bn" }.action)

        val fatherNidExtracted = ExtractedDocumentFields(
            docType = ScanDocumentType.FATHER_NID,
            banglaName = "করিম আহমেদ",
            englishName = "MD KARIM AHMED"
        )
        val fatherProposals = DocumentOcrParser.evaluateStudentNameMerges(student, fatherNidExtracted, ScanDocumentType.FATHER_NID)
        assertEquals(NameMergeAction.UNCHANGED, fatherProposals.first { it.fieldKey == "father_bn" }.action)
        assertEquals(NameMergeAction.CONFLICT_CHANGED, fatherProposals.first { it.fieldKey == "father_en" }.action)
    }

    @Test
    fun `moduleControlSettings defaults and SchoolWorkspace persistence map work cleanly`() {
        val defaults = ModuleControlSettings()
        assertFalse(defaults.teacherDataInputEnabled)
        assertTrue(defaults.examMarksBatchEntryEnabled)
        assertTrue(defaults.govtPortalsEditEnabled)
        assertTrue(defaults.offlineDocScannerEnabled)
        assertTrue(defaults.classPromotionBulkToolsEnabled)

        val workspace = SchoolWorkspace(
            schoolId = "SMB139783",
            teacherDataInputEnabled = true,
            examMarksBatchEntryEnabled = false,
            govtPortalsEditEnabled = true,
            offlineDocScannerEnabled = false,
            classPromotionBulkToolsEnabled = false
        )
        val mapped = workspace.moduleControlSettings()
        assertTrue(mapped.teacherDataInputEnabled)
        assertFalse(mapped.examMarksBatchEntryEnabled)
        assertTrue(mapped.govtPortalsEditEnabled)
        assertFalse(mapped.offlineDocScannerEnabled)
        assertFalse(mapped.classPromotionBulkToolsEnabled)

        val createMap = workspace.toCreateMap()
        assertEquals(true, createMap["teacherDataInputEnabled"])
        assertEquals(false, createMap["examMarksBatchEntryEnabled"])
        assertEquals(false, createMap["offlineDocScannerEnabled"])
        assertEquals(false, createMap["classPromotionBulkToolsEnabled"])
    }

    @Test
    fun `dropdown options enforce 2-shift all BD MFS providers and merge admin custom options`() {
        assertEquals(2, GovtPortalHelper.SHIFT_OPTIONS.size)
        assertEquals(9, GovtPortalHelper.MFS_PROVIDER_OPTIONS.size)
        assertTrue(GovtPortalHelper.BLOOD_GROUP_OPTIONS.any { it.contains("Unknown") })

        assertTrue(GovtPortalHelper.isExtensibleDropdownField("cf_govt_religion", "Religion"))
        assertTrue(GovtPortalHelper.isExtensibleDropdownField("cf_govt_mfs_provider", "MFS Provider"))
        assertTrue(GovtPortalHelper.isExtensibleDropdownField("cf_govt_ethnic", "Ethnic Minority"))
        assertFalse(GovtPortalHelper.isExtensibleDropdownField("cf_govt_shift", "Shift"))

        val merged = GovtPortalHelper.mergedDropdownOptions(
            fieldId = "cf_govt_mfs_provider",
            label = "MFS Provider",
            customOptionsByField = mapOf(
                "cf_govt_mfs_provider" to listOf("bKash (বিকাশ)", "CellFin", "  CellFin ", "")
            )
        )
        assertNotNull(merged)
        assertEquals(10, merged!!.size)
        assertTrue(merged.contains("CellFin"))

        val student = StudentRecord(
            id = "s_shift",
            customValues = mapOf("cf_govt_shift" to "  2nd Shift (২য় শিফট) ")
        )
        assertEquals("2nd Shift (২য় শিফট)", student.shiftLabel())
    }

    @Test
    fun `sanitizePortalUrl rejects dangerous schemes and adds https for bare domains`() {
        assertEquals("", CustomGovtPortal.sanitizePortalUrl(""))
        assertEquals("", CustomGovtPortal.sanitizePortalUrl("javascript:alert(1)"))
        assertEquals("", CustomGovtPortal.sanitizePortalUrl("data:text/html,<h1>x</h1>"))
        assertEquals("", CustomGovtPortal.sanitizePortalUrl("file:///etc/passwd"))
        assertEquals("https://dpe.gov.bd", CustomGovtPortal.sanitizePortalUrl("dpe.gov.bd"))
        assertEquals("https://pesp.finance.gov.bd/", CustomGovtPortal.sanitizePortalUrl("https://pesp.finance.gov.bd/"))
        assertEquals("http://portal.local", CustomGovtPortal.sanitizePortalUrl("http://portal.local"))
    }

    @Test
    fun `computeSubsampledDimensions and computeSampleSize cap max dimension at 1600px preserving ratio`() {
        assertEquals(1600 to 1200, DocumentOcrParser.computeSubsampledDimensions(4000, 3000, 1600))
        assertEquals(1200 to 1600, DocumentOcrParser.computeSubsampledDimensions(3000, 4000, 1600))
        assertEquals(1080 to 720, DocumentOcrParser.computeSubsampledDimensions(1080, 720, 1600))

        assertEquals(1, DocumentOcrParser.computeSampleSize(1200, 1600, 1600))
        assertEquals(2, DocumentOcrParser.computeSampleSize(3200, 2400, 1600))
        assertEquals(4, DocumentOcrParser.computeSampleSize(4000, 3000, 1600))
    }
}
