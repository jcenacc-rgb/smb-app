package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.example.data.model.GovtPortalHelper
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class ScanDocumentType(
    val key: String,
    val labelBn: String,
    val labelEn: String
) {
    BIRTH_REG("brn", "জন্ম নিবন্ধন (BRN)", "Birth Registration (BRN)"),
    FATHER_NID("father_nid", "পিতার NID কার্ড", "Father's NID Card"),
    MOTHER_NID("mother_nid", "মাতার NID কার্ড", "Mother's NID Card"),
    MOBILE_GENERAL("mobile_general", "মোবাইল ও সাধারণ তথ্য", "Mobile & General Info");

    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn
}

data class ExtractedDocumentFields(
    val docType: ScanDocumentType,
    val brn17: String = "",
    val nidNumber: String = "",
    val dobDmy: String = "",
    val mobile11: String = "",
    val englishName: String = "",
    val fatherNameEn: String = "",
    val motherNameEn: String = "",
    val rawTextPreview: String = ""
) {
    fun hasAnyExtractedField(): Boolean =
        brn17.isNotBlank() ||
            nidNumber.isNotBlank() ||
            dobDmy.isNotBlank() ||
            mobile11.isNotBlank() ||
            englishName.isNotBlank() ||
            fatherNameEn.isNotBlank() ||
            motherNameEn.isNotBlank()
}

object DocumentOcrParser {

