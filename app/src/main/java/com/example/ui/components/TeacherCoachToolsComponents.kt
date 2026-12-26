package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ScatterPlot
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.i18n.LocalLiteMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BenchSeatPair
import com.example.data.model.ClassLevels
import com.example.data.model.ScatterQuadrant
import com.example.data.model.ScatterStudentPoint
import com.example.data.model.StudentCoachingProfile
import com.example.data.model.StudentRecord
import com.example.data.model.StudyBuddyPairing
import com.example.data.model.TeacherClassroomCoachEngine
import com.example.data.model.VoiceObservationHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SemanticIronGold
import com.example.ui.theme.SemanticOnPassGreenContainer
import com.example.ui.theme.SemanticPassGreen
import com.example.ui.theme.SemanticPassGreenContainer
import com.example.ui.theme.SemanticWarningAmber

/**
 * STRICTLY TEACHER-ONLY: Head-to-Head Dual-Polygon Comparison against a peer in the same class.
 */
@Composable
fun HeadToHeadComparisonCard(
    primaryProfile: StudentCoachingProfile,
    peerProfiles: List<StudentCoachingProfile>,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    val candidates = remember(primaryProfile.student.id, peerProfiles) {
        peerProfiles.filter { it.student.id != primaryProfile.student.id }
    }
    var selectedPeerId by remember(primaryProfile.student.id) { mutableStateOf(candidates.firstOrNull()?.student?.id) }
    val selectedPeer = remember(candidates, selectedPeerId) {
        candidates.firstOrNull { it.student.id == selectedPeerId } ?: candidates.firstOrNull()
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (isBangla) "মুখোমুখি শিক্ষার্থী তুলনা (Teacher Only)" else "Head-to-Head Student Comparison",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (selectedPeer == null) {
                Text(
                    text = if (isBangla) "একই শ্রেণিতে অন্তত ২ জন শিক্ষার্থী থাকলে তুলনা করা যাবে।" else "Need at least 2 students in the same class for comparison.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    candidates.take(20).forEach { peer ->
                        FilterChip(
                            selected = peer.student.id == selectedPeer.student.id,
                            onClick = { selectedPeerId = peer.student.id },
                            label = {
                                Text("${peer.student.primaryName()} (${ClassLevels.shortLabel(peer.student.classLevel)}-${peer.student.rollNumber})")
                            }
                        )
                    }
                }

                PentagonRadarChart(
                    axes = primaryProfile.scorecard5Metrics.map { RadarAxisMetric(it.first, it.second) },
                    comparisonAxes = selectedPeer.scorecard5Metrics.map { RadarAxisMetric(it.first, it.second) },
                    primaryLabel = primaryProfile.student.primaryName(),
                    comparisonLabel = selectedPeer.student.primaryName()
                )

                val subPairs = remember(primaryProfile, selectedPeer) {
                    primaryProfile.subjectMetrics.mapNotNull { mA ->
                        val mB = selectedPeer.subjectMetrics.firstOrNull {
                            it.subjectKey == mA.subjectKey || it.subjectName.equals(mA.subjectName, ignoreCase = true)
                        } ?: return@mapNotNull null
                        SubjectComparisonMetric(mA.subjectName, mA.avgPct, mB.avgPct)
                    }
                }
                if (subPairs.isNotEmpty()) {
                    HorizontalDivider()
                    SubjectComparisonBarChart(
                        items = subPairs,
                        studentLabel = primaryProfile.student.primaryName(),
                        classAvgLabel = selectedPeer.student.primaryName()
                    )
                }
            }
        }
    }
}

/**
 * STRICTLY TEACHER-ONLY: Suggested Study Buddy / Peer-Mentor Pairings ("Chemistry Link").
 */
