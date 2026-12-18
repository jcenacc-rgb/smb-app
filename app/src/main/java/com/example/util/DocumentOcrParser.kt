package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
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
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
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
    val rawTextPreview: String = ""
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
            gender.isNotBlank()
}

private data class BarcodeExtractedData(
    val brn17: String = "",
    val nid: String = "",
    val dobDmy: String = "",
    val englishName: String = "",
    val banglaName: String = "",
    val fatherName: String = "",
    val motherName: String = ""
)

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
        "national id", "nid no", "id no", "voter no", "birth registration",
        "registrar", "office of the", "date of birth", "date of issue",
        "date of registration", "issue date", "issuance", "last updated",
        "expiry", "valid", "signature", "blood group", "place of birth",
        "sex", "gender", "nationality", "bangladeshi", "address",
        "permanent", "present", "ward", "union", "upazila", "district",
        "smart card", "election commission", "bdris", "form-3", "form 3",
        "গণপ্রজাতন্ত্রী", "বাংলাদেশ", "সরকার", "জন্ম নিবন্ধন", "জন্ম ও মৃত্যু",
        "নির্বাচন কমিশন", "জাতীয় পরিচয়", "জাতীয় পরিচয়", "নিবন্ধকের",
        "কার্যালয়", "কার্যালয়", "ভোটার নং", "ফরম-৩", "ফরম ৩", "ফরম-3", "ফরম 3",
        "জমনি", "ইউপিজমনি",
        "নিবন্ধনের তারিখ", "প্রদানের তারিখ", "ইস্যু", "মেয়াদ", "মেয়াদ",
        "হালনাগাদ", "স্বাক্ষর", "ঠিকানা", "স্থায়ী", "বর্তমান", "লিঙ্গ", "জন্মস্থান"
    )

    private val DOB_BLACKLIST_KEYWORDS = listOf(
        "issue", "issuance", "date of issue", "issue date",
        "registration", "date of registration", "reg date", "reg. date",
        "last updated", "updated", "expiry", "expire", "valid", "print",
        "নিবন্ধনের তারিখ", "প্রদানের তারিখ", "ইস্যু", "মেয়াদ", "মেয়াদ", "হালনাগাদ"
    )

    private val NID_EXCLUDED_LINE_KEYWORDS = listOf(
        "voter no", "voter", "ভোটার নং", "ভোটার",
        "form no", "form-", "ফরম নং", "ফরম",
        "serial", "sl no", "ক্রমিক",
        "mobile", "phone", "cell", "মোবাইল", "ফোন"
    )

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
     * Pure JVM-testable helper combining Latin OCR text, Devanagari/Bangla OCR text,
     * and scanned QR/PDF417 barcode payloads cleanly without altering existing call signatures.
     */
    fun extractFieldsFromOcrText(
        rawText: String,
        docType: ScanDocumentType,
        banglaText: String = "",
        barcodePayloads: List<String> = emptyList()
    ): ExtractedDocumentFields {
        val combinedRaw = buildString {
            if (rawText.isNotBlank()) appendLine(rawText.trim())
            if (banglaText.isNotBlank() && banglaText.trim() != rawText.trim()) {
                appendLine(banglaText.trim())
            }
        }.trim()

        val normalized = toAsciiDigits(combinedRaw)
        val lines = normalized
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val barcodeData = parseBarcodePayloads(barcodePayloads)

        val brn17 = if (docType == ScanDocumentType.FATHER_NID || docType == ScanDocumentType.MOTHER_NID) {
            ""
        } else {
            barcodeData.brn17.ifBlank { extractBrn17(lines, docType) }
        }

        val dobDmy = barcodeData.dobDmy.ifBlank { extractDobDmy(lines) }
        val nidNumber = if (docType == ScanDocumentType.BIRTH_REG) {
            ""
        } else {
            barcodeData.nid.ifBlank { extractNid(lines, docType, excludeBrn = brn17) }
        }

        val mobile11 = extractBdMobile11(lines)
        val gender = extractGender(lines)
        val extractedNames = extractNames(lines, docType)

        val mergedEnName = extractedNames.englishName.ifBlank { barcodeData.englishName }
        val mergedBnName = extractedNames.banglaName.ifBlank { barcodeData.banglaName }
        val mergedFatherEn = extractedNames.fatherNameEn.ifBlank { barcodeData.fatherName }
        val mergedMotherEn = extractedNames.motherNameEn.ifBlank { barcodeData.motherName }

        return ExtractedDocumentFields(
            docType = docType,
            brn17 = brn17,
            nidNumber = nidNumber,
            dobDmy = dobDmy,
            mobile11 = mobile11,
            banglaName = mergedBnName,
            englishName = mergedEnName,
            fatherNameBn = extractedNames.fatherNameBn,
            fatherNameEn = mergedFatherEn,
            motherNameBn = extractedNames.motherNameBn,
            motherNameEn = mergedMotherEn,
            gender = gender,
            barcodePayload = barcodePayloads.firstOrNull { it.isNotBlank() }.orEmpty().take(300),
            rawTextPreview = buildString {
                append(normalized.take(700))
                if (barcodePayloads.isNotEmpty()) {
                    append("\n[QR/Barcode] ")
                    append(barcodePayloads.joinToString(" | ").take(250))
                }
            }.trim()
        )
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

        payloads.forEach { raw ->
            val clean = toAsciiDigits(raw).trim()
            if (clean.isBlank()) return@forEach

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

            // 4. Smart NID PDF417 MRZ / delimited payload fallback (NW/pin/DOB/NM)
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
            motherName = motherName
        )
    }

    private fun extractBrn17(lines: List<String>, docType: ScanDocumentType): String {
        if (docType == ScanDocumentType.FATHER_NID || docType == ScanDocumentType.MOTHER_NID) {
            return ""
        }
        val candidates = mutableListOf<Pair<Int, String>>()
        // Handles spaces, hyphens, or form box pipes/brackets between digits (e.g. জমনি ফরম-৩)
        val boxedOrSpacedPattern = Regex("""(?<!\d)(?:\d[\s\-|_/\\\[\]]*){16}\d(?!\d)""")
        lines.forEachIndexed { idx, line ->
            val low = line.lowercase()
            val prevLow = lines.getOrNull(idx - 1)?.lowercase().orEmpty()
            val combinedCtx = "$prevLow $low"
            val priorityBoost = when {
                combinedCtx.contains("birth registration") ||
                    combinedCtx.contains("bdris") ||
                    combinedCtx.contains("ubrn") ||
                    combinedCtx.contains("জন্ম নিবন্ধন") ||
                    combinedCtx.contains("নিবন্ধন নম্বর") ||
                    combinedCtx.contains("নিবন্ধন নং") ||
                    combinedCtx.contains("জমনি ফরম") ||
                    combinedCtx.contains("ইউপিজমনি") ||
                    combinedCtx.contains("ফরম-৩") ||
                    combinedCtx.contains("ফরম ৩") ||
                    combinedCtx.contains("brn") -> 30
                combinedCtx.contains("reg") -> 15
                else -> 0
            }
            boxedOrSpacedPattern.findAll(line).forEach { m ->
                val digits = m.value.filter { it.isDigit() }
                if (digits.length == 17) {
                    val isCenturyPrefixed = digits.startsWith("19") || digits.startsWith("20")
                    val yearScore = if (isCenturyPrefixed) 15 else 0
                    candidates += (priorityBoost + yearScore) to digits
                }
            }
        }

        // Global fallback across full joined text for (19|20)\d{15} (e.g. split across wrapped lines)
        if (candidates.isEmpty()) {
            val joinedCompact = lines.joinToString(" ").replace(Regex("""(?<=\d)[\s\-|_]+(?=\d)"""), "")
            Regex("""(?<!\d)((?:19|20)\d{15})(?!\d)""").find(joinedCompact)?.let { m ->
                return m.groupValues[1]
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

        lines.forEachIndexed { idx, line ->
            val low = line.lowercase()
            if (NID_EXCLUDED_LINE_KEYWORDS.any { low.contains(it) }) return@forEachIndexed

            val prevLow = lines.getOrNull(idx - 1)?.lowercase().orEmpty()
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

    private fun extractDobDmy(lines: List<String>): String {
        val candidates = mutableListOf<Pair<Int, String>>()

        lines.forEachIndexed { idx, line ->
            val low = line.lowercase()
            if (DOB_BLACKLIST_KEYWORDS.any { low.contains(it) }) {
                return@forEachIndexed
            }
            val prevLine = lines.getOrNull(idx - 1)?.lowercase().orEmpty()
            val prev2Line = lines.getOrNull(idx - 2)?.lowercase().orEmpty()

            // If this line has no explicit DOB label of its own, make sure the immediately preceding label wasn't blacklisted (e.g. Date of Registration\n12-03-2020)
            val prevWasBlacklisted = DOB_BLACKLIST_KEYWORDS.any { prevLine.contains(it) } &&
                !low.contains("date of birth") && !low.contains("জন্ম তারিখ")
            if (prevWasBlacklisted) {
                return@forEachIndexed
            }

            val hasSameLineDobLabel = low.contains("date of birth") ||
                low.contains("জন্ম তারিখ") ||
                low.contains("dob") ||
                (low.contains("birth") && !low.contains("place of birth") && !low.contains("birth registration"))

            val prevHasDobLabel = (prevLine.contains("date of birth") ||
                prevLine.contains("জন্ম তারিখ") ||
                prevLine.contains("dob")) && !DOB_BLACKLIST_KEYWORDS.any { prevLine.contains(it) }

            val prev2HasDobLabel = (prev2Line.contains("date of birth") ||
                prev2Line.contains("জন্ম তারিখ")) && !DOB_BLACKLIST_KEYWORDS.any { prev2Line.contains(it) }

            val lineScore = when {
                hasSameLineDobLabel -> 40
                prevHasDobLabel -> 30
                prev2HasDobLabel -> 20
                else -> 0
            }

            extractDatesFromLine(line).forEach { (bonus, formatted) ->
                candidates += (lineScore + bonus) to formatted
            }
        }
        return candidates.maxByOrNull { it.first }?.second.orEmpty()
    }

    private fun parseSingleDobToken(rawToken: String): String? {
        val normalized = toAsciiDigits(rawToken).trim()
        if (normalized.isBlank()) return null
        return extractDatesFromLine(normalized).maxByOrNull { it.first }?.second
    }

    private fun extractDatesFromLine(line: String): List<Pair<Int, String>> {
        val results = mutableListOf<Pair<Int, String>>()
        val numericDateRegex = Regex("""(?<!\d)(\d{1,4})[/\-.](\d{1,2})[/\-.](\d{2,4})(?!\d)""")
        val namedMonthRegex = Regex("""(?i)\b(\d{1,2})[\s\-,.]+([A-Za-z]{3,9})[\s\-,.]+(\d{4})\b""")
        val monthFirstRegex = Regex("""(?i)\b([A-Za-z]{3,9})[\s\-,.]+(\d{1,2})[\s\-,.]+(\d{4})\b""")

        namedMonthRegex.findAll(line).forEach { m ->
            val d = m.groupValues[1].toIntOrNull()
            val mon = MONTH_MAP[m.groupValues[2].lowercase()]
            val y = m.groupValues[3].toIntOrNull()
            formatIfValidDate(d, mon, y)?.let { results += 15 to it }
        }
        monthFirstRegex.findAll(line).forEach { m ->
            val mon = MONTH_MAP[m.groupValues[1].lowercase()]
            val d = m.groupValues[2].toIntOrNull()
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

    private fun extractGender(lines: List<String>): String {
        for (i in lines.indices) {
            val low = lines[i].lowercase()
            val hasGenderLabel = low.contains("sex") || low.contains("gender") || low.contains("লিঙ্গ")
            val nextLow = if (hasGenderLabel) lines.getOrNull(i + 1)?.lowercase().orEmpty() else ""
            val scope = if (hasGenderLabel) "$low $nextLow" else low

            if (hasGenderLabel || low == "male" || low == "female") {
                if (scope.contains("female") ||
                    scope.contains("girl") ||
                    scope.contains("নারী") ||
                    scope.contains("মহিলা") ||
                    scope.contains("মেয়ে") ||
                    scope.contains("মেয়ে") ||
                    Regex("""\bsex\s*[:\-]?\s*f\b|\bgender\s*[:\-]?\s*f\b""").containsMatchIn(scope)
                ) {
                    return "Girl (মেয়ে)"
                }
                if (scope.contains("male") ||
                    scope.contains("boy") ||
                    scope.contains("পুরুষ") ||
                    scope.contains("ছেলে") ||
                    Regex("""\bsex\s*[:\-]?\s*m\b|\bgender\s*[:\-]?\s*m\b""").containsMatchIn(scope)
                ) {
                    return "Boy (ছেলে)"
                }
                if (scope.contains("third") || scope.contains("other") || scope.contains("তৃতীয়") || scope.contains("হিজড়া")) {
                    return "Other (অন্যান্য)"
                }
            }
        }
        return ""
    }

    private data class ExtractedNameFields(
        val banglaName: String = "",
        val englishName: String = "",
        val fatherNameBn: String = "",
        val fatherNameEn: String = "",
        val motherNameBn: String = "",
        val motherNameEn: String = ""
    )

    private fun containsBanglaScript(text: String): Boolean =
        text.any { it in '\u0980'..'\u09FF' }

    private fun cleanEnglishName(raw: String): String =
        raw.replace(Regex("""[^A-Za-z .'\-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', '-', ':')

    private fun cleanBanglaName(raw: String): String =
        raw.replace(Regex("""[^\u0980-\u09FF .'\-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', '-', ':', '।')

    private fun extractNames(lines: List<String>, docType: ScanDocumentType): ExtractedNameFields {
        var primaryEn = ""
        var primaryBn = ""
        var fatherEn = ""
        var fatherBn = ""
        var motherEn = ""
        var motherBn = ""

        fun isNoiseLine(raw: String): Boolean {
            val low = raw.lowercase().trim()
            if (low.isBlank()) return true
            if (HEADER_NOISE_KEYWORDS.any { low.contains(it) }) return true
            return false
        }

        fun looksLikeEnName(candidate: String): Boolean {
            if (candidate.length < 3 || candidate.length > 75) return false
            val low = candidate.lowercase()
            if (HEADER_NOISE_KEYWORDS.any { low.contains(it) }) return false
            val words = candidate.split(" ").filter { it.length >= 2 }
            return words.size >= 2 || (words.size == 1 && candidate.length >= 4)
        }

        fun looksLikeBnName(candidate: String): Boolean {
            if (candidate.length < 3 || candidate.length > 75) return false
            if (HEADER_NOISE_KEYWORDS.any { candidate.contains(it) }) return false
            val bnLetters = candidate.count { it in '\u0980'..'\u09FF' }
            return bnLetters >= 3
        }

        fun isFieldLabelLine(line: String): Boolean {
            val low = line.lowercase()
            return low.contains("father") ||
                low.contains("mother") ||
                low.contains("f/name") ||
                low.contains("m/name") ||
                low.contains("পিতার নাম") ||
                low.contains("পিতা") ||
                low.contains("বাবার নাম") ||
                low.contains("মাতার নাম") ||
                low.contains("মাতা") ||
                low.contains("মায়ের নাম") ||
                low.contains("মায়ের নাম") ||
                low.startsWith("name") ||
                low.contains("student name") ||
                low.contains("child name") ||
                low.contains("name:") ||
                low.contains("নিবন্ধিত ব্যক্তির নাম") ||
                low.contains("শিশুর নাম") ||
                low.startsWith("নাম") ||
                low.contains("নাম:") ||
                low.contains("date of birth") ||
                low.contains("জন্ম তারিখ") ||
                low.contains("birth reg") ||
                low.contains("nationality") ||
                low.contains("address") ||
                low.contains("sex") ||
                low.contains("gender") ||
                low.contains("nid") ||
                low.contains("id no")
        }

        fun collectBlockValues(startIdx: Int, afterColonRaw: String): Pair<String, String> {
            val bnParts = mutableListOf<String>()
            val enParts = mutableListOf<String>()

            fun absorbSegment(seg: String) {
                if (seg.isBlank()) return
                val stripped = seg.trim()
                // Ignore pure dates or pure long ID numbers
                if (Regex("""^\d[\d\s\-/.]*$""").matches(stripped)) return
                val bnClean = cleanBanglaName(stripped)
                val enClean = cleanEnglishName(stripped)
                if (looksLikeBnName(bnClean)) {
                    bnParts += bnClean
                }
                if (looksLikeEnName(enClean)) {
                    enParts += enClean
                }
            }

            if (afterColonRaw.isNotBlank()) {
                absorbSegment(afterColonRaw)
            }
            // Look ahead up to 2 contiguous value lines (handles vertical multi-line & stacked BN/EN rows)
            for (offset in 1..2) {
                val nextLine = lines.getOrNull(startIdx + offset)?.trim().orEmpty()
                if (nextLine.isBlank() || isFieldLabelLine(nextLine) || isNoiseLine(nextLine)) break
                absorbSegment(nextLine)
                if (bnParts.isNotEmpty() && enParts.isNotEmpty()) break
            }

            val finalBn = bnParts.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
            val finalEn = enParts.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
            return finalBn to finalEn
        }

        for (i in lines.indices) {
            val line = lines[i]
            val low = line.lowercase()
            val afterColon = line.substringAfter(':', "").trim()
                .takeIf { it != line.trim() }
                .orEmpty()

            when {
                (low.contains("father") || low.contains("f/name") || low.contains("পিতার নাম") || low.contains("বাবার নাম") || low == "পিতা") -> {
                    val (bn, en) = collectBlockValues(i, afterColon)
                    if (fatherBn.isBlank() && bn.isNotBlank()) fatherBn = bn
                    if (fatherEn.isBlank() && en.isNotBlank()) fatherEn = en
                }
                (low.contains("mother") || low.contains("m/name") || low.contains("মাতার নাম") || low.contains("মায়ের নাম") || low.contains("মায়ের নাম") || low == "মাতা") -> {
                    val (bn, en) = collectBlockValues(i, afterColon)
                    if (motherBn.isBlank() && bn.isNotBlank()) motherBn = bn
                    if (motherEn.isBlank() && en.isNotBlank()) motherEn = en
                }
                (low.startsWith("name") ||
                    low.contains("student name") ||
                    low.contains("child name") ||
                    low.contains("name:") ||
                    low.contains("নিবন্ধিত ব্যক্তির নাম") ||
                    low.contains("শিশুর নাম") ||
                    low.startsWith("নাম") ||
                    low.contains("নাম:")) &&
                    !low.contains("father") && !low.contains("mother") &&
                    !low.contains("পিতা") && !low.contains("মাতা") -> {
                    val (bn, en) = collectBlockValues(i, afterColon)
                    if (primaryBn.isBlank() && bn.isNotBlank()) primaryBn = bn
                    if (primaryEn.isBlank() && en.isNotBlank()) primaryEn = en
                }
            }
        }

        if (primaryEn.isBlank()) {
            val fallbackCandidate = lines.firstNotNullOfOrNull { line ->
                val low = line.lowercase()
                if (low.contains("father") || low.contains("mother") || HEADER_NOISE_KEYWORDS.any { low.contains(it) }) {
                    null
                } else {
                    val cleaned = cleanEnglishName(line)
                    val upperCount = cleaned.count { it in 'A'..'Z' }
                    if (looksLikeEnName(cleaned) && (upperCount >= 4 || docType != ScanDocumentType.MOBILE_GENERAL)) {
                        cleaned
                    } else null
                }
            }
            if (!fallbackCandidate.isNullOrBlank()) {
                primaryEn = fallbackCandidate
            }
        }

        if (primaryBn.isBlank()) {
            val fallbackBn = lines.firstNotNullOfOrNull { line ->
                if (line.contains("পিতা") || line.contains("মাতা") || HEADER_NOISE_KEYWORDS.any { line.contains(it) }) {
                    null
                } else {
                    val cleaned = cleanBanglaName(line)
                    if (looksLikeBnName(cleaned)) cleaned else null
                }
            }
            if (!fallbackBn.isNullOrBlank()) {
                primaryBn = fallbackBn
            }
        }

        return ExtractedNameFields(
            banglaName = primaryBn,
            englishName = primaryEn,
            fatherNameBn = fatherBn,
            fatherNameEn = fatherEn,
            motherNameBn = motherBn,
            motherNameEn = motherEn
        )
    }

    /**
     * Smart Non-Destructive Name Merge:
     * - UNCHANGED: Existing value already matches scanned value (preserve untouched).
     * - AUTO_FILLED_MISSING: Existing field is empty/missing -> safe to auto-fill.
     * - CONFLICT_CHANGED: Existing differs from scanned -> flag visually & apply only on explicit confirmation.
     */
    fun smartMergeNameField(existing: String, scanned: String): NameMergeAction {
        val cleanScanned = scanned.trim().replace(Regex("""\s+"""), " ")
        if (cleanScanned.isBlank()) return NameMergeAction.UNCHANGED
        val cleanExisting = existing.trim().replace(Regex("""\s+"""), " ")
        if (cleanExisting.isBlank()) return NameMergeAction.AUTO_FILLED_MISSING
        return if (cleanExisting.equals(cleanScanned, ignoreCase = true)) {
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

    /**
     * Pure JVM-testable helper computing aspect-preserving target dimensions capped at [maxSidePx].
     */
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

    /**
     * Pure JVM-testable power-of-two `inSampleSize` calculator keeping output near [maxSidePx].
     */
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

    suspend fun scanDocumentUri(
        context: Context,
        uri: Uri,
        docType: ScanDocumentType
    ): Result<ExtractedDocumentFields> = withContext(Dispatchers.Default) {
        var bitmap: Bitmap? = null
        var cachedScanFile: File? = null
        val latinRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val banglaScriptRecognizer = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        val barcodeScanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE, Barcode.FORMAT_PDF417)
                .build()
        )
        try {
            val decodedPair = withContext(Dispatchers.IO) {
                val copied = copyUriToOcrCacheFile(context, uri)
                val bmp = decodeSoftwareBitmapForOcr(
                    context = context,
                    uri = uri,
                    cachedFile = copied,
                    maxSidePx = MAX_OCR_DIMENSION_PX
                )
                copied to bmp
            }
            cachedScanFile = decodedPair.first
            bitmap = decodedPair.second
                ?: return@withContext Result.failure(IllegalStateException("Could not decode selected document image."))

            val inputImage = InputImage.fromBitmap(bitmap, 0)

            val (latinText, banglaText, barcodePayloads) = coroutineScope {
                val latinDeferred = async {
                    runCatching {
                        suspendCancellableCoroutine<String> { cont ->
                            latinRecognizer.process(inputImage)
                                .addOnSuccessListener { res ->
                                    if (cont.isActive) cont.resume(res.text.orEmpty())
                                }
                                .addOnFailureListener { err ->
                                    if (cont.isActive) cont.resumeWithException(err)
                                }
                        }
                    }.getOrDefault("")
                }
                val banglaDeferred = async {
                    runCatching {
                        suspendCancellableCoroutine<String> { cont ->
                            banglaScriptRecognizer.process(inputImage)
                                .addOnSuccessListener { res ->
                                    if (cont.isActive) cont.resume(res.text.orEmpty())
                                }
                                .addOnFailureListener { err ->
                                    if (cont.isActive) cont.resumeWithException(err)
                                }
                        }
                    }.getOrDefault("")
                }
                val barcodeDeferred = async {
                    runCatching {
                        suspendCancellableCoroutine<List<String>> { cont ->
                            barcodeScanner.process(inputImage)
                                .addOnSuccessListener { codes ->
                                    val values = codes.mapNotNull { it.rawValue?.trim() }.filter { it.isNotBlank() }
                                    if (cont.isActive) cont.resume(values)
                                }
                                .addOnFailureListener { err ->
                                    if (cont.isActive) cont.resumeWithException(err)
                                }
                        }
                    }.getOrDefault(emptyList())
                }
                Triple(latinDeferred.await(), banglaDeferred.await(), barcodeDeferred.await())
            }

            Result.success(
                extractFieldsFromOcrText(
                    rawText = latinText,
                    docType = docType,
                    banglaText = banglaText,
                    barcodePayloads = barcodePayloads
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching {
                val bmp = bitmap
                if (bmp != null && !bmp.isRecycled) {
                    bmp.recycle()
                }
            }
            runCatching { latinRecognizer.close() }
            runCatching { banglaScriptRecognizer.close() }
            runCatching { barcodeScanner.close() }
            runCatching { cachedScanFile?.delete() }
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