    private val MONTH_MAP = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12
    )

    private val HEADER_NOISE_KEYWORDS = listOf(
        "government", "people's republic", "peoples republic", "bangladesh",
        "national id", "nid no", "id no", "birth registration", "registrar",
        "office of the", "date of birth", "date of issue", "issue date",
        "signature", "blood group", "place of birth", "sex", "gender",
        "nationality", "bangladeshi", "address", "permanent", "present",
        "ward", "union", "upazila", "district", "smart card", "election commission"
    )

    fun toAsciiDigits(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '\u09E6'..'\u09EF' -> sb.append(('0'.code + (ch.code - '\u09E6'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun extractFieldsFromOcrText(
        rawText: String,
        docType: ScanDocumentType
    ): ExtractedDocumentFields {
        val normalized = toAsciiDigits(rawText)
        val lines = normalized
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val brn17 = extractBrn17(lines, docType)
        val nidNumber = extractNid(lines, docType, excludeBrn = brn17)
        val dobDmy = extractDobDmy(lines)
        val mobile11 = extractBdMobile11(lines)
        val (englishName, fatherName, motherName) = extractNames(lines, docType)

        return ExtractedDocumentFields(
            docType = docType,
            brn17 = brn17,
            nidNumber = nidNumber,
            dobDmy = dobDmy,
            mobile11 = mobile11,
            englishName = englishName,
            fatherNameEn = fatherName,
            motherNameEn = motherName,
            rawTextPreview = normalized.take(800)
        )
    }

    private fun extractBrn17(lines: List<String>, docType: ScanDocumentType): String {
        if (docType == ScanDocumentType.FATHER_NID || docType == ScanDocumentType.MOTHER_NID) {
            return ""
        }
        val candidates = mutableListOf<Pair<Int, String>>()
        val pattern = Regex("""(?<!\d)(?:\d[\s-]?){16}\d(?!\d)""")
        lines.forEach { line ->
            val low = line.lowercase()
            val priorityBoost = when {
                low.contains("birth reg") || low.contains("brn") || low.contains("reg") || low.contains("bdris") -> 20
                else -> 0
            }
            pattern.findAll(line).forEach { m ->
                val digits = m.value.filter { it.isDigit() }
                if (digits.length == 17) {
                    val prefixYear = digits.substring(0, 4).toIntOrNull() ?: 0
                    val yearScore = if (prefixYear in 1950..2035) 10 else 0
                    candidates += (priorityBoost + yearScore) to digits
                }
            }
        }
        return candidates.maxByOrNull { it.first }?.second.orEmpty()
    }

    private fun extractNid(
        lines: List<String>,
        docType: ScanDocumentType,
        excludeBrn: String
    ): String {
        if (docType == ScanDocumentType.BIRTH_REG) return ""
        val candidates = mutableListOf<Pair<Int, String>>()
        val digitGroupRegex = Regex("""(?<!\d)(?:\d[\s-]?){9,16}\d(?!\d)""")

        lines.forEach { line ->
            val low = line.lowercase()
            if (low.contains("mobile") || low.contains("phone") || low.contains("cell")) return@forEach
            val linePriority = when {
                low.contains("id no") || low.contains("nid") || low.contains("national id") || low.contains("pin") -> 30
                low.contains("no:") || low.contains("no.") -> 15
                else -> 0
            }
            digitGroupRegex.findAll(line).forEach { m ->
                val digits = m.value.filter { it.isDigit() }
                if (digits.length in setOf(10, 13, 17) && digits != excludeBrn) {
                    // Reject obvious BD mobile numbers or DDMMYYYY dates
                    val isPhoneLike = digits.length == 11 && digits.startsWith("01")
                    if (!isPhoneLike) {
                        val lenScore = when (digits.length) {
                            10 -> 12
                            17 -> 10
                            13 -> 8
                            else -> 0
                        }
                        candidates += (linePriority + lenScore) to digits
                    }
                }
            }
        }
        return candidates.maxByOrNull { it.first }?.second.orEmpty()
    }

    private fun extractDobDmy(lines: List<String>): String {
        val candidates = mutableListOf<Pair<Int, String>>()
        val numericDateRegex = Regex("""(?<!\d)(\d{1,4})[/\-.](\d{1,2})[/\-.](\d{2,4})(?!\d)""")
        val namedMonthRegex = Regex("""(?i)\b(\d{1,2})[\s\-,.]+([A-Za-z]{3,9})[\s\-,.]+(\d{4})\b""")
        val monthFirstRegex = Regex("""(?i)\b([A-Za-z]{3,9})[\s\-,.]+(\d{1,2})[\s\-,.]+(\d{4})\b""")

        lines.forEach { line ->
            val low = line.lowercase()
            if (low.contains("issue") || low.contains("issuance") || low.contains("expiry") || low.contains("valid")) {
                return@forEach
            }
            val lineScore = if (low.contains("birth") || low.contains("dob")) 25 else 0

            namedMonthRegex.findAll(line).forEach { m ->
                val d = m.groupValues[1].toIntOrNull()
                val mon = MONTH_MAP[m.groupValues[2].lowercase()]
                val y = m.groupValues[3].toIntOrNull()
                formatIfValidDate(d, mon, y)?.let { candidates += (lineScore + 15) to it }
            }
            monthFirstRegex.findAll(line).forEach { m ->
                val mon = MONTH_MAP[m.groupValues[1].lowercase()]
                val d = m.groupValues[2].toIntOrNull()
                val y = m.groupValues[3].toIntOrNull()
                formatIfValidDate(d, mon, y)?.let { candidates += (lineScore + 15) to it }
            }
            numericDateRegex.findAll(line).forEach { m ->
                val p1 = m.groupValues[1]
                val p2 = m.groupValues[2]
                val p3 = m.groupValues[3]
                val formatted = if (p1.length == 4) {
                    formatIfValidDate(p3.toIntOrNull(), p2.toIntOrNull(), p1.toIntOrNull())
                } else {
                    val yRaw = p3.toIntOrNull()
                    val y = when {
                        yRaw == null -> null
                        yRaw in 1940..2035 -> yRaw
                        p3.length == 2 && yRaw >= 40 -> 1900 + yRaw
                        p3.length == 2 -> 2000 + yRaw
                        else -> null
                    }
                    val first = p1.toIntOrNull()
                    val second = p2.toIntOrNull()
                    if (first != null && second != null && second > 12 && first in 1..12) {
                        formatIfValidDate(second, first, y)
                    } else {
                        formatIfValidDate(first, second, y)
                    }
                }
                if (formatted != null) {
                    candidates += (lineScore + 10) to formatted
                }
            }
        }
        return candidates.maxByOrNull { it.first }?.second.orEmpty()
    }

    private fun formatIfValidDate(d: Int?, m: Int?, y: Int?): String? {
        if (d == null || m == null || y == null) return null
        if (d !in 1..31 || m !in 1..12 || y !in 1940..2035) return null
        return String.format(Locale.US, "%02d-%02d-%04d", d, m, y)
    }

    private fun extractBdMobile11(lines: List<String>): String {
        val bdPhoneRegex = Regex("""(?:\+?880[\s-]*|0)1[3-9](?:[\s-]*\d){8}""")
        for (line in lines) {
            val match = bdPhoneRegex.find(line) ?: continue
            val normalized = GovtPortalHelper.normalizeBdPhone11(match.value)
            if (normalized.length == 11 && normalized.startsWith("01") && normalized[2] in '3'..'9') {
                return normalized
            }
        }
        return ""
    }

    private data class ExtractedNameTriple(
        val primaryName: String,
        val fatherName: String,
        val motherName: String
    )

    private fun extractNames(lines: List<String>, docType: ScanDocumentType): ExtractedNameTriple {
        var primary = ""
        var father = ""
        var mother = ""

        fun cleanPersonName(raw: String): String {
            return raw
                .replace(Regex("""[^A-Za-z .'\-]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .trim('.', '-', ':')
        }

        fun looksLikePersonName(candidate: String): Boolean {
            if (candidate.length < 4 || candidate.length > 70) return false
            val low = candidate.lowercase()
            if (HEADER_NOISE_KEYWORDS.any { low.contains(it) }) return false
            val words = candidate.split(" ").filter { it.length >= 2 }
            return words.size >= 2 || (words.size == 1 && candidate.length >= 5)
        }

        for (i in lines.indices) {
            val line = lines[i]
            val low = line.lowercase()

            when {
                father.isBlank() && (low.contains("father") || low.contains("f/name")) -> {
                    val afterColon = line.substringAfter(':', "").trim()
                    val candidate = cleanPersonName(
                        afterColon.ifBlank { lines.getOrNull(i + 1).orEmpty() }
                    )
                    if (looksLikePersonName(candidate)) father = candidate
                }
                mother.isBlank() && (low.contains("mother") || low.contains("m/name")) -> {
                    val afterColon = line.substringAfter(':', "").trim()
                    val candidate = cleanPersonName(
                        afterColon.ifBlank { lines.getOrNull(i + 1).orEmpty() }
                    )
                    if (looksLikePersonName(candidate)) mother = candidate
                }
                primary.isBlank() && (
                    low.startsWith("name") ||
                        low.contains("student name") ||
                        low.contains("child name") ||
                        low.contains("name:")
                    ) && !low.contains("father") && !low.contains("mother") -> {
                    val afterColon = line.substringAfter(':', "").trim()
                    val candidate = cleanPersonName(
                        afterColon.ifBlank { lines.getOrNull(i + 1).orEmpty() }
                    )
                    if (looksLikePersonName(candidate)) primary = candidate
                }
            }
        }

        if (primary.isBlank()) {
            val fallbackCandidate = lines.firstNotNullOfOrNull { line ->
                val low = line.lowercase()
                if (low.contains("father") || low.contains("mother") || HEADER_NOISE_KEYWORDS.any { low.contains(it) }) {
                    null
                } else {
                    val cleaned = cleanPersonName(line)
                    val upperCount = cleaned.count { it in 'A'..'Z' }
                    if (looksLikePersonName(cleaned) && (upperCount >= 4 || docType != ScanDocumentType.MOBILE_GENERAL)) {
                        cleaned
                    } else null
                }
            }
            if (!fallbackCandidate.isNullOrBlank()) {
                primary = fallbackCandidate
            }
        }

        return ExtractedNameTriple(
            primaryName = primary,
            fatherName = father,
            motherName = mother
        )
    }

    suspend fun scanDocumentUri(
        context: Context,
        uri: Uri,
        docType: ScanDocumentType
    ): Result<ExtractedDocumentFields> = withContext(Dispatchers.Default) {
        var bitmap: Bitmap? = null
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            bitmap = decodeDownsampledUprightBitmap(context, uri, maxSidePx = 2048)
                ?: return@withContext Result.failure(IllegalStateException("Could not decode selected document image."))
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val visionText = suspendCancellableCoroutine { cont ->
                recognizer.process(inputImage)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result.text.orEmpty())
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resumeWithException(err)
                    }
            }
            Result.success(extractFieldsFromOcrText(visionText, docType))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { bitmap?.recycle() }
            runCatching { recognizer.close() }
        }
    }

    private fun decodeDownsampledUprightBitmap(
        context: Context,
        uri: Uri,
        maxSidePx: Int
    ): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sample = 1
        while ((rawW / sample) > maxSidePx || (rawH / sample) > maxSidePx) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample.coerceAtLeast(1)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotationDegrees = resolver.openInputStream(uri)?.use { exifStream ->
            runCatching {
                val exif = ExifInterface(exifStream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)
        } ?: 0f

        if (rotationDegrees == 0f) return decoded

        val matrix = Matrix().apply { postRotate(rotationDegrees) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) {
            decoded.recycle()
        }
        return rotated
    }
}
