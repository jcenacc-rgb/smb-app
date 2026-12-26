package com.example

import com.example.data.model.CustomGovtPortal
import com.example.data.model.GovtPortalHelper
import com.example.data.model.ModuleControlSettings
import com.example.data.model.SchoolWorkspace
import com.example.data.model.StudentRecord
import com.example.util.DocumentOcrParser
import com.example.util.ExtractedDocumentFields
import com.example.util.NameMergeAction
import com.example.util.OcrFieldConfidence
import com.example.util.OcrLineBox
import com.example.util.ScanDocumentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    fun `sanitizeQrVerificationUrl cleans hidden spaces prepends https and blocks unsafe schemes or XML`() {
        assertEquals(
            "https://everify.bdris.gov.bd/ubrn/20182612345678901?dob=2018-03-02",
            DocumentOcrParser.sanitizeQrVerificationUrl("  everify.bdris.gov.bd/\nubrn/20182612345678901?dob=2018-03-02 \t")
        )
        assertEquals(
            "https://bdris.gov.bd/verify?id=123",
            DocumentOcrParser.sanitizeQrVerificationUrl("https://bdris.gov.bd/verify?id=123")
        )
        assertEquals("", DocumentOcrParser.sanitizeQrVerificationUrl("javascript:alert(1)"))
        assertEquals("", DocumentOcrParser.sanitizeQrVerificationUrl("data:text/html,<script>1</script>"))
        assertEquals("", DocumentOcrParser.sanitizeQrVerificationUrl("<pin>8201234567</pin><name>SALMA BEGUM</name>"))
        assertEquals("", DocumentOcrParser.sanitizeQrVerificationUrl("   "))
    }

    @Test
    fun `extractFieldsFromOcrText uses anchor-relative geometry for online BDRIS 2-line bilingual names DOB SEX and BRN`() {
        val banglaBoxes = listOf(
            OcrLineBox("নিবন্ধনাধীন ব্যক্তির নাম", left = 40, top = 300, right = 230, bottom = 328),
            OcrLineBox("তাহিয়াত তারান্নুম", left = 250, top = 298, right = 440, bottom = 324),
            OcrLineBox("আরজা", left = 250, top = 330, right = 340, bottom = 356),
            OcrLineBox("জন্মস্থান", left = 40, top = 380, right = 180, bottom = 406),
            OcrLineBox("মাতার নাম", left = 40, top = 430, right = 180, bottom = 458),
            OcrLineBox("ফাহমিদা", left = 250, top = 428, right = 360, bottom = 454),
            OcrLineBox("আক্তার", left = 250, top = 460, right = 350, bottom = 486),
            OcrLineBox("মাতার জাতীয়তা", left = 40, top = 510, right = 210, bottom = 538),
            OcrLineBox("পিতার নাম", left = 40, top = 560, right = 180, bottom = 588),
            OcrLineBox("মোঃ আরশাদ", left = 250, top = 558, right = 390, bottom = 584),
            OcrLineBox("হোসেন", left = 250, top = 590, right = 350, bottom = 616),
            OcrLineBox("পিতার জাতীয়তা", left = 40, top = 640, right = 210, bottom = 668)
        )
        val latinBoxes = listOf(
            OcrLineBox("REGISTRATION DATE", left = 40, top = 120, right = 220, bottom = 144),
            OcrLineBox("15 APRIL 2021", left = 40, top = 152, right = 200, bottom = 176),
            OcrLineBox("DATE OF BIRTH", left = 280, top = 120, right = 450, bottom = 144),
            OcrLineBox("02 MARCH 2018", left = 280, top = 152, right = 460, bottom = 176),
            OcrLineBox("ISSUANCE DATE", left = 520, top = 120, right = 680, bottom = 144),
            OcrLineBox("20 APRIL 2021", left = 520, top = 152, right = 680, bottom = 176),
            OcrLineBox("BIRTH REGISTRATION NUMBER", left = 250, top = 200, right = 540, bottom = 224),
            OcrLineBox("2018 2612 3456 78901", left = 260, top = 232, right = 520, bottom = 258),
            OcrLineBox("SEX", left = 600, top = 200, right = 660, bottom = 224),
            OcrLineBox("FEMALE", left = 595, top = 232, right = 685, bottom = 256),
            OcrLineBox("REGISTERED PERSON NAME", left = 490, top = 300, right = 680, bottom = 328),
            OcrLineBox("TAHIYAT", left = 700, top = 298, right = 820, bottom = 324),
            OcrLineBox("TARANNUM ARJA", left = 700, top = 330, right = 900, bottom = 356),
            OcrLineBox("PLACE OF BIRTH", left = 490, top = 380, right = 660, bottom = 406),
            OcrLineBox("MOTHER'S NAME", left = 490, top = 430, right = 660, bottom = 458),
            OcrLineBox("FAHMIDA", left = 700, top = 428, right = 820, bottom = 454),
            OcrLineBox("AKTER", left = 700, top = 460, right = 800, bottom = 486),
            OcrLineBox("MOTHER'S NATIONALITY", left = 490, top = 510, right = 680, bottom = 538),
            OcrLineBox("FATHER'S NAME", left = 490, top = 560, right = 660, bottom = 588),
            OcrLineBox("MD ARSHAD", left = 700, top = 558, right = 840, bottom = 584),
            OcrLineBox("HOSSEN", left = 700, top = 590, right = 820, bottom = 616),
            OcrLineBox("FATHER'S NATIONALITY", left = 490, top = 640, right = 680, bottom = 668)
        )

        val extracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = latinBoxes.joinToString("\n") { it.text },
            docType = ScanDocumentType.BIRTH_REG,
            banglaText = banglaBoxes.joinToString("\n") { it.text },
            barcodePayloads = listOf("everify.bdris.gov.bd/verify/abc123\n"),
            latinLineBoxes = latinBoxes,
            banglaLineBoxes = banglaBoxes
        )

        assertEquals("তাহিয়াত তারান্নুম আরজা", extracted.banglaName)
        assertEquals("TAHIYAT TARANNUM ARJA", extracted.englishName)
        assertEquals("মোঃ আরশাদ হোসেন", extracted.fatherNameBn)
        assertEquals("MD ARSHAD HOSSEN", extracted.fatherNameEn)
        assertEquals("ফাহমিদা আক্তার", extracted.motherNameBn)
        assertEquals("FAHMIDA AKTER", extracted.motherNameEn)
        assertEquals("02-03-2018", extracted.dobDmy)
        assertEquals("Girl (মেয়ে)", extracted.gender)
        assertEquals("20182612345678901", extracted.brn17)
        assertEquals("https://everify.bdris.gov.bd/verify/abc123", extracted.qrVerificationUrl)
    }

    @Test
    fun `extractFieldsFromOcrText parses Bangla Form-3 horizontal boxed DOB Kothay hint and birth-year matched BRN`() {
        val banglaBoxes = listOf(
            OcrLineBox("ইউপিজমনি ফরম-৩", left = 180, top = 40, right = 420, bottom = 70),
            OcrLineBox("নিবন্ধনের তারিখ: ১০-০২-২০২২", left = 40, top = 95, right = 340, bottom = 120),
            OcrLineBox("সনদ প্রদানের তারিখ: ১২-০৫-২০২৩", left = 360, top = 95, right = 680, bottom = 120),
            OcrLineBox("জন্ম নিবন্ধন নম্বর", left = 40, top = 140, right = 230, bottom = 170),
            OcrLineBox("2|0|1|7|2|6|9|8|7|6|5|4|3|2|1|0|1", left = 250, top = 138, right = 720, bottom = 172),
            OcrLineBox("জন্ম তারিখ", left = 40, top = 200, right = 180, bottom = 228),
            OcrLineBox("০|৬|১|২|২|০|১|৭", left = 210, top = 198, right = 470, bottom = 230),
            OcrLineBox("কথায়: ছয় ডিসেম্বর দুই হাজার সতের", left = 40, top = 245, right = 540, bottom = 274)
        )

        val extracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = "20231111111111111",
            docType = ScanDocumentType.BIRTH_REG,
            banglaText = banglaBoxes.joinToString("\n") { it.text },
            banglaLineBoxes = banglaBoxes
        )

        assertEquals("06-12-2017", extracted.dobDmy)
        assertEquals("20172698765432101", extracted.brn17)
    }

    @Test
    fun `smartMergeNameField handles Bangla punctuation variants and matchNidToParentSlot snaps parent NID`() {
        assertEquals(
            NameMergeAction.UNCHANGED,
            DocumentOcrParser.smartMergeNameField("মোঃ আরশাদ হোসেন", "মো. আরশাদ হোসেন")
        )
        assertEquals(
            NameMergeAction.UNCHANGED,
            DocumentOcrParser.smartMergeNameField("মোঃ রয়হান মিয়া", "মোঃ রযহান মিযা")
        )
        assertEquals(
            NameMergeAction.UNCHANGED,
            DocumentOcrParser.smartMergeNameField("মোঃ করিম", "মো: করিম")
        )

        val student = StudentRecord(
            id = "stu_anchor_1",
            fatherNameEn = "MD ARSHAD HOSSEN",
            motherNameEn = "FAHMIDA AKTER",
            customValues = mapOf(
                DocumentOcrParser.ANCHOR_FATHER_BN_KEY to "মোঃ আরশাদ হোসেন",
                DocumentOcrParser.ANCHOR_FATHER_EN_KEY to "MD ARSHAD HOSSEN",
                DocumentOcrParser.ANCHOR_MOTHER_BN_KEY to "ফাহমিদা আক্তার",
                DocumentOcrParser.ANCHOR_MOTHER_EN_KEY to "FAHMIDA AKTER"
            )
        )

        val motherNidScannedUnderFatherTab = ExtractedDocumentFields(
            docType = ScanDocumentType.FATHER_NID,
            banglaName = "ফাহমিদা আক্তার",
            englishName = "FAHMIDA AKTER",
            nidNumber = "5511223344"
        )
        assertEquals(
            ScanDocumentType.MOTHER_NID,
            DocumentOcrParser.matchNidToParentSlot(student, motherNidScannedUnderFatherTab)
        )

        val fatherNidScannedUnderMotherTab = ExtractedDocumentFields(
            docType = ScanDocumentType.MOTHER_NID,
            banglaName = "মো. আরশাদ হোসেন",
            englishName = "MD ARSHAD HOSSEN",
            nidNumber = "6611223344"
        )
        assertEquals(
            ScanDocumentType.FATHER_NID,
            DocumentOcrParser.matchNidToParentSlot(student, fatherNidScannedUnderMotherTab)
        )

        val unrelatedPerson = ExtractedDocumentFields(
            docType = ScanDocumentType.FATHER_NID,
            banglaName = "অন্য নাম",
            englishName = "UNKNOWN PERSON"
        )
        assertNull(DocumentOcrParser.matchNidToParentSlot(student, unrelatedPerson))
    }

    @Test
    fun `admission form enforces first-name student block rule stops at parent sections and ignores parent NID or admission date`() {
        val admissionBangla = """
            ৬৫নং শ্রীপুর মসজিদ বাড়ি সরকারি প্রাথমিক বিদ্যালয়
            ভর্তি ফরম - ২০২৬
            ভর্তির তারিখঃ ০৫/০১/২০২৬
            তারিখঃ ০৫-০১-২০২৬
            শিক্ষার্থীর তথ্য
            তানজিলা আক্তার মিম
            জন্ম তারিখঃ ১৫ মে ২০১৯
            জন্ম নিবন্ধন নম্বরঃ ২ ০ ১ ৯ ২ ৬ ১ ২ ৩ ৪ ৫ ৬ ৭ ৮ ৯ ০ ১
            লিঙ্গঃ মেয়ে
            মাতার তথ্য
            নামঃ খাদিজা বেগম
            জন্ম তারিখঃ ১০-০৪-১৯৯৪
            মাতার এনআইডিঃ ১৯৯৪২৬১২৩৪৫৬৭৮৯০২
            পিতার তথ্য
            নামঃ মোঃ রফিকুল ইসলাম
            জন্ম তারিখঃ ১২-০৮-১৯৮৮
            পিতার এনআইডিঃ ১৯৮৮২৬১২৩৪৫৬৭৮৯০৩
            অভিভাবকের তথ্য
            নামঃ চাচা করিম মিয়া
            মোবাইলঃ ০১৭১১-২২৩৩৪৪
        """.trimIndent()

        val extracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = "",
            docType = ScanDocumentType.BIRTH_REG,
            banglaText = admissionBangla
        )

        assertTrue(extracted.isAdmissionForm)
        assertEquals("তানজিলা আক্তার মিম", extracted.banglaName)
        assertEquals("", extracted.englishName)
        assertEquals("15-05-2019", extracted.dobDmy)
        assertEquals("20192612345678901", extracted.brn17)
        assertEquals("Girl (মেয়ে)", extracted.gender)
        assertEquals("খাদিজা বেগম", extracted.motherNameBn)
        assertEquals("মোঃ রফিকুল ইসলাম", extracted.fatherNameBn)
        assertEquals("01711223344", extracted.mobile11)
        assertEquals(OcrFieldConfidence.HIGH, extracted.confidenceFor("brn17"))
        assertEquals(OcrFieldConfidence.HIGH, extracted.confidenceFor("dobDmy"))
        assertFalse(extracted.isLowConfidenceScan)
    }

    @Test
    fun `Bangla Form-3 and English BDR Form-3 normalize digits map gender and ignore registration or issuance dates`() {
        val banglaForm3 = """
            গণপ্রজাতন্ত্রী বাংলাদেশ সরকার
            ইউপিজমনি ফরম-৩
            নিবন্ধনের তারিখঃ ০৪-০৩-২০২১
            সনদ প্রদানের তারিখঃ ১০-০৬-২০২২
            নিবন্ধনাধীন ব্যক্তির নামঃ সাব্বির আহমেদ
            লিঙ্গঃ পুরুষ
            জন্ম তারিখঃ ২৪ মে ২০১৭
            জন্ম নিবন্ধন নম্বরঃ ২০১৭|১৯|১২৩৪|৫৬৭৮|৯০১
        """.trimIndent()

        val bnExtracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = "",
            docType = ScanDocumentType.BIRTH_REG,
            banglaText = banglaForm3
        )
        assertEquals("20171912345678901", bnExtracted.brn17)
        assertEquals("24-05-2017", bnExtracted.dobDmy)
        assertEquals("Boy (ছেলে)", bnExtracted.gender)
        assertEquals("সাব্বির আহমেদ", bnExtracted.banglaName)

        val englishBdrForm3 = """
            BDR Form-3
            Birth Registration Certificate
            Date of Registration: 02-02-2020
            Issuance Date: 15-03-2023
            Birth Registration No: 2016 3344 5566 77889
            Date of Birth: 11 Nov 2016
            Sex: FEMALE
            Name: NUSRAT SULTANA
            Father's Name: KAMAL UDDIN
            Mother's Name: NASIMA AKTER
        """.trimIndent()

        val enExtracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = englishBdrForm3,
            docType = ScanDocumentType.BIRTH_REG
        )
        assertEquals("20163344556677889", enExtracted.brn17)
        assertEquals("11-11-2016", enExtracted.dobDmy)
        assertEquals("Girl (মেয়ে)", enExtracted.gender)
        assertEquals("NUSRAT SULTANA", enExtracted.englishName)
        assertEquals("", enExtracted.banglaName)
    }

    @Test
    fun `everify printout extracts inline anchor remainder and ignores unchecked dual gender lines`() {
        val everifyLatin = listOf(
            OcrLineBox("REGISTRATION DATE", left = 40, top = 80, right = 210, bottom = 104),
            OcrLineBox("01 JANUARY 2022", left = 40, top = 112, right = 210, bottom = 136),
            OcrLineBox("DATE OF BIRTH", left = 260, top = 80, right = 420, bottom = 104),
            OcrLineBox("09 SEPTEMBER 2017", left = 250, top = 112, right = 440, bottom = 136),
            OcrLineBox("BIRTH REGISTRATION NUMBER", left = 240, top = 160, right = 500, bottom = 184),
            OcrLineBox("20172611223344556", left = 250, top = 192, right = 490, bottom = 216),
            OcrLineBox("SEX", left = 560, top = 160, right = 620, bottom = 184),
            OcrLineBox("MALE", left = 555, top = 192, right = 625, bottom = 216),
            OcrLineBox("REGISTERED PERSON NAME MAHMUDUL HASAN", left = 450, top = 260, right = 880, bottom = 286),
            OcrLineBox("FATHER'S NAME ABDUL JABBAR", left = 450, top = 340, right = 820, bottom = 366),
            OcrLineBox("MOTHER'S NAME REHENA PARVIN", left = 450, top = 420, right = 830, bottom = 446)
        )

        val everifyExtracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = everifyLatin.joinToString("\n") { it.text },
            docType = ScanDocumentType.BIRTH_REG,
            barcodePayloads = listOf("everify.bdris.gov.bd/verify/xyz999"),
            latinLineBoxes = everifyLatin
        )
        assertEquals("MAHMUDUL HASAN", everifyExtracted.englishName)
        assertEquals("ABDUL JABBAR", everifyExtracted.fatherNameEn)
        assertEquals("REHENA PARVIN", everifyExtracted.motherNameEn)
        assertEquals("09-09-2017", everifyExtracted.dobDmy)
        assertEquals("Boy (ছেলে)", everifyExtracted.gender)
        assertEquals("20172611223344556", everifyExtracted.brn17)
        assertEquals("https://everify.bdris.gov.bd/verify/xyz999", everifyExtracted.qrVerificationUrl)

        val uncheckedDualGenderForm = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = "Admission Form\nলিঙ্গঃ ছেলে / মেয়ে\nনামঃ আরিয়ান খান",
            docType = ScanDocumentType.BIRTH_REG
        )
        assertEquals("", uncheckedDualGenderForm.gender)
        assertEquals("আরিয়ান খান", uncheckedDualGenderForm.banglaName)
    }

    @Test
    fun `rotated vertical scan boxes normalize back to upright reading order and rotation helper cycles cleanly`() {
        assertEquals(90, DocumentOcrParser.computeNextRotationDegrees(0))
        assertEquals(180, DocumentOcrParser.computeNextRotationDegrees(90))
        assertEquals(270, DocumentOcrParser.computeNextRotationDegrees(180))
        assertEquals(0, DocumentOcrParser.computeNextRotationDegrees(270))

        // Simulate upright boxes first, then rotate 90 degrees CCW (so rotating 90 CW restores upright!)
        // When an upright box (l, t, r, b) is rotated 270 CW (90 CCW): x_rot = t, y_rot = -r .. -l
        val uprightBoxes = listOf(
            OcrLineBox("BDR Form-3", left = 120, top = 40, right = 340, bottom = 68),
            OcrLineBox("Birth Registration No: 2018 5566 7788 99001", left = 40, top = 110, right = 540, bottom = 138),
            OcrLineBox("Date of Birth: 03-04-2018", left = 40, top = 170, right = 360, bottom = 198),
            OcrLineBox("Sex: Female", left = 40, top = 230, right = 220, bottom = 258),
            OcrLineBox("Name: LAMIA TASNIM", left = 40, top = 290, right = 340, bottom = 318)
        )
        val rotatedBoxes = uprightBoxes.map { b ->
            OcrLineBox(
                text = b.text,
                left = b.top,
                top = 700 - b.right,
                right = b.bottom,
                bottom = 700 - b.left
            )
        }

        val extracted = DocumentOcrParser.extractFieldsFromOcrText(
            rawText = "",
            docType = ScanDocumentType.BIRTH_REG,
            latinLineBoxes = rotatedBoxes,
            appliedRotationDegrees = 90
        )

        assertEquals("20185566778899001", extracted.brn17)
        assertEquals("03-04-2018", extracted.dobDmy)
        assertEquals("Girl (মেয়ে)", extracted.gender)
        assertEquals("LAMIA TASNIM", extracted.englishName)
        assertEquals(90, extracted.appliedRotationDegrees)
    }
}

