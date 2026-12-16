package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.model.GovtPortalType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

enum class PortalBgMode(
    val key: String,
    val labelEn: String,
    val labelBn: String,
    val hexLabel: String,
    val bgArgb: Int?
) {
    WHITE("white", "White", "সাদা", "#FFFFFF", 0xFFFFFFFF.toInt()),
    SKY_BLUE("sky_blue", "Sky Blue", "নীল", "#38BDF8", 0xFF38BDF8.toInt()),
    ORIGINAL("original", "Original", "আসল", "Original", null)
}

enum class PortalPhotoDimension(
    val key: String,
    val width: Int,
    val height: Int,
    val labelEn: String,
    val labelBn: String
) {
    SQUARE_300("300x300", 300, 300, "300×300 Square", "৩০০×৩০০ বর্গ"),
    PASSPORT_300_380("300x380", 300, 380, "300×380 Passport", "৩০০×৩৮০ পাসপোর্ট")
}

enum class PortalSizeLimit(
    val key: String,
    val labelEn: String,
    val labelBn: String
) {
    STANDARD("standard", "Standard", "স্ট্যান্ডার্ড"),
    STRICT_50("strict_50", "Strict <50KB", "স্ট্রিক্ট <৫০KB")
}

data class PortalPhotoPreset(
    val siteKey: String,
    val siteLabelEn: String,
    val siteLabelBn: String,
    val defaultDimension: PortalPhotoDimension,
    val standardMaxKb: Int,
    val defaultBgMode: PortalBgMode
)

data class AdaptedPortalPhoto(
    val jpegBytes: ByteArray,
    val width: Int,
    val height: Int,
    val bgMode: PortalBgMode,
    val maxKbLimit: Int,
    val qualityUsed: Int,
    val previewBitmap: ImageBitmap
) {
    val sizeKbRounded: Int
        get() = ((jpegBytes.size + 512) / 1024).coerceAtLeast(1)
}

class PortalPhotoSession internal constructor(
    val masterWidth: Int,
    val masterHeight: Int,
    private val masterBitmap: Bitmap,
    private val fgPixels: IntArray,
    private val smoothedMask: FloatArray?
) {
    val subjectDetected: Boolean get() = smoothedMask != null

    fun renderAdapted(
        bgMode: PortalBgMode,
        dimension: PortalPhotoDimension,
        maxKbLimit: Int
    ): AdaptedPortalPhoto? {
        if (masterBitmap.isRecycled || masterWidth <= 0 || masterHeight <= 0) return null

        val bgArgb = bgMode.bgArgb
        val mask = smoothedMask
        val useSolidBg = bgArgb != null && mask != null
        val sourceBitmap = if (useSolidBg) {
            val composited = StudentPhotoHelper.compositeForegroundOverSolidColor(
                fgPixels = fgPixels,
                maskConfidence = mask!!,
                bgArgb = bgArgb!!
            )
            Bitmap.createBitmap(composited, masterWidth, masterHeight, Bitmap.Config.ARGB_8888)
        } else {
            masterBitmap
        }

        var croppedBitmap: Bitmap? = null
        var scaledBitmap: Bitmap? = null
        return try {
            val bounds = StudentPhotoHelper.computeHeadWeightedCropBounds(
                srcW = sourceBitmap.width,
                srcH = sourceBitmap.height,
                targetW = dimension.width,
                targetH = dimension.height
            )
            val cropW = bounds[2].coerceIn(1, sourceBitmap.width)
            val cropH = bounds[3].coerceIn(1, sourceBitmap.height)
            val cropX = bounds[0].coerceIn(0, (sourceBitmap.width - cropW).coerceAtLeast(0))
            val cropY = bounds[1].coerceIn(0, (sourceBitmap.height - cropH).coerceAtLeast(0))

            croppedBitmap = if (cropX == 0 && cropY == 0 && cropW == sourceBitmap.width && cropH == sourceBitmap.height) {
                sourceBitmap
            } else {
                Bitmap.createBitmap(sourceBitmap, cropX, cropY, cropW, cropH)
            }

            scaledBitmap = if (croppedBitmap.width == dimension.width && croppedBitmap.height == dimension.height) {
                croppedBitmap
            } else {
                Bitmap.createScaledBitmap(croppedBitmap, dimension.width, dimension.height, true)
            }

            val maxBytes = (maxKbLimit.coerceIn(20, 200) * 1024) - 512 // strictly under target KB
            val (jpegBytes, quality) = PortalPhotoAdapter.compressBitmapUnderBytes(scaledBitmap, maxBytes)
            val preview = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)?.asImageBitmap()
                ?: scaledBitmap.asImageBitmap()

            AdaptedPortalPhoto(
                jpegBytes = jpegBytes,
                width = dimension.width,
                height = dimension.height,
                bgMode = if (useSolidBg) bgMode else PortalBgMode.ORIGINAL,
                maxKbLimit = maxKbLimit,
                qualityUsed = quality,
                previewBitmap = preview
            )
        } finally {
            if (scaledBitmap != null && scaledBitmap !== croppedBitmap && scaledBitmap !== sourceBitmap && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
            if (croppedBitmap != null && croppedBitmap !== sourceBitmap && !croppedBitmap.isRecycled) {
                croppedBitmap.recycle()
            }
            if (sourceBitmap !== masterBitmap && !sourceBitmap.isRecycled) {
                sourceBitmap.recycle()
            }
        }
    }

    fun recycle() {
        if (!masterBitmap.isRecycled) masterBitmap.recycle()
    }
}

