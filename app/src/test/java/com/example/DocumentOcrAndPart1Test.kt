package com.example

import com.example.data.model.CustomGovtPortal
import com.example.data.model.GovtPortalHelper
import com.example.data.model.StudentRecord
import com.example.util.DocumentOcrParser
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
        assertEquals("NUSRAT JAHAN MIM", extracted.englishName)
        assertEquals("MD KARIM AHMED", extracted.fatherNameEn)
        assertEquals("SALMA BEGUM", extracted.motherNameEn)
        assertTrue(extracted.hasAnyExtractedField())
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
}
