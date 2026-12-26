package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.CustomFieldDef
import com.example.data.model.StudentRecord
import com.example.data.model.StudentsCsvExporter
import com.example.data.model.SubjectDefinition
import com.example.data.model.TeacherProfile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportTargetFormat(
    val title: String,
    val subtitle: String,
    val mimeType: String,
    val extension: String
) {
    PDF(
        title = "PDF Document (.pdf)",
        subtitle = "Official printable A4 school report",
        mimeType = "application/pdf",
        extension = "pdf"
    ),
    GOOGLE_SHEETS(
        title = "Google Sheets / Excel (.csv)",
        subtitle = "Spreadsheet with all fixed, yearly, subject & custom fields",
        mimeType = "text/csv",
        extension = "csv"
    ),
    MICROSOFT_WORD(
        title = "Microsoft Word (.docx)",
        subtitle = "Editable Word document with formatted entries & comments",
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        extension = "docx"
    ),
    WHATSAPP(
        title = "WhatsApp / Messaging Share",
        subtitle = "Instant formatted summary for parents or headteacher",
        mimeType = "text/plain",
        extension = "txt"
    )
}

data class DynamicFieldExportEntry(
    val group: String,
    val label: String,
    val value: String,
    val comment: String
)

object ReportExporter {

    fun extractStudentEntries(
        s: StudentRecord,
        subjects: List<SubjectDefinition>,
        customFields: List<CustomFieldDef>
    ): List<DynamicFieldExportEntry> {
        val entries = mutableListOf<DynamicFieldExportEntry>()

        // Fixed Core Fields
        if (s.uniqueStudentId.isNotBlank()) {
            entries += DynamicFieldExportEntry("Fixed", "Unique Student ID", s.uniqueStudentId, "")
        }
        entries += DynamicFieldExportEntry("Fixed", "Student Name (EN)", s.studentNameEn.ifBlank { "—" }, s.noteForKey("fixed_name_en"))
        entries += DynamicFieldExportEntry("Fixed", "Student Name (BN)", s.studentNameBn.ifBlank { "—" }, s.noteForKey("fixed_name_bn"))
        entries += DynamicFieldExportEntry("Fixed", "Father's Name", s.fatherNameEn.ifBlank { "—" }, s.noteForKey("fixed_father"))
        entries += DynamicFieldExportEntry("Fixed", "Mother's Name", s.motherNameEn.ifBlank { "—" }, s.noteForKey("fixed_mother"))
        entries += DynamicFieldExportEntry("Fixed", "Date of Birth", s.dateOfBirth.ifBlank { "—" }, s.noteForKey("fixed_dob"))
        entries += DynamicFieldExportEntry("Fixed", "Phone Number", s.guardianPhone.ifBlank { "—" }, s.noteForKey("fixed_phone"))
        entries += DynamicFieldExportEntry("Fixed", "Address", s.effectiveAddress().ifBlank { "—" }, s.noteForKey("fixed_address"))

        // Yearly Fields
        entries += DynamicFieldExportEntry("Yearly", "Academic Year", s.academicYear.toString(), s.noteForKey("yearly_year"))
        entries += DynamicFieldExportEntry("Yearly", "Class Name", s.classLevel.ifBlank { "—" }, s.noteForKey("yearly_class"))
        entries += DynamicFieldExportEntry("Yearly", "Roll Number", s.rollNumber.ifBlank { "—" }, s.noteForKey("yearly_roll"))
        entries += DynamicFieldExportEntry(
            "Yearly",
            "Attendance",
            if (s.totalSchoolDays > 0) "${s.daysPresent}/${s.totalSchoolDays} (${s.attendancePercentage()}%)" else "—",
            s.noteForKey("yearly_attendance")
        )
        entries += DynamicFieldExportEntry("Yearly", "Promotion Status", s.promotionStatus.ifBlank { "—" }, s.noteForKey("yearly_promotion"))

        // Subject Fields (matching class or with entered values)
        subjects.forEach { subject ->
            val hasAnyValue = subject.fields.any { s.subjectValue(subject.id, it.fieldId).isNotBlank() }
            if (subject.appliesToClass(s.classLevel) || hasAnyValue) {
                subject.fields.forEach { field ->
                    val valStr = s.subjectValue(subject.id, field.fieldId).ifBlank { "—" }
                    val noteKey = "sf_${subject.id}__${field.fieldId}"
                    entries += DynamicFieldExportEntry(
                        group = subject.name,
                        label = field.label,
                        value = valStr,
                        comment = s.noteForKey(noteKey)
                    )
                }
            }
        }

        // Flexible Custom Category Fields
        customFields.forEach { cf ->
            val valStr = s.customValue(cf.id).ifBlank { "—" }
            entries += DynamicFieldExportEntry(
                group = cf.category,
                label = cf.label,
                value = valStr,
                comment = s.noteForKey("cf_${cf.id}")
            )
        }

        return entries
    }

    fun buildRegisterPdfBytes(
        students: List<StudentRecord>,
        teacherProfile: TeacherProfile?,
        year: Int,
        subjects: List<SubjectDefinition> = emptyList(),
        customFields: List<CustomFieldDef> = emptyList()
    ): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f

        val titlePaint = Paint().apply {
            color = Color.rgb(0, 106, 78)
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(70, 75, 72)
            textSize = 9.5f
            isAntiAlias = true
        }
        val headerPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(30, 32, 30)
            textSize = 9f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(200, 206, 202)
            strokeWidth = 0.8f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 44f

        fun drawHeader() {
            val school = teacherProfile?.schoolName?.ifBlank { "Govt. Primary School Register" }
                ?: "Govt. Primary School Register"
            canvas.drawText("$school — $year Register", margin, y, titlePaint)
            y += 16f
            val teacherLine = buildString {
                append("Teacher: ${teacherProfile?.teacherName?.ifBlank { "—" } ?: "—"}")
                if (!teacherProfile?.displaySchoolCode.isNullOrBlank()) append("  |  Code: ${teacherProfile?.displaySchoolCode}")
                if (!teacherProfile?.emisCode.isNullOrBlank()) append("  |  EMIS: ${teacherProfile?.emisCode}")
                append("  |  Students: ${students.size}  |  Subjects: ${subjects.size}")
            }
            canvas.drawText(teacherLine, margin, y, subtitlePaint)
            y += 14f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f
            canvas.drawText("Roll", margin, y, headerPaint)
            canvas.drawText("Student Name", margin + 36f, y, headerPaint)
            canvas.drawText("Class", margin + 185f, y, headerPaint)
            canvas.drawText("Phone", margin + 255f, y, headerPaint)
            canvas.drawText("Att%", margin + 350f, y, headerPaint)
            canvas.drawText("Perf%", margin + 395f, y, headerPaint)
            canvas.drawText("Fields", margin + 455f, y, headerPaint)
            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f
        }

        drawHeader()

        if (students.isEmpty()) {
            canvas.drawText("No student records available for $year.", margin, y, bodyPaint)
        } else {
            students.forEach { s ->
                if (y > pageHeight - 48f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = 44f
                    drawHeader()
                }
                val (filled, total) = s.filledFieldProgress(customFields, subjects)
                canvas.drawText(s.rollNumber.take(6), margin, y, bodyPaint)
                canvas.drawText(s.primaryName().take(25), margin + 36f, y, bodyPaint)
                canvas.drawText(s.classLevel.take(11), margin + 185f, y, bodyPaint)
                canvas.drawText(s.guardianPhone.ifBlank { "—" }.take(14), margin + 255f, y, bodyPaint)
                canvas.drawText("${s.attendancePercentage()}%", margin + 350f, y, bodyPaint)
                canvas.drawText("${s.overallPerformanceScore(subjects)}%", margin + 395f, y, bodyPaint)
                canvas.drawText("$filled/$total", margin + 455f, y, bodyPaint)
                y += 16f
            }
        }

        doc.finishPage(page)
        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    private fun sanitizeFileSegment(raw: String, fallback: String): String =
        raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .trim('_')
            .take(42)
            .ifBlank { fallback }

    fun sanitizeUnicodeFileName(fileName: String): String =
        fileName.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .trim('_')
            .ifBlank { "export_report.pdf" }

    fun buildMarksheetShareFileName(
        student: StudentRecord,
        exam: com.example.data.model.ExamTermConfig,
        strings: com.example.ui.i18n.AppStrings,
        ext: String = "pdf"
    ): String {
        val namePart = sanitizeFileSegment(student.primaryName(), "Student")
        val classPart = sanitizeFileSegment(strings.localizeClass(student.classLevel), "Class")
        val rollPart = sanitizeFileSegment(student.rollNumber, "0")
        val examPart = sanitizeFileSegment(strings.localizeExamTitle(exam), exam.examId)
        return "${namePart}_${classPart}_Roll_${rollPart}_${examPart}.${ext.trimStart('.')}"
    }

    fun buildStudentCvFileName(
        student: StudentRecord,
        strings: com.example.ui.i18n.AppStrings? = null,
        ext: String = "pdf"
    ): String {
        val namePart = sanitizeFileSegment(student.primaryName(), "Student")
        val classPart = sanitizeFileSegment(strings?.localizeClass(student.classLevel) ?: student.classLevel, "Class")
        val rollPart = sanitizeFileSegment(student.rollNumber, "0")
        return "${namePart}_${classPart}_Roll_${rollPart}_Profile_CV.${ext.trimStart('.')}"
    }

