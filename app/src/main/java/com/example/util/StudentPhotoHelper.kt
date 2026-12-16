package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.min
import kotlin.math.roundToInt

enum class PassportBackgroundChoice(
    val prefKey: String,
    val bgArgb: Int?,
    val labelEn: String,
    val labelBn: String
) {
    LIGHT_SKY_BLUE("light_sky_blue", 0xFFAEDFF7.toInt(), "Light Sky Blue", "হালকা আকাশী নীল"),
    STUDIO_SKY_BLUE("studio_sky_blue", 0xFF6BB6E8.toInt(), "Studio Sky Blue", "স্টুডিও আকাশী নীল"),
    CLASSIC_BLUE("classic_blue", 0xFF3D85C6.toInt(), "Classic Blue", "গাঢ় নীল"),
    PURE_WHITE("pure_white", 0xFFFFFFFF.toInt(), "Pure White", "সাদা (White)"),
    STUDIO_GREY("studio_grey", 0xFFECEFF4.toInt(), "Light Grey", "হালকা ধূসর"),
    ORIGINAL("original", null, "Original", "মূল ছবি");

    companion object {
        val SOLID_CHOICES: List<PassportBackgroundChoice> = listOf(
            LIGHT_SKY_BLUE,
            STUDIO_SKY_BLUE,
            CLASSIC_BLUE,
            PURE_WHITE,
            STUDIO_GREY
        )

        fun fromKey(key: String?): PassportBackgroundChoice {
            val clean = key?.trim().orEmpty()
            return entries.firstOrNull { it.prefKey == clean } ?: LIGHT_SKY_BLUE
        }
    }
}

class PassportPhotoSession internal constructor(
    val width: Int,
    val height: Int,
    private val enhancedOriginalBitmap: Bitmap,
    private val fgPixels: IntArray,
    private val smoothedMask: FloatArray?,
    val originalPreview: ImageBitmap
) {
    val subjectDetected: Boolean get() = smoothedMask != null

    fun renderPreviewImage(choice: PassportBackgroundChoice): ImageBitmap {
        val previewW = 300
        val previewH = ((previewW * height.toFloat()) / width.coerceAtLeast(1).toFloat())
            .roundToInt()
            .coerceIn(200, 480)
        val bg = choice.bgArgb
        if (bg == null || smoothedMask == null) return originalPreview
        val composited = StudentPhotoHelper.compositeForegroundOverSolidColor(
            fgPixels = fgPixels,
            maskConfidence = smoothedMask,
            bgArgb = bg
        )
        val fullBmp = Bitmap.createBitmap(composited, width, height, Bitmap.Config.ARGB_8888)
        return try {
            Bitmap.createScaledBitmap(fullBmp, previewW, previewH, true).asImageBitmap()
        } finally {
            fullBmp.recycle()
        }
    }

    fun encodeForSave(choice: PassportBackgroundChoice): String? {
        val bg = choice.bgArgb
        return if (bg == null || smoothedMask == null) {
            StudentPhotoHelper.encodePassportBitmapUnderLimit(enhancedOriginalBitmap)
        } else {
            val composited = StudentPhotoHelper.compositeForegroundOverSolidColor(
                fgPixels = fgPixels,
                maskConfidence = smoothedMask,
                bgArgb = bg
            )
            val fullBmp = Bitmap.createBitmap(composited, width, height, Bitmap.Config.ARGB_8888)
            try {
                StudentPhotoHelper.encodePassportBitmapUnderLimit(fullBmp)
            } finally {
                if (!fullBmp.isRecycled) fullBmp.recycle()
            }
        }
    }

    /**
     * Encodes the selected studio portrait at HD Master Passport resolution (600x750, quality 0.90+,
     * targeting 200-300 KB zero-visible-loss) for LocalPhotoStore & Google Drive master archival.
     */
    fun encodeHdMasterBytesForSave(choice: PassportBackgroundChoice): ByteArray? {
        val bg = choice.bgArgb
        return if (bg == null || smoothedMask == null) {
            StudentPhotoHelper.encodeHdMasterBitmapBytes(enhancedOriginalBitmap)
        } else {
            val composited = StudentPhotoHelper.compositeForegroundOverSolidColor(
                fgPixels = fgPixels,
                maskConfidence = smoothedMask,
                bgArgb = bg
            )
            val fullBmp = Bitmap.createBitmap(composited, width, height, Bitmap.Config.ARGB_8888)
            try {
                StudentPhotoHelper.encodeHdMasterBitmapBytes(fullBmp)
            } finally {
                if (!fullBmp.isRecycled) fullBmp.recycle()
            }
        }
    }

    fun recycle() {
        if (!enhancedOriginalBitmap.isRecycled) enhancedOriginalBitmap.recycle()
    }
}