@Composable
fun StudyBuddyChemistryCard(
    pairings: List<StudyBuddyPairing>,
    isBangla: Boolean,
    onOpenStudent: (StudentRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.GroupAdd, contentDescription = null, tint = SemanticPassGreen)
                Column {
                    Text(
                        text = if (isBangla) "স্টাডি বাডি ও সহপাঠী মেন্টর লিংক" else "Suggested Study Buddy Pairings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBangla) "শক্তিশালী বিষয়ে দক্ষ সহপাঠীর সাথে দুর্বল শিক্ষার্থীর জোড়া (শুধুমাত্র শিক্ষক)" else "Pairs struggling learners with high-chemistry peer mentors",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (pairings.isEmpty()) {
                Text(
                    text = if (isBangla) "পর্যাপ্ত পরীক্ষা নম্বর এন্ট্রি হলে স্বয়ংক্রিয় বাডি জোড়া তৈরি হবে।" else "Enter exam marks across subjects to compute peer mentor pairings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                pairings.forEach { pair ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = pair.targetSubjectName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Surface(color = SemanticPassGreenContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = if (isBangla) "ম্যাচ স্কোর ${pair.chemistryScore}%" else "Chemistry ${pair.chemistryScore}%",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SemanticOnPassGreenContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f).clickable { onOpenStudent(pair.mentee.student) }
                                ) {
                                    Text(
                                        text = "${pair.mentee.student.primaryName()} (${pair.menteeSubjectPct}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                                Text("+", fontWeight = FontWeight.Bold)
                                Surface(
                                    color = SemanticPassGreenContainer.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f).clickable { onOpenStudent(pair.mentor.student) }
                                ) {
                                    Text(
                                        text = "${pair.mentor.student.primaryName()} (${pair.mentorSubjectPct}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SemanticOnPassGreenContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * STRICTLY TEACHER-ONLY: Classroom 2-Students-Per-Bench Layout with peer-balanced pairing.
 */
@Composable
fun ClassroomBenchFormationCard(
    classProfiles: List<StudentCoachingProfile>,
    isBangla: Boolean,
    onOpenStudent: (StudentRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var seed by remember { mutableIntStateOf(0) }
    val benches: List<BenchSeatPair> = remember(classProfiles, seed) {
        TeacherClassroomCoachEngine.buildClassroomBenches(classProfiles, seed)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.EventSeat, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Column {
                        Text(
                            text = if (isBangla) "শ্রেণিকক্ষ বেঞ্চ বিন্যাস (২ জন/বেঞ্চ)" else "Classroom Bench Formation",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBangla) "দক্ষ মেন্টরের পাশে সহপাঠী সমন্বয়" else "Peer-balanced 2-per-bench seating plan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = { seed++ },
                    modifier = Modifier.testTag("classroom_bench_rotate_button")
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBangla) "ঘোরান" else "Rotate")
                }
            }

            if (benches.isEmpty()) {
                Text(
                    text = if (isBangla) "এই শ্রেণিতে কোনো শিক্ষার্থী নেই।" else "No students in this class.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                benches.take(16).forEach { bench ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isBangla) "বেঞ্চ #${bench.benchNumber}" else "Bench #${bench.benchNumber}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isBangla) bench.reasonBn else bench.reasonEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f).clickable { onOpenStudent(bench.leftStudent.student) }
                                ) {
                                    Text(
                                        text = "${bench.leftStudent.student.primaryName()} (R-${bench.leftStudent.student.rollNumber})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                                if (bench.rightStudent != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f).clickable { onOpenStudent(bench.rightStudent.student) }
                                    ) {
                                        Text(
                                            text = "${bench.rightStudent.student.primaryName()} (R-${bench.rightStudent.student.rollNumber})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * STRICTLY TEACHER-ONLY: 4-Quadrant Correlation Scatter Plot (Attendance % vs Exam Avg %).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FourQuadrantScatterPlotCard(
    points: List<ScatterStudentPoint>,
    isBangla: Boolean,
    onOpenStudentProfile: (StudentRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPoint by remember(points) { mutableStateOf<ScatterStudentPoint?>(null) }
    val errorColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary

    fun quadrantColor(q: ScatterQuadrant): Color = when (q) {
        ScatterQuadrant.STAR_PERFORMERS -> SemanticPassGreen
        ScatterQuadrant.NEEDS_SUPPORT -> SemanticWarningAmber
        ScatterQuadrant.IRREGULAR_TALENTS -> SemanticIronGold
        ScatterQuadrant.CRITICAL_RISK -> errorColor
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.ScatterPlot, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = if (isBangla) "উপস্থিতি বনাম ফলাফল ৪-চতুর্থাংশ ম্যাট্রিক্স" else "4-Quadrant Attendance vs Exam Scatter",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBangla) "যেকোনো বিন্দুতে ট্যাপ করে শিক্ষার্থী দেখুন (X: হাজিরা%, Y: গড়%)" else "Tap any dot to inspect student (X: Attendance %, Y: Exam %)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (points.isEmpty()) {
                Text(
                    text = if (isBangla) "কোনো শিক্ষার্থী ডেটা পাওয়া যায়নি।" else "No student points available.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (LocalLiteMode.current) {
                var selectedQuadrant by remember(points) { mutableStateOf(ScatterQuadrant.CRITICAL_RISK) }
                val counts = remember(points) { points.groupingBy { it.quadrant }.eachCount() }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ScatterQuadrant.entries.forEach { q ->
                        val c = quadrantColor(q)
                        FilterChip(
                            selected = selectedQuadrant == q,
                            onClick = { selectedQuadrant = q },
                            label = {
                                Text(
                                    text = "${q.label(isBangla)} (${counts[q] ?: 0})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selectedQuadrant == q) c else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        )
                    }
                }
                val filteredPts = remember(points, selectedQuadrant) {
                    points.filter { it.quadrant == selectedQuadrant }.take(8)
                }
                if (filteredPts.isEmpty()) {
                    Text(
                        text = if (isBangla) "এই বিভাগে কোনো শিক্ষার্থী নেই।" else "No students in this quadrant.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        filteredPts.forEach { pt ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenStudentProfile(pt.profile.student) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${pt.profile.student.primaryName()} (Roll ${pt.profile.student.rollNumber})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pt.attendancePct}% • ${pt.examAvgPct}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = quadrantColor(pt.quadrant),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                var plotW by remember { mutableStateOf(1f) }
                var plotH by remember { mutableStateOf(1f) }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                        .pointerInput(points) {
                            detectTapGestures { tap ->
                                val pad = 16.dp.toPx()
                                val w = (size.width - pad * 2f).coerceAtLeast(1f)
                                val h = (size.height - pad * 2f).coerceAtLeast(1f)
                                val nearest = points.minByOrNull { pt ->
                                    val px = pad + (pt.attendancePct.coerceIn(0, 100) / 100f) * w
                                    val py = pad + (1f - pt.examAvgPct.coerceIn(0, 100) / 100f) * h
                                    val dx = px - tap.x
                                    val dy = py - tap.y
                                    dx * dx + dy * dy
                                }
                                if (nearest != null) {
                                    val px = pad + (nearest.attendancePct.coerceIn(0, 100) / 100f) * w
                                    val py = pad + (1f - nearest.examAvgPct.coerceIn(0, 100) / 100f) * h
                                    val distSq = (px - tap.x) * (px - tap.x) + (py - tap.y) * (py - tap.y)
                                    val maxRadiusPx = 28.dp.toPx()
                                    if (distSq <= maxRadiusPx * maxRadiusPx) {
                                        selectedPoint = nearest
                                    }
                                }
                            }
                        }
                ) {
                    if (size.width <= 32f || size.height <= 32f) return@Canvas
                    plotW = size.width
                    plotH = size.height
                    val pad = 16.dp.toPx()
                    val w = (plotW - pad * 2f).coerceAtLeast(1f)
                    val h = (plotH - pad * 2f).coerceAtLeast(1f)

                    // Quadrant threshold lines: Attendance = 75%, Score = 60%
                    val divX = pad + 0.75f * w
                    val divY = pad + (1f - 0.60f) * h
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    drawLine(gridColor, Offset(divX, pad), Offset(divX, pad + h), strokeWidth = 1.4.dp.toPx(), pathEffect = dash)
                    drawLine(gridColor, Offset(pad, divY), Offset(pad + w, divY), strokeWidth = 1.4.dp.toPx(), pathEffect = dash)

                    points.forEach { pt ->
                        val px = pad + (pt.attendancePct.coerceIn(0, 100) / 100f) * w
                        val py = pad + (1f - pt.examAvgPct.coerceIn(0, 100) / 100f) * h
                        val isSelected = selectedPoint?.profile?.student?.id == pt.profile.student.id
                        val dotColor = quadrantColor(pt.quadrant)
                        if (isSelected) {
                            drawCircle(primaryColor.copy(alpha = 0.25f), radius = 11.dp.toPx(), center = Offset(px, py))
                        }
                        drawCircle(Color.White, radius = 6.dp.toPx(), center = Offset(px, py))
                        drawCircle(dotColor, radius = 4.6.dp.toPx(), center = Offset(px, py))
                    }
                }

                selectedPoint?.let { sel ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${sel.profile.student.primaryName()} (Roll ${sel.profile.student.rollNumber})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${if (isBangla) "হাজিরা" else "Attend"} ${sel.attendancePct}% • ${if (isBangla) "গড়" else "Exam"} ${sel.examAvgPct}% • ${sel.quadrant.label(isBangla)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            IconButton(onClick = { onOpenStudentProfile(sel.profile.student) }) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = "Open Profile")
                            }
                        }
                    }
                }

                if (!LocalLiteMode.current) {
                    val counts = remember(points) { points.groupingBy { it.quadrant }.eachCount() }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScatterQuadrant.entries.forEach { q ->
                            val c = quadrantColor(q)
                            Surface(color = c.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(Modifier.size(8.dp).background(c, CircleShape))
                                    Text(
                                        text = "${q.label(isBangla)} (${counts[q] ?: 0})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = c
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * STRICTLY TEACHER-ONLY: Voice-to-Text Classroom Observation Log using Android RecognizerIntent
 * (Zero RECORD_AUDIO permission required). Saves timestamped notes in StudentRecord.sectorNotes.
 */
@Composable
fun VoiceObservationLogCard(
    student: StudentRecord,
    isBangla: Boolean,
    isSaving: Boolean,
    onSaveStudent: (StudentRecord, onSuccess: () -> Unit) -> Unit,
    onCopyToOverviewComment: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    isAdmin: Boolean = true
) {
    val context = LocalContext.current
    var speechLangTag by remember { mutableStateOf(if (isBangla) "bn-BD" else "en-US") }
    var draftText by remember(student.id) { mutableStateOf("") }
    val observations = remember(student.sectorNotes) { VoiceObservationHelper.readObservations(student) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                draftText = if (draftText.isBlank()) spoken else "${draftText.trim()} $spoken"
            }
        }
    }

    fun launchDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLangTag)
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (speechLangTag == "bn-BD") "শিক্ষার্থীর পর্যবেক্ষণ বলুন..." else "Speak classroom observation..."
            )
        }
        runCatching {
            speechLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(
                context,
                if (isBangla) "এই ডিভাইসে ভয়েস টাইপিং সাপোর্ট পাওয়া যায়নি; হাতে লিখে সেভ করুন।" else "Speech recognizer not installed on this device; type your note manually.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBangla) "ভয়েস ও শ্রেণিকক্ষ পর্যবেক্ষণ নোট" else "Voice & Observation Log",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (isAdmin) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = speechLangTag == "bn-BD",
                            onClick = { speechLangTag = "bn-BD" },
                            label = { Text("বাংলা") }
                        )
                        FilterChip(
                            selected = speechLangTag == "en-US",
                            onClick = { speechLangTag = "en-US" },
                            label = { Text("EN") }
                        )
                    }
                }
            }

            if (isAdmin) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    label = { Text(if (isBangla) "পর্যবেক্ষণ লিখুন বা মুখে বলুন" else "Dictate or type classroom observation") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_observation_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { launchDictation() },
                        modifier = Modifier.testTag("voice_observation_mic_button")
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBangla) "ভয়েস ইনপুট" else "Speak")
                    }
                    Button(
                        onClick = {
                            val updated = VoiceObservationHelper.appendObservation(student, draftText)
                            onSaveStudent(updated) {
                                draftText = ""
                                Toast.makeText(
                                    context,
                                    if (isBangla) "পর্যবেক্ষণ সংরক্ষিত হয়েছে" else "Observation saved",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        enabled = !isSaving && draftText.isNotBlank(),
                        modifier = Modifier.weight(1f).testTag("voice_observation_save_button")
                    ) {
                        Text(if (isBangla) "নোট সেভ করুন" else "Save Observation")
                    }
                }
            }

            if (observations.isNotEmpty()) {
                HorizontalDivider()
                observations.take(6).forEach { obs ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (obs.timestampLabel.isNotBlank()) {
                                    Text(
                                        text = obs.timestampLabel,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(text = obs.text, style = MaterialTheme.typography.bodySmall)
                            }
                            if (isAdmin && onCopyToOverviewComment != null) {
                                TextButtonOrCopyChip(
                                    label = if (isBangla) "রিপোর্টে দিন" else "To Report",
                                    onClick = { onCopyToOverviewComment(obs.text) }
                                )
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = {
                                        val updated = VoiceObservationHelper.deleteObservation(student, obs.noteKey)
                                        onSaveStudent(updated) {}
                                    }
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete observation", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            } else if (!isAdmin) {
                Text(
                    text = if (isBangla) "এখনো কোনো পর্যবেক্ষণ নোট নেই।" else "No observation notes yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TextButtonOrCopyChip(label: String, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
