package com.example.messaging

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.ClassLevels
import com.example.data.model.SchoolTeacherMember
import com.example.data.model.StudentRecord
import com.example.data.model.TeacherApprovalStatuses
import java.io.File
import java.io.FileOutputStream

/**
 * Zero-permission helper for saving guardian + teacher phone numbers into Android Contacts
 * (via standard ContactsContract Insert Intent or 1-tap multi-contact .vcf import)
 * and streamlining class/school WhatsApp group creation & invite distribution.
 */
object ContactsAndGroupHelper {

    const val SCOPE_ALL_SCHOOL = "ALL_SCHOOL"

    data class ContactExportPreview(
        val vcfBytes: ByteArray,
        val contactCount: Int,
        val guardianContactCount: Int,
        val teacherContactCount: Int,
        val searchPrefix: String,
        val fileName: String
    )

    fun classSearchPrefix(classScope: String): String = when (classScope) {
        SCOPE_ALL_SCHOOL -> "SCH-"
        "Pre-Primary" -> "PP-"
        "Class 1" -> "C1-"
        "Class 2" -> "C2-"
        "Class 3" -> "C3-"
        "Class 4" -> "C4-"
        "Class 5" -> "C5-"
        else -> "SCH-"
    }

    fun normalizeInternationalBdPhone(rawPhone: String): String {
        val clean = rawPhone.trim().filter { it.isDigit() || it == '+' }
        val digits = clean.filter { it.isDigit() }
        return when {
            digits.startsWith("880") && digits.length >= 13 -> "+$digits"
            digits.startsWith("01") && digits.length == 11 -> "+88$digits"
            digits.startsWith("1") && digits.length == 10 -> "+880$digits"
            clean.startsWith("+") && digits.length >= 7 -> clean
            digits.length >= 7 -> digits
            else -> ""
        }
    }