data class CameraPassportPhotoOptions(
    val originalBase64: String,
    val originalPreview: ImageBitmap?,
    val skyBlueBase64: String?,
    val skyBluePreview: ImageBitmap?,
    val subjectDetected: Boolean
)

object StudentPhotoHelper {

    /** Crisp studio passport solid blue backdrop (#3D85C6) — preserved for compatibility & Classic Blue option. */
    const val OFFICIAL_SKY_BLUE_ARGB: Int = 0xFF3D85C6.toInt()
    const val PASSPORT_OUTPUT_WIDTH: Int = 600
    const val PASSPORT_OUTPUT_HEIGHT: Int = 800
    const val MAX_PASSPORT_PHOTO_BYTES: Int = 100_000

    /** HD Master archival passport resolution saved on Drive & used for A4 marksheets / dynamic portal resizing. */
    const val HD_MASTER_WIDTH: Int = 600
    const val HD_MASTER_HEIGHT: Int = 750
    const val HD_MASTER_DEFAULT_QUALITY: Int = 90
    const val HD_MASTER_MIN_BYTES: Int = 200_000
    const val HD_MASTER_MAX_BYTES: Int = 300_000

    fun createTempCameraPhotoUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        val file = File(dir, "student_cam_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun createTempPhotoUriFromBytes(context: Context, bytes: ByteArray): Uri? {
        if (bytes.isEmpty()) return null
        return runCatching {
            val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
            val file = File(dir, "student_edit_${System.currentTimeMillis()}.jpg")
            file.writeBytes(bytes)
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }.getOrNull()
    }