    private fun drawStudentPhotoBox(
        canvas: android.graphics.Canvas,
        photoBytes: ByteArray?,
        rect: RectF,
        borderPaint: Paint,
        bgPaint: Paint,
        placeholderPaint: android.text.TextPaint,
        scale: Float = 1f
    ) {
        canvas.drawRoundRect(rect, 5f * scale, 5f * scale, bgPaint)
        var drawn = false
        if (photoBytes != null && photoBytes.isNotEmpty()) {
            val bmp = runCatching {
                BitmapFactory.decodeByteArray(photoBytes, 0, photoBytes.size)
            }.getOrNull()
            if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                val targetRatio = rect.width() / rect.height()
                val bmpRatio = bmp.width.toFloat() / bmp.height.toFloat()
                val srcRect = if (bmpRatio > targetRatio) {
                    val desiredW = (bmp.height * targetRatio).toInt().coerceIn(1, bmp.width)
                    val left = ((bmp.width - desiredW) / 2).coerceAtLeast(0)
                    Rect(left, 0, left + desiredW, bmp.height)
                } else {
                    val desiredH = (bmp.width / targetRatio).toInt().coerceIn(1, bmp.height)
                    val top = ((bmp.height - desiredH) / 4).coerceAtLeast(0)
                    Rect(0, top, bmp.width, top + desiredH)
                }
                canvas.save()
                val clipPath = android.graphics.Path().apply {
                    addRoundRect(rect, 5f * scale, 5f * scale, android.graphics.Path.Direction.CW)
                }
                canvas.clipPath(clipPath)
                canvas.drawBitmap(bmp, srcRect, rect, Paint(Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
                bmp.recycle()
                drawn = true
            }
        }
        if (!drawn) {
            drawTextInCell(
                canvas = canvas,
                text = "Student\nPhoto",
                x = rect.left + 6f * scale,
                yTop = rect.centerY() - 14f * scale,
                width = rect.width() - 12f * scale,
                paint = placeholderPaint,
                alignment = android.text.Layout.Alignment.ALIGN_CENTER
            )
        }
        canvas.drawRoundRect(rect, 5f * scale, 5f * scale, borderPaint)
    }

    fun buildStudentPdfBytes(
        student: StudentRecord,
        teacherProfile: TeacherProfile?,
        subjects: List<SubjectDefinition> = emptyList(),
        customFields: List<CustomFieldDef> = emptyList(),
        studentPhotoBytes: ByteArray? = null,
        examConfigs: List<com.example.data.model.ExamTermConfig> = com.example.data.model.ExamDefaults.defaultThreeExams(),
        allStudents: List<StudentRecord> = emptyList(),
        strings: com.example.ui.i18n.AppStrings? = null,
        attendanceLogs: List<com.example.data.model.AttendanceLog> = emptyList(),
        historyRecords: List<StudentRecord> = emptyList()
    ): ByteArray {
        val doc = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 32f
            val contentWidth = pageWidth - margin * 2f
            val bottomLimit = pageHeight - 40f

            val schoolTitlePaint = android.text.TextPaint().apply {
                color = Color.WHITE
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val schoolSubPaint = android.text.TextPaint().apply {
                color = Color.rgb(220, 245, 235)
                textSize = 9.5f
                isAntiAlias = true
            }
            val namePaint = android.text.TextPaint().apply {
                color = Color.rgb(0, 78, 56)
                textSize = 15.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val sectionTitlePaint = android.text.TextPaint().apply {
                color = Color.rgb(0, 106, 78)
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val labelPaint = android.text.TextPaint().apply {
                color = Color.rgb(55, 62, 58)
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val valuePaint = android.text.TextPaint().apply {
                color = Color.rgb(20, 24, 22)
                textSize = 9f
                isAntiAlias = true
            }
            val notePaint = android.text.TextPaint().apply {
                color = Color.rgb(130, 88, 0)
                textSize = 8.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                isAntiAlias = true
            }
            val footerPaint = android.text.TextPaint().apply {
                color = Color.rgb(120, 128, 124)
                textSize = 8f
                isAntiAlias = true
            }
            val placeholderPaint = android.text.TextPaint().apply {
                color = Color.rgb(120, 130, 125)
                textSize = 9f
                isAntiAlias = true
            }
            val bannerBg = Paint().apply {
                color = Color.rgb(0, 106, 78)
                style = Paint.Style.FILL
            }
            val softBg = Paint().apply {
                color = Color.rgb(242, 248, 245)
                style = Paint.Style.FILL
            }
            val chipBg = Paint().apply {
                color = Color.rgb(224, 240, 233)
                style = Paint.Style.FILL
            }
            val warnBg = Paint().apply {
                color = Color.rgb(253, 236, 236)
                style = Paint.Style.FILL
            }
            val barTrackPaint = Paint().apply {
                color = Color.rgb(228, 235, 231)
                style = Paint.Style.FILL
            }
            val barPrimaryPaint = Paint().apply {
                color = Color.rgb(0, 128, 92)
                style = Paint.Style.FILL
            }
            val barComparePaint = Paint().apply {
                color = Color.rgb(120, 144, 156)
                style = Paint.Style.FILL
            }
            val borderPaint = Paint().apply {
                color = Color.rgb(175, 190, 182)
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            val dividerPaint = Paint().apply {
                color = Color.rgb(212, 222, 217)
                strokeWidth = 0.8f
            }

            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = 24f

            fun drawFooter() {
                canvas.drawLine(margin, pageHeight - 28f, pageWidth - margin, pageHeight - 28f, dividerPaint)
                drawTextInCell(
                    canvas,
                    "${student.combinedDisplayName()} • ID: ${student.uniqueStudentId.ifBlank { "—" }} • Full 4-Tab Profile (Page $pageNum)",
                    margin,
                    pageHeight - 23f,
                    contentWidth,
                    footerPaint,
                    android.text.Layout.Alignment.ALIGN_CENTER
                )
            }

            fun nextPage(windowTitle: String) {
                drawFooter()
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                drawTextInCell(canvas, "${student.primaryName()} — $windowTitle (Page $pageNum)", margin, 24f, contentWidth, sectionTitlePaint)
                canvas.drawLine(margin, 41f, pageWidth - margin, 41f, dividerPaint)
                y = 50f
            }

            fun ensureSpace(neededHeight: Float, windowTitle: String) {
                if (y + neededHeight > bottomLimit) {
                    nextPage(windowTitle)
                }
            }

            fun drawProgressBarRow(label: String, pct: Int, subtitle: String = "", comparePct: Int? = null) {
                val cleanPct = pct.coerceIn(0, 100)
                val barX = margin + 158f
                val barW = contentWidth - 220f
                drawTextInCell(canvas, label.take(28), margin + 4f, y + 1f, 150f, labelPaint)
                canvas.drawRoundRect(RectF(barX, y + 2f, barX + barW, y + 10f), 4f, 4f, barTrackPaint)
                if (cleanPct > 0) {
                    val fillW = (barW * (cleanPct / 100f)).coerceAtLeast(4f)
                    canvas.drawRoundRect(RectF(barX, y + 2f, barX + fillW, y + 10f), 4f, 4f, barPrimaryPaint)
                }
                if (comparePct != null) {
                    val cPct = comparePct.coerceIn(0, 100)
                    canvas.drawRoundRect(RectF(barX, y + 12f, barX + barW, y + 16f), 2f, 2f, barTrackPaint)
                    if (cPct > 0) {
                        val cFillW = (barW * (cPct / 100f)).coerceAtLeast(3f)
                        canvas.drawRoundRect(RectF(barX, y + 12f, barX + cFillW, y + 16f), 2f, 2f, barComparePaint)
                    }
                }
                val rightTxt = if (subtitle.isNotBlank()) "$cleanPct% ($subtitle)" else "$cleanPct%"
                drawTextInCell(canvas, rightTxt, barX + barW + 6f, y, 56f, valuePaint)
                y += if (comparePct != null) 21f else 15f
            }

            canvas.drawColor(Color.WHITE)

            // 1. CV TOP HEADER BANNER
            val schoolName = teacherProfile?.schoolName?.ifBlank { "Govt. Primary School" } ?: "Govt. Primary School"
            val bannerRect = RectF(margin, 24f, pageWidth - margin, 74f)
            canvas.drawRoundRect(bannerRect, 8f, 8f, bannerBg)
            drawTextInCell(
                canvas,
                schoolName,
                margin + 14f,
                32f,
                contentWidth - 28f,
                schoolTitlePaint,
                android.text.Layout.Alignment.ALIGN_CENTER
            )
            val idBadgeHeader = if (student.uniqueStudentId.isNotBlank()) "ID: ${student.uniqueStudentId}  •  " else ""
            drawTextInCell(
                canvas,
                "COMPLETE STUDENT PROFILE (ALL 4 WINDOWS)  •  ${idBadgeHeader}Year ${student.academicYear}",
                margin + 14f,
                52f,
                contentWidth - 28f,
                schoolSubPaint,
                android.text.Layout.Alignment.ALIGN_CENTER
            )

            y = 84f

            // 2. IDENTITY & PHOTO BLOCK
            val photoW = 90f
            val photoH = 120f
            val leftColW = contentWidth - photoW - 22f
            val photoRect = RectF(pageWidth - margin - photoW - 8f, y + 8f, pageWidth - margin - 8f, y + 8f + photoH)

            val brn = com.example.data.model.GovtPortalHelper.resolveFieldValue(
                student,
                com.example.data.model.GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_brn" },
                customFields
            )
            val gender = com.example.data.model.GovtPortalHelper.resolveFieldValue(
                student,
                com.example.data.model.GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_gender" },
                customFields
            )
            val religion = com.example.data.model.GovtPortalHelper.resolveFieldValue(
                student,
                com.example.data.model.GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_religion" },
                customFields
            )
            val bloodGroup = com.example.data.model.GovtPortalHelper.resolveFieldValue(
                student,
                com.example.data.model.GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_blood_group" },
                customFields
            )
            val fatherNid = com.example.data.model.GovtPortalHelper.resolveFieldValue(
                student,
                com.example.data.model.GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_father_nid" },
                customFields
            )
            val motherNid = com.example.data.model.GovtPortalHelper.resolveFieldValue(
                student,
                com.example.data.model.GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_mother_nid" },
                customFields
            )
            val mfsNo = com.example.data.model.GovtPortalHelper.resolveFieldValue(
                student,
                com.example.data.model.GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_mfs_number" },
                customFields
            )
            val mfsProvider = com.example.data.model.GovtPortalHelper.resolveFieldValue(
                student,
                com.example.data.model.GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_mfs_provider" },
                customFields
            )
            val cubPack = com.example.data.model.GovtPortalHelper.resolveFieldValue(
                student,
                com.example.data.model.GovtPortalHelper.PRESET_FIELDS.first { it.id == "cf_govt_cub_pack" },
                customFields
            )

            val cvInfoLines = buildList {
                if (student.uniqueStudentId.isNotBlank()) add("Unique ID" to student.uniqueStudentId)
                add("Class & Roll" to "${strings?.localizeClass(student.classLevel) ?: student.classLevel}  •  Roll ${student.rollNumber.ifBlank { "—" }}")
                add("Father's Name" to student.fatherNameEn.ifBlank { "—" } + if (fatherNid.isNotBlank()) " (NID: $fatherNid)" else "")
                add("Mother's Name" to student.motherNameEn.ifBlank { "—" } + if (motherNid.isNotBlank()) " (NID: $motherNid)" else "")
                add("Guardian Phone" to student.guardianPhone.ifBlank { "—" })
                add("Date of Birth" to student.dateOfBirth.ifBlank { "—" })
                add("Online BRN (17)" to brn.ifBlank { "—" })
                add("Address" to student.effectiveAddress().ifBlank { "—" })
                if (gender.isNotBlank() || religion.isNotBlank() || bloodGroup.isNotBlank()) {
                    val gStr = listOfNotNull(
                        gender.takeIf { it.isNotBlank() },
                        religion.takeIf { it.isNotBlank() },
                        bloodGroup.takeIf { it.isNotBlank() }?.let { "Blood: $it" }
                    ).joinToString(" • ")
                    add("Stipend/Cub Info" to gStr)
                }
                if (mfsNo.isNotBlank() || cubPack.isNotBlank()) {
                    val pStr = buildString {
                        if (mfsNo.isNotBlank()) append("MFS: $mfsNo${if (mfsProvider.isNotBlank()) " ($mfsProvider)" else ""}")
                        if (cubPack.isNotBlank()) {
                            if (isNotEmpty()) append("  |  ")
                            append("Cub: $cubPack")
                        }
                    }
                    add("Portal Account" to pStr)
                }
            }

            val infoBlockH = maxOf(photoH + 18f, 34f + cvInfoLines.size * 15f + 12f)
            val identityBox = RectF(margin, y, pageWidth - margin, y + infoBlockH)
            canvas.drawRoundRect(identityBox, 8f, 8f, softBg)
            canvas.drawRoundRect(identityBox, 8f, 8f, borderPaint)
            drawStudentPhotoBox(canvas, studentPhotoBytes, photoRect, borderPaint, chipBg, placeholderPaint)

            var iy = y + 10f
            drawTextInCell(canvas, student.combinedDisplayName(), margin + 12f, iy, leftColW, namePaint)
            iy += 21f
            cvInfoLines.forEach { (k, v) ->
                drawTextInCell(canvas, "$k:", margin + 12f, iy, 96f, labelPaint)
                drawTextInCell(canvas, v, margin + 110f, iy, leftColW - 102f, valuePaint)
                iy += 15f
            }
            y += infoBlockH + 10f

            // Compute shared Analytics (Scout, Coaching, Benchmark, Lifelong Portfolio)
            val isBn = strings?.language == com.example.ui.i18n.AppLanguage.BN
            val normalizedExams = com.example.data.model.ExamDefaults.ensureThreeExams(examConfigs)
            val matchingSubjects = subjects.filter { sub ->
                sub.appliesToClass(student.classLevel) ||
                    sub.fields.any { student.subjectValue(sub.id, it.fieldId).isNotBlank() }
            }
            val peers = allStudents.filter { it.classLevel == student.classLevel }.ifEmpty { listOf(student) }
            val baseline = com.example.data.model.CarryForwardBaseline.decodeOrNull(
                student.customValues[com.example.data.model.CarryForwardBaseline.CUSTOM_VALUE_KEY]
            )
            val rawProfile = com.example.data.model.StudentCoachingAnalytics.buildStudentProfile(
                student = student,
                classPeers = peers,
                subjects = matchingSubjects,
                examConfigs = normalizedExams,
                isBangla = isBn
            )
            val coachingProfile = com.example.data.model.LifelongPortfolioEngine.applyBaselineIfCurrentYearEmpty(
                profile = rawProfile,
                baseline = baseline,
                isBangla = isBn
            )
            val classBenchmark = com.example.data.model.FmScoutEngine.buildAnonymizedBenchmark(
                classLevel = student.classLevel,
                classPeers = peers,
                subjects = matchingSubjects,
                allExams = normalizedExams,
                onlyPublishedExams = false,
                isBangla = isBn
            )
            val fmMetrics = com.example.data.model.FmScoutEngine.buildScoutMetrics(
                profile = coachingProfile,
                allExams = normalizedExams,
                benchmark = classBenchmark,
                attendanceLogs = attendanceLogs,
                guardianMode = false
            )
            val lifelongPortfolio = com.example.data.model.LifelongPortfolioEngine.buildPortfolio(
                currentStudent = student,
                historyRecords = historyRecords,
                subjects = matchingSubjects,
                examConfigs = normalizedExams,
                isBangla = isBn,
                guardianMode = false
            )

            // ── WINDOW 1: SCOUT & OVERVIEW ──
            val attPct = student.attendancePercentage()
            val attText = if (student.totalSchoolDays > 0) "${student.daysPresent}/${student.totalSchoolDays} days ($attPct%)" else "Not Recorded"
            val statStripH = if (student.overviewComment().isNotBlank()) 44f else 28f
            ensureSpace(statStripH + 20f, "Scout & Overview")
            val statRect = RectF(margin, y, pageWidth - margin, y + statStripH)
            canvas.drawRoundRect(statRect, 6f, 6f, chipBg)
            canvas.drawRoundRect(statRect, 6f, 6f, borderPaint)
            drawTextInCell(
                canvas,
                "Attendance: $attText   |   Score: ${coachingProfile.overallPct}%   |   Form: ${coachingProfile.formTier.localized(isBn)}   |   Status: ${student.promotionStatus.ifBlank { "Studying" }}",
                margin + 10f,
                y + 7f,
                contentWidth - 20f,
                labelPaint
            )
            if (student.overviewComment().isNotBlank()) {
                drawTextInCell(
                    canvas,
                    "Teacher Comment: ${student.overviewComment()}",
                    margin + 10f,
                    y + 23f,
                    contentWidth - 20f,
                    notePaint
                )
            }
            y += statStripH + 12f

            ensureSpace(130f, "1. Scout Summary")
            drawTextInCell(canvas, "1. Scout Shield & 5-Metric Evaluation", margin, y, contentWidth, sectionTitlePaint)
            y += 16f
            val percLine = fmMetrics.percentile?.let { p ->
                "  |  Class Avg: ${p.classAvgPct}% (Top ${p.topPercent}%, z=${String.format(java.util.Locale.US, "%.2f", p.zScore)})"
            }.orEmpty()
            drawTextInCell(
                canvas,
                "OVR Rating: ${fmMetrics.ovr}/99   |   Potential: ${fmMetrics.potentialStars}/5.0   |   Profile: ${fmMetrics.archetype.title(isBn)}$percLine",
                margin + 4f,
                y,
                contentWidth - 8f,
                labelPaint
            )
            y += 15f
            val pillsSummary = fmMetrics.formPills.joinToString("  •  ") { pill ->
                val valStr = pill.percentage?.let { "$it%" } ?: "—"
                "${if (isBn) pill.termShortBn else pill.termShortEn}: $valStr"
            }
            if (pillsSummary.isNotBlank()) {
                drawTextInCell(canvas, "Term Form: $pillsSummary", margin + 4f, y, contentWidth - 8f, valuePaint)
                y += 14f
            }
            coachingProfile.scorecard5Metrics.forEachIndexed { idx, (lbl, pct) ->
                ensureSpace(22f, "1. Scout Scorecard")
                val classCmp = classBenchmark.scorecard5ClassAvg.getOrNull(idx)?.second
                drawProgressBarRow(
                    label = lbl,
                    pct = pct,
                    subtitle = if (classCmp != null) "Cls $classCmp%" else "",
                    comparePct = classCmp
                )
            }
            if (fmMetrics.trophies.isNotEmpty()) {
                ensureSpace(20f, "1. Trophies")
                val trophyLine = fmMetrics.trophies.joinToString("  •  ") { "[${it.tier}] ${it.title(isBn)}" }
                drawTextInCell(canvas, "Badges & Trophies: $trophyLine", margin + 4f, y, contentWidth - 8f, valuePaint)
                y += 15f
            }
            val autoFeedback = coachingProfile.reportCardSummary(isBn)
            if (autoFeedback.isNotBlank()) {
                ensureSpace(34f, "1. Feedback Summary")
                drawTextInCell(canvas, "Summary Evaluation: $autoFeedback", margin + 4f, y, contentWidth - 8f, notePaint)
                y += 28f
            }
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            y += 12f

            // ── WINDOW 2: GRAPHS & VISUAL ANALYTICS ──
            val examRows = normalizedExams.map { ex ->
                val sheet = com.example.data.model.ExamResultCalculator.computeClassResultSheet(
                    exam = ex,
                    classLevel = student.classLevel,
                    allStudentsInYear = peers,
                    allExamConfigs = normalizedExams
                )
                val sSummary = sheet.studentSummaries.firstOrNull { it.student.id == student.id }
                    ?: com.example.data.model.ExamResultCalculator.computeClassResultSheet(
                        exam = ex,
                        classLevel = student.classLevel,
                        allStudentsInYear = listOf(student),
                        allExamConfigs = normalizedExams
                    ).studentSummaries.first()
                ex to sSummary
            }
            ensureSpace(88f, "2. Graphs & Performance Charts")
            drawTextInCell(canvas, "2. Academic Graphs & Term Comparison", margin, y, contentWidth, sectionTitlePaint)
            y += 16f
            examRows.forEach { (ex, sSum) ->
                ensureSpace(24f, "2. Term Progress")
                val exTitle = strings?.localizeExamTitle(ex) ?: ex.title
                val hasVisible = sSum.scoredCount > 0 || sSum.outcome == com.example.data.model.ExamPassOutcome.FAIL
                val fullM = if (sSum.scoredFullMarks > 0L) sSum.scoredFullMarks else sSum.configuredFullMarks
                if (hasVisible) {
                    val meritStr = if (sSum.isFinalExam && sSum.meritPosition != null) {
                        " | Merit ${com.example.data.model.ExamResultCalculator.ordinal(sSum.meritPosition)}"
                    } else ""
                    drawProgressBarRow(
                        label = exTitle,
                        pct = sSum.percentage,
                        subtitle = "${com.example.data.model.ExamResultCalculator.formatMark(sSum.totalObtained)}/$fullM • GPA ${com.example.data.model.ExamResultCalculator.formatGpa(sSum.gpa)}$meritStr"
                    )
                } else {
                    drawTextInCell(canvas, "$exTitle: Not Scored Yet", margin + 4f, y, contentWidth - 8f, valuePaint)
                    y += 14f
                }
            }

            if (coachingProfile.subjectMetrics.isNotEmpty()) {
                ensureSpace(34f, "2. Subject Comparison Graph")
                y += 4f
                drawTextInCell(canvas, "Subject Performance vs. Class Average (Green = Student, Grey = Class Avg)", margin, y, contentWidth, labelPaint)
                y += 14f
                coachingProfile.subjectMetrics.forEach { sm ->
                    ensureSpace(24f, "2. Subject Graph")
                    val splitInfo = buildString {
                        sm.continuousPct?.let { append("C:$it% ") }
                        sm.summativePct?.let { append("S:$it%") }
                    }.trim()
                    drawProgressBarRow(
                        label = sm.subjectName,
                        pct = sm.avgPct,
                        subtitle = splitInfo.ifBlank { sm.latestGrade },
                        comparePct = sm.classAvgPct
                    )
                }
            }
            y += 4f
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            y += 12f

            // ── WINDOW 3: COACHING, TALENTS & LIFELONG PORTFOLIO ──
            ensureSpace(70f, "3. Coaching, Talents & Lifelong Portfolio")
            drawTextInCell(canvas, "3. Action Plan, Co-Curricular Talents & Lifelong Portfolio", margin, y, contentWidth, sectionTitlePaint)
            y += 16f

            val risks = coachingProfile.riskReasons(isBn)
            if (risks.isNotEmpty()) {
                ensureSpace(20f + risks.size * 13f, "3. Risk & Attention Areas")
                val riskBox = RectF(margin, y, pageWidth - margin, y + 14f + risks.size * 13f)
                canvas.drawRoundRect(riskBox, 6f, 6f, warnBg)
                var ry = y + 5f
                risks.forEach { r ->
                    drawTextInCell(canvas, "• $r", margin + 8f, ry, contentWidth - 16f, valuePaint)
                    ry += 13f
                }
                y = riskBox.bottom + 8f
            }

            if (coachingProfile.actionPlan.isNotEmpty()) {
                coachingProfile.actionPlan.forEach { ap ->
                    ensureSpace(28f, "3. Action Plan")
                    drawTextInCell(canvas, "[${ap.audience}] ${ap.title(isBn)}: ${ap.detail(isBn)}", margin + 4f, y, contentWidth - 8f, valuePaint)
                    y += 22f
                }
            }

            val skilledRaw = student.skilledTalents()
            val interestedRaw = student.interestedTalents()
            val skilledLabels = skilledRaw.map { "★ ${com.example.data.model.CoCurricularCatalog.displayLabel(it, isBn)}" }
            val interestedLabels = interestedRaw.map { com.example.data.model.CoCurricularCatalog.displayLabel(it, isBn) }
            val customTalentLabels = student.customTalents().filterNot { it in skilledRaw || it in interestedRaw }
            val allTalentLabels = (skilledLabels + interestedLabels + customTalentLabels).distinct()
            if (allTalentLabels.isNotEmpty()) {
                ensureSpace(24f, "3. Co-Curricular Talents")
                drawTextInCell(canvas, "Co-Curricular Talents & Interests: ${allTalentLabels.joinToString(", ")}", margin + 4f, y, contentWidth - 8f, labelPaint)
                y += 16f
            }

            // Lifelong Portfolio Summary & History
            ensureSpace(44f, "3. Lifelong Career Portfolio")
            val deltaLabel = lifelongPortfolio.yearOverYearDeltaPct?.let { d ->
                "  |  YoY Growth: ${if (d >= 0) "+" else ""}$d%"
            }.orEmpty()
            drawTextInCell(
                canvas,
                "Lifelong Unique ID Portfolio (${lifelongPortfolio.snapshotsAsc.size} year record(s)$deltaLabel)",
                margin + 4f,
                y,
                contentWidth - 8f,
                labelPaint
            )
            y += 14f
            lifelongPortfolio.carriedBaseline?.let { base ->
                ensureSpace(16f, "3. Carried Baseline")
                drawTextInCell(
                    canvas,
                    "Carried Baseline (${base.sourceYear} ${base.sourceClassLevel}): ${base.examAvgPct ?: base.overallPct}% | Strong: ${base.strongSubjects.joinToString(", ").ifBlank { "—" }} | Focus: ${(base.weakSubjects + base.skillGaps).joinToString(", ").ifBlank { "—" }}",
                    margin + 8f,
                    y,
                    contentWidth - 14f,
                    notePaint
                )
                y += 15f
            }
            if (lifelongPortfolio.recurringStrengths.isNotEmpty() || lifelongPortfolio.continuousSkillHighlights.isNotEmpty()) {
                ensureSpace(16f, "3. Consistent Strengths")
                val txt = (lifelongPortfolio.recurringStrengths + lifelongPortfolio.continuousSkillHighlights).distinct().joinToString(", ")
                drawTextInCell(canvas, "Consistent Strengths & Skills: $txt", margin + 8f, y, contentWidth - 14f, valuePaint)
                y += 14f
            }
            if (lifelongPortfolio.resolvedWeaknesses.isNotEmpty()) {
                ensureSpace(16f, "3. Overcome Weaknesses")
                drawTextInCell(canvas, "Overcome Weaknesses: ${lifelongPortfolio.resolvedWeaknesses.joinToString(", ")}", margin + 8f, y, contentWidth - 14f, valuePaint)
                y += 14f
            }
            if (lifelongPortfolio.persistentWeaknesses.isNotEmpty() || lifelongPortfolio.continuousSkillGaps.isNotEmpty()) {
                ensureSpace(16f, "3. Ongoing Support")
                val txt = (lifelongPortfolio.persistentWeaknesses + lifelongPortfolio.continuousSkillGaps).distinct().joinToString(", ")
                drawTextInCell(canvas, "Ongoing Support Areas: $txt", margin + 8f, y, contentWidth - 14f, valuePaint)
                y += 14f
            }
            if (lifelongPortfolio.snapshotsAsc.size >= 2) {
                ensureSpace(20f + lifelongPortfolio.snapshotsAsc.size * 15f, "3. Multi-Year Timeline")
                lifelongPortfolio.snapshotsAsc.forEach { snap ->
                    ensureSpace(18f, "3. Multi-Year Timeline")
                    drawProgressBarRow(
                        label = "${snap.academicYear} (${snap.classLevel})",
                        pct = (snap.examAvgPct ?: snap.overallPct),
                        subtitle = "OVR ${snap.ovrScore} • Att ${snap.attendancePct}%"
                    )
                }
            }
            val voiceNotes = com.example.data.model.VoiceObservationHelper.readObservations(student)
            if (voiceNotes.isNotEmpty()) {
                ensureSpace(18f + voiceNotes.size * 13f, "3. Teacher Observation Log")
                drawTextInCell(canvas, "Teacher Observation Notes:", margin + 4f, y, contentWidth - 8f, labelPaint)
                y += 13f
                voiceNotes.take(6).forEach { obs ->
                    ensureSpace(14f, "3. Teacher Observation Log")
                    val line = if (obs.timestampLabel.isNotBlank()) "[${obs.timestampLabel}] ${obs.text}" else obs.text
                    drawTextInCell(canvas, "• $line", margin + 10f, y, contentWidth - 16f, valuePaint)
                    y += 13f
                }
            }
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            y += 12f

            // ── WINDOW 4: BIO, ATTENDANCE & SUBJECT/CUSTOM RECORDS ──
            val entries = extractStudentEntries(student, subjects, customFields)
                .filter { it.group != "Fixed" }
            ensureSpace(50f, "4. Bio, Attendance & Assessment Details")
            drawTextInCell(canvas, "4. Bio, Attendance & Subject Assessment Records", margin, y, contentWidth, sectionTitlePaint)
            y += 16f
            val safeYear = student.academicYear.toInt().coerceIn(2000, 2100)
            val stipendDone = com.example.data.model.GovtPortalHelper.isSubmitted(student, com.example.data.model.GovtPortalType.STIPEND, safeYear)
            val cubDone = com.example.data.model.GovtPortalHelper.isSubmitted(student, com.example.data.model.GovtPortalType.CUB_SCOUT, safeYear)
            drawTextInCell(
                canvas,
                "Attendance: $attText  |  Stipend Portal: ${if (stipendDone) "Submitted" else "Pending"}  |  Cub Scout Portal: ${if (cubDone) "Submitted" else "Pending"}",
                margin + 4f,
                y,
                contentWidth - 8f,
                valuePaint
            )
            y += 16f

            if (entries.isNotEmpty()) {
                var lastGroup = ""
                entries.forEach { item ->
                    val needed = (if (item.comment.isNotBlank()) 28f else 15f) + (if (item.group != lastGroup) 18f else 0f)
                    ensureSpace(needed, "4. Assessment Records")
                    if (item.group != lastGroup) {
                        lastGroup = item.group
                        drawTextInCell(canvas, item.group, margin, y, contentWidth, labelPaint)
                        y += 14f
                    }
                    drawTextInCell(canvas, "• ${item.label}:", margin + 10f, y, 210f, valuePaint)
                    drawTextInCell(canvas, item.value, margin + 224f, y, contentWidth - 230f, valuePaint)
                    y += 14f
                    if (item.comment.isNotBlank()) {
                        drawTextInCell(canvas, "Note: ${item.comment}", margin + 18f, y, contentWidth - 24f, notePaint)
                        y += 13f
                    }
                }
            }

            drawFooter()
            doc.finishPage(page)
            return ByteArrayOutputStream().use { out ->
                doc.writeTo(out)
                out.toByteArray()
            }
        } finally {
            runCatching { doc.close() }
        }
    }

    fun buildRegisterDocxBytes(
        students: List<StudentRecord>,
        teacherProfile: TeacherProfile?,
        year: Int,
        subjects: List<SubjectDefinition> = emptyList(),
        customFields: List<CustomFieldDef> = emptyList()
    ): ByteArray {
        val bodyXml = buildString {
            val school = xmlEscape(teacherProfile?.schoolName?.ifBlank { "Govt. Primary School Register" } ?: "Govt. Primary School Register")
            val teacher = xmlEscape(teacherProfile?.teacherName?.ifBlank { "Teacher" } ?: "Teacher")
            val codeAndEmis = buildString {
                if (!teacherProfile?.displaySchoolCode.isNullOrBlank()) append("School Code: ${xmlEscape(teacherProfile?.displaySchoolCode.orEmpty())} | ")
                if (!teacherProfile?.emisCode.isNullOrBlank()) append("EMIS: ${xmlEscape(teacherProfile?.emisCode.orEmpty())} | ")
            }
            append(docxParagraph("$school — $year Annual Student Register", bold = true, sizeHalfPts = 32))
            append(docxParagraph("${codeAndEmis}Teacher: $teacher | Total Students: ${students.size} | Subjects: ${subjects.size} | Flexible Fields: ${customFields.size}", bold = false, sizeHalfPts = 20))
            append(docxParagraph("", bold = false, sizeHalfPts = 20))

            students.forEach { s ->
                val (filled, total) = s.filledFieldProgress(customFields, subjects)
                append(
                    docxParagraph(
                        "Roll ${xmlEscape(s.rollNumber)} — ${xmlEscape(s.primaryName())} (${xmlEscape(s.classLevel)}) | Att: ${s.attendancePercentage()}% | Perf: ${s.overallPerformanceScore(subjects)}% | Filled: $filled/$total",
                        bold = true,
                        sizeHalfPts = 22
                    )
                )
                val summaryLine = "Father: ${s.fatherNameEn.ifBlank { "—" }} | Mother: ${s.motherNameEn.ifBlank { "—" }} | Phone: ${s.guardianPhone.ifBlank { "—" }} | Address: ${s.effectiveAddress().ifBlank { "—" }}"
                append(docxParagraph(xmlEscape(summaryLine), bold = false, sizeHalfPts = 18))

                val comments = extractStudentEntries(s, subjects, customFields).filter { it.comment.isNotBlank() }
                if (comments.isNotEmpty()) {
                    val notes = comments.joinToString("; ") { "[${it.group}] ${it.label}: ${it.comment}" }
                    append(docxParagraph("Field Notes: ${xmlEscape(notes)}", bold = false, sizeHalfPts = 18))
                }
            }
        }
        return packageDocx(bodyXml)
    }

    fun buildStudentDocxBytes(
        student: StudentRecord,
        teacherProfile: TeacherProfile?,
        subjects: List<SubjectDefinition> = emptyList(),
        customFields: List<CustomFieldDef> = emptyList()
    ): ByteArray {
        val bodyXml = buildString {
            val school = xmlEscape(teacherProfile?.schoolName?.ifBlank { "Govt. Primary School" } ?: "Govt. Primary School")
            append(docxParagraph("${xmlEscape(student.primaryName())} — Student Record", bold = true, sizeHalfPts = 32))
            append(docxParagraph("$school | ${xmlEscape(student.classLevel)} | Roll ${xmlEscape(student.rollNumber)} | Year ${student.academicYear}", bold = false, sizeHalfPts = 20))
            append(docxParagraph("Overall Performance: ${student.overallPerformanceScore(subjects)}% | Attendance: ${student.attendancePercentage()}%", bold = true, sizeHalfPts = 20))
            append(docxParagraph("", bold = false, sizeHalfPts = 18))

            extractStudentEntries(student, subjects, customFields).forEach { item ->
                append(docxParagraph("[${xmlEscape(item.group)}] ${xmlEscape(item.label)}: ${xmlEscape(item.value)}", bold = true, sizeHalfPts = 20))
                if (item.comment.isNotBlank()) {
                    append(docxParagraph("    Comment/Detail: ${xmlEscape(item.comment)}", bold = false, sizeHalfPts = 18))
                }
            }
        }
        return packageDocx(bodyXml)
    }

    fun buildRegisterWhatsAppText(
        students: List<StudentRecord>,
        teacherProfile: TeacherProfile?,
        year: Int,
        subjects: List<SubjectDefinition> = emptyList()
    ): String {
        val school = teacherProfile?.schoolName?.ifBlank { "Govt. Primary School" } ?: "Govt. Primary School"
        val avgAtt = if (students.any { it.totalSchoolDays > 0 }) {
            students.filter { it.totalSchoolDays > 0 }.map { it.attendancePercentage() }.average().toInt()
        } else 0
        val avgPerf = if (students.isNotEmpty()) {
            students.map { it.overallPerformanceScore(subjects) }.average().toInt()
        } else 0
        val topStudents = students.sortedByDescending { it.overallPerformanceScore(subjects) }.take(5)

        return buildString {
            appendLine("*$school — $year Register Summary*")
            appendLine("Total Enrolled: ${students.size} students")
            appendLine("Average Attendance: $avgAtt%")
            appendLine("Overall Performance Avg: $avgPerf%")
            if (topStudents.isNotEmpty()) {
                appendLine()
                appendLine("*Top Performing Students:*")
                topStudents.forEachIndexed { idx, s ->
                    appendLine("${idx + 1}. ${s.primaryName()} (${s.classLevel}, Roll ${s.rollNumber}) — ${s.overallPerformanceScore(subjects)}%")
                }
            }
        }
    }

    fun buildStudentWhatsAppText(
        student: StudentRecord,
        teacherProfile: TeacherProfile?,
        subjects: List<SubjectDefinition> = emptyList(),
        customFields: List<CustomFieldDef> = emptyList()
    ): String {
        val school = teacherProfile?.schoolName?.ifBlank { "Govt. Primary School" } ?: "Govt. Primary School"
        val entries = extractStudentEntries(student, subjects, customFields)
        val notes = entries.filter { it.comment.isNotBlank() }
        return buildString {
            appendLine("*$school (${student.academicYear})*")
            appendLine("*Student:* ${student.combinedDisplayName()}")
            appendLine("*Class:* ${student.classLevel} | *Roll:* ${student.rollNumber}")
            appendLine("*Father:* ${student.fatherNameEn.ifBlank { "—" }} | *Mother:* ${student.motherNameEn.ifBlank { "—" }}")
            appendLine("*Attendance:* ${student.daysPresent}/${student.totalSchoolDays} (${student.attendancePercentage()}%)")
            appendLine("*Overall Performance:* ${student.overallPerformanceScore(subjects)}% | *Status:* ${student.promotionStatus}")
            val subjectEntries = entries.filter { it.group != "Fixed" && it.group != "Yearly" && it.value != "—" }
            if (subjectEntries.isNotEmpty()) {
                appendLine()
                appendLine("*Recorded Subject & Flexible Fields:*")
                subjectEntries.take(15).forEach {
                    appendLine("• [${it.group}] ${it.label}: ${it.value}")
                }
            }
            if (notes.isNotEmpty()) {
                appendLine()
                appendLine("*Field Comments (${notes.size}):*")
                notes.take(10).forEach {
                    appendLine("• ${it.label}: ${it.comment}")
                }
            }
        }
    }

    fun writeCsvBytes(
        students: List<StudentRecord>,
        subjects: List<SubjectDefinition> = emptyList(),
        customFields: List<CustomFieldDef> = emptyList()
    ): ByteArray = StudentsCsvExporter.exportToCsv(students, subjects, customFields).toByteArray(Charsets.UTF_8)

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
        }
    }

    fun shareFile(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        chooserTitle: String
    ) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, sanitizeUnicodeFileName(fileName))
        FileOutputStream(file).use { it.write(bytes) }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    }

    fun shareWhatsAppText(context: Context, text: String) {
        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage("com.whatsapp")
        }
        try {
            context.startActivity(waIntent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(fallback, "Share Summary via WhatsApp / Messaging"))
        }
    }