    private fun escapeVCardText(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace("\r", "")
        .replace(";", "\\;")
        .replace(",", "\\,")

    /**
     * Builds a valid UTF-8 vCard 3.0 file containing unique guardian numbers (merging siblings)
     * plus optional approved school teachers, prefixed cleanly by class code so WhatsApp group
     * creation takes seconds by searching the prefix (e.g. "C5-").
     */
    fun buildContactsExport(
        students: List<StudentRecord>,
        teachers: List<SchoolTeacherMember> = emptyList(),
        classScope: String = SCOPE_ALL_SCHOOL,
        schoolName: String = "My School",
        includeTeachers: Boolean = true,
        isBangla: Boolean = false
    ): ContactExportPreview {
        val scopedStudents = if (classScope == SCOPE_ALL_SCHOOL) {
            students.filter { !it.deleted }
        } else {
            students.filter { !it.deleted && it.classLevel == classScope }
        }.sortedWith(
            compareBy<StudentRecord> { ClassLevels.sortOrder(it.classLevel) }
                .thenBy { it.rollSortKey() }
                .thenBy { it.primaryName() }
        )

        val prefix = classSearchPrefix(classScope)
        val cleanSchool = schoolName.trim().ifBlank { "My School" }

        // Group students by normalized phone so siblings share 1 clean contact card instead of duplicates
        val byPhone = linkedMapOf<String, MutableList<StudentRecord>>()
        scopedStudents.forEach { stu ->
            val phone = normalizeInternationalBdPhone(stu.guardianPhone)
            if (phone.isBlank()) return@forEach
            byPhone.getOrPut(phone) { mutableListOf() }.add(stu)
        }

        val sb = StringBuilder()
        var guardianCount = 0
        val seenTeacherPhones = hashSetOf<String>()

        byPhone.forEach { (phone, list) ->
            guardianCount++
            seenTeacherPhones.add(phone)
            val first = list.first()
            val clsPrefix = if (classScope == SCOPE_ALL_SCHOOL) {
                classSearchPrefix(first.classLevel)
            } else {
                prefix
            }
            val namesSummary = list.take(2).joinToString(" & ") { s ->
                val roll = s.rollNumber.trim().ifBlank { "-" }
                val nm = s.primaryName().ifBlank { "Student" }
                "$roll $nm"
            } + if (list.size > 2) " (+${list.size - 2})" else ""

            val roleTag = if (isBangla) "[অভিভাবক]" else "[Guardian]"
            val displayName = "${prefix}$namesSummary $roleTag".trim().take(90)
            val noteText = buildString {
                append(cleanSchool)
                append(" • ")
                append(list.joinToString(", ") { "${it.classLevel} Roll ${it.rollNumber} (${it.primaryName()})" })
                if (first.uniqueStudentId.isNotBlank()) {
                    append(" • ID: ${first.uniqueStudentId}")
                }
            }.take(240)

            sb.append("BEGIN:VCARD\r\n")
            sb.append("VERSION:3.0\r\n")
            sb.append("FN;CHARSET=UTF-8:${escapeVCardText(displayName)}\r\n")
            sb.append("N;CHARSET=UTF-8:${escapeVCardText(displayName)};;;;\r\n")
            sb.append("TEL;TYPE=CELL:$phone\r\n")
            sb.append("ORG;CHARSET=UTF-8:${escapeVCardText("$cleanSchool ($clsPrefix)")}\r\n")
            sb.append("NOTE;CHARSET=UTF-8:${escapeVCardText(noteText)}\r\n")
            sb.append("END:VCARD\r\n")
        }

        var teacherCount = 0
        if (includeTeachers) {
            teachers
                .filter { it.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED }
                .forEach { teacher ->
                    val phone = normalizeInternationalBdPhone(teacher.phoneNumber)
                    if (phone.isBlank() || phone in seenTeacherPhones) return@forEach
                    seenTeacherPhones.add(phone)
                    teacherCount++
                    val rolePrefix = if (isBangla) "শিক্ষক" else "Teacher"
                    val clsHint = teacher.classTeacherOf.trim().takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    val displayName = "$prefix$rolePrefix - ${teacher.effectiveDisplayName()}$clsHint".take(90)
                    val noteText = "$cleanSchool • ${teacher.designation.ifBlank { rolePrefix }}$clsHint".take(200)

                    sb.append("BEGIN:VCARD\r\n")
                    sb.append("VERSION:3.0\r\n")
                    sb.append("FN;CHARSET=UTF-8:${escapeVCardText(displayName)}\r\n")
                    sb.append("N;CHARSET=UTF-8:${escapeVCardText(displayName)};;;;\r\n")
                    sb.append("TEL;TYPE=CELL:$phone\r\n")
                    sb.append("ORG;CHARSET=UTF-8:${escapeVCardText(cleanSchool)}\r\n")
                    sb.append("NOTE;CHARSET=UTF-8:${escapeVCardText(noteText)}\r\n")
                    sb.append("END:VCARD\r\n")
                }
        }

        val safeScope = classScope.lowercase().replace(" ", "_").replace("-", "_")
        val fileName = "contacts_${safeScope}.vcf"
        return ContactExportPreview(
            vcfBytes = sb.toString().toByteArray(Charsets.UTF_8),
            contactCount = guardianCount + teacherCount,
            guardianContactCount = guardianCount,
            teacherContactCount = teacherCount,
            searchPrefix = prefix,
            fileName = fileName
        )
    }

    /**
     * Zero-permission 1-tap launch into Android's built-in Contacts importer via FileProvider.
     */
    fun launchVcfImport(context: Context, preview: ContactExportPreview, isBangla: Boolean): Boolean {
        if (preview.contactCount <= 0 || preview.vcfBytes.isEmpty()) {
            Toast.makeText(
                context,
                if (isBangla) "সেভ করার মতো কোনো বৈধ ফোন নম্বর পাওয়া যায়নি।" else "No valid phone numbers found to save.",
                Toast.LENGTH_SHORT
            ).show()
            return false
        }
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = preview.fileName.replace(Regex("[^a-zA-Z0-9._\\-]+"), "_")
            val file = File(exportDir, safeName)
            FileOutputStream(file).use { it.write(preview.vcfBytes) }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/x-vcard")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startActivity(viewIntent)
                Toast.makeText(
                    context,
                    if (isBangla) {
                        "${preview.contactCount}টি নম্বর সেভ করতে Contacts নির্বাচন করুন।"
                    } else {
                        "Choose Contacts to import all ${preview.contactCount} numbers."
                    },
                    Toast.LENGTH_LONG
                ).show()
                true
            } catch (_: Exception) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/x-vcard"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    Intent.createChooser(
                        shareIntent,
                        if (isBangla) "ফোনে কন্টাক্ট ইম্পোর্ট করুন" else "Import Contacts (.vcf)"
                    )
                )
                true
            }
        } catch (e: Exception) {
            Toast.makeText(
                context,
                e.localizedMessage ?: "Could not open Contacts importer.",
                Toast.LENGTH_SHORT
            ).show()
            false
        }
    }

    /**
     * Opens system Contacts Insert screen pre-filled with a single student's guardian phone & name.
     */
    fun openSingleContactInsert(
        context: Context,
        student: StudentRecord,
        schoolName: String,
        isBangla: Boolean
    ) {
        val phone = normalizeInternationalBdPhone(student.guardianPhone).ifBlank { student.guardianPhone.trim() }
        if (phone.isBlank()) {
            Toast.makeText(
                context,
                if (isBangla) "অভিভাবকের ফোন নম্বর দেওয়া নেই।" else "Guardian phone number is blank.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val prefix = classSearchPrefix(student.classLevel)
        val roll = student.rollNumber.trim().ifBlank { "-" }
        val role = if (isBangla) "[অভিভাবক]" else "[Guardian]"
        val displayName = "${prefix}$roll ${student.primaryName()} $role".trim()
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.Contacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.NAME, displayName)
            putExtra(ContactsContract.Intents.Insert.PHONE, phone)
            putExtra(ContactsContract.Intents.Insert.PHONE_TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
            putExtra(ContactsContract.Intents.Insert.COMPANY, "${schoolName.ifBlank { "My School" }} (${student.classLevel})")
            putExtra(ContactsContract.Intents.Insert.NOTES, "Roll: $roll • Class: ${student.classLevel}")
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                if (isBangla) "ফোনের Contacts অ্যাপ খোলা যায়নি।" else "No Contacts app available.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun normalizeWhatsAppInviteUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else if (trimmed.contains("chat.whatsapp.com", ignoreCase = true)) {
            "https://$trimmed"
        } else {
            return ""
        }
        return if (withScheme.contains("chat.whatsapp.com/", ignoreCase = true) ||
            withScheme.contains("wa.me/", ignoreCase = true)
        ) {
            withScheme.take(300)
        } else {
            ""
        }
    }

    fun openWhatsAppAppForGroupSetup(context: Context, searchPrefix: String, isBangla: Boolean) {
        val tip = if (isBangla) {
            "WhatsApp খুলে New Group-এ গিয়ে '$searchPrefix' লিখে সার্চ করুন — সবাই একসাথে আসবে।"
        } else {
            "In WhatsApp -> New Group, search '$searchPrefix' to select all saved guardians & teachers."
        }
        Toast.makeText(context, tip, Toast.LENGTH_LONG).show()
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                try {
                    context.startActivity(launch)
                    return
                } catch (_: Exception) {
                    // try next
                }
            }
        }
        Toast.makeText(
            context,
            if (isBangla) "ফোনে WhatsApp পাওয়া যায়নি।" else "WhatsApp app is not installed on this phone.",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun buildGroupInviteMessage(
        schoolName: String,
        classScope: String,
        inviteUrl: String,
        isBangla: Boolean
    ): String {
        val label = if (classScope == SCOPE_ALL_SCHOOL) {
            if (isBangla) "পুরো স্কুল" else "All School"
        } else {
            classScope
        }
        return if (isBangla) {
            "আসসালামু আলাইকুম।\n$schoolName ($label)-এর অফিসিয়াল WhatsApp গ্রুপে যুক্ত হতে নিচের লিংকে ক্লিক করুন:\n$inviteUrl"
        } else {
            "Assalamu Alaikum.\nJoin the official $schoolName ($label) WhatsApp group using this invite link:\n$inviteUrl"
        }
    }

    fun collectPhonesForInvite(
        students: List<StudentRecord>,
        teachers: List<SchoolTeacherMember>,
        classScope: String,
        includeTeachers: Boolean
    ): List<String> {
        val scopedStudents = if (classScope == SCOPE_ALL_SCHOOL) {
            students.filter { !it.deleted }
        } else {
            students.filter { !it.deleted && it.classLevel == classScope }
        }
        val phones = linkedSetOf<String>()
        scopedStudents.forEach { s ->
            val p = normalizeInternationalBdPhone(s.guardianPhone)
            if (p.isNotBlank()) phones.add(p)
        }
        if (includeTeachers) {
            teachers.filter { it.normalizedApprovalStatus() == TeacherApprovalStatuses.APPROVED }
                .forEach { t ->
                    val p = normalizeInternationalBdPhone(t.phoneNumber)
                    if (p.isNotBlank()) phones.add(p)
                }
        }
        return phones.toList()
    }

    fun openWhatsAppInviteLink(context: Context, inviteUrl: String): Boolean {
        val clean = normalizeWhatsAppInviteUrl(inviteUrl)
        if (clean.isBlank()) return false
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(clean)))
            true
        } catch (_: Exception) {
            false
        }
    }
}
