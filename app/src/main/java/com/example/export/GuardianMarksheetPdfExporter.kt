package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.ClassLevels
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamPassOutcome
import com.example.data.model.ExamResultCalculator
import com.example.data.model.ExamTermConfig
import com.example.data.model.StudentRecord
import com.example.data.model.TeacherProfile
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object GuardianMarksheetPdfExporter {

    private fun drawStaticText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        yTop: Float,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        if (text.isBlank()) return 0f
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(align)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, yTop)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun decodeStudentPhoto(base64: String): Bitmap? {
        val clean = base64.substringAfter("base64,", base64).trim()
        if (clean.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun generateMarksheetPdf(
        context: Context,
        student: StudentRecord,
        exam: ExamTermConfig,
        allExamConfigs: List<ExamTermConfig>,
        highestBySubjectId: Map<String, Double>,
        meritRank: Int?,
        totalClassStudents: Int?,
        schoolProfile: TeacherProfile,
        isBangla: Boolean
    ): File {
        val normalizedConfigs = ExamDefaults.ensureThreeExams(allExamConfigs)
        val publishedExamIds = normalizedConfigs.filter { it.publishedForGuardians }.map { it.examId }.toSet()
        val summary = ExamResultCalculator.evaluateSingleStudentSummary(
            exam = exam,
            student = student,
            highestBySubjectId = highestBySubjectId,
            allExamConfigs = normalizedConfigs,
            normalizedConfigs = normalizedConfigs,
            meritPosition = meritRank
        )
        val combined = ExamResultCalculator.computeCombinedThreeTermTotals(
            student = student,
            examConfigs = normalizedConfigs,
            activeExamId = exam.examId
        )

        val pdf = PdfDocument()
        val pageWidth = 842 // A4 Landscape (pt)
        val pageHeight = 595
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val margin = 32f
        val contentWidth = pageWidth - margin * 2f

        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

        val borderPaint = Paint().apply {
            color = Color.parseColor("#0B6E75")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(18f, 18f, pageWidth - 18f, pageHeight - 18f, borderPaint)

        val headerBandPaint = Paint().apply { color = Color.parseColor("#E8F5F5") }
        canvas.drawRect(22f, 22f, pageWidth - 22f, 88f, headerBandPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B3D42")
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10.5f
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val headerCellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val schoolName = schoolProfile.schoolName.ifBlank {
            if (isBangla) "শ্রীপুর মসজিদ বাড়ি সরকারি প্রাথমিক বিদ্যালয়" else "Sreepur Masjid Bari GPS"
        }
        drawStaticText(
            canvas,
            schoolName,
            titlePaint,
            margin,
            28f,
            (contentWidth - 80f).toInt(),
            Layout.Alignment.ALIGN_CENTER
        )
        val metaLine = buildString {
            append(if (isBangla) "বিদ্যালয় কোড: " else "School ID: ")
            append(schoolProfile.displaySchoolCode.ifBlank { "139783" })
            if (schoolProfile.emisCode.isNotBlank()) {
                append("  •  EMIS: ${schoolProfile.emisCode}")
            }
            if (schoolProfile.upazilaDistrict.isNotBlank()) {
                append("  •  ${schoolProfile.upazilaDistrict}")
            }
        }
        drawStaticText(canvas, metaLine, subPaint, margin, 51f, (contentWidth - 80f).toInt(), Layout.Alignment.ALIGN_CENTER)
        drawStaticText(
            canvas,
            "${exam.title} — ${if (isBangla) "একাডেমিক মার্কশিট" else "Academic Marksheet"} (${student.academicYear})",
            boldPaint,
            margin,
            68f,
            (contentWidth - 80f).toInt(),
            Layout.Alignment.ALIGN_CENTER
        )

        // Optional Student Photo Box (top-right inside header)
        val photoRect = RectF(pageWidth - 86f, 26f, pageWidth - 28f, 84f)
        val bmp = decodeStudentPhoto(student.photoBase64)
        if (bmp != null) {
            runCatching {
                canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), photoRect, null)
                bmp.recycle()
            }
        } else {
            val phStroke = Paint().apply {
                color = Color.parseColor("#94A3B8")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRect(photoRect, phStroke)
        }

        // Student Info Bar
        var y = 96f
        val infoLeft = buildString {
            append(if (isBangla) "শিক্ষার্থী: " else "Student: ")
            append(student.combinedDisplayName())
            append("\n")
            append(if (isBangla) "পিতা: " else "Father: ")
            append(student.fatherNameEn.ifBlank { "—" })
            append("   •   ")
            append(if (isBangla) "মাতা: " else "Mother: ")
            append(student.motherNameEn.ifBlank { "—" })
        }
        val infoRight = buildString {
            append(if (isBangla) "শ্রেণি: " else "Class: ")
            append(ClassLevels.localized(student.classLevel, isBangla))
            append("   •   ")
            append(if (isBangla) "রোল: " else "Roll: ")
            append(student.rollNumber.ifBlank { "—" })
            append("\n")
            append(if (isBangla) "উপস্থিতি: " else "Attendance: ")
            append("${student.daysPresent}/${student.totalSchoolDays} (${student.attendancePercentage()}%)")
        }
        drawStaticText(canvas, infoLeft, cellPaint, margin, y, (contentWidth * 0.56f).toInt())
        drawStaticText(canvas, infoRight, cellPaint, margin + contentWidth * 0.58f, y, (contentWidth * 0.42f).toInt())
        y += 34f

        // Table Header
        val colWidths = if (summary.isFinalExam && publishedExamIds.size > 1) {
            floatArrayOf(180f, 52f, 52f, 56f, 66f, 66f, 66f, 70f, 60f, 60f, 50f)
        } else {
            floatArrayOf(220f, 65f, 65f, 78f, 78f, 92f, 70f, 55f, 55f)
        }
        val headers = if (summary.isFinalExam && publishedExamIds.size > 1) {
            if (isBangla) listOf("বিষয়", "পূর্ণ", "পাস", "সর্বোচ্চ", "১ম", "২য়", "৩য়", "ধারাবাহিক", "সামষ্টিক", "মোট", "গ্রেড")
            else listOf("Subject", "Full", "Pass", "High", "T1", "T2", "T3", "Cont.", "Summ.", "Total", "Grade")
        } else {
            if (isBangla) listOf("বিষয়", "পূর্ণ নম্বর", "পাস নম্বর", "ধারাবাহিক", "সামষ্টিক", "মোট প্রাপ্ত", "শ্রেণি সর্বোচ্চ", "শতাংশ", "গ্রেড")
            else listOf("Subject", "Full", "Pass", "Continuous", "Summative", "Obtained", "Highest", "%", "Grade")
        }

        val thPaint = Paint().apply { color = Color.parseColor("#0B6E75") }
        val rowBorderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val rowHeight = 23f
        canvas.drawRect(margin, y, margin + colWidths.sum(), y + rowHeight, thPaint)
        var x = margin
        headers.forEachIndexed { idx, h ->
            drawStaticText(
                canvas,
                h,
                headerCellPaint,
                x + 4f,
                y + 5f,
                (colWidths[idx] - 8f).toInt(),
                if (idx == 0) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
            )
            x += colWidths[idx]
        }
        y += rowHeight

        // Subject Rows (only marks for the published exam)
        val altPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
        summary.subjectEvaluations.take(12).forEachIndexed { rIdx, ev ->
            val rowRectTop = y
            if (rIdx % 2 == 1) {
                canvas.drawRect(margin, rowRectTop, margin + colWidths.sum(), rowRectTop + rowHeight, altPaint)
            }
            canvas.drawRect(margin, rowRectTop, margin + colWidths.sum(), rowRectTop + rowHeight, rowBorderPaint)

            val combinedRow = combined.subjectRows.firstOrNull {
                it.subjectName.equals(ev.spec.subjectName, ignoreCase = true)
            }
            val pctVal = ev.obtained?.let {
                ((it / ev.spec.fullMarks.coerceAtLeast(1L).toDouble()) * 100.0).toInt().toString() + "%"
            } ?: "—"

            val cells = if (summary.isFinalExam && publishedExamIds.size > 1) {
                fun termLabel(termId: String, tbTotal: Double?, isAbs: Boolean): String = when {
                    termId !in publishedExamIds -> "—"
                    isAbs -> "ABS"
                    tbTotal != null -> ExamResultCalculator.formatMark(tbTotal)
                    else -> "—"
                }
                listOf(
                    ev.spec.subjectName,
                    ev.spec.fullMarks.toString(),
                    ev.effectivePassMarks.toString(),
                    if (ev.highestInClass > 0.0) ExamResultCalculator.formatMark(ev.highestInClass) else "—",
                    termLabel(normalizedConfigs[0].examId, combinedRow?.term1?.total, combinedRow?.term1?.isAbsent == true),
                    termLabel(normalizedConfigs[1].examId, combinedRow?.term2?.total, combinedRow?.term2?.isAbsent == true),
                    termLabel(normalizedConfigs[2].examId, combinedRow?.term3?.total, combinedRow?.term3?.isAbsent == true),
                    if (ev.continuousAbsent) "ABS" else ev.continuous?.let { ExamResultCalculator.formatMark(it) } ?: "—",
                    if (ev.summativeAbsent) "ABS" else ev.summative?.let { ExamResultCalculator.formatMark(it) } ?: "—",
                    if (ev.isAbsent) "ABS" else ev.obtained?.let { ExamResultCalculator.formatMark(it) } ?: "—",
                    ev.letterGrade
                )
            } else {
                listOf(
                    ev.spec.subjectName,
                    ev.spec.fullMarks.toString(),
                    ev.effectivePassMarks.toString(),
                    if (ev.continuousAbsent) "ABS" else ev.continuous?.let { ExamResultCalculator.formatMark(it) } ?: "—",
                    if (ev.summativeAbsent) "ABS" else ev.summative?.let { ExamResultCalculator.formatMark(it) } ?: "—",
                    if (ev.isAbsent) "ABS" else ev.obtained?.let { ExamResultCalculator.formatMark(it) } ?: "—",
                    if (ev.highestInClass > 0.0) ExamResultCalculator.formatMark(ev.highestInClass) else "—",
                    pctVal,
                    ev.letterGrade
                )
            }

            x = margin
            cells.forEachIndexed { idx, txt ->
                drawStaticText(
                    canvas,
                    txt,
                    cellPaint,
                    x + 4f,
                    rowRectTop + 5f,
                    (colWidths[idx] - 8f).toInt(),
                    if (idx == 0) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
                )
                x += colWidths[idx]
            }
            y += rowHeight
        }

        // Totals Summary Box
        y += 10f
        val summaryBoxPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
        canvas.drawRect(margin, y, margin + colWidths.sum(), y + 40f, summaryBoxPaint)
        canvas.drawRect(margin, y, margin + colWidths.sum(), y + 40f, rowBorderPaint)

        val statusStr = when (summary.outcome) {
            ExamPassOutcome.PASS -> if (isBangla) "উত্তীর্ণ (PASS)" else "PASSED"
            ExamPassOutcome.FAIL -> if (isBangla) "অকৃতকার্য (FAIL)" else "FAILED"
            ExamPassOutcome.PENDING -> if (isBangla) "প্রক্রিয়াধীন" else "PENDING"
        }
        val meritStr = if (meritRank != null) {
            val outOf = totalClassStudents?.let { " / $it" }.orEmpty()
            if (isBangla) "মেধাক্রম: ${ExamResultCalculator.ordinal(meritRank)}$outOf"
            else "Merit Position: ${ExamResultCalculator.ordinal(meritRank)}$outOf"
        } else ""

        val totalsLine = buildString {
            append(if (isBangla) "মোট নম্বর: " else "Total Obtained: ")
            append("${ExamResultCalculator.formatMark(summary.totalObtained)} / ${summary.configuredFullMarks}")
            append(" (${summary.percentage}%)   •   ")
            append("GPA: ${ExamResultCalculator.formatGpa(summary.gpa)}   •   ")
            append(if (isBangla) "ফলাফল: " else "Outcome: ")
            append(statusStr)
            if (meritStr.isNotBlank()) append("   •   $meritStr")
        }
        drawStaticText(canvas, totalsLine, boldPaint, margin + 10f, y + 12f, (colWidths.sum() - 20f).toInt())

        // Signatures at bottom
        val sigY = pageHeight - 54f
        val classTeacher = schoolProfile.classTeacherFor(student.classLevel).ifBlank {
            if (isBangla) "শ্রেণি শিক্ষক" else "Class Teacher"
        }
        val headTeacher = schoolProfile.headTeacherName.ifBlank {
            if (isBangla) "প্রধান শিক্ষক" else "Head Teacher"
        }
        val sigLinePaint = Paint().apply {
            color = Color.parseColor("#475569")
            strokeWidth = 1f
        }
        canvas.drawLine(margin, sigY, margin + 190f, sigY, sigLinePaint)
        canvas.drawLine(pageWidth - margin - 190f, sigY, pageWidth - margin, sigY, sigLinePaint)

        drawStaticText(
            canvas,
            "${if (isBangla) "শ্রেণি শিক্ষক" else "Class Teacher"}: $classTeacher",
            subPaint,
            margin,
            sigY + 4f,
            190
        )
        drawStaticText(
            canvas,
            "${if (isBangla) "প্রধান শিক্ষক" else "Head Teacher"}: $headTeacher",
            subPaint,
            pageWidth - margin - 190f,
            sigY + 4f,
            190,
            Layout.Alignment.ALIGN_OPPOSITE
        )

        pdf.finishPage(page)

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val cleanName = student.primaryName().replace(Regex("[^a-zA-Z0-9\\u0980-\\u09FF]+"), "_").take(24)
        val fileName = "Marksheet_${cleanName}_${exam.examId}_${student.academicYear}.pdf"
        val outFile = File(exportsDir, fileName)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    fun sharePdfFile(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