object PortalPhotoAdapter {

    fun detectPortalPhotoPreset(
        url: String,
        fallbackPortal: GovtPortalType
    ): PortalPhotoPreset {
        val u = url.trim().lowercase()
        val detectedKey = when {
            u.contains("pesp.finance.gov.bd") || u.contains("pesmis") || u.contains("stipend") -> "pesp"
            u.contains("ipemis.dpe.gov.bd") || u.contains("ipemis") -> "ipemis"
            u.contains("scouts.gov.bd") || u.contains("scout") -> "scouts"
            u.contains("scholarship") || u.contains("britti") -> "scholarship"
            else -> when (fallbackPortal) {
                GovtPortalType.STIPEND -> "pesp"
                GovtPortalType.CUB_SCOUT -> "scouts"
                GovtPortalType.PRIMARY_SCHOLARSHIP -> "scholarship"
            }
        }

        return when (detectedKey) {
            "pesp" -> PortalPhotoPreset(
                siteKey = "pesp",
                siteLabelEn = "PESP Stipend",
                siteLabelBn = "উপবৃত্তি (PESP)",
                defaultDimension = PortalPhotoDimension.SQUARE_300,
                standardMaxKb = 95,
                defaultBgMode = PortalBgMode.WHITE
            )
            "scholarship" -> PortalPhotoPreset(
                siteKey = "scholarship",
                siteLabelEn = "Scholarship",
                siteLabelBn = "প্রাথমিক বৃত্তি",
                defaultDimension = PortalPhotoDimension.SQUARE_300,
                standardMaxKb = 95,
                defaultBgMode = PortalBgMode.WHITE
            )
            "ipemis" -> PortalPhotoPreset(
                siteKey = "ipemis",
                siteLabelEn = "IPEMIS",
                siteLabelBn = "আইপিইএমআইএস",
                defaultDimension = PortalPhotoDimension.PASSPORT_300_380,
                standardMaxKb = 98,
                defaultBgMode = PortalBgMode.WHITE
            )
            else -> PortalPhotoPreset(
                siteKey = "scouts",
                siteLabelEn = "BD Scouts",
                siteLabelBn = "বাংলাদেশ স্কাউটস",
                defaultDimension = PortalPhotoDimension.PASSPORT_300_380,
                standardMaxKb = 98,
                defaultBgMode = PortalBgMode.WHITE
            )
        }
    }

    fun effectiveMaxKb(preset: PortalPhotoPreset, limit: PortalSizeLimit): Int =
        when (limit) {
            PortalSizeLimit.STANDARD -> preset.standardMaxKb
            PortalSizeLimit.STRICT_50 -> 50
        }

    fun effectiveMaxBytes(preset: PortalPhotoPreset, limit: PortalSizeLimit): Int =
        effectiveMaxKb(preset, limit) * 1024

    internal fun compressBitmapUnderBytes(bitmap: Bitmap, maxBytes: Int): Pair<ByteArray, Int> {
        var quality = 94
        var lastBytes = ByteArray(0)
        while (quality >= 24) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val attempt = out.toByteArray()
            lastBytes = attempt
            if (attempt.size <= maxBytes) {
                return attempt to quality
            }
            quality -= if (attempt.size > maxBytes * 1.4f) 8 else 4
        }
        return lastBytes to 24
    }

    suspend fun prepareSessionFromMasterBytes(masterBytes: ByteArray): PortalPhotoSession? =
        withContext(Dispatchers.Default) {
            if (masterBytes.isEmpty()) return@withContext null
            val decoded = BitmapFactory.decodeByteArray(masterBytes, 0, masterBytes.size)
                ?: return@withContext null
            val workBmp = if (decoded.config == Bitmap.Config.ARGB_8888) {
                decoded
            } else {
                decoded.copy(Bitmap.Config.ARGB_8888, false).also {
                    decoded.recycle()
                }
            }
            val w = workBmp.width
            val h = workBmp.height
            if (w <= 0 || h <= 0) {
                workBmp.recycle()
                return@withContext null
            }
            val fgPixels = IntArray(w * h)
            workBmp.getPixels(fgPixels, 0, w, 0, 0, w, h)
            val smoothedMask = StudentPhotoHelper.detectPersonMaskOnDevice(workBmp)
            PortalPhotoSession(
                masterWidth = w,
                masterHeight = h,
                masterBitmap = workBmp,
                fgPixels = fgPixels,
                smoothedMask = smoothedMask
            )
        }
}
