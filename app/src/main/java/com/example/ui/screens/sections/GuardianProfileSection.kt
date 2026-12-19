package com.example.ui.screens.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassLevels
import com.example.data.model.StudentRecord
import com.example.ui.components.ChildPhotoAvatar
import com.example.ui.components.GuardianEmptyStateCard
import com.example.ui.components.GuardianInfoRow
import com.example.ui.components.GuardianSectionCard
import com.example.ui.components.resolveChildShiftLabel
import com.example.ui.theme.SemanticPassGreen

@Composable
fun GuardianProfileSection(
    selectedChild: StudentRecord?,
    stipendThresholdPct: Int,
    isBangla: Boolean
) {
    if (selectedChild == null) {
        GuardianEmptyStateCard(
            icon = Icons.Rounded.Person,
            title = if (isBangla) "শিক্ষার্থী নির্বাচিত নয়" else "No Child Selected",
            subtitle = if (isBangla) "প্রোফাইল দেখতে অনুগ্রহ করে একজন শিক্ষার্থী নির্বাচন করুন।" else "Select a child to view full profile details.",
            modifier = Modifier.padding(16.dp)
        )
        return
    }

    val brn = selectedChild.customValue("cf_govt_brn")
    val gender = selectedChild.customValue("cf_govt_gender")
    val religion = selectedChild.customValue("cf_govt_religion")
    val bloodGroup = selectedChild.customValue("cf_govt_blood_group")
    val fatherBn = selectedChild.customValue("cf_govt_father_name_bn")
    val motherBn = selectedChild.customValue("cf_govt_mother_name_bn")
    val mfsNumber = selectedChild.customValue("cf_govt_mfs_number")
    val mfsProvider = selectedChild.customValue("cf_govt_mfs_provider")
    val cubPack = selectedChild.customValue("cf_govt_cub_pack")
    val isCubMember = cubPack.isNotBlank() ||
        "cub_scout" in selectedChild.skilledTalents() ||
        "cub_scout" in selectedChild.interestedTalents()

    val attPct = selectedChild.attendancePercentage()
    val stipendEligible = selectedChild.totalSchoolDays == 0L || attPct >= stipendThresholdPct

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("guardian_profile_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Header Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ChildPhotoAvatar(student = selectedChild, size = 76.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = selectedChild.studentNameBn.ifBlank { selectedChild.primaryName() },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (selectedChild.studentNameEn.isNotBlank()) {
                            Text(
                                text = selectedChild.studentNameEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selectedChild.uniqueStudentId.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "UID: ${selectedChild.uniqueStudentId}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Academic Identity
        item {
            GuardianSectionCard(
                title = if (isBangla) "একাডেমিক ও ব্যক্তিগত তথ্য" else "Academic & Identity",
                icon = Icons.Rounded.School
            ) {
                GuardianInfoRow(
                    label = if (isBangla) "শ্রেণি ও শিফট" else "Class & Shift",
                    value = "${ClassLevels.localized(selectedChild.classLevel, isBangla)} • ${resolveChildShiftLabel(selectedChild, isBangla)}",
                    icon = Icons.Rounded.School
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                GuardianInfoRow(
                    label = if (isBangla) "রোল নম্বর ও শিক্ষাবর্ষ" else "Roll & Academic Year",
                    value = "${if (isBangla) "রোল" else "Roll"} ${selectedChild.rollNumber.ifBlank { "—" }} • ${selectedChild.academicYear}",
                    icon = Icons.Rounded.Badge
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                GuardianInfoRow(
                    label = if (isBangla) "জন্ম তারিখ" else "Date of Birth",
                    value = selectedChild.dateOfBirth,
                    icon = Icons.Rounded.Cake
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                GuardianInfoRow(
                    label = if (isBangla) "১৭ ডিজিটের জন্ম নিবন্ধন নম্বর (BRN)" else "17-Digit Birth Reg. No (BRN)",
                    value = brn,
                    icon = Icons.Rounded.Badge
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                GuardianInfoRow(
                    label = if (isBangla) "লিঙ্গ ও ধর্ম" else "Gender & Religion",
                    value = listOf(gender, religion).filter { it.isNotBlank() }.joinToString(" • "),
                    icon = Icons.Rounded.Wc
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                GuardianInfoRow(
                    label = if (isBangla) "রক্তের গ্রুপ" else "Blood Group",
                    value = bloodGroup,
                    icon = Icons.Rounded.Bloodtype
                )
            }
        }

        // Parents & Contact
        item {
            GuardianSectionCard(
                title = if (isBangla) "পিতা-মাতা ও যোগাযোগের তথ্য" else "Parents & Contact Info",
                icon = Icons.Rounded.FamilyRestroom
            ) {
                val fatherCombined = listOf(fatherBn, selectedChild.fatherNameEn)
                    .filter { it.isNotBlank() }.distinct().joinToString(" / ")
                val motherCombined = listOf(motherBn, selectedChild.motherNameEn)
                    .filter { it.isNotBlank() }.distinct().joinToString(" / ")

                GuardianInfoRow(
                    label = if (isBangla) "পিতার নাম" else "Father's Name",
                    value = fatherCombined,
                    icon = Icons.Rounded.Person
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                GuardianInfoRow(
                    label = if (isBangla) "মাতার নাম" else "Mother's Name",
                    value = motherCombined,
                    icon = Icons.Rounded.Person
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                GuardianInfoRow(
                    label = if (isBangla) "অভিভাবকের মোবাইল নম্বর" else "Guardian Mobile",
                    value = selectedChild.guardianPhone,
                    icon = Icons.Rounded.Call
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                GuardianInfoRow(
                    label = if (isBangla) "ঠিকানা" else "Address",
                    value = selectedChild.effectiveAddress(),
                    icon = Icons.Rounded.Home
                )
            }
        }

        // Stipend MFS & Cub Scout
        item {
            GuardianSectionCard(
                title = if (isBangla) "উপবৃত্তি (MFS) ও কাব স্কাউট" else "Stipend (MFS) & Cub Scout",
                icon = Icons.Rounded.AccountBalanceWallet
            ) {
                GuardianInfoRow(
                    label = if (isBangla) "উপবৃত্তি অ্যাকাউন্ট (MFS)" else "Stipend MFS Account",
                    value = listOf(mfsProvider, mfsNumber).filter { it.isNotBlank() }.joinToString(" • "),
                    icon = Icons.Rounded.AccountBalanceWallet
                )
                GuardianInfoRow(
                    label = if (isBangla) "উপস্থিতি শর্ত ($stipendThresholdPct%)" else "Attendance Eligibility ($stipendThresholdPct%)",
                    value = if (selectedChild.totalSchoolDays == 0L) {
                        if (isBangla) "উপস্থিতি হালনাগাদ হলে প্রদর্শিত হবে" else "Pending attendance logs"
                    } else if (stipendEligible) {
                        if (isBangla) "যোগ্য ($attPct% উপস্থিতি — $stipendThresholdPct%+ শর্ত পূরণ)" else "Eligible ($attPct% >= $stipendThresholdPct%)"
                    } else {
                        if (isBangla) "মনোযোগ প্রয়োজন ($attPct% — ন্যূনতম $stipendThresholdPct% প্রয়োজন)" else "Below threshold ($attPct% < $stipendThresholdPct%)"
                    },
                    highlightColor = if (stipendEligible) SemanticPassGreen else MaterialTheme.colorScheme.error
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                GuardianInfoRow(
                    label = if (isBangla) "কাব স্কাউট অবস্থা" else "Cub Scout Status",
                    value = when {
                        cubPack.isNotBlank() -> cubPack
                        isCubMember -> if (isBangla) "সক্রিয় কাব স্কাউট সদস্য" else "Active Cub Scout Member"
                        else -> if (isBangla) "তালিকাভুক্ত নয়" else "Not Enrolled"
                    },
                    icon = Icons.Rounded.MilitaryTech
                )
            }
        }
    }
}