    /**
     * Loads the selected or camera-captured image Uri, applies EXIF orientation,
     * center-crops cleanly to a 3:4 passport portrait ratio, scales to crisp 600x800 px,
     * enhances lighting/clarity, and compresses as high-quality JPEG Base64 (< 100 KB).
     */
    fun compressUriToPassportBase64(context: Context, uri: Uri): String? {
        return try {
            val cropped = decodeUprightPassportBitmap(
                context,
                uri,
                targetW = PASSPORT_OUTPUT_WIDTH,
                targetH = PASSPORT_OUTPUT_HEIGHT
            ) ?: return null
            val enhanced = enhancePortraitBitmap(cropped)
            if (enhanced !== cropped) cropped.recycle()
            val b64 = encodePassportBitmapToBase64(enhanced)
            enhanced.recycle()
            b64
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Prepares a single lightweight in-memory session for [uri] so ML Kit Selfie Segmentation
     * runs only ONCE, while switching between any of the standard solid passport background
     * colors or Original renders a live preview instantaneously without slowing down the app.
     */
    suspend fun preparePassportPhotoSession(
        context: Context,
        uri: Uri,
        targetW: Int = PASSPORT_OUTPUT_WIDTH,
        targetH: Int = PASSPORT_OUTPUT_HEIGHT
    ): PassportPhotoSession? = withContext(Dispatchers.Default) {
        val rawWork = withContext(Dispatchers.IO) {
            decodeUprightPassportBitmap(
                context,
                uri,
                targetW = targetW,
                targetH = targetH
            )
        } ?: return@withContext null

        val workBitmap = try {
            enhancePortraitBitmap(rawWork).also { enhanced ->
                if (enhanced !== rawWork) rawWork.recycle()
            }
        } catch (_: Exception) {
            rawWork
        }

        val w = workBitmap.width
        val h = workBitmap.height
        val fgPixels = IntArray(w * h)
        workBitmap.getPixels(fgPixels, 0, w, 0, 0, w, h)
        val previewW = 300
        val previewH = ((previewW * h.toFloat()) / w.coerceAtLeast(1).toFloat())
            .roundToInt()
            .coerceIn(200, 480)
        val origPreview = Bitmap.createScaledBitmap(workBitmap, previewW, previewH, true).asImageBitmap()
        val smoothedMask = detectPersonMaskOnDevice(workBitmap)

        PassportPhotoSession(
            width = w,
            height = h,
            enhancedOriginalBitmap = workBitmap,
            fgPixels = fgPixels,
            smoothedMask = smoothedMask,
            originalPreview = origPreview
        )
    }

    /**
     * Decodes a captured camera [uri] into a crisp 600x800 3:4 portrait bitmap, enhances
     * lighting/sharpness on-device, and optionally removes the background via ML Kit Selfie
     * Segmentation + bilinear mask smoothing onto the solid studio blue backdrop (#3D85C6).
     */
    suspend fun prepareCameraPassportOptions(
        context: Context,
        uri: Uri
    ): CameraPassportPhotoOptions? = withContext(Dispatchers.Default) {
        val session = preparePassportPhotoSession(context, uri) ?: return@withContext null
        try {
            val origBase64 = session.encodeForSave(PassportBackgroundChoice.ORIGINAL) ?: return@withContext null
            val skyBase64 = if (session.subjectDetected) {
                session.encodeForSave(PassportBackgroundChoice.CLASSIC_BLUE)
            } else null
            val skyPreview = if (!skyBase64.isNullOrBlank()) {
                session.renderPreviewImage(PassportBackgroundChoice.CLASSIC_BLUE)
            } else null
            CameraPassportPhotoOptions(
                originalBase64 = origBase64,
                originalPreview = session.originalPreview,
                skyBlueBase64 = skyBase64,
                skyBluePreview = skyPreview,
                subjectDetected = !skyBase64.isNullOrBlank()
            )
        } finally {
            session.recycle()
        }
    }

    internal suspend fun detectPersonMaskOnDevice(source: Bitmap): FloatArray? {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        val segmenter = Segmentation.getClient(options)
        return try {
            val image = InputImage.fromBitmap(source, 0)
            val mask = segmenter.process(image).awaitTaskResult()
            val maskW = mask.width
            val maskH = mask.height
            if (maskW <= 0 || maskH <= 0) return null

            val buffer = mask.buffer
            buffer.rewind()
            val totalMaskFloats = maskW * maskH
            if (buffer.remaining() < totalMaskFloats * 4) return null
            val rawMask = FloatArray(totalMaskFloats)
            for (i in 0 until totalMaskFloats) {
                rawMask[i] = buffer.float
            }

            val srcW = source.width
            val srcH = source.height
            val upsampledMask = if (maskW == srcW && maskH == srcH) {
                rawMask
            } else {
                upsampleMaskBilinear(rawMask, maskW, maskH, srcW, srcH)
            }
            val smoothedMask = smoothMaskEdges(upsampledMask, srcW, srcH)

            // Ensure a human subject is meaningfully detected (> 5% of portrait pixels)
            var fgCount = 0
            for (c in smoothedMask) {
                if (c >= 0.45f) fgCount++
            }
            val fgRatio = fgCount.toFloat() / smoothedMask.size.coerceAtLeast(1).toFloat()
            if (fgRatio < 0.05f) null else smoothedMask
        } catch (_: Exception) {
            null
        } finally {
            runCatching { segmenter.close() }
        }
    }

    /**
     * Bilinear upsampling of ML Kit's segmentation confidence mask to prevent jagged/blocky edges.
     */
    fun upsampleMaskBilinear(
        rawMask: FloatArray,
        maskW: Int,
        maskH: Int,
        targetW: Int,
        targetH: Int
    ): FloatArray {
        if (maskW <= 0 || maskH <= 0 || targetW <= 0 || targetH <= 0) return FloatArray(0)
        if (maskW == targetW && maskH == targetH && rawMask.size >= targetW * targetH) {
            return rawMask.copyOf(targetW * targetH)
        }
        val out = FloatArray(targetW * targetH)
        val scaleX = if (targetW > 1) (maskW - 1).toFloat() / (targetW - 1).toFloat() else 0f
        val scaleY = if (targetH > 1) (maskH - 1).toFloat() / (targetH - 1).toFloat() else 0f

        for (y in 0 until targetH) {
            val fy = y * scaleY
            val y0 = fy.toInt().coerceIn(0, maskH - 1)
            val y1 = (y0 + 1).coerceIn(0, maskH - 1)
            val wy = fy - y0
            val invWy = 1f - wy
            val row0 = y0 * maskW
            val row1 = y1 * maskW
            val outRow = y * targetW

            for (x in 0 until targetW) {
                val fx = x * scaleX
                val x0 = fx.toInt().coerceIn(0, maskW - 1)
                val x1 = (x0 + 1).coerceIn(0, maskW - 1)
                val wx = fx - x0
                val invWx = 1f - wx

                val c00 = rawMask[row0 + x0]
                val c10 = rawMask[row0 + x1]
                val c01 = rawMask[row1 + x0]
                val c11 = rawMask[row1 + x1]

                val top = c00 * invWx + c10 * wx
                val bottom = c01 * invWx + c11 * wx
                out[outRow + x] = (top * invWy + bottom * wy).coerceIn(0f, 1f)
            }
        }
        return out
    }

    /**
     * Softly anti-aliases only boundary pixels (0.08..0.92) for cleaner hair and collar cutouts.
     */
    fun smoothMaskEdges(mask: FloatArray, width: Int, height: Int): FloatArray {
        if (width < 3 || height < 3 || mask.size < width * height) return mask
        val out = mask.copyOf()
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val c = mask[row + x]
                if (c in 0.08f..0.92f) {
                    val sum =
                        mask[row - width + x - 1] + mask[row - width + x] + mask[row - width + x + 1] +
                            mask[row + x - 1] + c * 2f + mask[row + x + 1] +
                            mask[row + width + x - 1] + mask[row + width + x] + mask[row + width + x + 1]
                    out[row + x] = (sum / 10f).coerceIn(0f, 1f)
                }
            }
        }
        return out
    }

