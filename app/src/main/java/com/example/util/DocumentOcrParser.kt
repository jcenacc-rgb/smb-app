package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.data.model.GovtPortalHelper
import com.example.data.model.StudentRecord
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.roundToInt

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

enum class NameMergeAction {
    UNCHANGED,
    AUTO_FILLED_MISSING,
    CONFLICT_CHANGED
}

data class NameMergeProposal(
    val fieldKey: String,
    val labelBn: String,
    val labelEn: String,
    val existingValue: String,
    val scannedValue: String,
    val action: NameMergeAction
)

data class OcrLineBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val centerY: Int get() = (top + bottom) / 2
    val centerX: Int get() = (left + right) / 2
}

enum class OcrFieldConfidence(val labelBn: String, val labelEn: String) {
    HIGH("উচ্চ নিশ্চিত", "High"),
    MEDIUM("মাঝারি — যাচাই করুন", "Medium — Check"),
    LOW("কম — মিলিয়ে নিন", "Low — Verify")
}

data class ExtractedDocumentFields(
    val docType: ScanDocumentType,
    val brn17: String = "",
    val nidNumber: String = "",
    val dobDmy: String = "",
    val mobile11: String = "",
    val banglaName: String = "",
    val englishName: String = "",
    val fatherNameBn: String = "",
    val fatherNameEn: String = "",
    val motherNameBn: String = "",
    val motherNameEn: String = "",
    val gender: String = "",
    val barcodePayload: String = "",
    val qrVerificationUrl: String = "",
    val rawTextPreview: String = "",
    val fieldConfidences: Map<String, OcrFieldConfidence> = emptyMap(),
    val appliedRotationDegrees: Int = 0,
    val isAdmissionForm: Boolean = false,
    val isLowConfidenceScan: Boolean = false
) {
    fun hasAnyExtractedField(): Boolean =
        brn17.isNotBlank() ||
            nidNumber.isNotBlank() ||
            dobDmy.isNotBlank() ||
            mobile11.isNotBlank() ||
            banglaName.isNotBlank() ||
            englishName.isNotBlank() ||
            fatherNameBn.isNotBlank() ||
            fatherNameEn.isNotBlank() ||
            motherNameBn.isNotBlank() ||
            motherNameEn.isNotBlank() ||
            gender.isNotBlank() ||
            qrVerificationUrl.isNotBlank()

    fun confidenceFor(fieldKey: String): OcrFieldConfidence? = fieldConfidences[fieldKey]
}

private data class BarcodeExtractedData(
    val brn17: String = "",
    val nid: String = "",
    val dobDmy: String = "",
    val englishName: String = "",
    val banglaName: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val qrUrl: String = ""
)

private data class AnchoredBdrisData(
    val studentBn: String = "",
    val studentEn: String = "",
    val fatherBn: String = "",
    val fatherEn: String = "",
    val motherBn: String = "",
    val motherEn: String = "",
    val dobDmy: String = "",
    val gender: String = "",
    val brn17: String = ""
)

object DocumentOcrParser {

    const val ANCHOR_FATHER_BN_KEY = "__ocr_anchor_father_bn"
    const val ANCHOR_FATHER_EN_KEY = "__ocr_anchor_father_en"
    const val ANCHOR_MOTHER_BN_KEY = "__ocr_anchor_mother_bn"
    const val ANCHOR_MOTHER_EN_KEY = "__ocr_anchor_mother_en"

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

    private val BANGLA_MONTH_MAP = mapOf(
        "জানুয়ারি" to 1, "জানুয়ারি" to 1, "জানুয়ারী" to 1, "জানুয়ারী" to 1,
        "ফেব্রুয়ারি" to 2, "ফেব্রুয়ারি" to 2, "ফেব্রুয়ারী" to 2, "ফেব্রুয়ারী" to 2,
        "মার্চ" to 3,
        "এপ্রিল" to 4,
        "মে" to 5,
        "জুন" to 6,
        "জুলাই" to 7,
        "আগস্ট" to 8, "আগষ্ট" to 8,
        "সেপ্টেম্বর" to 9,
        "অক্টোবর" to 10,
        "নভেম্বর" to 11,
        "ডিসেম্বর" to 12
    )

    private enum class DocSection {
        STUDENT_HEADER,
        MOTHER_SECTION,
        FATHER_SECTION,
        GUARDIAN_SECTION
    }

    private val HEADER_NOISE_KEYWORDS = listOf(
        "government", "people's republic", "peoples republic", "bangladesh",
        "national id", "nid no", "id no", "voter no", "birth registration",
        "registrar", "office of the", "date of birth", "date of issue",
        "date of registration", "registration date", "issuance date", "issue date", "issuance",
        "date of admission", "admission date", "admission form", "student admission",
        "last updated", "expiry", "valid", "signature", "blood group", "place of birth",
        "nationality", "bangladeshi", "address", "registered person",
        "permanent", "present", "ward", "union", "upazila", "district",
        "smart card", "election commission", "bdris", "bdr form", "form-3", "form 3",
        "primary school", "govt. primary", "govt primary", "everify",
        "student information", "student info", "guardian",
        "গণপ্রজাতন্ত্রী", "বাংলাদেশ", "বাংলাদেশী", "জাতীয়তা", "জাতীয়তা",
        "সরকার", "সরকারি প্রাথমিক", "প্রাথমিক বিদ্যালয়", "প্রাথমিক বিদ্যালয়", "সপ্রাবি",
        "বিদ্যালয়", "বিদ্যালয়", "উচ্চ বিদ্যালয়", "মাদ্রাসা", "একাডেমি",
        "জন্ম নিবন্ধন", "জন্ম ও মৃত্যু", "ভর্তি ফরম", "ভর্তির আবেদন", "ভর্তি নং", "ভর্তি নম্বর",
        "শিক্ষার্থীর তথ্য", "ছাত্র/ছাত্রীর তথ্য", "ছাত্র-ছাত্রীর তথ্য", "মাতার তথ্য", "পিতার তথ্য", "অভিভাবকের তথ্য",
        "নির্বাচন কমিশন", "জাতীয় পরিচয়", "জাতীয় পরিচয়", "নিবন্ধকের",
        "কার্যালয়", "কার্যালয়", "ভোটার নং", "ফরম-৩", "ফরম ৩", "ফরম-3", "ফরম 3",
        "জমনি", "ইউপিজমনি", "পৌরজমনি", "ভর্তির তারিখ", "ভর্তি তারিখ",
        "নিবন্ধনের তারিখ", "সনদ প্রদানের তারিখ", "সনদ ইস্যুর তারিখ", "প্রদানের তারিখ",
        "ইস্যু", "মেয়াদ", "মেয়াদ", "হালনাগাদ", "স্বাক্ষর", "ঠিকানা", "স্থায়ী", "বর্তমান",
        "লিঙ্গ", "লিংগ", "জন্মস্থান", "কথায়", "কথায়",
        "শ্রেণি", "শ্রেণী", "শাখা", "রোল নং", "রোল নম্বর", "শিক্ষাবর্ষ", "সেশন", "রক্তের গ্রুপ",
        "পেশা", "প্রধান শিক্ষক", "ডাকঘর", "উপজেলা", "জেলা", "পৌরসভা", "ইউনিয়ন", "ইউনিয়ন"
    )

    private val DOB_BLACKLIST_KEYWORDS = listOf(
        "issue", "issuance", "date of issue", "issue date", "issuance date",
        "registration", "date of registration", "registration date", "reg date", "reg. date",
        "admission", "date of admission", "admission date", "admitted",
        "last updated", "updated", "expiry", "expire", "valid", "print",
        "father's dob", "fathers dob", "father dob", "mother's dob", "mothers dob", "mother dob", "guardian dob",
        "নিবন্ধনের তারিখ", "সনদ প্রদানের তারিখ", "সনদ ইস্যুর তারিখ",
        "প্রদানের তারিখ", "নিবন্ধন তারিখ", "ইস্যু", "মেয়াদ", "মেয়াদ", "হালনাগাদ",
        "ভর্তির তারিখ", "ভর্তি তারিখ", "ভর্তির তাং", "ভর্তি তাং", "ভর্ত্তির তারিখ",
        "পিতার জন্ম", "মাতার জন্ম", "বাবার জন্ম", "মায়ের জন্ম", "মায়ের জন্ম", "অভিভাবকের জন্ম"
    )

    private val NID_EXCLUDED_LINE_KEYWORDS = listOf(
        "voter no", "voter", "ভোটার নং", "ভোটার",
        "form no", "form-", "ফরম নং", "ফরম",
        "serial", "sl no", "ক্রমিক",
        "mobile", "phone", "cell", "মোবাইল", "ফোন"
    )

    private fun detectSectionHeader(line: String): DocSection? {
        val low = line.replace('ঃ', ':').lowercase(Locale.US).trim()
        return when {
            low.contains("মাতার তথ্য") || low.contains("মায়ের তথ্য") || low.contains("মায়ের তথ্য") ||
                low.contains("মাতা সংক্রান্ত") || low.contains("মাতার বিবরণ") ||
                low.contains("mother's info") || low.contains("mothers info") ||
                low.contains("mother info") || low.contains("mother details") -> DocSection.MOTHER_SECTION

            low.contains("পিতার তথ্য") || low.contains("বাবার তথ্য") ||
                low.contains("পিতা সংক্রান্ত") || low.contains("পিতার বিবরণ") ||
                low.contains("father's info") || low.contains("fathers info") ||
                low.contains("father info") || low.contains("father details") -> DocSection.FATHER_SECTION

            low.contains("অভিভাবকের তথ্য") || low.contains("অভিভাবক সংক্রান্ত") ||
                low.contains("অভিভাবকের বিবরণ") || low.contains("স্থানীয় অভিভাবক") || low.contains("স্থানীয় অভিভাবক") ||
                low.contains("guardian's info") || low.contains("guardians info") ||
                low.contains("guardian info") || low.contains("guardian details") ||
                low.contains("local guardian") -> DocSection.GUARDIAN_SECTION

            low.contains("শিক্ষার্থীর তথ্য") || low.contains("ছাত্র/ছাত্রীর তথ্য") ||
                low.contains("ছাত্র-ছাত্রীর তথ্য") || low.contains("ছাত্রীর তথ্য") || low.contains("ছাত্রের তথ্য") ||
                low.contains("আবেদনকারীর তথ্য") ||
                low.contains("student information") || low.contains("student's info") ||
                low.contains("student info") -> DocSection.STUDENT_HEADER

            else -> null
        }
    }

    private fun computeLineSections(lines: List<String>): List<DocSection> {
        var current = DocSection.STUDENT_HEADER
        return lines.map { line ->
            detectSectionHeader(line)?.let { next -> current = next }
            current
        }
    }

    private fun detectAdmissionForm(lines: List<String>): Boolean {
        val joined = lines.joinToString(" ").lowercase(Locale.US)
        if (joined.contains("ভর্তি ফরম") ||
            joined.contains("ভর্তির আবেদন") ||
            joined.contains("ভর্তি সংক্রান্ত") ||
            joined.contains("admission form") ||
            joined.contains("student admission") ||
            joined.contains("মাতার তথ্য") ||
            joined.contains("পিতার তথ্য") ||
            joined.contains("অভিভাবকের তথ্য")
        ) {
            return true
        }
        val hasSchoolBanner = joined.contains("সরকারি প্রাথমিক") ||
            joined.contains("প্রাথমিক বিদ্যাল") ||
            joined.contains("primary school")
        val hasAdmissionFields = joined.contains("ভর্তি") ||
            joined.contains("শ্রেণি") ||
            joined.contains("শ্রেণী") ||
            joined.contains("রোল")
        return hasSchoolBanner && hasAdmissionFields
    }

    private fun isParentOrNidContextLine(raw: String): Boolean {
        val low = raw.replace('ঃ', ':').lowercase(Locale.US)
        return low.contains("পিতা") ||
            low.contains("বাবা") ||
            low.contains("মাতা") ||
            low.contains("মায়ের") ||
            low.contains("মায়ের") ||
            low.contains("অভিভাবক") ||
            low.contains("father") ||
            low.contains("mother") ||
            low.contains("guardian") ||
            low.contains("f/name") ||
            low.contains("m/name") ||
            low.contains("nid") ||
            low.contains("এনআইডি") ||
            low.contains("জাতীয় পরিচয়") ||
            low.contains("জাতীয় পরিচয়") ||
            low.contains("পরিচয়পত্র") ||
            low.contains("পরিচয়পত্র") ||
            low.contains("ভোটার") ||
            low.contains("voter") ||
            low.contains("smart card")
    }

    private fun isSchoolOrFormHeaderLine(raw: String): Boolean {
        val low = raw.replace('ঃ', ':').lowercase(Locale.US).trim()
        if (low.isBlank()) return true
        if (detectSectionHeader(raw) != null) return true
        if (low.contains("তারিখ") || Regex("""\bdate\b""").containsMatchIn(low)) return true
        if (HEADER_NOISE_KEYWORDS.any { low.contains(it) }) return true
        if (Regex("""^\s*\d+\s*(?:নং|no\.?)\b.*(?:বিদ্যাল|স্কুল|school|সরকারি|govt|প্রাথমিক|মাদ্রাসা|একাডেমি)""").containsMatchIn(low)) {
            return true
        }
        return false
    }

