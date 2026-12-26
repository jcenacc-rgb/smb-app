package com.example

import com.example.data.model.GovtPortalType
import com.example.util.PortalBgMode
import com.example.util.PortalPhotoAdapter
import com.example.util.PortalPhotoDimension
import com.example.util.PortalSizeLimit
import com.example.util.StudentPhotoHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortalPhotoAdapterTest {

    @Test
    fun hdMasterConstants_matchSpec_whilePreservingLegacyPassportConstants() {
        assertEquals(600, StudentPhotoHelper.HD_MASTER_WIDTH)
        assertEquals(750, StudentPhotoHelper.HD_MASTER_HEIGHT)
        assertEquals(90, StudentPhotoHelper.HD_MASTER_DEFAULT_QUALITY)
        assertEquals(200_000, StudentPhotoHelper.HD_MASTER_MIN_BYTES)
        assertEquals(300_000, StudentPhotoHelper.HD_MASTER_MAX_BYTES)

        // Legacy compatibility assertions
        assertEquals(600, StudentPhotoHelper.PASSPORT_OUTPUT_WIDTH)
        assertEquals(800, StudentPhotoHelper.PASSPORT_OUTPUT_HEIGHT)
        assertEquals(100_000, StudentPhotoHelper.MAX_PASSPORT_PHOTO_BYTES)
    }

    @Test
    fun detectPortalPhotoPreset_autoDetectsGovtWebsitesCorrectly() {
        val pesp = PortalPhotoAdapter.detectPortalPhotoPreset(
            url = "https://pesp.finance.gov.bd/pesp-mis/student/edit",
            fallbackPortal = GovtPortalType.CUB_SCOUT
        )
        assertEquals("pesp", pesp.siteKey)
        assertEquals(PortalPhotoDimension.SQUARE_300, pesp.defaultDimension)
        assertEquals(95, pesp.standardMaxKb)
        assertEquals(PortalBgMode.WHITE, pesp.defaultBgMode)

        val scholarship = PortalPhotoAdapter.detectPortalPhotoPreset(
            url = "https://dpe.gov.bd/primary-scholarship/apply",
            fallbackPortal = GovtPortalType.STIPEND
        )
        assertEquals("scholarship", scholarship.siteKey)
        assertEquals(PortalPhotoDimension.SQUARE_300, scholarship.defaultDimension)
        assertEquals(95, scholarship.standardMaxKb)
        assertEquals(PortalBgMode.WHITE, scholarship.defaultBgMode)

        val ipemis = PortalPhotoAdapter.detectPortalPhotoPreset(
            url = "https://ipemis.dpe.gov.bd/student-profile",
            fallbackPortal = GovtPortalType.STIPEND
        )
        assertEquals("ipemis", ipemis.siteKey)
        assertEquals(PortalPhotoDimension.PASSPORT_300_380, ipemis.defaultDimension)
        assertEquals(98, ipemis.standardMaxKb)

        val scouts = PortalPhotoAdapter.detectPortalPhotoPreset(
            url = "https://service.scouts.gov.bd/cub/registration",
            fallbackPortal = GovtPortalType.STIPEND
        )
        assertEquals("scouts", scouts.siteKey)
        assertEquals(PortalPhotoDimension.PASSPORT_300_380, scouts.defaultDimension)
        assertEquals(98, scouts.standardMaxKb)
    }

    @Test
    fun effectiveSizeLimits_honorStandardAndStrict50Kb() {
        val pesp = PortalPhotoAdapter.detectPortalPhotoPreset("https://pesp.finance.gov.bd", GovtPortalType.STIPEND)
        val ipemis = PortalPhotoAdapter.detectPortalPhotoPreset("https://ipemis.dpe.gov.bd", GovtPortalType.STIPEND)

        assertEquals(95, PortalPhotoAdapter.effectiveMaxKb(pesp, PortalSizeLimit.STANDARD))
        assertEquals(98, PortalPhotoAdapter.effectiveMaxKb(ipemis, PortalSizeLimit.STANDARD))
        assertEquals(50, PortalPhotoAdapter.effectiveMaxKb(pesp, PortalSizeLimit.STRICT_50))
        assertEquals(50, PortalPhotoAdapter.effectiveMaxKb(ipemis, PortalSizeLimit.STRICT_50))
        assertEquals(50 * 1024, PortalPhotoAdapter.effectiveMaxBytes(ipemis, PortalSizeLimit.STRICT_50))
    }

    @Test
    fun headWeightedCropBounds_accuratelyCropsHdMasterToSquareAndPassport() {
        // 600x750 -> 300x300 (Square 1:1)
        val squareBounds = StudentPhotoHelper.computeHeadWeightedCropBounds(600, 750, 300, 300)
        assertEquals(0, squareBounds[0])
        assertEquals(37, squareBounds[1]) // (750 - 600) / 4 = 37 (keeps head/hair safe)
        assertEquals(600, squareBounds[2])
        assertEquals(600, squareBounds[3])

        // 600x750 -> 300x380 (Passport 300:380, slightly narrower than 600:750 = 0.80 vs 0.789)
        val passportBounds = StudentPhotoHelper.computeHeadWeightedCropBounds(600, 750, 300, 380)
        assertEquals(4, passportBounds[0])
        assertEquals(0, passportBounds[1])
        assertTrue(passportBounds[2] in 590..594)
        assertEquals(750, passportBounds[3])
    }

    @Test
    fun backgroundModes_compositeWhiteAndSkyBlueCorrectly() {
        assertEquals(0xFFFFFFFF.toInt(), PortalBgMode.WHITE.bgArgb)
        assertEquals(0xFF38BDF8.toInt(), PortalBgMode.SKY_BLUE.bgArgb)
        assertNull(PortalBgMode.ORIGINAL.bgArgb)

        val fg = intArrayOf(0xFF112233.toInt(), 0xFF445566.toInt())
        val mask = floatArrayOf(0.95f, 0.05f) // pixel 0 = student face, pixel 1 = background

        val whiteComposited = StudentPhotoHelper.compositeForegroundOverSolidColor(
            fgPixels = fg,
            maskConfidence = mask,
            bgArgb = PortalBgMode.WHITE.bgArgb!!
        )
        assertEquals(fg[0], whiteComposited[0])
        assertEquals(0xFFFFFFFF.toInt(), whiteComposited[1])

        val skyBlueComposited = StudentPhotoHelper.compositeForegroundOverSolidColor(
            fgPixels = fg,
            maskConfidence = mask,
            bgArgb = PortalBgMode.SKY_BLUE.bgArgb!!
        )
        assertEquals(fg[0], skyBlueComposited[0])
        assertEquals(0xFF38BDF8.toInt(), skyBlueComposited[1])
    }
}
