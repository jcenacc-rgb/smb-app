package com.example.export

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.LessonPlanRecord
import com.example.data.model.SchoolRoutineDoc
import com.example.data.model.SchoolWorkspace
import com.example.data.model.SmartRoutineDefaults
import java.io.ByteArrayOutputStream

/**
 * Dedicated A4 PDF & Share Text generator for Smart Class Routines and NCTB Digital Lesson Plans.
 */
object RoutineAndLessonExporter {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 32f

    fun buildRoutinePdfBytes(
        workspace: SchoolWorkspace?,
        routines: List<SchoolRoutineDoc>,
        focusClassLevel: String?,
        teacherFilterName: String?,
        isBangla: Boolean
    ): ByteArray {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10f
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F4C81")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val headerFill = Paint().apply { color = Color.parseColor("#0F4C81") }
        val breakFill = Paint().apply { color = Color.parseColor("#FEF3C7") }
        val altFill = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        val schoolName = workspace?.schoolName?.ifBlank { "My School" } ?: "My School"
        val codeLine = "School Code: ${workspace?.effectiveDisplaySchoolCode().orEmpty()}  •  EMIS: ${workspace?.effectiveEmisCode().orEmpty()}"
        val reportHeading = when {
            !teacherFilterName.isNullOrBlank() ->
                if (isBangla) "শিক্ষকের ক্লাস রুটিন: $teacherFilterName" else "Teacher Class Schedule: $teacherFilterName"
            !focusClassLevel.isNullOrBlank() ->
                if (isBangla) "শ্রেণি রুটিন: $focusClassLevel" else "Class Routine: $focusClassLevel"
            else ->
                if (isBangla) "পূর্ণ বিদ্যালয় ক্লাস রুটিন (রবি–বৃহঃ)" else "Complete School Routine (Sun–Thu)"
        }

        var y = MARGIN

        fun drawHeader() {
            y = MARGIN
            canvas.drawText(schoolName, MARGIN, y + 14f, titlePaint)
            y += 18f
            canvas.drawText(codeLine, MARGIN, y + 10f, subtitlePaint)
            y += 14f
            canvas.drawText(reportHeading, MARGIN, y + 12f, sectionPaint)
            y += 22f
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_H - MARGIN) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                canvas = page.canvas
                drawHeader()
            }
        }

        drawHeader()

        val targetRoutines = if (!focusClassLevel.isNullOrBlank()) {
            routines.filter { it.classLevel.equals(focusClassLevel, ignoreCase = true) }
        } else {
            routines
        }

        val tableW = PAGE_W - MARGIN * 2f
        val colWidths = listOf(tableW * 0.16f, tableW * 0.22f, tableW * 0.36f, tableW * 0.26f)
        val headers = if (isBangla) {
            listOf("দিন", "সময়", "বিষয় / বিরতি", "শিক্ষক / শ্রেণি")
        } else {
            listOf("Day", "Time", "Subject / Break", "Teacher / Class")
        }

        targetRoutines.forEach { routine ->
            val matchingRows = mutableListOf<List<String>>()
            val matchingIsBreak = mutableListOf<Boolean>()

            SmartRoutineDefaults.WEEK_DAYS.forEach { (dayKey, _, _) ->
                val dayName = SmartRoutineDefaults.dayLabel(dayKey, isBangla)
                routine.dayPeriods(dayKey).forEach { slot ->
                    if (!teacherFilterName.isNullOrBlank()) {
                        if (slot.isBreak) return@forEach
                        val tLow = slot.teacherName.trim().lowercase()
                        val filterLow = teacherFilterName.trim().lowercase()
                        if (tLow.isBlank() || (!tLow.contains(filterLow) && !filterLow.contains(tLow))) {
                            return@forEach
                        }
                    }
                    val teacherOrCls = if (!teacherFilterName.isNullOrBlank()) {
                        "${routine.classLevel} • ${slot.teacherName.ifBlank { teacherFilterName }}"
                    } else if (slot.isBreak) {
                        "—"
                    } else {
                        slot.teacherName.ifBlank { if (isBangla) "নির্ধারিত নয়" else "Unassigned" }
                    }
                    matchingRows += listOf(
                        dayName,
                        slot.effectiveTimeRange(),
                        slot.effectiveSubjectOrBreak(isBangla),
                        teacherOrCls
                    )
                    matchingIsBreak += slot.isBreak
                }
            }

            if (matchingRows.isEmpty()) return@forEach

            ensureSpace(56f)
            val clsTitle = "${routine.classLevel}  —  ${routine.shiftLabel.ifBlank { SmartRoutineDefaults.defaultShiftLabel(routine.classLevel, isBangla) }}"
            canvas.drawText(clsTitle, MARGIN, y + 12f, sectionPaint)
            y += 18f

            // Header row
            val headerRect = RectF(MARGIN, y, MARGIN + tableW, y + 22f)
            canvas.drawRect(headerRect, headerFill)
            var cx = MARGIN
            headers.forEachIndexed { idx, h ->
                drawStaticCell(canvas, h, cx + 4f, y + 5f, colWidths[idx] - 8f, cellHeaderPaint)
                cx += colWidths[idx]
            }
            y += 22f

            matchingRows.forEachIndexed { rowIdx, cols ->
                val rowH = 22f
                ensureSpace(rowH + 6f)
                val rect = RectF(MARGIN, y, MARGIN + tableW, y + rowH)
                if (matchingIsBreak[rowIdx]) {
                    canvas.drawRect(rect, breakFill)
                } else if (rowIdx % 2 == 1) {
                    canvas.drawRect(rect, altFill)
                }
                canvas.drawRect(rect, borderPaint)

                var cellX = MARGIN
                cols.forEachIndexed { cIdx, txt ->
                    drawStaticCell(canvas, txt, cellX + 4f, y + 5f, colWidths[cIdx] - 8f, cellTextPaint)
                    if (cIdx > 0) {
                        canvas.drawLine(cellX, y, cellX, y + rowH, borderPaint)
                    }
                    cellX += colWidths[cIdx]
                }
                y += rowH
            }
            y += 14f
        }

        doc.finishPage(page)
        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    fun buildLessonPlanPdfBytes(
        workspace: SchoolWorkspace?,
        plan: LessonPlanRecord,
        isBangla: Boolean
    ): ByteArray {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10f
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F4C81")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
        }
        val headerFill = Paint().apply { color = Color.parseColor("#0F4C81") }
        val cellHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val cardFill = Paint().apply { color = Color.parseColor("#F8FAFC") }

        val schoolName = workspace?.schoolName?.ifBlank { "My School" } ?: "My School"
        val tableW = PAGE_W - MARGIN * 2f
        var y = MARGIN

        fun drawHeader() {
            y = MARGIN
            canvas.drawText(schoolName, MARGIN, y + 14f, titlePaint)
            y += 18f
            val planTitle = if (isBangla) "ডিজিটাল পাঠ পরিকল্পনা (NCTB)" else "Digital Lesson Plan (NCTB)"
            canvas.drawText(planTitle, MARGIN, y + 11f, labelPaint)
            y += 18f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_H - MARGIN) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                canvas = page.canvas
                drawHeader()
            }
        }

        drawHeader()

        // Metadata box
        val metaLines = listOf(
            "${if (isBangla) "শ্রেণি:" else "Class:"} ${plan.classLevel}   •   ${if (isBangla) "বিষয়:" else "Subject:"} ${plan.subjectName.ifBlank { "—" }}",
            "${if (isBangla) "পাঠের শিরোনাম:" else "Lesson Title:"} ${plan.lessonTitle.ifBlank { "—" }}",
            "${if (isBangla) "শিক্ষক:" else "Teacher:"} ${plan.teacherName.ifBlank { "—" }}   •   ${if (isBangla) "তারিখ:" else "Date:"} ${plan.dateText.ifBlank { "—" }}   •   ${if (isBangla) "সময়:" else "Duration:"} ${plan.durationText.ifBlank { "—" }}"
        )
        val metaRect = RectF(MARGIN, y, MARGIN + tableW, y + 58f)
        canvas.drawRoundRect(metaRect, 6f, 6f, cardFill)
        canvas.drawRoundRect(metaRect, 6f, 6f, borderPaint)
        var my = y + 8f
        metaLines.forEach { line ->
            drawStaticCell(canvas, line, MARGIN + 8f, my, tableW - 16f, bodyPaint)
            my += 16f
        }
        y += 68f

        fun drawLabeledBlock(title: String, content: String) {
            if (content.isBlank()) return
            val layout = buildStaticLayout(content, (tableW - 16f).toInt(), bodyPaint)
            val blockH = (layout.height + 26f).coerceAtLeast(42f)
            ensureSpace(blockH + 8f)
            canvas.drawText(title, MARGIN, y + 11f, labelPaint)
            y += 15f
            val rect = RectF(MARGIN, y, MARGIN + tableW, y + layout.height + 12f)
            canvas.drawRoundRect(rect, 4f, 4f, cardFill)
            canvas.drawRoundRect(rect, 4f, 4f, borderPaint)
            canvas.save()
            canvas.translate(MARGIN + 8f, y + 6f)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 20f
        }

        drawLabeledBlock(if (isBangla) "শিখনফল (Learning Outcomes)" else "Learning Outcomes", plan.learningOutcomes)
        drawLabeledBlock(if (isBangla) "পদ্ধতি ও কৌশল (Methods & Techniques)" else "Methods & Techniques", plan.methodsTechniques)
        drawLabeledBlock(if (isBangla) "উপকরণ (Teaching Aids)" else "Teaching Aids", plan.teachingAids)

        // 3-Stage Lesson Matrix
        ensureSpace(70f)
        canvas.drawText(if (isBangla) "৩-ধাপ পাঠ সঞ্চালন ছক" else "3-Stage Lesson Delivery Matrix", MARGIN, y + 11f, labelPaint)
        y += 16f

        val stageColW = listOf(tableW * 0.22f, tableW * 0.39f, tableW * 0.39f)
        val headerRect = RectF(MARGIN, y, MARGIN + tableW, y + 22f)
        canvas.drawRect(headerRect, headerFill)
        val stageHeaders = if (isBangla) {
            listOf("ধাপ ও সময়", "শিক্ষকের কার্যক্রম", "শিক্ষার্থীর কার্যক্রম")
        } else {
            listOf("Stage & Time", "Teacher Activities", "Student Activities")
        }
        var hx = MARGIN
        stageHeaders.forEachIndexed { idx, txt ->
            drawStaticCell(canvas, txt, hx + 4f, y + 5f, stageColW[idx] - 8f, cellHeaderPaint)
            hx += stageColW[idx]
        }
        y += 22f

        plan.stages.forEach { st ->
            val stLabel = buildString {
                append(st.localizedTitle(isBangla))
                if (st.durationMinutes.isNotBlank()) append("\n(${st.durationMinutes} min)")
            }
            val tText = st.teacherActivity.ifBlank { "—" }
            val sText = st.studentActivity.ifBlank { "—" }

            val l1 = buildStaticLayout(stLabel, (stageColW[0] - 8f).toInt(), bodyPaint)
            val l2 = buildStaticLayout(tText, (stageColW[1] - 8f).toInt(), bodyPaint)
            val l3 = buildStaticLayout(sText, (stageColW[2] - 8f).toInt(), bodyPaint)
            val rowH = (maxOf(l1.height, l2.height, l3.height) + 14f).coerceAtLeast(36f)
            ensureSpace(rowH + 6f)

            val rowRect = RectF(MARGIN, y, MARGIN + tableW, y + rowH)
            canvas.drawRect(rowRect, borderPaint)
            canvas.drawLine(MARGIN + stageColW[0], y, MARGIN + stageColW[0], y + rowH, borderPaint)
            canvas.drawLine(MARGIN + stageColW[0] + stageColW[1], y, MARGIN + stageColW[0] + stageColW[1], y + rowH, borderPaint)

            listOf(l1 to MARGIN, l2 to MARGIN + stageColW[0], l3 to MARGIN + stageColW[0] + stageColW[1]).forEach { (lay, xStart) ->
                canvas.save()
                canvas.translate(xStart + 4f, y + 6f)
                lay.draw(canvas)
                canvas.restore()
            }
            y += rowH
        }
        y += 14f

        // Remedial Corner
        val remedialSummary = buildString {
            if (plan.remedialMinutes.isNotBlank()) {
                append("${if (isBangla) "অতিরিক্ত সময়:" else "Extra Time:"} ${plan.remedialMinutes} min\n")
            }
            if (plan.remedialStudentNames.isNotEmpty()) {
                append("${if (isBangla) "লক্ষ্যভুক্ত শিক্ষার্থী:" else "Targeted Students:"} ${plan.remedialStudentNames.joinToString(", ")}\n")
            }
            if (plan.remedialNotes.isNotBlank()) {
                append(plan.remedialNotes)
            }
        }.trim()
        if (remedialSummary.isNotBlank()) {
            drawLabeledBlock(if (isBangla) "নিরাময়মূলক সহায়তা কর্নার (Remedial Corner)" else "Remedial Corner", remedialSummary)
        }

        doc.finishPage(page)
        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    fun buildLessonPlanShareText(plan: LessonPlanRecord, schoolName: String, isBangla: Boolean): String = buildString {
        appendLine(if (isBangla) "📘 *ডিজিটাল পাঠ পরিকল্পনা*" else "📘 *Digital Lesson Plan*")
        if (schoolName.isNotBlank()) appendLine(schoolName)
        appendLine("${if (isBangla) "শ্রেণি:" else "Class:"} ${plan.classLevel} | ${if (isBangla) "বিষয়:" else "Subject:"} ${plan.subjectName.ifBlank { "—" }}")
        if (plan.lessonTitle.isNotBlank()) appendLine("${if (isBangla) "পাঠ:" else "Lesson:"} ${plan.lessonTitle}")
        if (plan.teacherName.isNotBlank() || plan.dateText.isNotBlank()) {
            appendLine("${plan.teacherName} • ${plan.dateText} • ${plan.durationText}")
        }
        if (plan.learningOutcomes.isNotBlank()) {
            appendLine()
            appendLine("${if (isBangla) "🎯 শিখনফল:" else "🎯 Outcomes:"}\n${plan.learningOutcomes}")
        }
        if (plan.methodsTechniques.isNotBlank()) {
            appendLine("${if (isBangla) "🧠 কৌশল:" else "🧠 Methods:"} ${plan.methodsTechniques}")
        }
        if (plan.teachingAids.isNotBlank()) {
            appendLine("${if (isBangla) "🧰 উপকরণ:" else "🧰 Teaching Aids:"} ${plan.teachingAids}")
        }
        plan.stages.forEach { st ->
            if (st.teacherActivity.isNotBlank() || st.studentActivity.isNotBlank()) {
                appendLine()
                appendLine("*${st.localizedTitle(isBangla)}* (${st.durationMinutes.ifBlank { "—" }} min)")
                if (st.teacherActivity.isNotBlank()) appendLine("• Teacher: ${st.teacherActivity}")
                if (st.studentActivity.isNotBlank()) appendLine("• Students: ${st.studentActivity}")
            }
        }
        if (plan.remedialStudentNames.isNotEmpty() || plan.remedialNotes.isNotBlank()) {
            appendLine()
            appendLine(if (isBangla) "🩹 *নিরাময়মূলক কর্নার:*" else "🩹 *Remedial Corner:*")
            if (plan.remedialStudentNames.isNotEmpty()) appendLine(plan.remedialStudentNames.joinToString(", "))
            if (plan.remedialNotes.isNotBlank()) appendLine(plan.remedialNotes)
        }
    }

    private fun buildStaticLayout(text: String, widthPx: Int, paint: TextPaint): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(24))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.5f, 1.05f)
            .setIncludePad(false)
            .build()

    private fun drawStaticCell(
        canvas: android.graphics.Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint
    ) {
        val layout = buildStaticLayout(text, width.toInt(), paint)
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