    internal fun enhancePortraitBitmap(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 2 || h <= 2) return source
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val enhanced = enhancePortraitPixels(pixels, w, h)
        return Bitmap.createBitmap(enhanced, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Pure pixel-level portrait quality enhancer (unit-testable on JVM):
     * 1) Gentle percentile tonal normalization & dim-classroom shadow lift (preserves natural skin tones)
     * 2) Subtle luminance-only 3x3 crispness sharpening
     */
    fun enhancePortraitPixels(pixels: IntArray, width: Int, height: Int): IntArray {
        val count = min(pixels.size, width * height)
        if (count <= 0) return IntArray(0)

        val lums = IntArray(count)
        val hist = IntArray(256)
        for (i in 0 until count) {
            val px = pixels[i]
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val lum = ((77 * r + 150 * g + 29 * b) shr 8).coerceIn(0, 255)
            lums[i] = lum
            hist[lum]++
        }

        val lowTarget = (count * 0.02f).roundToInt().coerceAtLeast(1)
        val medTarget = (count * 0.50f).roundToInt().coerceAtLeast(1)
        val highTarget = (count * 0.98f).roundToInt().coerceAtLeast(1)
        var acc = 0
        var pLow = 0
        var pMed = 128
        var pHigh = 255
        var foundLow = false
        var foundMed = false
        for (v in 0..255) {
            acc += hist[v]
            if (!foundLow && acc >= lowTarget) {
                pLow = v
                foundLow = true
            }
            if (!foundMed && acc >= medTarget) {
                pMed = v
                foundMed = true
            }
            if (acc >= highTarget) {
                pHigh = v
                break
            }
        }

        val span = (pHigh - pLow).coerceAtLeast(1)
        val applyStretch = span in 24..235
        val shadowLift = if (pMed < 112) ((112 - pMed) * 0.28f).coerceAtMost(22f) else 0f
        val targetLow = (pLow * 0.85f).coerceAtMost(28f)
        val targetHigh = maxOf(pHigh.toFloat(), 248f)

        val toned = IntArray(count)
        val tonedLum = IntArray(count)
        for (i in 0 until count) {
            val px = pixels[i]
            val a = px and 0xFF000000.toInt()
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val origL = lums[i].coerceAtLeast(1)

            val stretchedL = if (applyStretch) {
                val norm = ((origL - pLow).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                val mappedL = targetLow + norm * (targetHigh - targetLow)
                // Blend 35% stretched + 65% original to avoid harsh contrast
                origL * 0.65f + mappedL * 0.35f
            } else {
                origL.toFloat()
            }
            val boostedL = (stretchedL + shadowLift * (1f - origL / 260f)).coerceIn(0f, 255f)
            val gain = (boostedL / origL.toFloat()).coerceIn(0.88f, 1.38f)

            val nr = (r * gain).roundToInt().coerceIn(0, 255)
            val ng = (g * gain).roundToInt().coerceIn(0, 255)
            val nb = (b * gain).roundToInt().coerceIn(0, 255)
            toned[i] = a or (nr shl 16) or (ng shl 8) or nb
            tonedLum[i] = ((77 * nr + 150 * ng + 29 * nb) shr 8).coerceIn(0, 255)
        }

        if (width < 3 || height < 3) return toned

        val out = toned.copyOf()
        val sharpenStrength = 0.26f
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val idx = row + x
                val centerL = tonedLum[idx]
                val avgNeighborsL = (
                    tonedLum[idx - width] +
                        tonedLum[idx + width] +
                        tonedLum[idx - 1] +
                        tonedLum[idx + 1]
                    ) * 0.25f
                val delta = ((centerL - avgNeighborsL) * sharpenStrength).roundToInt().coerceIn(-22, 22)
                if (delta != 0) {
                    val px = toned[idx]
                    val a = px and 0xFF000000.toInt()
                    val r = (((px ushr 16) and 0xFF) + delta).coerceIn(0, 255)
                    val g = (((px ushr 8) and 0xFF) + delta).coerceIn(0, 255)
                    val b = ((px and 0xFF) + delta).coerceIn(0, 255)
                    out[idx] = a or (r shl 16) or (g shl 8) or b
                }
            }
        }
        return out
    }

    /**
     * Pure pixel-blending helper (unit-testable on JVM) that keeps the detected person foreground
     * and smoothly feathers edges onto a solid [bgArgb] backdrop (solid studio blue by default).
     */
    fun compositeForegroundOverSolidColor(
        fgPixels: IntArray,
        maskConfidence: FloatArray,
        bgArgb: Int = OFFICIAL_SKY_BLUE_ARGB
    ): IntArray {
        val count = min(fgPixels.size, maskConfidence.size)
        val out = IntArray(count)
        val bgR = (bgArgb ushr 16) and 0xFF
        val bgG = (bgArgb ushr 8) and 0xFF
        val bgB = bgArgb and 0xFF

        for (i in 0 until count) {
            val conf = maskConfidence[i]
            val alpha = when {
                conf >= 0.72f -> 1f
                conf <= 0.28f -> 0f
                else -> {
                    val t = ((conf - 0.28f) / 0.44f).coerceIn(0f, 1f)
                    t * t * (3f - 2f * t)
                }
            }
            if (alpha <= 0f) {
                out[i] = (0xFF shl 24) or (bgR shl 16) or (bgG shl 8) or bgB
            } else if (alpha >= 1f) {
                out[i] = (0xFF shl 24) or (fgPixels[i] and 0x00FFFFFF)
            } else {
                val px = fgPixels[i]
                val fgR = (px ushr 16) and 0xFF
                val fgG = (px ushr 8) and 0xFF
                val fgB = px and 0xFF
                val inv = 1f - alpha
                val r = (fgR * alpha + bgR * inv).roundToInt().coerceIn(0, 255)
                val g = (fgG * alpha + bgG * inv).roundToInt().coerceIn(0, 255)
                val b = (fgB * alpha + bgB * inv).roundToInt().coerceIn(0, 255)
                out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return out
    }

    private fun decodeUprightPassportBitmap(
        context: Context,
        uri: Uri,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        val rotationDegrees = readExifRotationDegrees(context, uri)
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (origW / sampleSize > 2048 || origH / sampleSize > 2048) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decodedBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val uprightBitmap = if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            Bitmap.createBitmap(
                decodedBitmap, 0, 0, decodedBitmap.width, decodedBitmap.height, matrix, true
            ).also {
                if (it !== decodedBitmap) decodedBitmap.recycle()
            }
        } else {
            decodedBitmap
        }

        val targetRatio = targetW.toFloat() / targetH.coerceAtLeast(1).toFloat()
        val cropped = centerCropPassportRatio(uprightBitmap, targetRatio)
        if (cropped !== uprightBitmap) {
            uprightBitmap.recycle()
        }

        return if (cropped.width != targetW || cropped.height != targetH) {
            Bitmap.createScaledBitmap(cropped, targetW, targetH, true).also {
                if (it !== cropped) cropped.recycle()
            }
        } else {
            cropped
        }
    }

    /**
     * Encodes an HD Master JPEG at native portrait resolution (default 600x750) targeting
     * 200-300 KB with crisp quality >= 90 where possible (steps down only if > 300 KB).
     */
    fun encodeHdMasterBitmapBytes(bitmap: Bitmap): ByteArray? {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
        fun compressAt(q: Int): ByteArray {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q.coerceIn(1, 100), out)
            return out.toByteArray()
        }

        var bestBytes = compressAt(HD_MASTER_DEFAULT_QUALITY)
        if (bestBytes.size in HD_MASTER_MIN_BYTES..HD_MASTER_MAX_BYTES) {
            return bestBytes
        }
        if (bestBytes.size > HD_MASTER_MAX_BYTES) {
            var q = HD_MASTER_DEFAULT_QUALITY - 4
            while (q >= 68) {
                val attempt = compressAt(q)
                bestBytes = attempt
                if (attempt.size <= HD_MASTER_MAX_BYTES) return attempt
                q -= 4
            }
            return bestBytes
        }
        // Size at Q=90 is < 200 KB (e.g. uniform studio backdrop): raise quality up to 100 within <= 300 KB cap.
        for (q in listOf(94, 97, 99, 100)) {
            val attempt = compressAt(q)
            if (attempt.size <= HD_MASTER_MAX_BYTES) {
                bestBytes = attempt
                if (attempt.size >= HD_MASTER_MIN_BYTES) return attempt
            } else {
                break
            }
        }
        return bestBytes
    }

    internal fun encodePassportBitmapUnderLimit(bitmap: Bitmap): String? =
        encodePassportBitmapToBase64(bitmap)

    /**
     * Strictly guarantees the output JPEG is <= MAX_PASSPORT_PHOTO_BYTES (100,000 bytes / <= 100 KB)
     * by tuning JPEG quality first and stepping down dimensions only if needed.
     */
    private fun encodePassportBitmapToBase64(bitmap: Bitmap): String? {
        val candidates = listOf(
            bitmap.width to bitmap.height,
            450 to 600,
            360 to 480,
            300 to 400
        ).distinct()

        for ((w, h) in candidates) {
            val target = if (w == bitmap.width && h == bitmap.height) {
                bitmap
            } else {
                Bitmap.createScaledBitmap(bitmap, w, h, true)
            }
            try {
                var quality = if (w >= 600) 90 else 86
                val minQuality = if (w >= 600) 52 else 45
                while (quality >= minQuality) {
                    val out = ByteArrayOutputStream()
                    target.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    val encodedBytes = out.toByteArray()
                    if (encodedBytes.size <= MAX_PASSPORT_PHOTO_BYTES) {
                        val b64 = Base64.encodeToString(encodedBytes, Base64.NO_WRAP)
                        if (b64.length <= 138_000) return b64
                    }
                    quality -= 5
                }
            } finally {
                if (target !== bitmap && !target.isRecycled) target.recycle()
            }
        }
        return null
    }

    private suspend fun <T> Task<T>.awaitTaskResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { res ->
            if (cont.isActive) cont.resume(res)
        }
        addOnFailureListener { ex ->
            if (cont.isActive) cont.resumeWithException(ex)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    /**
     * Compresses a teacher portrait to a compact 150x200 JPEG Base64 (< 40 KB)
     * so `schools/{schoolId}.teachers` stays lightweight while syncing across devices.
     */
    fun compressUriToCompactTeacherBase64(context: Context, uri: Uri): String? {
        return try {
            val full = compressUriToPassportBase64(context, uri) ?: return null
            val rawBytes = Base64.decode(full, Base64.DEFAULT)
            if (full.length <= 42_000) return full
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return full.take(42_000)
            val scaled = Bitmap.createScaledBitmap(decoded, 150, 200, true)
            if (scaled != decoded) decoded.recycle()
            var quality = 78
            var encodedBytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encodedBytes = out.toByteArray()
                quality -= 10
            } while (encodedBytes.size > 30_000 && quality >= 30)
            scaled.recycle()
            val b64 = Base64.encodeToString(encodedBytes, Base64.NO_WRAP)
            if (b64.length > 44_000) null else b64
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Pure JVM-testable head-weighted portrait crop bounds `[xOffset, yOffset, cropW, cropH]`.
     */
    fun computeHeadWeightedCropBounds(
        srcW: Int,
        srcH: Int,
        targetW: Int,
        targetH: Int
    ): IntArray {
        if (srcW <= 0 || srcH <= 0 || targetW <= 0 || targetH <= 0) {
            return intArrayOf(0, 0, srcW.coerceAtLeast(1), srcH.coerceAtLeast(1))
        }
        val targetRatio = targetW.toFloat() / targetH.toFloat()
        val currentRatio = srcW.toFloat() / srcH.toFloat()
        return if (currentRatio > targetRatio) {
            val desiredW = min(srcW, (srcH * targetRatio).roundToInt()).coerceAtLeast(1)
            val xOffset = ((srcW - desiredW) / 2).coerceIn(0, (srcW - desiredW).coerceAtLeast(0))
            intArrayOf(xOffset, 0, desiredW, srcH)
        } else {
            val desiredH = min(srcH, (srcW / targetRatio).roundToInt()).coerceAtLeast(1)
            val yOffset = ((srcH - desiredH) / 4).coerceIn(0, (srcH - desiredH).coerceAtLeast(0))
            intArrayOf(0, yOffset, srcW, desiredH)
        }
    }

    fun centerCropPassportRatio(src: Bitmap, targetRatio: Float = 3f / 4f): Bitmap {
        val targetW = (1000f * targetRatio).roundToInt().coerceAtLeast(1)
        val bounds = computeHeadWeightedCropBounds(src.width, src.height, targetW, 1000)
        return if (bounds[0] == 0 && bounds[1] == 0 && bounds[2] == src.width && bounds[3] == src.height) {
            src
        } else {
            Bitmap.createBitmap(src, bounds[0], bounds[1], bounds[2], bounds[3])
        }
    }
}