    fun toAsciiDigits(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '\u09E6'..'\u09EF' -> sb.append(('0'.code + (ch.code - '\u09E6'.code)).toChar())
                in '\u0966'..'\u096F' -> sb.append(('0'.code + (ch.code - '\u0966'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Cleans scanned QR payload URLs: trims hidden newlines/spaces, blocks unsafe schemes,
     * and prepends "https://" when missing (e.g. "everify.bdris.gov.bd/...").
     */
    fun sanitizeQrVerificationUrl(raw: String): String {
        val compact = raw
            .replace(Regex("""[\r\n\t\u00A0\u200B\uFEFF]+"""), "")
            .replace(" ", "")
            .trim()
        if (compact.isBlank()) return ""
        if (compact.startsWith("<")) return ""
        val lower = compact.lowercase(Locale.US)
        if (lower.startsWith("javascript:") ||
            lower.startsWith("data:") ||
            lower.startsWith("file:") ||
            lower.startsWith("about:") ||
            lower.startsWith("intent:")
        ) {
            return ""
        }
        val withScheme = when {
            lower.startsWith("https://") || lower.startsWith("http://") -> compact
            compact.contains('.') && !compact.all { it.isDigit() || it == '.' } -> "https://$compact"
            else -> return ""
        }
        return if (Regex("""(?i)^https?://[A-Za-z0-9.\-_]+\.[A-Za-z]{2,}(?::\d+)?(?:/.*|\?.*)?$""").matches(withScheme)) {
            withScheme
        } else {
            ""
        }
    }

    private fun areBoxesVertical(boxes: List<OcrLineBox>): Boolean {
        val sample = boxes.filter { box ->
            val trimmed = box.text.trim()
            trimmed.length >= 4 && trimmed.any { it.isLetter() }
        }
        if (sample.size < 3) return false
        val verticalCount = sample.count { box ->
            val w = (box.right - box.left).coerceAtLeast(1)
            val h = (box.bottom - box.top).coerceAtLeast(1)
            h > w * 1.35f
        }
        return verticalCount * 100 >= sample.size * 60
    }

    private fun rotateBoxesClockwise(boxes: List<OcrLineBox>, degrees: Int): List<OcrLineBox> {
        if (boxes.isEmpty() || degrees % 360 == 0) return boxes
        val rawRotated = boxes.map { b ->
            when ((degrees % 360 + 360) % 360) {
                90 -> OcrLineBox(
                    text = b.text,
                    left = -b.bottom,
                    top = b.left,
                    right = -b.top,
                    bottom = b.right
                )
                270 -> OcrLineBox(
                    text = b.text,
                    left = b.top,
                    top = -b.right,
                    right = b.bottom,
                    bottom = -b.left
                )
                180 -> OcrLineBox(
                    text = b.text,
                    left = -b.right,
                    top = -b.bottom,
                    right = -b.left,
                    bottom = -b.top
                )
                else -> b
            }
        }
        val minX = rawRotated.minOf { it.left }
        val minY = rawRotated.minOf { it.top }
        return rawRotated.map { b ->
            b.copy(
                left = b.left - minX,
                right = b.right - minX,
                top = b.top - minY,
                bottom = b.bottom - minY
            )
        }
    }

    private fun reconstructReadingLinesFromBoxes(boxes: List<OcrLineBox>): List<String> {
        if (boxes.isEmpty()) return emptyList()
        val sorted = boxes.sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })
        val avgH = sorted.map { (it.bottom - it.top).coerceAtLeast(8) }.average().roundToInt().coerceIn(12, 48)
        val rowThreshold = (avgH * 0.65f).roundToInt().coerceAtLeast(10)
        val rows = mutableListOf<MutableList<OcrLineBox>>()
        for (box in sorted) {
            val targetRow = rows.lastOrNull()?.takeIf { row ->
                val rowCenterY = row.map { it.centerY }.average()
                abs(box.centerY - rowCenterY) <= rowThreshold
            }
            if (targetRow != null) {
                targetRow += box
            } else {
                rows += mutableListOf(box)
            }
        }
        return rows.map { row ->
            row.sortedBy { it.left }
                .joinToString(" ") { it.text.trim() }
                .replace(Regex("""\s+"""), " ")
                .trim()
        }.filter { it.isNotBlank() }
    }

    private fun normalizeRotatedBoxesAndLines(
        latinBoxes: List<OcrLineBox>,
        banglaBoxes: List<OcrLineBox>,
        fallbackLines: List<String>
    ): Triple<List<OcrLineBox>, List<OcrLineBox>, List<String>> {
        val allBoxes = banglaBoxes + latinBoxes
        if (!areBoxesVertical(allBoxes)) {
            return Triple(latinBoxes, banglaBoxes, fallbackLines)
        }
        fun scoreOrientation(rotDeg: Int): Pair<Int, Triple<List<OcrLineBox>, List<OcrLineBox>, List<String>>> {
            val rLatin = rotateBoxesClockwise(latinBoxes, rotDeg)
            val rBangla = rotateBoxesClockwise(banglaBoxes, rotDeg)
            val combined = rBangla + rLatin
            val maxY = combined.maxOfOrNull { it.bottom }?.coerceAtLeast(1) ?: 1
            val headerScore = combined.sumOf { b ->
                val low = b.text.lowercase(Locale.US)
                val isHeaderAnchor = low.contains("government") ||
                    low.contains("birth") ||
                    low.contains("form-3") ||
                    low.contains("bdris") ||
                    low.contains("জন্ম নিবন্ধন") ||
                    low.contains("সরকারি প্রাথমিক") ||
                    low.contains("ভর্তি ফরম") ||
                    low.contains("ফরম") ||
                    low.contains("ইউপিজমনি")
                val isTopHalf = b.centerY < (maxY * 0.55f)
                when {
                    isHeaderAnchor && isTopHalf -> 30
                    isHeaderAnchor -> -10
                    else -> 0
                }
            }
            val lines = reconstructReadingLinesFromBoxes(combined)
            return headerScore to Triple(rLatin, rBangla, lines)
        }
        val cand90 = scoreOrientation(90)
        val cand270 = scoreOrientation(270)
        return if (cand270.first > cand90.first) cand270.second else cand90.second
    }

    /**
     * Pure JVM-testable helper combining Latin OCR text, Devanagari/Bangla OCR text,
     * scanned QR/PDF417 barcode payloads, and optional bounding-box line geometry.
     */
    fun extractFieldsFromOcrText(
        rawText: String,
        docType: ScanDocumentType,
        banglaText: String = "",
        barcodePayloads: List<String> = emptyList(),
        latinLineBoxes: List<OcrLineBox> = emptyList(),
        banglaLineBoxes: List<OcrLineBox> = emptyList(),
        appliedRotationDegrees: Int = 0
    ): ExtractedDocumentFields {
        val combinedRaw = buildString {
            if (rawText.isNotBlank()) appendLine(rawText.trim())
            if (banglaText.isNotBlank() && banglaText.trim() != rawText.trim()) {
                appendLine(banglaText.trim())
            }
        }.trim()

        val normalized = toAsciiDigits(combinedRaw)
        val initialLines = normalized
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val rawNormLatinBoxes = latinLineBoxes.map { it.copy(text = toAsciiDigits(it.text).trim()) }
            .filter { it.text.isNotBlank() }
        val rawNormBanglaBoxes = banglaLineBoxes.map { it.copy(text = toAsciiDigits(it.text).trim()) }
            .filter { it.text.isNotBlank() }

        val (normLatinBoxes, normBanglaBoxes, lines) = normalizeRotatedBoxesAndLines(
            latinBoxes = rawNormLatinBoxes,
            banglaBoxes = rawNormBanglaBoxes,
            fallbackLines = initialLines
        )

        val lineSections = computeLineSections(lines)
        val isAdmissionForm = (docType == ScanDocumentType.BIRTH_REG || docType == ScanDocumentType.MOBILE_GENERAL) &&
            detectAdmissionForm(lines)

        val barcodeData = parseBarcodePayloads(barcodePayloads)
        val anchoredBdris = if (docType == ScanDocumentType.BIRTH_REG && !isAdmissionForm) {
            extractOnlineBdrisAnchoredFields(normLatinBoxes, normBanglaBoxes)
        } else {
            AnchoredBdrisData()
        }

        val kothayHint = extractKothayMonthYearHint(lines, normBanglaBoxes + normLatinBoxes)
        val geometryForm3Dob = if (docType == ScanDocumentType.BIRTH_REG) {
            extractForm3HorizontalDob(normBanglaBoxes + normLatinBoxes, lines, lineSections)
        } else {
            ""
        }

        val (dobDmy, dobConfidence) = when {
            anchoredBdris.dobDmy.isNotBlank() -> anchoredBdris.dobDmy to OcrFieldConfidence.HIGH
            barcodeData.dobDmy.isNotBlank() -> barcodeData.dobDmy to OcrFieldConfidence.HIGH
            geometryForm3Dob.isNotBlank() -> {
                val conf = if (kothayHint.second != null && geometryForm3Dob.endsWith(kothayHint.second.toString())) {
                    OcrFieldConfidence.HIGH
                } else {
                    OcrFieldConfidence.MEDIUM
                }
                geometryForm3Dob to conf
            }
            else -> {
                val (lineDob, explicitLabel) = extractDobDmyWithConfidence(
                    lines = lines,
                    kothayHint = kothayHint,
                    lineSections = lineSections,
                    isAdmissionForm = isAdmissionForm,
                    docType = docType
                )
                val conf = when {
                    lineDob.isBlank() -> null
                    explicitLabel -> OcrFieldConfidence.HIGH
                    kothayHint.first != null || kothayHint.second != null -> OcrFieldConfidence.MEDIUM
                    else -> OcrFieldConfidence.LOW
                }
                lineDob to conf
            }
        }

        val birthYear = dobDmy.takeLast(4).takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty()

        val (brn17, brnConfidence) = if (docType == ScanDocumentType.FATHER_NID || docType == ScanDocumentType.MOTHER_NID) {
            "" to null
        } else {
            when {
                barcodeData.brn17.length == 17 -> barcodeData.brn17 to OcrFieldConfidence.HIGH
                anchoredBdris.brn17.length == 17 -> {
                    val conf = if (birthYear.length == 4 && !anchoredBdris.brn17.startsWith(birthYear)) {
                        OcrFieldConfidence.MEDIUM
                    } else {
                        OcrFieldConfidence.HIGH
                    }
                    anchoredBdris.brn17 to conf
                }
                else -> extractBrn17WithConfidence(
                    lines = lines,
                    docType = docType,
                    lineBoxes = normLatinBoxes + normBanglaBoxes,
                    birthYear = birthYear,
                    lineSections = lineSections
                )
            }
        }

        val nidNumber = if (docType == ScanDocumentType.BIRTH_REG) {
            ""
        } else {
            barcodeData.nid.ifBlank { extractNid(lines, docType, excludeBrn = brn17) }
        }

        val mobile11 = extractBdMobile11(lines)
        val (gender, genderConfidence) = when {
            anchoredBdris.gender.isNotBlank() -> anchoredBdris.gender to OcrFieldConfidence.HIGH
            else -> extractGenderWithConfidence(lines, lineSections, docType)
        }
        val extractedNames = extractNames(lines, docType, lineSections, isAdmissionForm)

        val mergedEnName = anchoredBdris.studentEn
            .ifBlank { extractedNames.englishName }
            .ifBlank { barcodeData.englishName }
        val mergedBnName = anchoredBdris.studentBn
            .ifBlank { extractedNames.banglaName }
            .ifBlank { barcodeData.banglaName }
        val mergedFatherEn = anchoredBdris.fatherEn
            .ifBlank { extractedNames.fatherNameEn }
            .ifBlank { barcodeData.fatherName }
        val mergedFatherBn = anchoredBdris.fatherBn
            .ifBlank { extractedNames.fatherNameBn }
        val mergedMotherEn = anchoredBdris.motherEn
            .ifBlank { extractedNames.motherNameEn }
            .ifBlank { barcodeData.motherName }
        val mergedMotherBn = anchoredBdris.motherBn
            .ifBlank { extractedNames.motherNameBn }

        val confidences = buildMap<String, OcrFieldConfidence> {
            if (brn17.isNotBlank() && brnConfidence != null) put("brn17", brnConfidence)
            if (nidNumber.isNotBlank()) {
                put("nidNumber", if (barcodeData.nid.isNotBlank()) OcrFieldConfidence.HIGH else OcrFieldConfidence.MEDIUM)
            }
            if (dobDmy.isNotBlank() && dobConfidence != null) put("dobDmy", dobConfidence)
            if (mobile11.isNotBlank()) put("mobile11", OcrFieldConfidence.HIGH)
            if (gender.isNotBlank() && genderConfidence != null) put("gender", genderConfidence)
            if (mergedBnName.isNotBlank()) {
                put(
                    "banglaName",
                    when {
                        anchoredBdris.studentBn.isNotBlank() -> OcrFieldConfidence.HIGH
                        extractedNames.studentBnLabeled -> OcrFieldConfidence.HIGH
                        isAdmissionForm -> OcrFieldConfidence.MEDIUM
                        else -> OcrFieldConfidence.LOW
                    }
                )
            }
            if (mergedEnName.isNotBlank()) {
                put(
                    "englishName",
                    when {
                        anchoredBdris.studentEn.isNotBlank() || barcodeData.englishName.isNotBlank() -> OcrFieldConfidence.HIGH
                        extractedNames.studentEnLabeled -> OcrFieldConfidence.HIGH
                        isAdmissionForm -> OcrFieldConfidence.MEDIUM
                        else -> OcrFieldConfidence.LOW
                    }
                )
            }
            if (mergedFatherBn.isNotBlank()) {
                put("fatherNameBn", if (anchoredBdris.fatherBn.isNotBlank()) OcrFieldConfidence.HIGH else OcrFieldConfidence.MEDIUM)
            }
            if (mergedFatherEn.isNotBlank()) {
                put("fatherNameEn", if (anchoredBdris.fatherEn.isNotBlank()) OcrFieldConfidence.HIGH else OcrFieldConfidence.MEDIUM)
            }
            if (mergedMotherBn.isNotBlank()) {
                put("motherNameBn", if (anchoredBdris.motherBn.isNotBlank()) OcrFieldConfidence.HIGH else OcrFieldConfidence.MEDIUM)
            }
            if (mergedMotherEn.isNotBlank()) {
                put("motherNameEn", if (anchoredBdris.motherEn.isNotBlank()) OcrFieldConfidence.HIGH else OcrFieldConfidence.MEDIUM)
            }
        }

        val qrVerificationUrl = barcodeData.qrUrl.ifBlank {
            barcodePayloads.firstNotNullOfOrNull { sanitizeQrVerificationUrl(it).takeIf(String::isNotBlank) }.orEmpty()
        }

        val anyExtracted = brn17.isNotBlank() ||
            nidNumber.isNotBlank() ||
            dobDmy.isNotBlank() ||
            mobile11.isNotBlank() ||
            mergedBnName.isNotBlank() ||
            mergedEnName.isNotBlank() ||
            mergedFatherBn.isNotBlank() ||
            mergedFatherEn.isNotBlank() ||
            mergedMotherBn.isNotBlank() ||
            mergedMotherEn.isNotBlank() ||
            gender.isNotBlank() ||
            qrVerificationUrl.isNotBlank()

        val lowConfidenceScan = !anyExtracted ||
            (docType == ScanDocumentType.BIRTH_REG && brn17.isBlank() && dobDmy.isBlank()) ||
            (confidences.values.isNotEmpty() && confidences.values.all { it == OcrFieldConfidence.LOW })

        return ExtractedDocumentFields(
            docType = docType,
            brn17 = brn17,
            nidNumber = nidNumber,
            dobDmy = dobDmy,
            mobile11 = mobile11,
            banglaName = mergedBnName,
            englishName = mergedEnName,
            fatherNameBn = mergedFatherBn,
            fatherNameEn = mergedFatherEn,
            motherNameBn = mergedMotherBn,
            motherNameEn = mergedMotherEn,
            gender = gender,
            barcodePayload = barcodePayloads.firstOrNull { it.isNotBlank() }.orEmpty().take(300),
            qrVerificationUrl = qrVerificationUrl,
            rawTextPreview = buildString {
                append(normalized.take(700))
                if (barcodePayloads.isNotEmpty()) {
                    append("\n[QR/Barcode] ")
                    append(barcodePayloads.joinToString(" | ").take(250))
                }
            }.trim(),
            fieldConfidences = confidences,
            appliedRotationDegrees = appliedRotationDegrees,
            isAdmissionForm = isAdmissionForm,
            isLowConfidenceScan = lowConfidenceScan
        )
    }

    private fun extractOnlineBdrisAnchoredFields(
        latinBoxes: List<OcrLineBox>,
        banglaBoxes: List<OcrLineBox>
    ): AnchoredBdrisData {
        if (latinBoxes.isEmpty() && banglaBoxes.isEmpty()) return AnchoredBdrisData()
        val allBoxes = (banglaBoxes + latinBoxes)
            .sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })

        fun normLabel(s: String): String = s
            .replace('’', '\'')
            .replace('‘', '\'')
            .replace('ঃ', ':')
            .replace(Regex("""\s+"""), " ")
            .lowercase(Locale.US)
            .trim()

        fun findAnchor(
            preferBoxes: List<OcrLineBox>,
            fallbackBoxes: List<OcrLineBox>,
            vararg needles: String
        ): OcrLineBox? {
            fun matchIn(list: List<OcrLineBox>): OcrLineBox? = list.firstOrNull { box ->
                val nl = normLabel(box.text)
                needles.any { nl.contains(normLabel(it)) }
            }
            return matchIn(preferBoxes) ?: matchIn(fallbackBoxes)
        }

        fun findAllAnchors(list: List<OcrLineBox>, vararg needles: String): List<OcrLineBox> =
            list.filter { box ->
                val nl = normLabel(box.text)
                needles.any { nl.contains(normLabel(it)) }
            }

        fun nextRowTopAfter(anchor: OcrLineBox, vararg stopLabels: String): Int {
            val stopBoxes = findAllAnchors(allBoxes, *stopLabels)
                .filter { it.top > anchor.top + 15 }
            return stopBoxes.minOfOrNull { it.top } ?: (anchor.bottom + 140)
        }

        fun dedupeSpatialBoxes(boxes: List<OcrLineBox>): List<OcrLineBox> {
            val sorted = boxes.sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })
            val kept = mutableListOf<OcrLineBox>()
            for (cand in sorted) {
                val overlapsExisting = kept.any { prev ->
                    abs(prev.centerY - cand.centerY) <= 14 &&
                        abs(prev.left - cand.left) <= 20
                }
                if (!overlapsExisting) kept += cand
            }
            return kept
        }

        fun isAnchorOrNationalityNoise(text: String, isBangla: Boolean): Boolean {
            val low = normLabel(text)
            if (low.isBlank()) return true
            val knownNoise = listOf(
                "registered person name", "person name", "mother's name", "mothers name",
                "father's name", "fathers name", "mother's nationality", "father's nationality",
                "place of birth", "date of birth", "birth registration number",
                "bangladeshi", "nationality", "male", "female", "sex",
                "নিবন্ধনাধীন ব্যক্তির নাম", "নিবন্ধিত ব্যক্তির নাম", "পিতার নাম", "মাতার নাম",
                "পিতার জাতীয়তা", "পিতার জাতীয়তা", "মাতার জাতীয়তা", "মাতার জাতীয়তা",
                "জন্মস্থান", "জন্ম তারিখ", "বাংলাদেশী", "জাতীয়তা", "জাতীয়তা"
            )
            if (knownNoise.any { low == it || low.startsWith("$it:") || low.contains("nationality") || low.contains("জাতীয়তা") || low.contains("জাতীয়তা") }) {
                return true
            }
            return if (isBangla) {
                !containsBanglaScript(text) || cleanBanglaName(text).count { it in '\u0980'..'\u09FF' } < 2
            } else {
                val cleaned = cleanEnglishName(text)
                cleaned.count { it in 'A'..'Z' || it in 'a'..'z' } < 2 || containsBanglaScript(text)
            }
        }

        fun stripAnchorInlineRemainder(anchorText: String, isBangla: Boolean): String {
            var stripped = anchorText.replace('ঃ', ':')
            val labelTokens = listOf(
                "নিবন্ধনাধীন ব্যক্তির নাম", "নিবন্ধিত ব্যক্তির নাম", "পিতার নাম", "মাতার নাম",
                "registered person name", "person name", "mother's name", "mothers name",
                "mother name", "father's name", "fathers name", "father name"
            )
            labelTokens.forEach { tok ->
                stripped = Regex("""(?i)${Regex.escape(tok)}""").replace(stripped, " ")
            }
            stripped = stripped.replace(":", " ").trim()
            if (stripped.isBlank() || isAnchorOrNationalityNoise(stripped, isBangla = isBangla)) return ""
            return if (isBangla) cleanBanglaName(stripped) else cleanEnglishName(stripped)
        }

        fun collectBanglaZone(
            bnAnchor: OcrLineBox?,
            enAnchor: OcrLineBox?,
            vararg nextRowStopNeedles: String
        ): String {
            if (bnAnchor == null) return ""
            val maxBottomY = nextRowTopAfter(bnAnchor, *nextRowStopNeedles) - 8
            val minTopY = bnAnchor.top - 15
            val minLeft = bnAnchor.right - 4
            val maxLeft = enAnchor?.left ?: Int.MAX_VALUE

            // Prefer banglaBoxes first for Devanagari/Bangla recognition, fallback to allBoxes
            val sourcePool = if (banglaBoxes.isNotEmpty()) banglaBoxes + latinBoxes else allBoxes
            val candidates = sourcePool.filter { box ->
                box !== bnAnchor &&
                    box !== enAnchor &&
                    box.left >= minLeft &&
                    box.left < maxLeft &&
                    box.centerY in minTopY..maxBottomY &&
                    !isAnchorOrNationalityNoise(box.text, isBangla = true)
            }
            val inlineRemainder = stripAnchorInlineRemainder(bnAnchor.text, isBangla = true)
            val zoneText = dedupeSpatialBoxes(candidates)
                .map { cleanBanglaName(it.text) }
                .filter { it.isNotBlank() }
                .joinToString(" ")
            return listOf(inlineRemainder, zoneText)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .replace(Regex("""\s+"""), " ")
                .trim()
        }

        fun collectEnglishZone(
            enAnchor: OcrLineBox?,
            vararg nextRowStopNeedles: String
        ): String {
            if (enAnchor == null) return ""
            val maxBottomY = nextRowTopAfter(enAnchor, *nextRowStopNeedles) - 8
            val minTopY = enAnchor.top - 15
            val minLeft = enAnchor.right - 4

            val sourcePool = if (latinBoxes.isNotEmpty()) latinBoxes + banglaBoxes else allBoxes
            val candidates = sourcePool.filter { box ->
                box !== enAnchor &&
                    box.left >= minLeft &&
                    box.centerY in minTopY..maxBottomY &&
                    !isAnchorOrNationalityNoise(box.text, isBangla = false)
            }
            val inlineRemainder = stripAnchorInlineRemainder(enAnchor.text, isBangla = false)
            val zoneText = dedupeSpatialBoxes(candidates)
                .map { cleanEnglishName(it.text) }
                .filter { it.isNotBlank() }
                .joinToString(" ")
            return listOf(inlineRemainder, zoneText)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .replace(Regex("""\s+"""), " ")
                .trim()
        }

        val studentBnLabel = findAnchor(
            banglaBoxes,
            allBoxes,
            "নিবন্ধনাধীন ব্যক্তির নাম", "নিবন্ধিত ব্যক্তির নাম"
        )
        val studentEnLabel = findAnchor(
            latinBoxes,
            allBoxes,
            "REGISTERED PERSON NAME", "PERSON NAME"
        )
        val fatherBnLabel = findAnchor(banglaBoxes, allBoxes, "পিতার নাম")
        val fatherEnLabel = findAnchor(latinBoxes, allBoxes, "FATHER'S NAME", "FATHERS NAME", "FATHER NAME")
        val motherBnLabel = findAnchor(banglaBoxes, allBoxes, "মাতার নাম")
        val motherEnLabel = findAnchor(latinBoxes, allBoxes, "MOTHER'S NAME", "MOTHERS NAME", "MOTHER NAME")

        val studentBn = collectBanglaZone(
            studentBnLabel,
            studentEnLabel,
            "জন্মস্থান", "PLACE OF BIRTH", "মাতার নাম", "MOTHER'S NAME", "পিতার নাম", "FATHER'S NAME"
        )
        val studentEn = collectEnglishZone(
            studentEnLabel,
            "PLACE OF BIRTH", "MOTHER'S NAME", "FATHER'S NAME"
        )
        val motherBn = collectBanglaZone(
            motherBnLabel,
            motherEnLabel,
            "মাতার জাতীয়তা", "মাতার জাতীয়তা", "MOTHER'S NATIONALITY", "পিতার নাম", "FATHER'S NAME", "জন্মস্থান", "PLACE OF BIRTH"
        )
        val motherEn = collectEnglishZone(
            motherEnLabel,
            "MOTHER'S NATIONALITY", "FATHER'S NAME", "PLACE OF BIRTH"
        )
        val fatherBn = collectBanglaZone(
            fatherBnLabel,
            fatherEnLabel,
            "পিতার জাতীয়তা", "পিতার জাতীয়তা", "FATHER'S NATIONALITY", "মাতার নাম", "MOTHER'S NAME", "জন্মস্থান", "PLACE OF BIRTH"
        )
        val fatherEn = collectEnglishZone(
            fatherEnLabel,
            "FATHER'S NATIONALITY", "MOTHER'S NAME", "PLACE OF BIRTH"
        )

        // Online QR sheet: DATE OF BIRTH directly below label "DATE OF BIRTH" / "জন্ম তারিখ"
        val dobLabel = (latinBoxes + banglaBoxes).firstOrNull { box ->
            val nl = normLabel(box.text)
            (nl.contains("date of birth") || nl.contains("জন্ম তারিখ")) &&
                !DOB_BLACKLIST_KEYWORDS.any { nl.contains(it) } &&
                !isParentOrNidContextLine(nl)
        }
        val onlineDob = if (dobLabel != null) {
            val belowBoxes = (latinBoxes + banglaBoxes)
                .filter { box ->
                    box !== dobLabel &&
                        box.top >= dobLabel.bottom - 6 &&
                        box.top <= dobLabel.bottom + 120 &&
                        box.centerX >= dobLabel.left - 40 &&
                        box.centerX <= dobLabel.right + 140 &&
                        !DOB_BLACKLIST_KEYWORDS.any { normLabel(box.text).contains(it) } &&
                        !isParentOrNidContextLine(box.text)
                }
                .sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })
            belowBoxes.firstNotNullOfOrNull { box ->
                extractDatesFromLine(box.text, allowBoxedCompact = true).maxByOrNull { it.first }?.second
            }.orEmpty()
        } else ""

        // Online QR sheet: SEX directly below "SEX"
        val sexLabel = (latinBoxes + banglaBoxes).firstOrNull { box ->
            val nl = normLabel(box.text)
            nl == "sex" || nl == "sex:" || nl == "gender" || nl == "লিঙ্গ" || nl == "লিঙ্গ:"
        }
        val onlineGender = if (sexLabel != null) {
            val belowText = (latinBoxes + banglaBoxes)
                .filter { box ->
                    box !== sexLabel &&
                        box.top >= sexLabel.bottom - 6 &&
                        box.top <= sexLabel.bottom + 100 &&
                        abs(box.centerX - sexLabel.centerX) <= 130
                }
                .sortedBy { it.top }
                .joinToString(" ") { it.text.lowercase(Locale.US) }
            when {
                belowText.contains("female") || belowText.contains("নারী") -> "Girl (মেয়ে)"
                belowText.contains("male") || belowText.contains("পুরুষ") -> "Boy (ছেলে)"
                else -> ""
            }
        } else ""

        // Online QR sheet: BIRTH REGISTRATION NUMBER below label
        val brnLabel = (latinBoxes + banglaBoxes).firstOrNull { box ->
            val nl = normLabel(box.text)
            (nl.contains("birth registration number") ||
                nl.contains("birth registration no") ||
                nl.contains("জন্ম নিবন্ধন নম্বর") ||
                nl.contains("জন্ম নিবন্ধন নং")) &&
                !isParentOrNidContextLine(nl)
        }
        val onlineBrn = if (brnLabel != null) {
            val belowDigits = (latinBoxes + banglaBoxes)
                .filter { box ->
                    box !== brnLabel &&
                        box.top >= brnLabel.bottom - 6 &&
                        box.top <= brnLabel.bottom + 120 &&
                        box.centerX >= brnLabel.left - 60 &&
                        box.centerX <= brnLabel.right + 160 &&
                        !isParentOrNidContextLine(box.text)
                }
                .sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })
                .joinToString("") { stripGridBoxChars(it.text) }
            Regex("""(?<!\d)((?:19|20)\d{15})(?!\d)""").find(belowDigits)?.groupValues?.getOrNull(1)
                ?: belowDigits.filter(Char::isDigit).takeIf { it.length == 17 }.orEmpty()
        } else ""

        return AnchoredBdrisData(
            studentBn = studentBn,
            studentEn = studentEn,
            fatherBn = fatherBn,
            fatherEn = fatherEn,
            motherBn = motherBn,
            motherEn = motherEn,
            dobDmy = onlineDob,
            gender = onlineGender,
            brn17 = onlineBrn
        )
    }

    private fun stripGridBoxChars(raw: String): String =
        raw.replace(Regex("""[|Il\[\](){}_\s\-/\\]+"""), "")

    private fun extractForm3HorizontalDob(
        boxes: List<OcrLineBox>,
        lines: List<String> = emptyList(),
        lineSections: List<DocSection> = emptyList()
    ): String {
        if (boxes.isEmpty()) return ""
        val firstParentIdx = lineSections.indexOfFirst { it != DocSection.STUDENT_HEADER }
        val cutoffY = if (firstParentIdx > 0 && lines.isNotEmpty()) {
            val cutoffText = lines[firstParentIdx].lowercase(Locale.US)
            boxes.firstOrNull { it.text.lowercase(Locale.US).contains(cutoffText.take(10)) }?.top ?: Int.MAX_VALUE
        } else {
            Int.MAX_VALUE
        }

        val dobLabels = boxes.filter { box ->
            val low = box.text.replace('ঃ', ':').lowercase(Locale.US)
            box.top < cutoffY &&
                (low.contains("জন্ম তারিখ") || low.contains("date of birth") || low.contains("dob")) &&
                !DOB_BLACKLIST_KEYWORDS.any { low.contains(it) } &&
                !isParentOrNidContextLine(low)
        }
        for (label in dobLabels) {
            val rightBoxes = boxes
                .filter { box ->
                    box !== label &&
                        box.top < cutoffY &&
                        box.left >= label.right - 12 &&
                        abs(box.centerY - label.centerY) < 50 &&
                        !DOB_BLACKLIST_KEYWORDS.any { box.text.lowercase(Locale.US).contains(it) } &&
                        !isParentOrNidContextLine(box.text)
                }
                .sortedBy { it.left }
            if (rightBoxes.isNotEmpty()) {
                val joined = rightBoxes.joinToString(" ") { it.text }
                val standard = extractDatesFromLine(joined, allowBoxedCompact = true).maxByOrNull { it.first }?.second
                if (!standard.isNullOrBlank()) return standard
                val compactBoxed = stripGridBoxChars(joined)
                parseCompactEightDigitDob(compactBoxed)?.let { return it }
            }

            // Admission / Form-3 fallback: boxed DOB directly below the "জন্ম তারিখ" / "Date of Birth" header
            val belowBoxes = boxes
                .filter { box ->
                    box !== label &&
                        box.top < cutoffY &&
                        box.top >= label.bottom - 8 &&
                        box.top <= label.bottom + 100 &&
                        box.centerX >= label.left - 50 &&
                        box.centerX <= label.right + 160 &&
                        !DOB_BLACKLIST_KEYWORDS.any { box.text.lowercase(Locale.US).contains(it) } &&
                        !isParentOrNidContextLine(box.text)
                }
                .sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })
            if (belowBoxes.isNotEmpty()) {
                val joinedBelow = belowBoxes.joinToString(" ") { it.text }
                val standard = extractDatesFromLine(joinedBelow, allowBoxedCompact = true).maxByOrNull { it.first }?.second
                if (!standard.isNullOrBlank()) return standard
                parseCompactEightDigitDob(stripGridBoxChars(joinedBelow))?.let { return it }
            }
        }
        return ""
    }

    private fun parseCompactEightDigitDob(digitsOnlyOrRaw: String): String? {
        val m = Regex("""(?<!\d)(\d{8})(?!\d)""").find(digitsOnlyOrRaw) ?: return null
        val d8 = m.groupValues[1]
        val d = d8.substring(0, 2).toIntOrNull()
        val mon = d8.substring(2, 4).toIntOrNull()
        val y = d8.substring(4, 8).toIntOrNull()
        return formatIfValidDate(d, mon, y)
    }

    private fun extractKothayMonthYearHint(
        lines: List<String>,
        boxes: List<OcrLineBox>
    ): Pair<Int?, Int?> {
        val candidateLines = buildList {
            lines.forEachIndexed { idx, line ->
                if (line.contains("কথায়") || line.contains("কথায়") || line.contains("in words", ignoreCase = true)) {
                    add(line)
                    lines.getOrNull(idx + 1)?.let(::add)
                }
            }
            boxes.forEach { box ->
                if (box.text.contains("কথায়") || box.text.contains("কথায়")) {
                    val row = boxes.filter { abs(it.centerY - box.centerY) < 40 }
                        .sortedBy { it.left }
                        .joinToString(" ") { it.text }
                    add(row)
                }
            }
        }
        var detectedMonth: Int? = null
        var detectedYear: Int? = null
        for (text in candidateLines) {
            if (detectedMonth == null) {
                detectedMonth = BANGLA_MONTH_MAP.entries.firstOrNull { text.contains(it.key) }?.value
                    ?: MONTH_MAP.entries.firstOrNull {
                        Regex("""\b${Regex.escape(it.key)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
                    }?.value
            }
            if (detectedYear == null) {
                detectedYear = Regex("""\b(19\d{2}|20\d{2})\b""").find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: inferBanglaSpokenYear(text)
            }
        }
        return detectedMonth to detectedYear
    }

    private fun inferBanglaSpokenYear(text: String): Int? {
        if (!text.contains("দুই হাজার") && !text.contains("উনিশশ")) return null
        val onesMap = listOf(
            "পঁচিশ" to 25, "চব্বিশ" to 24, "তেইশ" to 23, "বাইশ" to 22, "একুশ" to 21,
            "বিশ" to 20, "উনিশ" to 19, "আঠার" to 18, "আঠারো" to 18, "সতের" to 17, "সতেরো" to 17,
            "ষোল" to 16, "ষোলো" to 16, "পনের" to 15, "পনেরো" to 15, "চৌদ্দ" to 14, "তের" to 13,
            "বারো" to 12, "বার" to 12, "এগার" to 11, "এগারো" to 11, "দশ" to 10, "নয়" to 9, "নয়" to 9,
            "আট" to 8, "সাত" to 7, "ছয়" to 6, "ছয়" to 6, "পাঁচ" to 5, "চার" to 4, "তিন" to 3,
            "দুই" to 2, "এক" to 1
        )
        if (text.contains("দুই হাজার")) {
            val tail = text.substringAfter("দুই হাজার")
            val offset = onesMap.firstOrNull { tail.contains(it.first) }?.second ?: 0
            return 2000 + offset
        }
        return null
    }

    private fun parseBarcodePayloads(payloads: List<String>): BarcodeExtractedData {
        if (payloads.isEmpty()) return BarcodeExtractedData()
        var brn = ""
        var nid = ""
        var dob = ""
        var nameEn = ""
        var nameBn = ""
        var fatherName = ""
        var motherName = ""
        var qrUrl = ""

        payloads.forEach { raw ->
            val clean = toAsciiDigits(raw).trim()
            if (clean.isBlank()) return@forEach

            if (qrUrl.isBlank()) {
                qrUrl = sanitizeQrVerificationUrl(raw)
            }

            // 1. Smart NID PDF417 XML payload (<pin>, <name>, <dob>, <fname>, <mname>)
            fun extractXmlTag(tag: String): String {
                val m = Regex("""(?is)<$tag>\s*([^<]+?)\s*</$tag>""").find(clean)
                return m?.groupValues?.getOrNull(1)?.trim().orEmpty()
            }
            val xmlPin = extractXmlTag("pin").ifBlank { extractXmlTag("nid") }.ifBlank { extractXmlTag("id") }
                .filter { it.isDigit() }
            if (nid.isBlank() && xmlPin.length in setOf(10, 13, 17)) {
                nid = xmlPin
            }
            val xmlDob = extractXmlTag("dob")
            if (dob.isBlank() && xmlDob.isNotBlank()) {
                dob = parseSingleDobToken(xmlDob).orEmpty()
            }
            val xmlName = extractXmlTag("name")
            if (xmlName.isNotBlank()) {
                if (containsBanglaScript(xmlName) && nameBn.isBlank()) nameBn = cleanBanglaName(xmlName)
                else if (nameEn.isBlank()) nameEn = cleanEnglishName(xmlName)
            }
            val xmlNameBn = extractXmlTag("name_bn").ifBlank { extractXmlTag("bangla_name") }
            if (nameBn.isBlank() && xmlNameBn.isNotBlank()) {
                nameBn = cleanBanglaName(xmlNameBn)
            }
            if (fatherName.isBlank()) {
                fatherName = cleanEnglishName(extractXmlTag("fname").ifBlank { extractXmlTag("father") })
            }
            if (motherName.isBlank()) {
                motherName = cleanEnglishName(extractXmlTag("mname").ifBlank { extractXmlTag("mother") })
            }

            // 2. BDRIS QR URL or query parameters (?brn=..., ?ubrn=..., &dob=...)
            val urlBrnMatch = Regex("""(?i)(?:brn|ubrn|reg(?:No)?)[=:/]((?:19|20)\d{15})(?!\d)""").find(clean)
            if (brn.isBlank() && urlBrnMatch != null) {
                brn = urlBrnMatch.groupValues[1]
            }
            val urlDobMatch = Regex("""(?i)(?:dob|birth(?:Date)?)=([0-9]{4}-[0-9]{2}-[0-9]{2}|[0-9]{2}[-/][0-9]{2}[-/][0-9]{4})""").find(clean)
            if (dob.isBlank() && urlDobMatch != null) {
                dob = parseSingleDobToken(urlDobMatch.groupValues[1]).orEmpty()
            }

            // 3. Fallback global 17-digit BRN in QR URL
            if (brn.isBlank() && (clean.contains("bdris", ignoreCase = true) || clean.startsWith("http"))) {
                Regex("""(?<!\d)((?:19|20)\d{15})(?!\d)""").find(clean)?.let { m ->
                    brn = m.groupValues[1]
                }
            }

            // 4. Smart NID PDF417 MRZ / delimited payload fallback
            if (nid.isBlank()) {
                Regex("""(?i)(?:pin|nid)\s*[:=]\s*(\d{10}|\d{13}|\d{17})(?!\d)""").find(clean)?.let { m ->
                    nid = m.groupValues[1]
                }
            }
            if (dob.isBlank()) {
                Regex("""(?i)(?:dob)\s*[:=]\s*([^\r\n,;<]+)""").find(clean)?.let { m ->
                    dob = parseSingleDobToken(m.groupValues[1]).orEmpty()
                }
            }
        }

        return BarcodeExtractedData(
            brn17 = brn,
            nid = nid,
            dobDmy = dob,
            englishName = nameEn,
            banglaName = nameBn,
            fatherName = fatherName,
            motherName = motherName,
            qrUrl = qrUrl
        )
    }

    private fun extractBrn17WithConfidence(
        lines: List<String>,
        docType: ScanDocumentType,
        lineBoxes: List<OcrLineBox> = emptyList(),
        birthYear: String = "",
        lineSections: List<DocSection> = emptyList()
    ): Pair<String, OcrFieldConfidence?> {
        if (docType == ScanDocumentType.FATHER_NID || docType == ScanDocumentType.MOTHER_NID) {
            return "" to null
        }
        data class BrnCandidate(val score: Int, val brn: String, val confidence: OcrFieldConfidence)
        val candidates = mutableListOf<BrnCandidate>()

        val firstParentIdx = lineSections.indexOfFirst { it != DocSection.STUDENT_HEADER }
        val cutoffY = if (firstParentIdx > 0 && lines.isNotEmpty() && lineBoxes.isNotEmpty()) {
            val cutoffText = lines[firstParentIdx].lowercase(Locale.US)
            lineBoxes.firstOrNull { it.text.lowercase(Locale.US).contains(cutoffText.take(10)) }?.top ?: Int.MAX_VALUE
        } else {
            Int.MAX_VALUE
        }

        // Geometry-aware boxed BRN right of or directly below "জন্ম নিবন্ধন নম্বর" / "BIRTH REGISTRATION NUMBER"
        if (lineBoxes.isNotEmpty()) {
            lineBoxes.forEach { label ->
                if (label.top >= cutoffY) return@forEach
                val low = label.text.replace('ঃ', ':').lowercase(Locale.US)
                if (isParentOrNidContextLine(low)) return@forEach
                val isBnBrnLabel = low.contains("জন্ম নিবন্ধন") || low.contains("নিবন্ধন নম্বর") || low.contains("নিবন্ধন নং")
                val isEnBrnLabel = low.contains("birth registration number") ||
                    low.contains("birth registration no") ||
                    low.contains("brn")
                if (isBnBrnLabel || isEnBrnLabel) {
                    val rightDigits = lineBoxes
                        .filter { box ->
                            box !== label &&
                                box.top < cutoffY &&
                                !isParentOrNidContextLine(box.text) &&
                                box.left >= label.right - 12 &&
                                abs(box.centerY - label.centerY) < 60
                        }
                        .sortedBy { it.left }
                        .joinToString("") { stripGridBoxChars(it.text) }
                        .filter(Char::isDigit)
                    if (rightDigits.length == 17) {
                        val yrMatch = birthYear.length == 4 && rightDigits.startsWith(birthYear)
                        val yrBoost = if (yrMatch) 100 else 0
                        val conf = if (yrMatch || rightDigits.startsWith("19") || rightDigits.startsWith("20")) {
                            OcrFieldConfidence.HIGH
                        } else {
                            OcrFieldConfidence.MEDIUM
                        }
                        candidates += BrnCandidate(65 + yrBoost, rightDigits, conf)
                    }

                    val belowDigits = lineBoxes
                        .filter { box ->
                            box !== label &&
                                box.top < cutoffY &&
                                !isParentOrNidContextLine(box.text) &&
                                box.top >= label.bottom - 8 &&
                                box.top <= label.bottom + 130 &&
                                box.centerX >= label.left - 60 &&
                                box.centerX <= label.right + 260
                        }
                        .sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })
                        .joinToString("") { stripGridBoxChars(it.text) }
                        .filter(Char::isDigit)
                    if (belowDigits.length == 17) {
                        val yrMatch = birthYear.length == 4 && belowDigits.startsWith(birthYear)
                        val yrBoost = if (yrMatch) 100 else 0
                        val conf = if (yrMatch || belowDigits.startsWith("19") || belowDigits.startsWith("20")) {
                            OcrFieldConfidence.HIGH
                        } else {
                            OcrFieldConfidence.MEDIUM
                        }
                        candidates += BrnCandidate(60 + yrBoost, belowDigits, conf)
                    }
                }
            }
        }

        // Handles spaces, hyphens, commas, dots, or form box pipes/brackets/I/l between digits (e.g. জমনি ফরম-৩ / Admission boxes)
        val boxedOrSpacedPattern = Regex("""(?<!\d)(?:\d[\s\-|Il_/\\\[\].,]*){16}\d(?!\d)""")
        lines.forEachIndexed { idx, line ->
            val section = lineSections.getOrElse(idx) { DocSection.STUDENT_HEADER }
            if (section != DocSection.STUDENT_HEADER) return@forEachIndexed

            val low = line.replace('ঃ', ':').lowercase(Locale.US)
            val prevLow = lines.getOrNull(idx - 1)?.replace('ঃ', ':')?.lowercase(Locale.US).orEmpty()
            val hasExplicitStudentBrnOnLine = low.contains("জন্ম নিবন্ধন") ||
                low.contains("birth registration") ||
                low.contains("brn") ||
                low.contains("ubrn")

            if (isParentOrNidContextLine(low)) return@forEachIndexed
            if (isParentOrNidContextLine(prevLow) && !hasExplicitStudentBrnOnLine) return@forEachIndexed

            val combinedCtx = "$prevLow $low"
            val hasStrongLabel = combinedCtx.contains("birth registration") ||
                combinedCtx.contains("bdris") ||
                combinedCtx.contains("ubrn") ||
                combinedCtx.contains("bdr form") ||
                combinedCtx.contains("জন্ম নিবন্ধন") ||
                combinedCtx.contains("নিবন্ধন নম্বর") ||
                combinedCtx.contains("নিবন্ধন নং") ||
                combinedCtx.contains("জমনি ফরম") ||
                combinedCtx.contains("ইউপিজমনি") ||
                combinedCtx.contains("ফরম-৩") ||
                combinedCtx.contains("ফরম ৩") ||
                combinedCtx.contains("ফরম-3") ||
                combinedCtx.contains("brn")
            val priorityBoost = when {
                hasStrongLabel -> 35
                combinedCtx.contains("reg") || combinedCtx.contains("নিবন্ধন") -> 15
                else -> 0
            }

            boxedOrSpacedPattern.findAll(line).forEach { m ->
                val digits = m.value.filter { it.isDigit() }
                if (digits.length == 17) {
                    val isCenturyPrefixed = digits.startsWith("19") || digits.startsWith("20")
                    val yearMatch = birthYear.length == 4 && digits.startsWith(birthYear)
                    val yearScore = when {
                        yearMatch -> 100
                        isCenturyPrefixed -> 15
                        else -> 0
                    }
                    val conf = when {
                        hasStrongLabel && (yearMatch || isCenturyPrefixed) -> OcrFieldConfidence.HIGH
                        hasStrongLabel || yearMatch || isCenturyPrefixed -> OcrFieldConfidence.MEDIUM
                        else -> OcrFieldConfidence.LOW
                    }
                    candidates += BrnCandidate(priorityBoost + yearScore, digits, conf)
                }
            }

            // If boxed BRN was split across two adjacent lines directly under a student BRN label
            if (hasExplicitStudentBrnOnLine) {
                val next1 = lines.getOrNull(idx + 1).orEmpty()
                val next2 = lines.getOrNull(idx + 2).orEmpty()
                val next1Section = lineSections.getOrElse(idx + 1) { DocSection.STUDENT_HEADER }
                val next2Section = lineSections.getOrElse(idx + 2) { DocSection.STUDENT_HEADER }
                val tailDigits = buildString {
                    append(stripGridBoxChars(line.substringAfter("জন্ম নিবন্ধন", line)).filter(Char::isDigit))
                    if (next1Section == DocSection.STUDENT_HEADER && !isParentOrNidContextLine(next1)) {
                        append(stripGridBoxChars(next1).filter(Char::isDigit))
                    }
                    if (next2Section == DocSection.STUDENT_HEADER && !isParentOrNidContextLine(next2)) {
                        val combinedSoFar = toString()
                        if (combinedSoFar.length < 17) {
                            append(stripGridBoxChars(next2).filter(Char::isDigit))
                        }
                    }
                }
                Regex("""(?<!\d)((?:19|20)\d{15})(?!\d)""").find(tailDigits)?.groupValues?.getOrNull(1)?.let { d17 ->
                    val yearMatch = birthYear.length == 4 && d17.startsWith(birthYear)
                    candidates += BrnCandidate(
                        score = if (yearMatch) 130 else 50,
                        brn = d17,
                        confidence = if (yearMatch) OcrFieldConfidence.HIGH else OcrFieldConfidence.MEDIUM
                    )
                }
            }
        }

        // Global fallback across ONLY student-header non-parent/non-NID lines
        if (candidates.isEmpty()) {
            val safeLines = lines.filterIndexed { idx, line ->
                val section = lineSections.getOrElse(idx) { DocSection.STUDENT_HEADER }
                section == DocSection.STUDENT_HEADER && !isParentOrNidContextLine(line)
            }
            val joinedCompact = safeLines.joinToString(" ").replace(Regex("""(?<=\d)[\s\-|Il_.,]+(?=\d)"""), "")
            val allGlobal = Regex("""(?<!\d)((?:19|20)\d{15})(?!\d)""").findAll(joinedCompact).map { it.groupValues[1] }.toList()
            if (allGlobal.isNotEmpty()) {
                val chosen = allGlobal.firstOrNull { birthYear.length == 4 && it.startsWith(birthYear) } ?: allGlobal.first()
                val conf = if (birthYear.length == 4 && chosen.startsWith(birthYear)) {
                    OcrFieldConfidence.MEDIUM
                } else {
                    OcrFieldConfidence.LOW
                }
                return chosen to conf
            }
        }

        val best = candidates.maxByOrNull { it.score } ?: return "" to null
        return best.brn to best.confidence
    }

    private fun extractNid(
        lines: List<String>,
        docType: ScanDocumentType,
        excludeBrn: String
    ): String {
        if (docType == ScanDocumentType.BIRTH_REG) return ""
        val candidates = mutableListOf<Pair<Int, String>>()
        val digitGroupRegex = Regex("""(?<!\d)(?:\d[\s-]?){9,16}\d(?!\d)""")

        lines.forEachIndexed { idx, line ->
            val low = line.lowercase(Locale.US)
            if (NID_EXCLUDED_LINE_KEYWORDS.any { low.contains(it) }) return@forEachIndexed

            val prevLow = lines.getOrNull(idx - 1)?.lowercase(Locale.US).orEmpty()
            val ctx = if (NID_EXCLUDED_LINE_KEYWORDS.any { prevLow.contains(it) } &&
                !low.contains("nid") && !low.contains("id no") && !low.contains("এনআইডি")
            ) {
                return@forEachIndexed
            } else {
                "$prevLow $low"
            }

            val linePriority = when {
                ctx.contains("nid no") ||
                    ctx.contains("national id") ||
                    ctx.contains("id no") ||
                    ctx.contains("এনআইডি") ||
                    ctx.contains("আইডি নং") ||
                    ctx.contains("জাতীয় পরিচয়") ||
                    ctx.contains("জাতীয় পরিচয়") ||
                    low == "nid" ||
                    ctx.contains("pin") -> 35
                ctx.contains("no:") || ctx.contains("no.") -> 15
                else -> 0
            }
            digitGroupRegex.findAll(line).forEach { m ->
                val digits = m.value.filter { it.isDigit() }
                if (digits.length in setOf(10, 13, 17) && digits != excludeBrn) {
                    val isPhoneLike = digits.length == 11 && digits.startsWith("01")
                    if (!isPhoneLike) {
                        val lenScore = when (digits.length) {
                            10 -> 14
                            17 -> 12
                            13 -> 10
                            else -> 0
                        }
                        candidates += (linePriority + lenScore) to digits
                    }
                }
            }
        }
        return candidates.maxByOrNull { it.first }?.second.orEmpty()
    }

    private fun extractDobDmyWithConfidence(
        lines: List<String>,
        kothayHint: Pair<Int?, Int?> = null to null,
        lineSections: List<DocSection> = emptyList(),
        isAdmissionForm: Boolean = false,
        docType: ScanDocumentType = ScanDocumentType.BIRTH_REG
    ): Pair<String, Boolean> {
        data class DobCandidate(val score: Int, val dob: String, val explicitLabel: Boolean)
        val candidates = mutableListOf<DobCandidate>()

        lines.forEachIndexed { idx, line ->
            val section = lineSections.getOrElse(idx) { DocSection.STUDENT_HEADER }
            if (docType == ScanDocumentType.BIRTH_REG && section != DocSection.STUDENT_HEADER) {
                return@forEachIndexed
            }

            val low = line.replace('ঃ', ':').lowercase(Locale.US)
            if (DOB_BLACKLIST_KEYWORDS.any { low.contains(it) }) {
                return@forEachIndexed
            }
            if (docType == ScanDocumentType.BIRTH_REG && isParentOrNidContextLine(low)) {
                return@forEachIndexed
            }

            val prevLine = lines.getOrNull(idx - 1)?.replace('ঃ', ':')?.lowercase(Locale.US).orEmpty()
            val prev2Line = lines.getOrNull(idx - 2)?.replace('ঃ', ':')?.lowercase(Locale.US).orEmpty()

            val prevWasBlacklisted = DOB_BLACKLIST_KEYWORDS.any { prevLine.contains(it) } &&
                !low.contains("date of birth") && !low.contains("জন্ম তারিখ") && !low.contains("dob")
            if (prevWasBlacklisted) {
                return@forEachIndexed
            }
            if (docType == ScanDocumentType.BIRTH_REG && isParentOrNidContextLine(prevLine) &&
                !low.contains("date of birth") && !low.contains("জন্ম তারিখ") && !low.contains("dob")
            ) {
                return@forEachIndexed
            }

            // On admission forms, ignore generic "তারিখ:" / "Date:" lines unless they specify birth
            val isGenericNonBirthDate = (low.contains("তারিখ") && !low.contains("জন্ম")) ||
                (Regex("""\bdate\s*:""").containsMatchIn(low) && !low.contains("birth") && !low.contains("dob"))
            if (isGenericNonBirthDate) {
                return@forEachIndexed
            }

            val hasSameLineDobLabel = low.contains("date of birth") ||
                low.contains("জন্ম তারিখ") ||
                low.contains("dob") ||
                (low.contains("birth") && !low.contains("place of birth") && !low.contains("birth registration"))

            val prevHasDobLabel = (prevLine.contains("date of birth") ||
                prevLine.contains("জন্ম তারিখ") ||
                prevLine.contains("dob")) &&
                !DOB_BLACKLIST_KEYWORDS.any { prevLine.contains(it) } &&
                !(docType == ScanDocumentType.BIRTH_REG && isParentOrNidContextLine(prevLine))

            val prev2HasDobLabel = (prev2Line.contains("date of birth") ||
                prev2Line.contains("জন্ম তারিখ")) &&
                !DOB_BLACKLIST_KEYWORDS.any { prev2Line.contains(it) } &&
                !(docType == ScanDocumentType.BIRTH_REG && isParentOrNidContextLine(prev2Line))

            val explicitLabel = hasSameLineDobLabel || prevHasDobLabel || prev2HasDobLabel
            if (isAdmissionForm && !explicitLabel) {
                return@forEachIndexed
            }

            val lineScore = when {
                hasSameLineDobLabel -> 40
                prevHasDobLabel -> 30
                prev2HasDobLabel -> 20
                else -> 0
            }

            extractDatesFromLine(line, allowBoxedCompact = hasSameLineDobLabel || prevHasDobLabel).forEach { (bonus, formatted) ->
                val parts = formatted.split("-")
                val candMonth = parts.getOrNull(1)?.toIntOrNull()
                val candYear = parts.getOrNull(2)?.toIntOrNull()
                val kothayBoost = when {
                    kothayHint.first != null && kothayHint.second != null &&
                        candMonth == kothayHint.first && candYear == kothayHint.second -> 60
                    kothayHint.second != null && candYear == kothayHint.second -> 25
                    kothayHint.first != null && candMonth == kothayHint.first -> 15
                    else -> 0
                }
                candidates += DobCandidate(lineScore + bonus + kothayBoost, formatted, explicitLabel)
            }
        }
        val best = candidates.maxByOrNull { it.score } ?: return "" to false
        return best.dob to best.explicitLabel
    }

    private fun parseSingleDobToken(rawToken: String): String? {
        val normalized = toAsciiDigits(rawToken).trim()
        if (normalized.isBlank()) return null
        return extractDatesFromLine(normalized, allowBoxedCompact = true).maxByOrNull { it.first }?.second
    }

    private fun extractDatesFromLine(
        line: String,
        allowBoxedCompact: Boolean = false
    ): List<Pair<Int, String>> {
        val results = mutableListOf<Pair<Int, String>>()
        val numericDateRegex = Regex("""(?<!\d)(\d{1,4})[/\-.](\d{1,2})[/\-.](\d{2,4})(?!\d)""")
        val namedMonthRegex = Regex("""(?i)\b(\d{1,2})[\s\-,.]+([A-Za-z]{3,9})[\s\-,.]+(\d{4})\b""")
        val monthFirstRegex = Regex("""(?i)\b([A-Za-z]{3,9})[\s\-,.]+(\d{1,2})[\s\-,.]+(\d{4})\b""")
        val banglaMonthRegex = Regex("""(?<!\d)(\d{1,2})[\s\-,.]+([\u0980-\u09FF]{2,14})[\s\-,.]+(\d{4})(?!\d)""")

        namedMonthRegex.findAll(line).forEach { m ->
            val d = m.groupValues[1].toIntOrNull()
            val mon = MONTH_MAP[m.groupValues[2].lowercase(Locale.US)]
            val y = m.groupValues[3].toIntOrNull()
            formatIfValidDate(d, mon, y)?.let { results += 15 to it }
        }
        monthFirstRegex.findAll(line).forEach { m ->
            val mon = MONTH_MAP[m.groupValues[1].lowercase(Locale.US)]
            val d = m.groupValues[2].toIntOrNull()
            val y = m.groupValues[3].toIntOrNull()
            formatIfValidDate(d, mon, y)?.let { results += 15 to it }
        }
        banglaMonthRegex.findAll(line).forEach { m ->
            val d = m.groupValues[1].toIntOrNull()
            val mon = BANGLA_MONTH_MAP[m.groupValues[2].trim()]
            val y = m.groupValues[3].toIntOrNull()
            formatIfValidDate(d, mon, y)?.let { results += 15 to it }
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
                results += 10 to formatted
            }
        }
        if (allowBoxedCompact && results.isEmpty()) {
            val normalizedLine = line.replace('ঃ', ':')
            val afterLabel = normalizedLine
                .substringAfter("জন্ম তারিখ", normalizedLine)
                .substringAfter("DATE OF BIRTH", normalizedLine)
                .substringAfter("date of birth", normalizedLine)
            val stripped = stripGridBoxChars(afterLabel)
            parseCompactEightDigitDob(stripped)?.let { results += 8 to it }
        }
        return results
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

    private fun extractGenderWithConfidence(
        lines: List<String>,
        lineSections: List<DocSection> = emptyList(),
        docType: ScanDocumentType = ScanDocumentType.BIRTH_REG
    ): Pair<String, OcrFieldConfidence?> {
        for (i in lines.indices) {
            val section = lineSections.getOrElse(i) { DocSection.STUDENT_HEADER }
            if (docType == ScanDocumentType.BIRTH_REG && section != DocSection.STUDENT_HEADER) {
                break
            }
            val low = lines[i].replace('ঃ', ':').lowercase(Locale.US)
            if (docType == ScanDocumentType.BIRTH_REG && isParentOrNidContextLine(low)) continue

            val hasGenderLabel = low.contains("sex") || low.contains("gender") || low.contains("লিঙ্গ") || low.contains("লিংগ")
            val nextLow = if (hasGenderLabel && lineSections.getOrElse(i + 1) { section } == section) {
                lines.getOrNull(i + 1)?.replace('ঃ', ':')?.lowercase(Locale.US).orEmpty()
            } else ""
            val scope = if (hasGenderLabel) "$low $nextLow" else low

            if (hasGenderLabel || low == "male" || low == "female" || low == "পুরুষ" || low == "নারী") {
                val hasFemale = scope.contains("female") ||
                    scope.contains("girl") ||
                    scope.contains("নারী") ||
                    scope.contains("মহিলা") ||
                    scope.contains("মেয়ে") ||
                    scope.contains("মেয়ে") ||
                    Regex("""\bsex\s*[:\-]?\s*f\b|\bgender\s*[:\-]?\s*f\b""").containsMatchIn(scope)
                val hasMale = Regex("""\bmale\b""").containsMatchIn(scope) ||
                    scope.contains("boy") ||
                    scope.contains("পুরুষ") ||
                    scope.contains("ছেলে") ||
                    Regex("""\bsex\s*[:\-]?\s*m\b|\bgender\s*[:\-]?\s*m\b""").containsMatchIn(scope)

                // Guard printed dual-option admission lines like "লিঙ্গ: ছেলে / মেয়ে" unless one is explicitly checked
                if (hasFemale && hasMale) {
                    val checkedFemale = Regex("""(?:[✓✔☑√]|\[[xX✓✔]\]|\([xX✓✔]\))\s*(?:female|girl|নারী|মহিলা|মেয়ে|মেয়ে)""").containsMatchIn(scope) ||
                        Regex("""(?:female|girl|নারী|মহিলা|মেয়ে|মেয়ে)\s*(?:[✓✔☑√]|\[[xX✓✔]\])""").containsMatchIn(scope)
                    val checkedMale = Regex("""(?:[✓✔☑√]|\[[xX✓✔]\]|\([xX✓✔]\))\s*(?:male|boy|পুরুষ|ছেলে)""").containsMatchIn(scope) ||
                        Regex("""(?:male|boy|পুরুষ|ছেলে)\s*(?:[✓✔☑√]|\[[xX✓✔]\])""").containsMatchIn(scope)
                    if (checkedFemale && !checkedMale) return "Girl (মেয়ে)" to OcrFieldConfidence.HIGH
                    if (checkedMale && !checkedFemale) return "Boy (ছেলে)" to OcrFieldConfidence.HIGH
                    continue
                }

                if (hasFemale) {
                    return "Girl (মেয়ে)" to (if (hasGenderLabel) OcrFieldConfidence.HIGH else OcrFieldConfidence.MEDIUM)
                }
                if (hasMale) {
                    return "Boy (ছেলে)" to (if (hasGenderLabel) OcrFieldConfidence.HIGH else OcrFieldConfidence.MEDIUM)
                }
                if (scope.contains("third") || scope.contains("other") || scope.contains("তৃতীয়") || scope.contains("তৃতীয়") || scope.contains("হিজড়া")) {
                    return "Other (অন্যান্য)" to (if (hasGenderLabel) OcrFieldConfidence.HIGH else OcrFieldConfidence.MEDIUM)
                }
            }
        }
        return "" to null
    }

    private data class ExtractedNameFields(
        val banglaName: String = "",
        val englishName: String = "",
        val fatherNameBn: String = "",
        val fatherNameEn: String = "",
        val motherNameBn: String = "",
        val motherNameEn: String = "",
        val studentBnLabeled: Boolean = false,
        val studentEnLabeled: Boolean = false
    )

    private fun containsBanglaScript(text: String): Boolean =
        text.any { it in '\u0980'..'\u09FF' }

    private fun cleanEnglishName(raw: String): String =
        raw.replace(Regex("""[^A-Za-z .'\-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim { it == '.' || it == '-' || it == ':' || it.isWhitespace() }

    private fun cleanBanglaName(raw: String): String =
        raw.replace(Regex("""[^\u0980-\u09FF .'\-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim { it == '.' || it == '-' || it == ':' || it == '।' || it.isWhitespace() }

    private fun extractValueAfterLabel(line: String): String {
        val original = line.trim()
        // Split only on label colons/bisargas (never on "মোঃ") so "মোঃ" inside names stays intact
        val delimMatch = Regex("""(?<!মো)[:ঃ]""").find(original)
        if (delimMatch != null) {
            val afterColon = original.substring(delimMatch.range.last + 1).trim()
            if (afterColon.isNotBlank()) {
                return afterColon
            }
        }
        var stripped = original
        val prefixes = listOf(
            "নিবন্ধনাধীন ব্যক্তির নাম", "নিবন্ধিত ব্যক্তির নাম", "শিক্ষার্থীর নাম",
            "ছাত্র/ছাত্রীর নাম", "ছাত্র-ছাত্রীর নাম", "শিশুর নাম",
            "পিতার নাম", "বাবার নাম", "মাতার নাম", "মায়ের নাম", "মায়ের নাম",
            "registered person name", "student's name", "student name", "child's name", "child name",
            "father's name", "fathers name", "father name", "f/name",
            "mother's name", "mothers name", "mother name", "m/name",
            "নাম (বাংলা)", "নাম (ইংরেজি)", "নাম(বাংলা)", "নাম(ইংরেজি)", "নাম",
            "name (bangla)", "name (english)", "name (in bangla)", "name (in english)",
            "name (bn)", "name (en)", "name"
        )
        for (p in prefixes) {
            if (stripped.lowercase(Locale.US).startsWith(p.lowercase(Locale.US))) {
                stripped = stripped.substring(p.length).trim()
                break
            }
        }
        stripped = stripped.replace(Regex("""^\((?:বাংলা|ইংরেজি|bangla|english|bn|en|in\s+english|in\s+bangla|block\s+letters?)\)\s*""", RegexOption.IGNORE_CASE), "").trim()
        return if (stripped != original) stripped.trimStart(':', 'ঃ', '-', ' ').trimEnd(':', '-', ' ') else ""
    }

    private fun extractNames(
        lines: List<String>,
        docType: ScanDocumentType,
        lineSections: List<DocSection> = emptyList(),
        isAdmissionForm: Boolean = false
    ): ExtractedNameFields {
        var primaryEn = ""
        var primaryBn = ""
        var fatherEn = ""
        var fatherBn = ""
        var motherEn = ""
        var motherBn = ""
        var studentBnLabeled = false
        var studentEnLabeled = false

        fun isNoiseLine(raw: String): Boolean {
            return isSchoolOrFormHeaderLine(raw)
        }

        fun looksLikeEnName(candidate: String): Boolean {
            if (candidate.length < 3 || candidate.length > 75) return false
            val low = candidate.lowercase(Locale.US)
            if (HEADER_NOISE_KEYWORDS.any { low.contains(it) }) return false
            if (isSchoolOrFormHeaderLine(candidate)) return false
            val words = candidate.split(" ").filter { it.length >= 2 }
            return words.size >= 2 || (words.size == 1 && candidate.length >= 4)
        }

        fun looksLikeBnName(candidate: String): Boolean {
            if (candidate.length < 3 || candidate.length > 75) return false
            if (HEADER_NOISE_KEYWORDS.any { candidate.contains(it) }) return false
            if (isSchoolOrFormHeaderLine(candidate)) return false
            val bnLetters = candidate.count { it in '\u0980'..'\u09FF' }
            return bnLetters >= 3
        }

        fun isFieldLabelLine(line: String): Boolean {
            val low = line.replace('ঃ', ':').lowercase(Locale.US)
            return detectSectionHeader(line) != null ||
                low.contains("father") ||
                low.contains("mother") ||
                low.contains("guardian") ||
                low.contains("f/name") ||
                low.contains("m/name") ||
                low.contains("পিতার নাম") ||
                low.contains("পিতা") ||
                low.contains("বাবার নাম") ||
                low.contains("মাতার নাম") ||
                low.contains("মাতা") ||
                low.contains("মায়ের নাম") ||
                low.contains("মায়ের নাম") ||
                low.contains("অভিভাবক") ||
                low.startsWith("name") ||
                low.contains("student name") ||
                low.contains("child name") ||
                low.contains("registered person") ||
                low.contains("name:") ||
                low.contains("নিবন্ধনাধীন ব্যক্তির নাম") ||
                low.contains("নিবন্ধিত ব্যক্তির নাম") ||
                low.contains("শিক্ষার্থীর নাম") ||
                low.contains("ছাত্র/ছাত্রীর নাম") ||
                low.contains("ছাত্র-ছাত্রীর নাম") ||
                low.contains("শিশুর নাম") ||
                low.startsWith("নাম") ||
                low.contains("নাম:") ||
                low.contains("date of birth") ||
                low.contains("জন্ম তারিখ") ||
                low.contains("তারিখ") ||
                Regex("""\b(?:date|roll|class|session|admission)\b""").containsMatchIn(low) ||
                low.contains("রোল") ||
                low.contains("শ্রেণি") ||
                low.contains("শ্রেণী") ||
                low.contains("ভর্তি") ||
                low.contains("birth reg") ||
                low.contains("জন্ম নিবন্ধন") ||
                low.contains("nationality") ||
                low.contains("জাতীয়তা") ||
                low.contains("জাতীয়তা") ||
                low.contains("address") ||
                low.contains("ঠিকানা") ||
                low.contains("sex") ||
                low.contains("gender") ||
                low.contains("লিঙ্গ") ||
                low.contains("nid") ||
                low.contains("এনআইডি") ||
                low.contains("id no") ||
                low.contains("mobile") ||
                low.contains("মোবাইল")
        }

        fun collectBlockValues(startIdx: Int, afterLabelRaw: String, section: DocSection): Pair<String, String> {
            val bnParts = mutableListOf<String>()
            val enParts = mutableListOf<String>()

            fun absorbSegment(seg: String) {
                if (seg.isBlank()) return
                val stripped = seg
                    .replace(Regex("""\((?:বাংলা|ইংরেজি|bangla|english|bn|en|block\s+letters?)\)""", RegexOption.IGNORE_CASE), " ")
                    .trim()
                if (stripped.isBlank() || Regex("""^\d[\d\s\-/.]*$""").matches(stripped)) return
                val bnClean = cleanBanglaName(stripped)
                val enClean = cleanEnglishName(stripped)
                if (looksLikeBnName(bnClean)) {
                    bnParts += bnClean
                }
                if (looksLikeEnName(enClean)) {
                    enParts += enClean
                }
            }

            if (afterLabelRaw.isNotBlank()) {
                absorbSegment(afterLabelRaw)
            }
            // Look ahead up to 2 contiguous value lines within the same document section
            for (offset in 1..2) {
                val nextIdx = startIdx + offset
                val nextSection = lineSections.getOrElse(nextIdx) { section }
                if (nextSection != section) break
                val nextLine = lines.getOrNull(nextIdx)?.trim().orEmpty()
                if (nextLine.isBlank() || isFieldLabelLine(nextLine) || isNoiseLine(nextLine)) break
                absorbSegment(nextLine)
            }

            val finalBn = bnParts.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
            val finalEn = enParts.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
            return finalBn to finalEn
        }

        for (i in lines.indices) {
            val section = lineSections.getOrElse(i) { DocSection.STUDENT_HEADER }
            val line = lines[i]
            val low = line.replace('ঃ', ':').lowercase(Locale.US)
            if (detectSectionHeader(line) != null) continue
            val afterLabel = extractValueAfterLabel(line)

            val isGenericNameLine = low.startsWith("name") ||
                low.startsWith("নাম") ||
                low.contains("নাম:")

            when {
                ((low.contains("father") || low.contains("f/name") || low.contains("পিতার নাম") || low.contains("বাবার নাম") || low == "পিতা" || low.startsWith("পিতা:")) ||
                    (section == DocSection.FATHER_SECTION && isGenericNameLine)) &&
                    !low.contains("nationality") && !low.contains("জাতীয়তা") && !low.contains("জাতীয়তা") -> {
                    val (bn, en) = collectBlockValues(i, afterLabel, section)
                    if (fatherBn.isBlank() && bn.isNotBlank()) fatherBn = bn
                    if (fatherEn.isBlank() && en.isNotBlank()) fatherEn = en
                }
                ((low.contains("mother") || low.contains("m/name") || low.contains("মাতার নাম") || low.contains("মায়ের নাম") || low.contains("মায়ের নাম") || low == "মাতা" || low.startsWith("মাতা:")) ||
                    (section == DocSection.MOTHER_SECTION && isGenericNameLine)) &&
                    !low.contains("nationality") && !low.contains("জাতীয়তা") && !low.contains("জাতীয়তা") -> {
                    val (bn, en) = collectBlockValues(i, afterLabel, section)
                    if (motherBn.isBlank() && bn.isNotBlank()) motherBn = bn
                    if (motherEn.isBlank() && en.isNotBlank()) motherEn = en
                }
                // Student name capture ONLY in STUDENT_HEADER (stops once মাতার তথ্য / পিতার তথ্য / অভিভাবকের তথ্য begins)
                section == DocSection.STUDENT_HEADER &&
                    (isGenericNameLine ||
                        low.contains("student name") ||
                        low.contains("student's name") ||
                        low.contains("child name") ||
                        low.contains("child's name") ||
                        low.contains("registered person name") ||
                        low.contains("person name") ||
                        low.contains("name:") ||
                        low.contains("নিবন্ধনাধীন ব্যক্তির নাম") ||
                        low.contains("নিবন্ধিত ব্যক্তির নাম") ||
                        low.contains("শিক্ষার্থীর নাম") ||
                        low.contains("ছাত্র/ছাত্রীর নাম") ||
                        low.contains("ছাত্র-ছাত্রীর নাম") ||
                        low.contains("শিশুর নাম")) &&
                    !low.contains("father") && !low.contains("mother") && !low.contains("guardian") &&
                    !low.contains("পিতা") && !low.contains("মাতা") && !low.contains("অভিভাবক") -> {
                    val (bn, en) = collectBlockValues(i, afterLabel, section)
                    if (primaryBn.isBlank() && bn.isNotBlank()) {
                        primaryBn = bn
                        studentBnLabeled = true
                    }
                    if (primaryEn.isBlank() && en.isNotBlank()) {
                        primaryEn = en
                        studentEnLabeled = true
                    }
                }
            }
        }

        // First-Name Rule fallback inside student header block ONLY (never crosses into parent/guardian sections)
        val headerLimitIdx = lineSections.indexOfFirst { it != DocSection.STUDENT_HEADER }
            .let { if (it < 0) lines.size else it }
        val headerLines = lines.take(headerLimitIdx)

        if (primaryEn.isBlank()) {
            for (line in headerLines) {
                val low = line.replace('ঃ', ':').lowercase(Locale.US)
                if (docType != ScanDocumentType.FATHER_NID && docType != ScanDocumentType.MOTHER_NID &&
                    isParentOrNidContextLine(low)
                ) {
                    break
                }
                if (isNoiseLine(line) || isFieldLabelLine(line)) continue
                val cleaned = cleanEnglishName(line)
                val upperCount = cleaned.count { it in 'A'..'Z' }
                if (looksLikeEnName(cleaned) && (upperCount >= 4 || isAdmissionForm || docType != ScanDocumentType.MOBILE_GENERAL)) {
                    primaryEn = cleaned
                    break
                }
            }
        }

        if (primaryBn.isBlank()) {
            for (line in headerLines) {
                val low = line.replace('ঃ', ':').lowercase(Locale.US)
                if (docType != ScanDocumentType.FATHER_NID && docType != ScanDocumentType.MOTHER_NID &&
                    isParentOrNidContextLine(low)
                ) {
                    break
                }
                if (isNoiseLine(line) || isFieldLabelLine(line)) continue
                val cleaned = cleanBanglaName(line)
                if (looksLikeBnName(cleaned)) {
                    primaryBn = cleaned
                    break
                }
            }
        }

        return ExtractedNameFields(
            banglaName = primaryBn,
            englishName = primaryEn,
            fatherNameBn = fatherBn,
            fatherNameEn = fatherEn,
            motherNameBn = motherBn,
            motherNameEn = motherEn,
            studentBnLabeled = studentBnLabeled,
            studentEnLabeled = studentEnLabeled
        )
    }

    /**
     * Normalizes Bangla punctuation/orthographic variants (ঃ == :, মো. == মোঃ, য় == য)
     * and whitespace/case before fuzzy equivalence checks.
     */
    fun normalizeNameForFuzzyCompare(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .trim()
            .replace("\u09AF\u09BC", "\u09DF") // decompose য+় -> য় first
            .replace('\u09DF', '\u09AF')          // য় == য
            .replace('\u0983', ':')               // ঃ == :
            .replace(Regex("""মো[:.]\s*"""), "মোঃ ")
            .replace(Regex("""[.,\-।]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .lowercase(Locale.US)
    }

    fun fuzzyNamesEquivalent(first: String, second: String): Boolean {
        val a = normalizeNameForFuzzyCompare(first)
        val b = normalizeNameForFuzzyCompare(second)
        return a.isNotBlank() && a == b
    }

    /**
     * Matches an NID's extracted Bangla/English name against stored Father & Mother
     * cross-verification anchors on [student] so parent NID scans snap automatically
     * to the correct Father or Mother slot even if the user had the other tab selected.
     */
    fun matchNidToParentSlot(
        student: StudentRecord,
        extracted: ExtractedDocumentFields
    ): ScanDocumentType? {
        val scannedNames = listOf(extracted.banglaName, extracted.englishName)
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (scannedNames.isEmpty()) return null

        val fatherAnchors = listOf(
            student.customValue(ANCHOR_FATHER_BN_KEY),
            student.customValue("cf_govt_father_name_bn"),
            student.customValue(ANCHOR_FATHER_EN_KEY),
            student.fatherNameEn
        ).map { it.trim() }.filter { it.isNotBlank() }

        val motherAnchors = listOf(
            student.customValue(ANCHOR_MOTHER_BN_KEY),
            student.customValue("cf_govt_mother_name_bn"),
            student.customValue(ANCHOR_MOTHER_EN_KEY),
            student.motherNameEn
        ).map { it.trim() }.filter { it.isNotBlank() }

        fun scoreMatch(anchors: List<String>): Int {
            var best = 0
            for (scanned in scannedNames) {
                val normScan = normalizeNameForFuzzyCompare(scanned)
                val scanTokens = normScan.split(" ").filter { it.length >= 2 }.toSet()
                for (anchor in anchors) {
                    val normAnchor = normalizeNameForFuzzyCompare(anchor)
                    if (normScan == normAnchor) return 100
                    val anchorTokens = normAnchor.split(" ").filter { it.length >= 2 }.toSet()
                    if (scanTokens.isNotEmpty() && anchorTokens.isNotEmpty()) {
                        val common = scanTokens.intersect(anchorTokens).size
                        val union = maxOf(scanTokens.size, anchorTokens.size)
                        val ratio = (common * 100) / union
                        if (ratio > best) best = ratio
                    }
                }
            }
            return best
        }

        val fatherScore = scoreMatch(fatherAnchors)
        val motherScore = scoreMatch(motherAnchors)
        return when {
            fatherScore >= 60 && fatherScore > motherScore + 15 -> ScanDocumentType.FATHER_NID
            motherScore >= 60 && motherScore > fatherScore + 15 -> ScanDocumentType.MOTHER_NID
            else -> null
        }
    }

    /**
     * Smart Fuzzy Non-Destructive Name Merge:
     * - UNCHANGED: Existing value already matches scanned value (including মো. == মোঃ, য় == য, ঃ == :).
     * - AUTO_FILLED_MISSING: Existing field is empty/missing -> safe to auto-fill.
     * - CONFLICT_CHANGED: Existing differs from scanned -> flag visually & apply only on confirmation.
     */
    fun smartMergeNameField(existing: String, scanned: String): NameMergeAction {
        val cleanScanned = scanned.trim().replace(Regex("""\s+"""), " ")
        if (cleanScanned.isBlank()) return NameMergeAction.UNCHANGED
        val cleanExisting = existing.trim().replace(Regex("""\s+"""), " ")
        if (cleanExisting.isBlank()) return NameMergeAction.AUTO_FILLED_MISSING
        return if (fuzzyNamesEquivalent(cleanExisting, cleanScanned)) {
            NameMergeAction.UNCHANGED
        } else {
            NameMergeAction.CONFLICT_CHANGED
        }
    }

    fun evaluateStudentNameMerges(
        student: StudentRecord,
        extracted: ExtractedDocumentFields,
        docType: ScanDocumentType
    ): List<NameMergeProposal> {
        val proposals = mutableListOf<NameMergeProposal>()

        fun consider(key: String, labelBn: String, labelEn: String, existing: String, scanned: String) {
            if (scanned.isBlank()) return
            proposals += NameMergeProposal(
                fieldKey = key,
                labelBn = labelBn,
                labelEn = labelEn,
                existingValue = existing.trim(),
                scannedValue = scanned.trim(),
                action = smartMergeNameField(existing, scanned)
            )
        }

        when (docType) {
            ScanDocumentType.FATHER_NID -> {
                consider(
                    key = "father_bn",
                    labelBn = "পিতার নাম (বাংলা)",
                    labelEn = "Father Name (Bangla)",
                    existing = student.customValue("cf_govt_father_name_bn"),
                    scanned = extracted.banglaName
                )
                consider(
                    key = "father_en",
                    labelBn = "পিতার নাম (ইংরেজি)",
                    labelEn = "Father Name (English)",
                    existing = student.fatherNameEn,
                    scanned = extracted.englishName
                )
            }
            ScanDocumentType.MOTHER_NID -> {
                consider(
                    key = "mother_bn",
                    labelBn = "মাতার নাম (বাংলা)",
                    labelEn = "Mother Name (Bangla)",
                    existing = student.customValue("cf_govt_mother_name_bn"),
                    scanned = extracted.banglaName
                )
                consider(
                    key = "mother_en",
                    labelBn = "মাতার নাম (ইংরেজি)",
                    labelEn = "Mother Name (English)",
                    existing = student.motherNameEn,
                    scanned = extracted.englishName
                )
            }
            ScanDocumentType.BIRTH_REG, ScanDocumentType.MOBILE_GENERAL -> {
                consider(
                    key = "student_bn",
                    labelBn = "শিক্ষার্থীর নাম (বাংলা)",
                    labelEn = "Student Name (Bangla)",
                    existing = student.studentNameBn,
                    scanned = extracted.banglaName
                )
                consider(
                    key = "student_en",
                    labelBn = "শিক্ষার্থীর নাম (ইংরেজি)",
                    labelEn = "Student Name (English)",
                    existing = student.studentNameEn,
                    scanned = extracted.englishName
                )
                consider(
                    key = "father_bn",
                    labelBn = "পিতার নাম (বাংলা)",
                    labelEn = "Father Name (Bangla)",
                    existing = student.customValue("cf_govt_father_name_bn"),
                    scanned = extracted.fatherNameBn
                )
                consider(
                    key = "father_en",
                    labelBn = "পিতার নাম (ইংরেজি)",
                    labelEn = "Father Name (English)",
                    existing = student.fatherNameEn,
                    scanned = extracted.fatherNameEn
                )
                consider(
                    key = "mother_bn",
                    labelBn = "মাতার নাম (বাংলা)",
                    labelEn = "Mother Name (Bangla)",
                    existing = student.customValue("cf_govt_mother_name_bn"),
                    scanned = extracted.motherNameBn
                )
                consider(
                    key = "mother_en",
                    labelBn = "মাতার নাম (ইংরেজি)",
                    labelEn = "Mother Name (English)",
                    existing = student.motherNameEn,
                    scanned = extracted.motherNameEn
                )
            }
        }
        return proposals
    }

    private const val MAX_OCR_DIMENSION_PX = 1600
    private const val OCR_CACHE_DIR = "ocr_scans"
    private const val TEMP_SCAN_FILENAME = "temp_scan.jpg"

    private fun ocrCacheDir(context: Context): File =
        File(context.cacheDir, OCR_CACHE_DIR).apply { mkdirs() }

    /**
     * Creates a fresh FileProvider URI inside `cacheDir/ocr_scans/` for camera document scans.
     */
    fun createTempOcrScanCameraUri(context: Context): Uri {
        val dir = ocrCacheDir(context)
        cleanupOldScanFiles(dir)
        val file = File(dir, "cam_scan_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    /**
     * Copies any `content://` or `file://` URI immediately into `cacheDir/ocr_scans/temp_scan.jpg`
     * so transient ContentResolver read grants never expire mid-scan and ImageDecoder/ExifInterface
     * always operate on a fast, seekable local file.
     */
    fun copyUriToOcrCacheFile(context: Context, uri: Uri): File? {
        val dir = ocrCacheDir(context)
        val tempFile = File(dir, TEMP_SCAN_FILENAME)

        val copiedViaStream = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                    output.fd.sync()
                }
                true
            } ?: false
        }.getOrDefault(false)

        if (copiedViaStream && tempFile.exists() && tempFile.length() > 0L) {
            return tempFile
        }

        val copiedViaPfd = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                        output.fd.sync()
                    }
                }
                true
            } ?: false
        }.getOrDefault(false)

        if (copiedViaPfd && tempFile.exists() && tempFile.length() > 0L) {
            return tempFile
        }

        if (uri.scheme.equals("file", ignoreCase = true)) {
            val localSrc = uri.path?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
            if (localSrc != null) {
                val copiedLocal = runCatching {
                    localSrc.inputStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            input.copyTo(output, bufferSize = 16 * 1024)
                        }
                    }
                    true
                }.getOrDefault(false)
                if (copiedLocal && tempFile.exists() && tempFile.length() > 0L) {
                    return tempFile
                }
            }
        }

        return null
    }

    fun computeSubsampledDimensions(
        srcW: Int,
        srcH: Int,
        maxSidePx: Int = MAX_OCR_DIMENSION_PX
    ): Pair<Int, Int> {
        if (srcW <= 0 || srcH <= 0 || maxSidePx <= 0) return 1 to 1
        val maxSide = maxOf(srcW, srcH)
        if (maxSide <= maxSidePx) return srcW to srcH
        val scale = maxSidePx.toFloat() / maxSide.toFloat()
        val targetW = (srcW * scale).roundToInt().coerceAtLeast(1)
        val targetH = (srcH * scale).roundToInt().coerceAtLeast(1)
        return targetW to targetH
    }

    fun computeSampleSize(
        srcW: Int,
        srcH: Int,
        maxSidePx: Int = MAX_OCR_DIMENSION_PX
    ): Int {
        if (srcW <= 0 || srcH <= 0 || maxSidePx <= 0) return 1
        var sample = 1
        while ((srcW / sample) > maxSidePx || (srcH / sample) > maxSidePx) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun cleanupOldScanFiles(dir: File) {
        runCatching {
            val cutoff = System.currentTimeMillis() - 2 * 60 * 60 * 1000L
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name != TEMP_SCAN_FILENAME && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
    }

    private fun buildRightHalfContrastedBitmap(source: Bitmap): Bitmap? {
        if (source.width < 60 || source.height < 60 || source.isRecycled) return null
        return runCatching {
            val cropX = (source.width * 0.45f).toInt().coerceIn(0, source.width - 1)
            val cropW = (source.width - cropX).coerceAtLeast(20)
            val out = Bitmap.createBitmap(cropW, source.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val cm = ColorMatrix().apply {
                setSaturation(0f)
                val contrast = 1.9f
                val translate = (-0.5f * contrast + 0.5f) * 255f
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            contrast, 0f, 0f, 0f, translate,
                            0f, contrast, 0f, 0f, translate,
                            0f, 0f, contrast, 0f, translate,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(cm)
            }
            canvas.drawBitmap(
                source,
                android.graphics.Rect(cropX, 0, source.width, source.height),
                android.graphics.Rect(0, 0, cropW, source.height),
                paint
            )
            out
        }.getOrNull()
    }

    private fun Text.toLineBoxes(): List<OcrLineBox> =
        textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val rect = line.boundingBox ?: return@mapNotNull null
                val txt = line.text.trim()
                if (txt.isBlank()) null
                else OcrLineBox(
                    text = txt,
                    left = rect.left,
                    top = rect.top,
                    right = rect.right,
                    bottom = rect.bottom
                )
            }
        }

    fun clearActiveScanCache(context: Context) {
        runCatching {
            File(ocrCacheDir(context), TEMP_SCAN_FILENAME).delete()
        }
    }

    fun computeNextRotationDegrees(current: Int): Int =
        ((current + 90) % 360 + 360) % 360

    private fun rotateBitmapDegrees(source: Bitmap, degrees: Int): Bitmap {
        val normDeg = (degrees % 360 + 360) % 360
        if (normDeg == 0 || source.isRecycled) return source
        val matrix = Matrix().apply { postRotate(normDeg.toFloat()) }
        return runCatching {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        }.getOrDefault(source)
    }

    private fun scoreExtractionCompleteness(fields: ExtractedDocumentFields, docType: ScanDocumentType): Int {
        var score = 0
        if (docType == ScanDocumentType.BIRTH_REG) {
            if (fields.brn17.length == 17) score += 40
            if (fields.dobDmy.isNotBlank()) score += 25
            if (fields.banglaName.isNotBlank()) score += 15
            if (fields.englishName.isNotBlank()) score += 15
            if (fields.gender.isNotBlank()) score += 10
            if (fields.qrVerificationUrl.isNotBlank()) score += 20
            if (fields.fatherNameBn.isNotBlank() || fields.fatherNameEn.isNotBlank()) score += 8
            if (fields.motherNameBn.isNotBlank() || fields.motherNameEn.isNotBlank()) score += 8
        } else {
            if (fields.nidNumber.isNotBlank()) score += 40
            if (fields.dobDmy.isNotBlank()) score += 25
            if (fields.banglaName.isNotBlank() || fields.englishName.isNotBlank()) score += 20
            if (fields.mobile11.isNotBlank()) score += 15
        }
        return score
    }

    suspend fun scanDocumentUri(
        context: Context,
        uri: Uri,
        docType: ScanDocumentType,
        manualRotationDegrees: Int = 0
    ): Result<ExtractedDocumentFields> = withContext(Dispatchers.Default) {
        var baseBitmap: Bitmap? = null
        var cachedScanFile: File? = null
        val latinRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val banglaScriptRecognizer = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        val barcodeScanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE, Barcode.FORMAT_PDF417)
                .build()
        )
        try {
            val normalizedManualRot = (manualRotationDegrees % 360 + 360) % 360
            val activeTempFile = File(ocrCacheDir(context), TEMP_SCAN_FILENAME)
            val decodedPair = withContext(Dispatchers.IO) {
                val copied = if (normalizedManualRot != 0 && activeTempFile.exists() && activeTempFile.length() > 0L) {
                    activeTempFile
                } else {
                    copyUriToOcrCacheFile(context, uri)
                }
                val bmp = decodeSoftwareBitmapForOcr(
                    context = context,
                    uri = uri,
                    cachedFile = copied,
                    maxSidePx = MAX_OCR_DIMENSION_PX
                )
                copied to bmp
            }
            cachedScanFile = decodedPair.first
            baseBitmap = decodedPair.second
                ?: return@withContext Result.failure(IllegalStateException("Could not decode selected document image."))

            suspend fun scanBarcodesOn(image: InputImage): List<String> = runCatching {
                withTimeoutOrNull(8_000L) {
                    suspendCancellableCoroutine<List<String>> { cont ->
                        barcodeScanner.process(image)
                            .addOnSuccessListener { codes ->
                                val values = codes.flatMap { code ->
                                    listOfNotNull(
                                        code.url?.url?.trim()?.takeIf { it.isNotBlank() },
                                        code.rawValue?.trim()?.takeIf { it.isNotBlank() }
                                    )
                                }.distinct()
                                if (cont.isActive) cont.resume(values)
                            }
                            .addOnFailureListener { err ->
                                if (cont.isActive) cont.resumeWithException(err)
                            }
                    }
                }.orEmpty()
            }.getOrDefault(emptyList())

            suspend fun runOcrPassAtDegrees(degrees: Int): ExtractedDocumentFields {
                val normDeg = (degrees % 360 + 360) % 360
                val orientedBitmap = rotateBitmapDegrees(baseBitmap, normDeg)
                val rightHalfBitmap = buildRightHalfContrastedBitmap(orientedBitmap)
                try {
                    val inputImage = InputImage.fromBitmap(orientedBitmap, 0)
                    val rightInputImage = rightHalfBitmap?.let { InputImage.fromBitmap(it, 0) }
                    val (latinResult, banglaResult, barcodePayloads) = coroutineScope {
                        val latinDeferred = async {
                            runCatching {
                                withTimeoutOrNull(10_000L) {
                                    suspendCancellableCoroutine<Text?> { cont ->
                                        latinRecognizer.process(inputImage)
                                            .addOnSuccessListener { res ->
                                                if (cont.isActive) cont.resume(res)
                                            }
                                            .addOnFailureListener { err ->
                                                if (cont.isActive) cont.resumeWithException(err)
                                            }
                                    }
                                }
                            }.getOrNull()
                        }
                        val banglaDeferred = async {
                            runCatching {
                                withTimeoutOrNull(10_000L) {
                                    suspendCancellableCoroutine<Text?> { cont ->
                                        banglaScriptRecognizer.process(inputImage)
                                            .addOnSuccessListener { res ->
                                                if (cont.isActive) cont.resume(res)
                                            }
                                            .addOnFailureListener { err ->
                                                if (cont.isActive) cont.resumeWithException(err)
                                            }
                                    }
                                }
                            }.getOrNull()
                        }
                        val fullBarcodeDeferred = async { scanBarcodesOn(inputImage) }
                        val rightBarcodeDeferred = async {
                            if (rightInputImage != null) scanBarcodesOn(rightInputImage) else emptyList()
                        }
                        val mergedBarcodes = (fullBarcodeDeferred.await() + rightBarcodeDeferred.await()).distinct()
                        Triple(latinDeferred.await(), banglaDeferred.await(), mergedBarcodes)
                    }
                    return extractFieldsFromOcrText(
                        rawText = latinResult?.text.orEmpty(),
                        docType = docType,
                        banglaText = banglaResult?.text.orEmpty(),
                        barcodePayloads = barcodePayloads,
                        latinLineBoxes = latinResult?.toLineBoxes().orEmpty(),
                        banglaLineBoxes = banglaResult?.toLineBoxes().orEmpty(),
                        appliedRotationDegrees = normDeg
                    )
                } finally {
                    runCatching {
                        if (rightHalfBitmap != null && !rightHalfBitmap.isRecycled) {
                            rightHalfBitmap.recycle()
                        }
                        if (orientedBitmap !== baseBitmap && !orientedBitmap.isRecycled) {
                            orientedBitmap.recycle()
                        }
                    }
                }
            }

            if (normalizedManualRot != 0) {
                return@withContext Result.success(runOcrPassAtDegrees(normalizedManualRot))
            }

            var bestFields = runOcrPassAtDegrees(0)
            var bestScore = scoreExtractionCompleteness(bestFields, docType)

            // Bounded auto-rotation fallback for rotated/sideways scans with missing EXIF tags
            val needsRotationFallback = bestScore < 40 ||
                (docType == ScanDocumentType.BIRTH_REG && bestFields.brn17.isBlank() && bestFields.dobDmy.isBlank())
            if (needsRotationFallback) {
                val fallbackAngles = listOf(90, 270, 180)
                for (angle in fallbackAngles) {
                    val candidate = runOcrPassAtDegrees(angle)
                    val candidateScore = scoreExtractionCompleteness(candidate, docType)
                    if (candidateScore > bestScore) {
                        bestFields = candidate
                        bestScore = candidateScore
                    }
                    if (bestScore >= 65) break
                }
            }

            Result.success(bestFields)
        } catch (e: CancellationException) {
            throw e
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException("Image too large to scan safely. Please try a closer crop or manual entry.", e))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching {
                val bmp = baseBitmap
                if (bmp != null && !bmp.isRecycled) {
                    bmp.recycle()
                }
            }
            runCatching { latinRecognizer.close() }
            runCatching { banglaScriptRecognizer.close() }
            runCatching { barcodeScanner.close() }
            // Keep TEMP_SCAN_FILENAME cached during dialog session for instant 90-degree rotation
            if (cachedScanFile != null && cachedScanFile.name != TEMP_SCAN_FILENAME) {
                runCatching { cachedScanFile.delete() }
            }
        }
    }

    private fun decodeSoftwareBitmapForOcr(
        context: Context,
        uri: Uri,
        cachedFile: File?,
        maxSidePx: Int
    ): Bitmap? {
        // 1. Android 9+ (API 28+): ImageDecoder supports HEIC/HEIF/WebP/PNG/JPEG, auto-EXIF, and ALLOCATOR_SOFTWARE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val sources = buildList {
                if (cachedFile != null && cachedFile.exists() && cachedFile.length() > 0L) {
                    add(ImageDecoder.createSource(cachedFile))
                }
                runCatching { ImageDecoder.createSource(context.contentResolver, uri) }
                    .getOrNull()?.let(::add)
            }
            for (source in sources) {
                val decoded = runCatching {
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = false
                        val (targetW, targetH) = computeSubsampledDimensions(
                            srcW = info.size.width,
                            srcH = info.size.height,
                            maxSidePx = maxSidePx
                        )
                        if (targetW < info.size.width || targetH < info.size.height) {
                            decoder.setTargetSize(targetW, targetH)
                        }
                    }
                }.getOrNull()
                if (decoded != null) {
                    return ensureArgb8888SoftwareBitmap(decoded)
                }
            }
        }

        // 2. Fallback for Android < 9 or unusual streams: BitmapFactory ARGB_8888 + ExifInterface rotation
        return decodeWithBitmapFactoryAndExif(
            context = context,
            uri = uri,
            cachedFile = cachedFile,
            maxSidePx = maxSidePx
        )
    }

    private fun decodeWithBitmapFactoryAndExif(
        context: Context,
        uri: Uri,
        cachedFile: File?,
        maxSidePx: Int
    ): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }

        if (cachedFile != null && cachedFile.exists() && cachedFile.length() > 0L) {
            BitmapFactory.decodeFile(cachedFile.absolutePath, bounds)
        } else {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return null
        }

        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(rawW, rawH, maxSidePx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val rawBitmap = if (cachedFile != null && cachedFile.exists() && cachedFile.length() > 0L) {
            BitmapFactory.decodeFile(cachedFile.absolutePath, decodeOpts)
        } else {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } ?: return null

        val orientation = readExifOrientation(context, uri, cachedFile)
        val upright = applyExifOrientation(rawBitmap, orientation)
        val capped = capBitmapMaxDimension(upright, maxSidePx)
        return ensureArgb8888SoftwareBitmap(capped)
    }

    private fun readExifOrientation(context: Context, uri: Uri, cachedFile: File?): Int {
        if (cachedFile != null && cachedFile.exists()) {
            val fromFile = runCatching {
                ExifInterface(cachedFile.absolutePath)
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }.getOrNull()
            if (fromFile != null) return fromFile
        }
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { exifStream ->
                ExifInterface(exifStream)
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    private fun applyExifOrientation(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return source
        }
        if (matrix.isIdentity) return source
        val transformed = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (transformed !== source && !source.isRecycled) {
            source.recycle()
        }
        return transformed
    }

    private fun capBitmapMaxDimension(source: Bitmap, maxSidePx: Int): Bitmap {
        val (targetW, targetH) = computeSubsampledDimensions(source.width, source.height, maxSidePx)
        if (targetW >= source.width && targetH >= source.height) return source
        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        if (scaled !== source && !source.isRecycled) {
            source.recycle()
        }
        return scaled
    }

    private fun ensureArgb8888SoftwareBitmap(source: Bitmap): Bitmap {
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            source.config == Bitmap.Config.HARDWARE
        if (!isHardware && source.config == Bitmap.Config.ARGB_8888) {
            return source
        }
        val copy = source.copy(Bitmap.Config.ARGB_8888, false)
        if (copy != null) {
            if (copy !== source && !source.isRecycled) {
                source.recycle()
            }
            return copy
        }
        return source
    }
}