    fun sharePlainText(context: Context, text: String, chooserTitle: String = "Share Result") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    // ─────────────────────────── EXAM MARKSHEET & CLASS RESULT EXPORTS ───────────────────────────

    private fun drawTextInCell(
        canvas: android.graphics.Canvas,
        text: String,
        x: Float,
        yTop: Float,
        width: Float,
        paint: android.text.TextPaint,
        alignment: android.text.Layout.Alignment = android.text.Layout.Alignment.ALIGN_NORMAL
    ) {
        val safeWidth = width.toInt().coerceAtLeast(10)
        val layout = android.text.StaticLayout.Builder
            .obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(alignment)
            .setMaxLines(2)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(x, yTop)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun effectiveHeldIdsForExport(
        student: StudentRecord,
        exam: com.example.data.model.ExamTermConfig,
        summary: com.example.data.model.StudentExamResultSummary,
        normalizedExams: List<com.example.data.model.ExamTermConfig>,
        explicitHeldExamIds: Set<String>?
    ): Set<String> {
        if (explicitHeldExamIds != null) return explicitHeldExamIds
        val base = com.example.data.model.ExamResultCalculator.inferStudentHeldExamIds(student, normalizedExams).toMutableSet()
        if (summary.outcome != com.example.data.model.ExamPassOutcome.PENDING ||
            summary.subjectEvaluations.any { it.isMissingInHeldExam }
        ) {
            base += exam.examId
        }
        return base
    }

    private fun renderStudentExamCardOnCanvas(
        canvas: android.graphics.Canvas,
        pageWidth: Float,
        pageHeight: Float,
        student: StudentRecord,
        exam: com.example.data.model.ExamTermConfig,
        summary: com.example.data.model.StudentExamResultSummary,
        examConfigs: List<com.example.data.model.ExamTermConfig>,
        teacherProfile: TeacherProfile?,
        strings: com.example.ui.i18n.AppStrings,
        studentPhotoBytes: ByteArray? = null,
        forceFullThreeTermView: Boolean = true,
        heldExamIds: Set<String>? = null
    ) {
        val scale = pageWidth / 842f
        val margin = 26f * scale
        val contentWidth = pageWidth - margin * 2f
        val normalizedExams = com.example.data.model.ExamDefaults.ensureThreeExams(examConfigs)
        val effectiveHeldIds = effectiveHeldIdsForExport(student, exam, summary, normalizedExams, heldExamIds)
        val combinedTotals = com.example.data.model.ExamResultCalculator.computeCombinedThreeTermTotals(
            student = student,
            examConfigs = normalizedExams,
            activeExamId = exam.examId,
            heldExamIds = effectiveHeldIds
        )

        val schoolPaint = android.text.TextPaint().apply {
            color = Color.rgb(0, 106, 78)
            textSize = 13.5f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val examTitlePaint = android.text.TextPaint().apply {
            color = Color.rgb(18, 22, 20)
            textSize = 15.5f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val metaPaint = android.text.TextPaint().apply {
            color = Color.rgb(55, 62, 58)
            textSize = 10f * scale
            isAntiAlias = true
        }
        val metaBoldPaint = android.text.TextPaint().apply {
            color = Color.rgb(20, 24, 22)
            textSize = 10f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val tableHeaderText = android.text.TextPaint().apply {
            color = Color.WHITE
            textSize = 8.4f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderText = android.text.TextPaint().apply {
            color = Color.rgb(12, 48, 36)
            textSize = 7.8f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cellText = android.text.TextPaint().apply {
            color = Color.rgb(25, 28, 26)
            textSize = 8.4f * scale
            isAntiAlias = true
        }
        val cellBoldText = android.text.TextPaint().apply {
            color = Color.rgb(15, 20, 18)
            textSize = 8.6f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val passPaint = android.text.TextPaint().apply {
            color = Color.rgb(0, 106, 78)
            textSize = 8.4f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val failPaint = android.text.TextPaint().apply {
            color = Color.rgb(186, 26, 26)
            textSize = 8.4f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val borderPaint = Paint().apply {
            color = Color.rgb(175, 185, 180)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f * scale
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(0, 106, 78)
            style = Paint.Style.FILL
        }
        val subHeaderBgPaint = Paint().apply {
            color = Color.rgb(222, 238, 231)
            style = Paint.Style.FILL
        }
        val infoBgPaint = Paint().apply {
            color = Color.rgb(241, 247, 244)
            style = Paint.Style.FILL
        }
        val zebraBgPaint = Paint().apply {
            color = Color.rgb(248, 250, 249)
            style = Paint.Style.FILL
        }
        val totalBgPaint = Paint().apply {
            color = Color.rgb(230, 242, 236)
            style = Paint.Style.FILL
        }

        canvas.drawColor(Color.WHITE)

        var y = 18f * scale
        val schoolName = teacherProfile?.schoolName?.ifBlank { strings.appName } ?: strings.appName

        // 1. TOP CENTER: School Name + Exam Name ONLY (School ID & EMIS intentionally omitted)
        drawTextInCell(
            canvas = canvas,
            text = schoolName,
            x = margin,
            yTop = y,
            width = contentWidth,
            paint = schoolPaint,
            alignment = android.text.Layout.Alignment.ALIGN_CENTER
        )
        y += 17f * scale

        drawTextInCell(
            canvas = canvas,
            text = "${strings.localizeExamTitle(exam)} • ${student.academicYear}",
            x = margin,
            yTop = y,
            width = contentWidth,
            paint = examTitlePaint,
            alignment = android.text.Layout.Alignment.ALIGN_CENTER
        )
        y += 20f * scale

        // 2. INFO + PHOTO BLOCK:
        //    RIGHT = Exact 1.5" x 2" (108 x 144 pt) Student Photo
        //    LEFT  = Clean list of Student Name, Class, Roll, Merit Position
        val photoW = 108f * scale // 1.5 inches (108 pt at 72 dpi)
        val photoH = 144f * scale // 2.0 inches (144 pt at 72 dpi)
        val infoBoxHeight = photoH
        val leftWidth = contentWidth - photoW - 22f * scale
        val infoRect = RectF(margin, y, margin + leftWidth, y + infoBoxHeight)
        canvas.drawRoundRect(infoRect, 6f * scale, 6f * scale, infoBgPaint)
        canvas.drawRoundRect(infoRect, 6f * scale, 6f * scale, borderPaint)

        val photoRect = RectF(pageWidth - margin - photoW, y, pageWidth - margin, y + photoH)
        val photoPlaceholderPaint = android.text.TextPaint().apply {
            color = Color.rgb(120, 130, 125)
            textSize = 9f * scale
            isAntiAlias = true
        }
        drawStudentPhotoBox(
            canvas = canvas,
            photoBytes = studentPhotoBytes,
            rect = photoRect,
            borderPaint = borderPaint,
            bgPaint = infoBgPaint,
            placeholderPaint = photoPlaceholderPaint,
            scale = scale
        )

        val displayName = student.combinedDisplayName()
        val classDisplay = strings.localizeClass(student.classLevel)
        val meritText = summary.meritPosition?.let {
            com.example.data.model.ExamResultCalculator.ordinal(it)
        } ?: "—"

        val rollDisplay = if (student.uniqueStudentId.isNotBlank()) {
            "${student.rollNumber.ifBlank { "—" }}   •   ID: ${student.uniqueStudentId}"
        } else {
            student.rollNumber.ifBlank { "—" }
        }
        val attendanceText = if (student.totalSchoolDays > 0L) {
            val dayUnit = if (strings.language == com.example.ui.i18n.AppLanguage.BN) "দিন" else "days"
            "${student.daysPresent}/${student.totalSchoolDays} $dayUnit (${student.attendancePercentage()}%)"
        } else {
            "0/0 (0%)"
        }
        val attendanceLabel = if (strings.language == com.example.ui.i18n.AppLanguage.BN) "উপস্থিতি" else "Attendance"

        val infoItems = listOf(
            strings.resultSheetStudentName to displayName,
            strings.resultSheetClassName to classDisplay,
            strings.resultSheetRollNo to rollDisplay,
            strings.meritPositionLabel to meritText,
            attendanceLabel to attendanceText
        )
        var iy = y + 11f * scale
        infoItems.forEach { (lbl, valStr) ->
            drawTextInCell(
                canvas,
                "$lbl:",
                margin + 14f * scale,
                iy,
                145f * scale,
                metaPaint
            )
            drawTextInCell(
                canvas,
                valStr,
                margin + 162f * scale,
                iy,
                leftWidth - 176f * scale,
                metaBoldPaint
            )
            iy += 23f * scale
        }
        y += infoBoxHeight + 10f * scale

        fun fmt(v: Double?): String = v?.let { com.example.data.model.ExamResultCalculator.formatMark(it) } ?: "—"
        fun fmtTermCell(tb: com.example.data.model.TermMarkBreakdown, v: Double?): String = when {
            tb.isAbsent -> "ABS"
            tb.total != null -> fmt(v)
            tb.isMissingInHeldExam -> "F"
            else -> "—"
        }

        val showCombinedThreeTerm = forceFullThreeTermView || summary.isFinalExam
        val totalRowsCount = if (!showCombinedThreeTerm) {
            summary.subjectEvaluations.size.coerceAtLeast(1)
        } else {
            combinedTotals.subjectRows.size.coerceAtLeast(1)
        }
        val tier1H = 21f * scale
        val tier2H = 19f * scale
        val reservedBottom = 94f * scale
        val availableForRows = (pageHeight - y - tier1H - (if (showCombinedThreeTerm) tier2H else 0f) - tier1H - reservedBottom)
            .coerceAtLeast(120f * scale)
        val rowHeight = (availableForRows / totalRowsCount).coerceIn(13.5f * scale, 21f * scale)

        if (!showCombinedThreeTerm) {
            // SINGLE-EXAM MARKSHEET FOR TERM 1 / TERM 2 ONLY
            val subjW = contentWidth * 0.28f
            val fullW = contentWidth * 0.10f
            val contW = contentWidth * 0.14f
            val sumW = contentWidth * 0.14f
            val totW = contentWidth * 0.14f
            val gradeW = contentWidth * 0.20f
            val colWidths = floatArrayOf(subjW, fullW, contW, sumW, totW, gradeW)

            canvas.drawRect(margin, y, pageWidth - margin, y + tier1H, headerBgPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + tier1H, borderPaint)
            val headers = listOf(
                strings.resultSheetSubjectCol,
                strings.resultSheetFullCol,
                strings.continuousShortCol,
                strings.summativeShortCol,
                strings.totalShortCol,
                strings.resultSheetGradeCol
            )
            var hx = margin
            headers.forEachIndexed { idx, label ->
                val align = if (idx == 0) android.text.Layout.Alignment.ALIGN_NORMAL else android.text.Layout.Alignment.ALIGN_CENTER
                drawTextInCell(canvas, label, hx + 4f * scale, y + 6f * scale, colWidths[idx] - 8f * scale, tableHeaderText, align)
                if (idx > 0) canvas.drawLine(hx, y, hx, y + tier1H, borderPaint)
                hx += colWidths[idx]
            }
            y += tier1H

            val evals = summary.subjectEvaluations
            if (evals.isEmpty()) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, borderPaint)
                drawTextInCell(
                    canvas,
                    "No subjects configured for ${strings.localizeExamTitle(exam)}",
                    margin + 8f * scale,
                    y + 6f * scale,
                    contentWidth - 16f * scale,
                    cellText,
                    android.text.Layout.Alignment.ALIGN_CENTER
                )
                y += rowHeight
            } else {
                evals.forEachIndexed { rowIdx, ev ->
                    if (rowIdx % 2 == 1) {
                        canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, zebraBgPaint)
                    }
                    canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, borderPaint)
                    val stText = when {
                        ev.isAbsPlusFail -> "ABS+ F"
                        ev.isMissingInHeldExam -> "${ev.letterGrade} (${strings.resultFail})"
                        !ev.hasScore -> "—"
                        ev.isPassed -> "${ev.letterGrade} (${strings.resultPass})"
                        else -> "${ev.letterGrade} (${strings.resultFail})"
                    }
                    val stPaint = when {
                        ev.isAbsPlusFail || ev.isMissingInHeldExam -> failPaint
                        !ev.hasScore -> cellText
                        ev.isPassed -> passPaint
                        else -> failPaint
                    }
                    val contAbs = ev.isAbsent || ev.continuousAbsent
                    val sumAbs = ev.isAbsent || ev.summativeAbsent
                    val totIsFail = ev.isAbsent || ev.isMissingInHeldExam || (!ev.isPassed && ev.hasScore)
                    val rowCells = listOf(
                        ev.spec.subjectName,
                        ev.spec.fullMarks.toString(),
                        if (contAbs) "ABS" else fmt(ev.continuous),
                        if (sumAbs) "ABS" else fmt(ev.summative),
                        when {
                            ev.isAbsent -> "ABS"
                            ev.isMissingInHeldExam -> "F"
                            else -> fmt(ev.obtained)
                        },
                        stText
                    )
                    var rx = margin
                    rowCells.forEachIndexed { colIdx, textVal ->
                        val align = if (colIdx == 0) android.text.Layout.Alignment.ALIGN_NORMAL else android.text.Layout.Alignment.ALIGN_CENTER
                        val p = when {
                            colIdx == 5 -> stPaint
                            colIdx == 2 && contAbs -> failPaint
                            colIdx == 3 && sumAbs -> failPaint
                            colIdx == 4 && totIsFail -> failPaint
                            colIdx == 0 || colIdx == 4 -> cellBoldText
                            else -> cellText
                        }
                        drawTextInCell(canvas, textVal, rx + 4f * scale, y + 5f * scale, colWidths[colIdx] - 8f * scale, p, align)
                        if (colIdx > 0) canvas.drawLine(rx, y, rx, y + rowHeight, borderPaint)
                        rx += colWidths[colIdx]
                    }
                    y += rowHeight
                }
            }

            // Total Row
            canvas.drawRect(margin, y, pageWidth - margin, y + tier1H, totalBgPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + tier1H, borderPaint)
            val contTotal = evals.sumOf { it.continuous ?: 0.0 }
            val sumTotal = evals.sumOf { it.summative ?: 0.0 }
            val anyCont = evals.any { it.continuous != null }
            val anySum = evals.any { it.summative != null }
            val overallStatusText = when (summary.outcome) {
                com.example.data.model.ExamPassOutcome.PASS ->
                    "${strings.resultPass} (${com.example.data.model.ExamResultCalculator.formatGpa(summary.gpa)})"
                com.example.data.model.ExamPassOutcome.FAIL -> "${strings.resultFail} (${summary.failedSubjectsCount}F)"
                com.example.data.model.ExamPassOutcome.PENDING -> strings.resultPending
            }
            val overallPaint = when (summary.outcome) {
                com.example.data.model.ExamPassOutcome.PASS -> passPaint
                com.example.data.model.ExamPassOutcome.FAIL -> failPaint
                com.example.data.model.ExamPassOutcome.PENDING -> cellBoldText
            }
            val hasVisibleTotal = summary.scoredCount > 0 || summary.outcome == com.example.data.model.ExamPassOutcome.FAIL
            val totalCells = listOf(
                strings.resultSheetTotalRow,
                summary.configuredFullMarks.toString(),
                if (anyCont) fmt(contTotal) else "—",
                if (anySum) fmt(sumTotal) else "—",
                if (hasVisibleTotal) fmt(summary.totalObtained) else "—",
                overallStatusText
            )
            var tx = margin
            totalCells.forEachIndexed { colIdx, txt ->
                val align = if (colIdx == 0) android.text.Layout.Alignment.ALIGN_NORMAL else android.text.Layout.Alignment.ALIGN_CENTER
                val p = when {
                    colIdx == 5 -> overallPaint
                    colIdx == 4 && summary.outcome == com.example.data.model.ExamPassOutcome.FAIL -> failPaint
                    else -> cellBoldText
                }
                drawTextInCell(canvas, txt, tx + 4f * scale, y + 6f * scale, colWidths[colIdx] - 8f * scale, p, align)
                if (colIdx > 0) canvas.drawLine(tx, y, tx, y + tier1H, borderPaint)
                tx += colWidths[colIdx]
            }
            y += tier1H + 12f * scale
        } else {
            // FINAL EXAM (TERM 3): WHOLE ACADEMIC YEAR COMBINED 3-EXAM MARKSHEET
            val subjW = contentWidth * 0.150f
            val fullW = contentWidth * 0.055f
            val contW = contentWidth * 0.068f
            val sumW = contentWidth * 0.068f
            val totW = contentWidth * 0.074f
            val termW = contW + sumW + totW
            val avgW = contentWidth * 0.075f
            val gradeW = contentWidth * 0.090f

            val leafColWidths = floatArrayOf(
                subjW, fullW,
                contW, sumW, totW,
                contW, sumW, totW,
                contW, sumW, totW,
                avgW, gradeW
            )

            // Tier 1 Header Row
            canvas.drawRect(margin, y, pageWidth - margin, y + tier1H, headerBgPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + tier1H, borderPaint)
            val tier1Specs = listOf(
                strings.resultSheetSubjectCol to subjW,
                strings.resultSheetFullCol to fullW,
                strings.localizeExamTitle(normalizedExams[0]) to termW,
                strings.localizeExamTitle(normalizedExams[1]) to termW,
                strings.localizeExamTitle(normalizedExams[2]) to termW,
                strings.threeTermAverageCol to avgW,
                strings.resultSheetGradeCol to gradeW
            )
            var t1x = margin
            tier1Specs.forEachIndexed { idx, (label, w) ->
                val align = if (idx == 0) android.text.Layout.Alignment.ALIGN_NORMAL else android.text.Layout.Alignment.ALIGN_CENTER
                drawTextInCell(canvas, label, t1x + 3f * scale, y + 6f * scale, w - 6f * scale, tableHeaderText, align)
                if (idx > 0) canvas.drawLine(t1x, y, t1x, y + tier1H, borderPaint)
                t1x += w
            }
            y += tier1H

            // Tier 2 Sub-Header Row
            canvas.drawRect(margin, y, pageWidth - margin, y + tier2H, subHeaderBgPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + tier2H, borderPaint)
            val tier2Labels = listOf(
                "", "",
                strings.continuousShortCol, strings.summativeShortCol, strings.totalShortCol,
                strings.continuousShortCol, strings.summativeShortCol, strings.totalShortCol,
                strings.continuousShortCol, strings.summativeShortCol, strings.totalShortCol,
                strings.threeTermAverageCol, strings.resultSheetOverallResult
            )
            var t2x = margin
            tier2Labels.forEachIndexed { idx, label ->
                if (label.isNotEmpty()) {
                    drawTextInCell(
                        canvas,
                        label,
                        t2x + 2f * scale,
                        y + 5f * scale,
                        leafColWidths[idx] - 4f * scale,
                        subHeaderText,
                        android.text.Layout.Alignment.ALIGN_CENTER
                    )
                }
                if (idx > 0) canvas.drawLine(t2x, y, t2x, y + tier2H, borderPaint)
                t2x += leafColWidths[idx]
            }
            y += tier2H

            // Subject Rows
            if (combinedTotals.subjectRows.isEmpty()) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, borderPaint)
                drawTextInCell(
                    canvas,
                    "No subjects configured for ${strings.localizeExamTitle(exam)}",
                    margin + 8f * scale,
                    y + 6f * scale,
                    contentWidth - 16f * scale,
                    cellText,
                    android.text.Layout.Alignment.ALIGN_CENTER
                )
                y += rowHeight
            } else {
                combinedTotals.subjectRows.forEachIndexed { rowIdx, row ->
                    if (rowIdx % 2 == 1) {
                        canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, zebraBgPaint)
                    }
                    canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, borderPaint)

                    val stText = when {
                        row.activeTermAbsPlusFail -> "ABS+ F"
                        !row.activeTermHasScore -> "—"
                        row.activeTermPassed -> "${row.activeTermGrade} (${strings.resultPass})"
                        else -> "${row.activeTermGrade} (${strings.resultFail})"
                    }
                    val stPaint = when {
                        row.activeTermAbsPlusFail -> failPaint
                        !row.activeTermHasScore -> cellText
                        row.activeTermPassed -> passPaint
                        else -> failPaint
                    }
                    val t1cAbs = row.term1.isAbsent || row.term1.continuousAbsent
                    val t1sAbs = row.term1.isAbsent || row.term1.summativeAbsent
                    val t2cAbs = row.term2.isAbsent || row.term2.continuousAbsent
                    val t2sAbs = row.term2.isAbsent || row.term2.summativeAbsent
                    val t3cAbs = row.term3.isAbsent || row.term3.continuousAbsent
                    val t3sAbs = row.term3.isAbsent || row.term3.summativeAbsent

                    val rowCells = listOf(
                        row.subjectName,
                        row.fullMarks.toString(),
                        if (t1cAbs) "ABS" else fmt(row.term1.continuous),
                        if (t1sAbs) "ABS" else fmt(row.term1.summative),
                        fmtTermCell(row.term1, row.term1.total),
                        if (t2cAbs) "ABS" else fmt(row.term2.continuous),
                        if (t2sAbs) "ABS" else fmt(row.term2.summative),
                        fmtTermCell(row.term2, row.term2.total),
                        if (t3cAbs) "ABS" else fmt(row.term3.continuous),
                        if (t3sAbs) "ABS" else fmt(row.term3.summative),
                        fmtTermCell(row.term3, row.term3.total),
                        fmt(row.threeTermAverage),
                        stText
                    )
                    var rx = margin
                    rowCells.forEachIndexed { colIdx, textVal ->
                        val align = if (colIdx == 0) android.text.Layout.Alignment.ALIGN_NORMAL else android.text.Layout.Alignment.ALIGN_CENTER
                        val isFailHighlight = when (colIdx) {
                            2 -> t1cAbs
                            3 -> t1sAbs
                            4 -> row.term1.isAbsPlusFail || row.term1.isAbsent || row.term1.isMissingInHeldExam || row.term1.isFailed
                            5 -> t2cAbs
                            6 -> t2sAbs
                            7 -> row.term2.isAbsPlusFail || row.term2.isAbsent || row.term2.isMissingInHeldExam || row.term2.isFailed
                            8 -> t3cAbs
                            9 -> t3sAbs
                            10 -> row.term3.isAbsPlusFail || row.term3.isAbsent || row.term3.isMissingInHeldExam || row.term3.isFailed
                            else -> false
                        }
                        val p = when {
                            colIdx == 12 -> stPaint
                            isFailHighlight -> failPaint
                            colIdx in listOf(0, 4, 7, 10, 11) -> cellBoldText
                            else -> cellText
                        }
                        drawTextInCell(
                            canvas,
                            textVal,
                            rx + 3f * scale,
                            y + 5f * scale,
                            leafColWidths[colIdx] - 6f * scale,
                            p,
                            align
                        )
                        if (colIdx > 0) canvas.drawLine(rx, y, rx, y + rowHeight, borderPaint)
                        rx += leafColWidths[colIdx]
                    }
                    y += rowHeight
                }
            }

            // Total Summary Row
            canvas.drawRect(margin, y, pageWidth - margin, y + tier1H, totalBgPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + tier1H, borderPaint)
            val overallStatusText = when (summary.outcome) {
                com.example.data.model.ExamPassOutcome.PASS ->
                    "${strings.resultPass} (${com.example.data.model.ExamResultCalculator.formatGpa(summary.gpa)})"
                com.example.data.model.ExamPassOutcome.FAIL -> "${strings.resultFail} (${summary.totalFailedAllExamsCount}F)"
                com.example.data.model.ExamPassOutcome.PENDING -> strings.resultPending
            }
            val overallPaint = when (summary.outcome) {
                com.example.data.model.ExamPassOutcome.PASS -> passPaint
                com.example.data.model.ExamPassOutcome.FAIL -> failPaint
                com.example.data.model.ExamPassOutcome.PENDING -> cellBoldText
            }

            val totalCells = listOf(
                strings.resultSheetTotalRow,
                combinedTotals.configuredFullMarks.toString(),
                if (combinedTotals.t1AllAbsent) "ABS" else if ((combinedTotals.t1HasScore || combinedTotals.t1Held) && combinedTotals.t1ContTotal > 0.0) fmt(combinedTotals.t1ContTotal) else "—",
                if (combinedTotals.t1AllAbsent) "ABS" else if ((combinedTotals.t1HasScore || combinedTotals.t1Held) && combinedTotals.t1SumTotal > 0.0) fmt(combinedTotals.t1SumTotal) else "—",
                if (combinedTotals.t1AllAbsent) "ABS" else if (combinedTotals.t1HasScore || combinedTotals.t1Held) fmt(combinedTotals.t1Total) else "—",
                if (combinedTotals.t2AllAbsent) "ABS" else if ((combinedTotals.t2HasScore || combinedTotals.t2Held) && combinedTotals.t2ContTotal > 0.0) fmt(combinedTotals.t2ContTotal) else "—",
                if (combinedTotals.t2AllAbsent) "ABS" else if ((combinedTotals.t2HasScore || combinedTotals.t2Held) && combinedTotals.t2SumTotal > 0.0) fmt(combinedTotals.t2SumTotal) else "—",
                if (combinedTotals.t2AllAbsent) "ABS" else if (combinedTotals.t2HasScore || combinedTotals.t2Held) fmt(combinedTotals.t2Total) else "—",
                if (combinedTotals.t3AllAbsent) "ABS" else if ((combinedTotals.t3HasScore || combinedTotals.t3Held) && combinedTotals.t3ContTotal > 0.0) fmt(combinedTotals.t3ContTotal) else "—",
                if (combinedTotals.t3AllAbsent) "ABS" else if ((combinedTotals.t3HasScore || combinedTotals.t3Held) && combinedTotals.t3SumTotal > 0.0) fmt(combinedTotals.t3SumTotal) else "—",
                if (combinedTotals.t3AllAbsent) "ABS" else if (combinedTotals.t3HasScore || combinedTotals.t3Held) fmt(combinedTotals.t3Total) else "—",
                fmt(combinedTotals.threeTermAvgTotal),
                overallStatusText
            )
            var tx = margin
            totalCells.forEachIndexed { colIdx, txt ->
                val align = if (colIdx == 0) android.text.Layout.Alignment.ALIGN_NORMAL else android.text.Layout.Alignment.ALIGN_CENTER
                val p = when {
                    colIdx == 12 -> overallPaint
                    txt == "ABS" -> failPaint
                    else -> cellBoldText
                }
                drawTextInCell(
                    canvas,
                    txt,
                    tx + 3f * scale,
                    y + 6f * scale,
                    leafColWidths[colIdx] - 6f * scale,
                    p,
                    align
                )
                if (colIdx > 0) canvas.drawLine(tx, y, tx, y + tier1H, borderPaint)
                tx += leafColWidths[colIdx]
            }
            y += tier1H + 12f * scale

            // Final Exam Merit Position Box (0-F priority) — High-Contrast Deep Emerald
            if (summary.meritPosition != null) {
                val meritH = 30f * scale
                val meritRect = android.graphics.RectF(margin, y, pageWidth - margin, y + meritH)
                val promoFillPaint = Paint().apply {
                    color = Color.rgb(6, 95, 70) // #065F46
                    style = Paint.Style.FILL
                }
                val promoBorderPaint = Paint().apply {
                    color = Color.rgb(4, 120, 87) // #047857
                    style = Paint.Style.STROKE
                    strokeWidth = 1.6f * scale
                }
                val promoTextPaint = android.text.TextPaint().apply {
                    color = Color.WHITE
                    textSize = 9.5f * scale
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                canvas.drawRoundRect(meritRect, 6f * scale, 6f * scale, promoFillPaint)
                canvas.drawRoundRect(meritRect, 6f * scale, 6f * scale, promoBorderPaint)
                val meritLabel = "★ ${strings.meritPositionLabel}: ${com.example.data.model.ExamResultCalculator.ordinal(summary.meritPosition)} (${summary.totalFailedAllExamsCount} F)"
                drawTextInCell(
                    canvas,
                    meritLabel,
                    margin + 12f * scale,
                    y + 8f * scale,
                    contentWidth - 24f * scale,
                    promoTextPaint,
                    android.text.Layout.Alignment.ALIGN_CENTER
                )
                y += meritH + 10f * scale
            }
        }

        // Signature Strip near bottom (Class Teacher, Guardian, Head Teacher)
        val sigY = maxOf(y + 18f * scale, pageHeight - 40f * scale)
        val classTeacherName = teacherProfile?.classTeacherFor(student.classLevel).orEmpty().trim()
        val headTeacherName = teacherProfile?.headTeacherName.orEmpty().trim()
        val guardianSigLabel = if (strings.language == com.example.ui.i18n.AppLanguage.BN) {
            "অভিভাবকের স্বাক্ষর / Guardian"
        } else {
            "Guardian's Signature"
        }
        val sigBoxW = 160f * scale
        val leftSigX = margin + 12f * scale
        val centerSigX = margin + (contentWidth - sigBoxW) / 2f
        val rightSigX = pageWidth - margin - 12f * scale - sigBoxW

        if (classTeacherName.isNotBlank()) {
            drawTextInCell(
                canvas,
                classTeacherName,
                leftSigX,
                sigY - 14f * scale,
                sigBoxW,
                metaBoldPaint,
                android.text.Layout.Alignment.ALIGN_CENTER
            )
        }
        if (headTeacherName.isNotBlank()) {
            drawTextInCell(
                canvas,
                headTeacherName,
                rightSigX,
                sigY - 14f * scale,
                sigBoxW,
                metaBoldPaint,
                android.text.Layout.Alignment.ALIGN_CENTER
            )
        }
        canvas.drawLine(leftSigX, sigY, leftSigX + sigBoxW, sigY, borderPaint)
        canvas.drawLine(centerSigX, sigY, centerSigX + sigBoxW, sigY, borderPaint)
        canvas.drawLine(rightSigX, sigY, rightSigX + sigBoxW, sigY, borderPaint)
        drawTextInCell(
            canvas,
            strings.resultSheetClassTeacherSig,
            leftSigX,
            sigY + 5f * scale,
            sigBoxW,
            metaPaint,
            android.text.Layout.Alignment.ALIGN_CENTER
        )
        drawTextInCell(
            canvas,
            guardianSigLabel,
            centerSigX,
            sigY + 5f * scale,
            sigBoxW,
            metaPaint,
            android.text.Layout.Alignment.ALIGN_CENTER
        )
        drawTextInCell(
            canvas,
            strings.resultSheetHeadTeacherSig,
            rightSigX,
            sigY + 5f * scale,
            sigBoxW,
            metaPaint,
            android.text.Layout.Alignment.ALIGN_CENTER
        )
    }

    fun buildStudentExamResultPdfBytes(
        student: StudentRecord,
        exam: com.example.data.model.ExamTermConfig,
        summary: com.example.data.model.StudentExamResultSummary,
        examConfigs: List<com.example.data.model.ExamTermConfig> = com.example.data.model.ExamDefaults.defaultThreeExams(),
        teacherProfile: TeacherProfile?,
        strings: com.example.ui.i18n.AppStrings,
        studentPhotoBytes: ByteArray? = null,
        forceFullThreeTermView: Boolean = true,
        heldExamIds: Set<String>? = null
    ): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 842
        val pageHeight = 595
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        renderStudentExamCardOnCanvas(
            canvas = page.canvas,
            pageWidth = pageWidth.toFloat(),
            pageHeight = pageHeight.toFloat(),
            student = student,
            exam = exam,
            summary = summary,
            examConfigs = examConfigs,
            teacherProfile = teacherProfile,
            strings = strings,
            studentPhotoBytes = studentPhotoBytes,
            forceFullThreeTermView = forceFullThreeTermView,
            heldExamIds = heldExamIds
        )
        doc.finishPage(page)
        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    fun buildBulkStudentsExamResultPdfBytes(
        targetStudents: List<StudentRecord>,
        allStudentsInYear: List<StudentRecord>,
        exam: com.example.data.model.ExamTermConfig,
        examConfigs: List<com.example.data.model.ExamTermConfig> = com.example.data.model.ExamDefaults.defaultThreeExams(),
        teacherProfile: TeacherProfile?,
        strings: com.example.ui.i18n.AppStrings,
        photoBytesProvider: (StudentRecord) -> ByteArray? = { null },
        forceFullThreeTermView: Boolean = true
    ): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 842
        val pageHeight = 595
        val normalizedExams = com.example.data.model.ExamDefaults.ensureThreeExams(examConfigs)
        val studentsByClass = allStudentsInYear.groupBy { it.classLevel }
        val classSummaryByStudentId = mutableMapOf<String, com.example.data.model.StudentExamResultSummary>()
        studentsByClass.forEach { (cls, clsList) ->
            val sheet = com.example.data.model.ExamResultCalculator.computeClassResultSheet(
                exam = exam,
                classLevel = cls,
                allStudentsInYear = clsList,
                allExamConfigs = normalizedExams
            )
            sheet.studentSummaries.forEach { sum ->
                classSummaryByStudentId[sum.student.id] = sum
            }
        }

        val heldByClass = studentsByClass.mapValues { (_, clsList) ->
            com.example.data.model.ExamResultCalculator.computeHeldExamIds(clsList, normalizedExams)
        }

        targetStudents.forEachIndexed { idx, student ->
            val summary = classSummaryByStudentId[student.id]
                ?: com.example.data.model.ExamResultCalculator.computeClassResultSheet(
                    exam = exam,
                    classLevel = student.classLevel,
                    allStudentsInYear = listOf(student),
                    allExamConfigs = normalizedExams
                ).studentSummaries.first()
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create())
            renderStudentExamCardOnCanvas(
                canvas = page.canvas,
                pageWidth = pageWidth.toFloat(),
                pageHeight = pageHeight.toFloat(),
                student = student,
                exam = exam,
                summary = summary,
                examConfigs = normalizedExams,
                teacherProfile = teacherProfile,
                strings = strings,
                studentPhotoBytes = photoBytesProvider(student),
                forceFullThreeTermView = forceFullThreeTermView,
                heldExamIds = heldByClass[student.classLevel]
            )
            doc.finishPage(page)
        }

        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    fun writeCacheFileAndGetUri(
        context: Context,
        fileName: String,
        bytes: ByteArray
    ): Uri {
        val appCtx = context.applicationContext
        val exportDir = File(appCtx.cacheDir, "exports").apply { mkdirs() }
        val cleanFileName = sanitizeUnicodeFileName(fileName)
        val file = File(exportDir, cleanFileName)
        FileOutputStream(file).use { it.write(bytes) }
        return FileProvider.getUriForFile(
            appCtx,
            "${appCtx.packageName}.fileprovider",
            file
        )
    }

    fun buildStudentExamResultPngBytes(
        student: StudentRecord,
        exam: com.example.data.model.ExamTermConfig,
        summary: com.example.data.model.StudentExamResultSummary,
        examConfigs: List<com.example.data.model.ExamTermConfig> = com.example.data.model.ExamDefaults.defaultThreeExams(),
        teacherProfile: TeacherProfile?,
        strings: com.example.ui.i18n.AppStrings,
        studentPhotoBytes: ByteArray? = null,
        forceFullThreeTermView: Boolean = true,
        heldExamIds: Set<String>? = null
    ): ByteArray {
        val width = 1400
        val normalizedExams = com.example.data.model.ExamDefaults.ensureThreeExams(examConfigs)
        val effectiveHeldIds = effectiveHeldIdsForExport(student, exam, summary, normalizedExams, heldExamIds)
        val combined = com.example.data.model.ExamResultCalculator.computeCombinedThreeTermTotals(
            student = student,
            examConfigs = normalizedExams,
            activeExamId = exam.examId,
            heldExamIds = effectiveHeldIds
        )
        val rowCount = maxOf(combined.subjectRows.size, 1)
        val estimatedHeight = (620 + rowCount * 46 + if ((forceFullThreeTermView || summary.isFinalExam) && summary.meritPosition != null) 80 else 0)
            .coerceAtLeast(980)
        val bitmap = android.graphics.Bitmap.createBitmap(width, estimatedHeight, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        renderStudentExamCardOnCanvas(
            canvas = canvas,
            pageWidth = width.toFloat(),
            pageHeight = estimatedHeight.toFloat(),
            student = student,
            exam = exam,
            summary = summary,
            examConfigs = normalizedExams,
            teacherProfile = teacherProfile,
            strings = strings,
            studentPhotoBytes = studentPhotoBytes,
            forceFullThreeTermView = forceFullThreeTermView,
            heldExamIds = effectiveHeldIds
        )
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }

    fun buildStudentExamResultWhatsAppText(
        student: StudentRecord,
        exam: com.example.data.model.ExamTermConfig,
        summary: com.example.data.model.StudentExamResultSummary,
        examConfigs: List<com.example.data.model.ExamTermConfig> = com.example.data.model.ExamDefaults.defaultThreeExams(),
        teacherProfile: TeacherProfile?,
        strings: com.example.ui.i18n.AppStrings,
        forceFullThreeTermView: Boolean = true,
        heldExamIds: Set<String>? = null
    ): String {
        val school = teacherProfile?.schoolName?.ifBlank { strings.appName } ?: strings.appName
        val examTitle = strings.localizeExamTitle(exam)
        val classLabel = strings.localizeClass(student.classLevel)
        val normalizedExams = com.example.data.model.ExamDefaults.ensureThreeExams(examConfigs)
        val effectiveHeldIds = effectiveHeldIdsForExport(student, exam, summary, normalizedExams, heldExamIds)
        val combined = com.example.data.model.ExamResultCalculator.computeCombinedThreeTermTotals(
            student = student,
            examConfigs = normalizedExams,
            activeExamId = exam.examId,
            heldExamIds = effectiveHeldIds
        )
        fun fmt(v: Double?): String = v?.let { com.example.data.model.ExamResultCalculator.formatMark(it) } ?: "—"
        return buildString {
            appendLine("*$school (${student.academicYear})*")
            appendLine("*$examTitle*")
            appendLine("──────────────────")
            appendLine("*${strings.resultSheetStudentName}:* ${student.combinedDisplayName()}")
            val uidSuffix = if (student.uniqueStudentId.isNotBlank()) " | *ID:* ${student.uniqueStudentId}" else ""
            appendLine("*${strings.resultSheetClassName}:* $classLabel | *${strings.resultSheetRollNo}:* ${student.rollNumber}$uidSuffix")
            appendLine()
            if (!forceFullThreeTermView && !summary.isFinalExam) {
                summary.subjectEvaluations.forEach { ev ->
                    val statusPart = when {
                        ev.isAbsPlusFail && ev.obtained == null -> "ABS+ F"
                        ev.isMissingInHeldExam -> "F (${strings.resultFail})"
                        !ev.hasScore -> "—"
                        else -> {
                            val totStr = fmt(ev.obtained)
                            val cStr = if (ev.continuousAbsent) "ABS" else fmt(ev.continuous)
                            val sStr = if (ev.summativeAbsent) "ABS" else fmt(ev.summative)
                            "${strings.continuousShortCol} $cStr + ${strings.summativeShortCol} $sStr = *$totStr* → ${ev.letterGrade}"
                        }
                    }
                    appendLine("• *${ev.spec.subjectName} (/${ev.spec.fullMarks}):* $statusPart")
                }
                appendLine()
                val hasVisible = summary.scoredCount > 0 || summary.outcome == com.example.data.model.ExamPassOutcome.FAIL
                val tot = if (hasVisible) {
                    "${com.example.data.model.ExamResultCalculator.formatMark(summary.totalObtained)} / ${summary.configuredFullMarks} (${summary.percentage}%)"
                } else "—"
                appendLine("*${strings.resultSheetTotalRow}:* $tot")
                appendLine("*${strings.resultSheetOverallResult}:* ${strings.localizeOutcome(summary.outcome.name)} | *${strings.resultSheetGpaLabel}:* ${com.example.data.model.ExamResultCalculator.formatGpa(summary.gpa)}")
            } else {
                combined.subjectRows.forEach { row ->
                    val t1Str = when {
                        row.term1.isAbsent -> "ABS"
                        row.term1.total != null -> fmt(row.term1.total)
                        row.term1.isMissingInHeldExam -> "F"
                        else -> "—"
                    }
                    val t2Str = when {
                        row.term2.isAbsent -> "ABS"
                        row.term2.total != null -> fmt(row.term2.total)
                        row.term2.isMissingInHeldExam -> "F"
                        else -> "—"
                    }
                    val t3Str = when {
                        row.term3.isAbsent -> "ABS"
                        row.term3.total != null -> fmt(row.term3.total)
                        row.term3.isMissingInHeldExam -> "F"
                        else -> "—"
                    }
                    val avgStr = fmt(row.threeTermAverage)
                    val st = when {
                        row.activeTermAbsPlusFail -> "ABS+ F"
                        !row.activeTermHasScore -> "—"
                        else -> "${row.activeTermGrade} (${if (row.activeTermPassed) strings.resultPass else strings.resultFail})"
                    }
                    appendLine("• *${row.subjectName} (/${row.fullMarks}):* T1: $t1Str | T2: $t2Str | T3: $t3Str | ${strings.threeTermAverageCol}: *$avgStr* → $st")
                }
                appendLine()
                val hasVisible = summary.scoredCount > 0 || summary.outcome == com.example.data.model.ExamPassOutcome.FAIL
                val tot = if (hasVisible) {
                    "${com.example.data.model.ExamResultCalculator.formatMark(summary.totalObtained)} / ${summary.configuredFullMarks} (${summary.percentage}%)"
                } else "—"
                appendLine("*${strings.resultSheetTotalRow}:* $tot | *${strings.threeTermAverageCol}:* ${fmt(combined.threeTermAvgTotal)}")
                appendLine("*${strings.resultSheetOverallResult}:* ${strings.localizeOutcome(summary.outcome.name)} (${summary.totalFailedAllExamsCount} F) | *${strings.resultSheetGpaLabel}:* ${com.example.data.model.ExamResultCalculator.formatGpa(summary.gpa)}")
                if (summary.meritPosition != null) {
                    appendLine("*${strings.meritPositionLabel}:* ${com.example.data.model.ExamResultCalculator.ordinal(summary.meritPosition)}")
                }
            }
            val cleanGuidance = student.guidanceText.trim()
            if (cleanGuidance.isNotBlank()) {
                appendLine()
                appendLine("──────────────────")
                appendLine(if (strings.language == com.example.ui.i18n.AppLanguage.BN) "*শিক্ষকের বিষয়ভিত্তিক নির্দেশনা:*" else "*Teacher Subject-Wise Guidance:*")
                appendLine(cleanGuidance)
            }
        }
    }

    fun buildClassExamResultPdfBytes(
        sheet: com.example.data.model.ClassExamResultSheet,
        teacherProfile: TeacherProfile?,
        year: Int,
        strings: com.example.ui.i18n.AppStrings
    ): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 842 // A4 Landscape for clean tabulation table
        val pageHeight = 595
        val margin = 32f

        val titlePaint = android.text.TextPaint().apply {
            color = Color.rgb(0, 106, 78)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val examPaint = android.text.TextPaint().apply {
            color = Color.rgb(20, 24, 22)
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = android.text.TextPaint().apply {
            color = Color.rgb(65, 72, 68)
            textSize = 9.5f
            isAntiAlias = true
        }
        val headerPaint = android.text.TextPaint().apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cellPaint = android.text.TextPaint().apply {
            color = Color.rgb(25, 28, 26)
            textSize = 8.5f
            isAntiAlias = true
        }
        val borderPaint = Paint().apply {
            color = Color.rgb(185, 192, 188)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val headerBg = Paint().apply {
            color = Color.rgb(0, 106, 78)
            style = Paint.Style.FILL
        }

        val specs = sheet.applicableSpecs.take(8)
        val contentWidth = pageWidth - margin * 2f
        val rollW = 38f
        val nameW = 132f
        val tailColsCount = if (sheet.isFinalExam) 4 else 3 // Total, %, Status, [Merit]
        val tailW = if (sheet.isFinalExam) 200f else 152f
        val subjCount = specs.size.coerceAtLeast(1)
        val subjW = ((contentWidth - rollW - nameW - tailW) / subjCount).coerceAtLeast(42f)

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 30f

        fun drawHeader() {
            val school = teacherProfile?.schoolName?.ifBlank { strings.appName } ?: strings.appName
            val schoolHeader = buildString {
                append(school)
                if (!teacherProfile?.displaySchoolCode.isNullOrBlank()) append("  •  Code: ${teacherProfile?.displaySchoolCode}")
                if (!teacherProfile?.emisCode.isNullOrBlank()) append("  •  EMIS: ${teacherProfile?.emisCode}")
                append("  •  ${strings.localizeClass(sheet.classLevel)}  •  $year")
            }
            drawTextInCell(
                canvas,
                schoolHeader,
                margin,
                y,
                contentWidth,
                titlePaint,
                android.text.Layout.Alignment.ALIGN_CENTER
            )
            y += 18f
            drawTextInCell(
                canvas,
                "${strings.localizeExamTitle(sheet.exam)} — ${strings.classResultSheetTitle}",
                margin,
                y,
                contentWidth,
                examPaint,
                android.text.Layout.Alignment.ALIGN_CENTER
            )
            y += 20f
            drawTextInCell(
                canvas,
                "${strings.appearedLabel}: ${sheet.appearedCount}  |  ${strings.passedLabel}: ${sheet.passedCount}  |  ${strings.failedLabel}: ${sheet.failedCount}  |  ${strings.passRateLabel}: ${sheet.passPercentage}%",
                margin,
                y,
                contentWidth,
                subPaint,
                android.text.Layout.Alignment.ALIGN_CENTER
            )
            y += 16f

            val hHeight = 24f
            canvas.drawRect(margin, y, pageWidth - margin, y + hHeight, headerBg)
            canvas.drawRect(margin, y, pageWidth - margin, y + hHeight, borderPaint)
            var x = margin
            drawTextInCell(canvas, strings.resultSheetRollNo, x + 3f, y + 6f, rollW - 6f, headerPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            x += rollW
            drawTextInCell(canvas, strings.resultSheetStudentName, x + 4f, y + 6f, nameW - 8f, headerPaint)
            x += nameW
            specs.forEach { sp ->
                drawTextInCell(canvas, "${sp.subjectName}\n(${sp.fullMarks})", x + 2f, y + 2f, subjW - 4f, headerPaint, android.text.Layout.Alignment.ALIGN_CENTER)
                x += subjW
            }
            val totalColW = 56f
            val pctColW = 42f
            val stColW = 54f
            drawTextInCell(canvas, strings.resultSheetTotalRow, x + 2f, y + 6f, totalColW - 4f, headerPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            x += totalColW
            drawTextInCell(canvas, "%", x + 2f, y + 6f, pctColW - 4f, headerPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            x += pctColW
            drawTextInCell(canvas, strings.resultSheetOverallResult, x + 2f, y + 6f, stColW - 4f, headerPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            x += stColW
            if (sheet.isFinalExam) {
                drawTextInCell(canvas, "Merit", x + 2f, y + 6f, 48f - 4f, headerPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            }
            y += hHeight
        }

        drawHeader()

        val sortedRows = if (sheet.isFinalExam) {
            sheet.studentSummaries.sortedWith(
                compareBy<com.example.data.model.StudentExamResultSummary> { it.meritPosition ?: Int.MAX_VALUE }
                    .thenBy { it.student.rollSortKey() }
            )
        } else {
            sheet.studentSummaries
        }

        sortedRows.forEach { s ->
            val rHeight = 22f
            if (y + rHeight > pageHeight - 30f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 30f
                drawHeader()
            }
            canvas.drawRect(margin, y, pageWidth - margin, y + rHeight, borderPaint)
            var x = margin
            drawTextInCell(canvas, s.student.rollNumber, x + 3f, y + 5f, rollW - 6f, cellPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            x += rollW
            drawTextInCell(canvas, s.student.primaryName(), x + 4f, y + 5f, nameW - 8f, cellPaint)
            x += nameW
            specs.forEach { sp ->
                val ev = s.subjectEvaluations.firstOrNull { it.spec.subjectId == sp.subjectId }
                val txt = when {
                    ev?.isAbsPlusFail == true || ev?.isAbsent == true -> "ABS+ F"
                    ev?.isMissingInHeldExam == true -> "F"
                    ev?.obtained != null -> com.example.data.model.ExamResultCalculator.formatMark(ev.obtained)
                    else -> "—"
                }
                drawTextInCell(canvas, txt, x + 2f, y + 5f, subjW - 4f, cellPaint, android.text.Layout.Alignment.ALIGN_CENTER)
                x += subjW
            }
            val totalColW = 56f
            val pctColW = 42f
            val stColW = 54f
            val hasVisibleTotal = s.scoredCount > 0 || s.outcome == com.example.data.model.ExamPassOutcome.FAIL
            val totStr = if (hasVisibleTotal) com.example.data.model.ExamResultCalculator.formatMark(s.totalObtained) else "—"
            drawTextInCell(canvas, totStr, x + 2f, y + 5f, totalColW - 4f, cellPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            x += totalColW
            drawTextInCell(canvas, if (hasVisibleTotal) "${s.percentage}%" else "—", x + 2f, y + 5f, pctColW - 4f, cellPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            x += pctColW
            drawTextInCell(canvas, strings.localizeOutcome(s.outcome.name), x + 2f, y + 5f, stColW - 4f, cellPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            x += stColW
            if (sheet.isFinalExam) {
                val meritStr = s.meritPosition?.let { "#$it" } ?: "—"
                drawTextInCell(canvas, meritStr, x + 2f, y + 5f, 44f, cellPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            }
            y += rHeight
        }

        doc.finishPage(page)
        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    fun buildClassExamResultCsvBytes(
        sheet: com.example.data.model.ClassExamResultSheet
    ): ByteArray {
        fun csvCell(raw: String): String {
            val escaped = raw.replace("\"", "\"\"")
            return "\"$escaped\""
        }
        val sb = StringBuilder()
        sb.append('\uFEFF')
        val headers = buildList {
            add("Roll No")
            add("Student Name")
            add("Class")
            sheet.applicableSpecs.forEach { add("${it.subjectName} (/${it.fullMarks})") }
            add("Total Obtained")
            add("Full Marks")
            add("Percentage %")
            add("GPA")
            add("Result")
            if (sheet.isFinalExam) add("Final Merit Rank")
        }
        sb.appendLine(headers.joinToString(",") { csvCell(it) })

        val rows = if (sheet.isFinalExam) {
            sheet.studentSummaries.sortedWith(
                compareBy<com.example.data.model.StudentExamResultSummary> { it.meritPosition ?: Int.MAX_VALUE }
                    .thenBy { it.student.rollSortKey() }
            )
        } else {
            sheet.studentSummaries
        }

        rows.forEach { s ->
            val cols = buildList {
                add(s.student.rollNumber)
                add(s.student.primaryName())
                add(s.student.classLevel)
                sheet.applicableSpecs.forEach { sp ->
                    val ev = s.subjectEvaluations.firstOrNull { it.spec.subjectId == sp.subjectId }
                    add(
                        when {
                            ev?.isAbsPlusFail == true || ev?.isAbsent == true -> "ABS+ F"
                            ev?.isMissingInHeldExam == true -> "F"
                            ev?.obtained != null -> com.example.data.model.ExamResultCalculator.formatMark(ev.obtained)
                            else -> ""
                        }
                    )
                }
                val hasVisible = s.scoredCount > 0 || s.outcome == com.example.data.model.ExamPassOutcome.FAIL
                add(if (hasVisible) com.example.data.model.ExamResultCalculator.formatMark(s.totalObtained) else "")
                add(s.configuredFullMarks.toString())
                add(if (hasVisible) "${s.percentage}%" else "")
                add(if (hasVisible) com.example.data.model.ExamResultCalculator.formatGpa(s.gpa) else "")
                add(s.outcome.name)
                if (sheet.isFinalExam) add(s.meritPosition?.toString().orEmpty())
            }
            sb.appendLine(cols.joinToString(",") { csvCell(it) })
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun docxParagraph(text: String, bold: Boolean, sizeHalfPts: Int): String {
        val rPr = buildString {
            append("<w:rPr>")
            if (bold) append("<w:b/>")
            append("<w:sz w:val=\"$sizeHalfPts\"/>")
            append("</w:rPr>")
        }
        return "<w:p><w:r>$rPr<w:t xml:space=\"preserve\">$text</w:t></w:r></w:p>"
    }

    private fun packageDocx(bodyParagraphsXml: String): ByteArray {
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $bodyParagraphsXml
    <w:sectPr/>
  </w:body>
</w:document>"""

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypes.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(rels.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return baos.toByteArray()
    }

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    // ─────────────────────────── TEACHER ID CARD PDF & PRINT ───────────────────────────

    fun buildTeacherIdCardFileName(
        member: com.example.data.model.SchoolTeacherMember,
        ext: String = "pdf"
    ): String {
        val cleanName = sanitizeFileSegment(member.effectiveDisplayName(), "Teacher")
        val cleanIpemis = sanitizeFileSegment(member.ipemisId, "ID")
        return "Teacher_ID_Card_${cleanName}_${cleanIpemis}.${ext.trimStart('.')}"
    }

    /**
     * Generates a vector A4 PDF containing Front & Back sides of a Teacher ID Card
     * at exact CR80 physical print dimensions: 54 mm x 85.6 mm (153.07 pt x 242.65 pt).
     */
    fun buildTeacherIdCardPdfBytes(
        member: com.example.data.model.SchoolTeacherMember,
        schoolNameEn: String,
        schoolNameBn: String,
        displaySchoolCode: String,
        emisCode: String,
        upazilaDistrict: String,
        teacherPhotoBytes: ByteArray?,
        year: Int = 2026
    ): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        // Exact CR80 dimensions at 72 DPI: 54mm = 153.07pt, 85.6mm = 242.65pt
        val cardW = 153.07f
        val cardH = 242.65f
        val gap = 28f
        val totalPairW = cardW * 2f + gap
        val startX = (pageWidth - totalPairW) / 2f
        val startY = 120f

        val pageTitlePaint = android.text.TextPaint().apply {
            color = Color.rgb(0, 106, 78)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val pageSubPaint = android.text.TextPaint().apply {
            color = Color.rgb(75, 85, 80)
            textSize = 8.5f
            isAntiAlias = true
        }
        drawTextInCell(
            canvas,
            schoolNameBn.ifBlank { schoolNameEn },
            36f,
            46f,
            pageWidth - 72f,
            pageTitlePaint,
            android.text.Layout.Alignment.ALIGN_CENTER
        )
        drawTextInCell(
            canvas,
            "Teacher Identity Card (CR80 Standard Print Size: 54 mm × 85.6 mm) • Cut along dashed lines",
            36f,
            66f,
            pageWidth - 72f,
            pageSubPaint,
            android.text.Layout.Alignment.ALIGN_CENTER
        )

        val dashPaint = Paint().apply {
            color = Color.rgb(150, 160, 155)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(3f, 2f), 0f)
        }
        val emeraldFill = Paint().apply {
            color = Color.rgb(0, 106, 78)
            style = Paint.Style.FILL
        }
        val goldFill = Paint().apply {
            color = Color.rgb(217, 119, 6)
            style = Paint.Style.FILL
        }
        val cardBgPaint = Paint().apply {
            color = Color.rgb(251, 253, 252)
            style = Paint.Style.FILL
        }
        val softChipFill = Paint().apply {
            color = Color.rgb(232, 244, 239)
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint().apply {
            color = Color.rgb(0, 106, 78)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val subtleBorderPaint = Paint().apply {
            color = Color.rgb(190, 205, 198)
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }

        // Helper text paints scaled cleanly for 153pt CR80 card
        val headerWhiteBold = android.text.TextPaint().apply {
            color = Color.WHITE
            textSize = 6.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headerWhiteSub = android.text.TextPaint().apply {
            color = Color.rgb(225, 245, 235)
            textSize = 5.3f
            isAntiAlias = true
        }
        val ribbonText = android.text.TextPaint().apply {
            color = Color.WHITE
            textSize = 5.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val nameBnPaint = android.text.TextPaint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val nameEnPaint = android.text.TextPaint().apply {
            color = Color.rgb(51, 65, 85)
            textSize = 6.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val desigPaint = android.text.TextPaint().apply {
            color = Color.rgb(0, 92, 68)
            textSize = 6.0f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelMicroPaint = android.text.TextPaint().apply {
            color = Color.rgb(90, 102, 96)
            textSize = 5.2f
            isAntiAlias = true
        }
        val valueMicroBoldPaint = android.text.TextPaint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 5.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        val valueMicroSansPaint = android.text.TextPaint().apply {
            color = Color.rgb(20, 28, 24)
            textSize = 5.7f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val placeholderPaint = android.text.TextPaint().apply {
            color = Color.rgb(110, 122, 118)
            textSize = 6.0f
            isAntiAlias = true
        }

        // Labels above cards
        drawTextInCell(canvas, "FRONT SIDE (54 × 85.6 mm)", startX, startY - 14f, cardW, pageSubPaint, android.text.Layout.Alignment.ALIGN_CENTER)
        drawTextInCell(canvas, "BACK SIDE (54 × 85.6 mm)", startX + cardW + gap, startY - 14f, cardW, pageSubPaint, android.text.Layout.Alignment.ALIGN_CENTER)

        // ── FRONT CARD ──────────────────────────────────────────────────────────────
        val fx = startX
        val fy = startY
        canvas.drawRect(fx - 3f, fy - 3f, fx + cardW + 3f, fy + cardH + 3f, dashPaint)
        val frontRect = RectF(fx, fy, fx + cardW, fy + cardH)
        canvas.save()
        val frontClip = android.graphics.Path().apply {
            addRoundRect(frontRect, 6f, 6f, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(frontClip)
        canvas.drawRect(frontRect, cardBgPaint)

        // Top Emerald Header
        val headerH = 38f
        canvas.drawRect(fx, fy, fx + cardW, fy + headerH, emeraldFill)
        drawTextInCell(
            canvas,
            schoolNameBn.ifBlank { schoolNameEn },
            fx + 5f,
            fy + 5f,
            cardW - 10f,
            headerWhiteBold,
            android.text.Layout.Alignment.ALIGN_CENTER
        )
        drawTextInCell(
            canvas,
            schoolNameEn,
            fx + 5f,
            fy + 20f,
            cardW - 10f,
            headerWhiteSub,
            android.text.Layout.Alignment.ALIGN_CENTER
        )
        // Ribbon
        val ribbonTop = fy + headerH
        val ribbonH = 12f
        canvas.drawRect(fx, ribbonTop, fx + cardW, ribbonTop + ribbonH, goldFill)
        drawTextInCell(
            canvas,
            "শিক্ষক পরিচিতি পত্র • TEACHER ID CARD",
            fx + 4f,
            ribbonTop + 2.2f,
            cardW - 8f,
            ribbonText,
            android.text.Layout.Alignment.ALIGN_CENTER
        )

        // Centered Photo Box (3:4 portrait)
        val pW = 50f
        val pH = 62f
        val pX = fx + (cardW - pW) / 2f
        val pY = ribbonTop + ribbonH + 7f
        val photoRect = RectF(pX, pY, pX + pW, pY + pH)
        drawStudentPhotoBox(
            canvas = canvas,
            photoBytes = teacherPhotoBytes,
            rect = photoRect,
            borderPaint = cardBorderPaint,
            bgPaint = softChipFill,
            placeholderPaint = placeholderPaint,
            scale = 0.55f
        )

        var cy = pY + pH + 5f
        val bnTitle = member.nameBn.trim().ifBlank { member.name.trim() }.ifBlank { member.nameEn.trim() }.ifBlank { "Teacher" }
        val enTitle = member.nameEn.trim().takeIf { it.isNotBlank() && !it.equals(bnTitle, ignoreCase = true) }.orEmpty()
        drawTextInCell(canvas, bnTitle, fx + 6f, cy, cardW - 12f, nameBnPaint, android.text.Layout.Alignment.ALIGN_CENTER)
        cy += if (bnTitle.length > 22) 17f else 11f
        if (enTitle.isNotBlank()) {
            drawTextInCell(canvas, enTitle, fx + 6f, cy, cardW - 12f, nameEnPaint, android.text.Layout.Alignment.ALIGN_CENTER)
            cy += 9f
        }

        val desigLabel = member.designation.trim().ifBlank {
            if (member.role.equals(com.example.data.model.TeacherRoles.ADMIN, ignoreCase = true)) {
                "প্রধান শিক্ষক / Admin"
            } else {
                "সহকারী শিক্ষক"
            }
        }
        val pillRect = RectF(fx + 14f, cy + 1f, fx + cardW - 14f, cy + 12.5f)
        canvas.drawRoundRect(pillRect, 4f, 4f, softChipFill)
        drawTextInCell(canvas, desigLabel, pillRect.left + 3f, cy + 3f, pillRect.width() - 6f, desigPaint, android.text.Layout.Alignment.ALIGN_CENTER)
        cy += 16f

        // Info Box (IPEMIS ID, Mobile, Class Duty)
        val infoTop = cy
        val infoBottom = fy + cardH - 22f
        val infoRect = RectF(fx + 7f, infoTop, fx + cardW - 7f, maxOf(infoTop + 34f, infoBottom))
        canvas.drawRoundRect(infoRect, 4f, 4f, Paint().apply { color = Color.WHITE; style = Paint.Style.FILL })
        canvas.drawRoundRect(infoRect, 4f, 4f, subtleBorderPaint)

        var ry = infoTop + 3.5f
        drawTextInCell(canvas, "IPEMIS ID:", fx + 11f, ry, 40f, labelMicroPaint)
        drawTextInCell(canvas, member.ipemisId.trim().ifBlank { "—" }, fx + 49f, ry, cardW - 60f, valueMicroBoldPaint)
        ry += 11f
        drawTextInCell(canvas, "Mobile:", fx + 11f, ry, 34f, labelMicroPaint)
        drawTextInCell(canvas, member.phoneNumber.trim().ifBlank { "—" }, fx + 45f, ry, cardW - 56f, valueMicroBoldPaint)
        ry += 11f
        if (member.classTeacherOf.isNotBlank()) {
            drawTextInCell(canvas, "Class:", fx + 11f, ry, 34f, labelMicroPaint)
            drawTextInCell(canvas, member.classTeacherOf.trim(), fx + 45f, ry, cardW - 56f, valueMicroSansPaint)
        } else {
            drawTextInCell(canvas, "School:", fx + 11f, ry, 34f, labelMicroPaint)
            drawTextInCell(canvas, "Code $displaySchoolCode", fx + 45f, ry, cardW - 56f, valueMicroBoldPaint)
        }

        // Bottom Signature Footer Strip
        val footY = fy + cardH - 15f
        canvas.drawRect(fx, footY, fx + cardW, fy + cardH, emeraldFill)
        drawTextInCell(
            canvas,
            "Code: $displaySchoolCode • EMIS: $emisCode",
            fx + 5f,
            footY + 4f,
            cardW - 10f,
            headerWhiteSub,
            android.text.Layout.Alignment.ALIGN_CENTER
        )
        canvas.restore()
        canvas.drawRoundRect(frontRect, 6f, 6f, cardBorderPaint)

        // ── BACK CARD ───────────────────────────────────────────────────────────────
        val bx = startX + cardW + gap
        val by = startY
        canvas.drawRect(bx - 3f, by - 3f, bx + cardW + 3f, by + cardH + 3f, dashPaint)
        val backRect = RectF(bx, by, bx + cardW, by + cardH)
        canvas.save()
        val backClip = android.graphics.Path().apply {
            addRoundRect(backRect, 6f, 6f, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(backClip)
        canvas.drawRect(backRect, cardBgPaint)

        canvas.drawRect(bx, by, bx + cardW, by + 24f, emeraldFill)
        drawTextInCell(
            canvas,
            "SCHOOL & VERIFICATION INFO",
            bx + 5f,
            by + 7.5f,
            cardW - 10f,
            headerWhiteBold,
            android.text.Layout.Alignment.ALIGN_CENTER
        )

        var bcy = by + 34f
        val backLines = buildList {
            add("School (BN)" to schoolNameBn.ifBlank { schoolNameEn })
            add("School (EN)" to schoolNameEn)
            add("School Code" to displaySchoolCode)
            add("EMIS Code" to emisCode)
            if (upazilaDistrict.isNotBlank()) add("Location" to upazilaDistrict)
            add("IPEMIS ID" to member.ipemisId.trim().ifBlank { "—" })
            add("Issue Year" to year.toString())
        }
        backLines.forEach { (k, v) ->
            drawTextInCell(canvas, "$k:", bx + 9f, bcy, 44f, labelMicroPaint)
            drawTextInCell(canvas, v, bx + 53f, bcy, cardW - 62f, valueMicroSansPaint)
            bcy += if (v.length > 26) 16f else 11.5f
        }

        val noticeRect = RectF(bx + 8f, by + cardH - 74f, bx + cardW - 8f, by + cardH - 38f)
        canvas.drawRoundRect(noticeRect, 4f, 4f, softChipFill)
        drawTextInCell(
            canvas,
            "এই পরিচয়পত্রটি বিদ্যালয়ের সম্পত্তি। পাওয়া গেলে প্রধান শিক্ষক বরাবর ফেরত দিন।\nIf found, please return to School Office.",
            bx + 12f,
            noticeRect.top + 5f,
            cardW - 24f,
            labelMicroPaint,
            android.text.Layout.Alignment.ALIGN_CENTER
        )

        val sigLineY = by + cardH - 22f
        canvas.drawLine(bx + 36f, sigLineY, bx + cardW - 36f, sigLineY, subtleBorderPaint)
        drawTextInCell(
            canvas,
            "প্রধান শিক্ষকের স্বাক্ষর • Head Teacher",
            bx + 10f,
            sigLineY + 3f,
            cardW - 20f,
            labelMicroPaint,
            android.text.Layout.Alignment.ALIGN_CENTER
        )
        canvas.restore()
        canvas.drawRoundRect(backRect, 6f, 6f, cardBorderPaint)

        doc.finishPage(page)
        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    private tailrec fun findActivity(context: Context): android.app.Activity? = when (context) {
        is android.app.Activity -> context
        is android.content.ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }

    fun printPdfBytes(
        context: Context,
        jobName: String,
        pdfBytes: ByteArray,
        fallbackShareFileName: String = "document.pdf",
        pageCount: Int = android.print.PrintDocumentInfo.PAGE_COUNT_UNKNOWN
    ) {
        val activity = findActivity(context)
        val printManager = activity?.getSystemService(Context.PRINT_SERVICE) as? android.print.PrintManager
        if (printManager == null) {
            shareFile(context, fallbackShareFileName, "application/pdf", pdfBytes, jobName)
            return
        }
        val resolvedPageCount = if (pageCount > 0) pageCount else android.print.PrintDocumentInfo.PAGE_COUNT_UNKNOWN
        val adapter = object : android.print.PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: android.print.PrintAttributes?,
                newAttributes: android.print.PrintAttributes?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = android.print.PrintDocumentInfo.Builder(sanitizeUnicodeFileName(fallbackShareFileName))
                    .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(resolvedPageCount)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out android.print.PageRange>?,
                destination: android.os.ParcelFileDescriptor?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (cancellationSignal?.isCanceled == true || destination == null) {
                    callback?.onWriteCancelled()
                    return
                }
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        out.write(pdfBytes)
                    }
                    callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        val attrs = android.print.PrintAttributes.Builder()
            .setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A4)
            .build()
        printManager.print(jobName, adapter, attrs)
    }
}
