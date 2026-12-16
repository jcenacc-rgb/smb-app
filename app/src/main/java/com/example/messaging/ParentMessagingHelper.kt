package com.example.messaging

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.ClassLevels
import com.example.data.model.MessagingPlatforms
import com.example.data.model.StudentRecord

data class GroupedParentTarget(
    val normalizedPhone: String,
    val displayPhone: String,
    val students: List<StudentRecord>,
    val preferredPlatform: String = MessagingPlatforms.WHATSAPP
) {
    fun studentsSummaryLabel(): String = students.joinToString(", ") { s ->
        "${s.primaryName()} (${ClassLevels.shortLabel(s.classLevel)}-${s.rollNumber})"
    }

    fun isSiblingGroup(): Boolean = students.size > 1
}

object ParentMessagingHelper {

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
    private val IMO_PACKAGES = listOf("com.imo.android.imoim", "com.imo.android.imoimhd", "com.imo.android.imoimbeta")

    fun normalizeBdPhoneForWhatsApp(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.startsWith("880") && digits.length >= 13 -> digits
            digits.startsWith("01") && digits.length == 11 -> "88$digits"
            digits.startsWith("1") && digits.length == 10 -> "880$digits"
            else -> digits
        }
    }

    /**
     * Groups students by normalized guardian phone number so twins or siblings sharing the same
     * guardian mobile number appear under one parent entry with all sibling student details.
     */
    fun buildGroupedParentTargets(students: List<StudentRecord>): List<GroupedParentTarget> {
        val groups = linkedMapOf<String, MutableList<StudentRecord>>()
        val displayPhoneByKey = linkedMapOf<String, String>()
        students.forEach { stu ->
            val raw = stu.guardianPhone.trim()
            if (raw.isBlank()) return@forEach
            val key = normalizeBdPhoneForWhatsApp(raw).ifBlank { raw }
            displayPhoneByKey.putIfAbsent(key, raw)
            groups.getOrPut(key) { mutableListOf() }.add(stu)
        }
        return groups.entries.map { (key, list) ->
            val sortedStudents = list.sortedWith(
                compareBy<StudentRecord> { ClassLevels.sortOrder(it.classLevel) }
                    .thenBy { it.rollSortKey() }
            )
            val platform = if (sortedStudents.any { it.isImoPreferred() }) {
                MessagingPlatforms.IMO
            } else {
                MessagingPlatforms.WHATSAPP
            }
            GroupedParentTarget(
                normalizedPhone = key,
                displayPhone = displayPhoneByKey[key] ?: key,
                students = sortedStudents,
                preferredPlatform = platform
            )
        }
    }

    fun formatFormalParentMessage(
        greeting: String,
        body: String,
        closingSignature: String,
        studentsForParent: List<StudentRecord> = emptyList(),
        isBangla: Boolean = false
    ): String = buildString {
        appendLine(greeting.trim())
        if (studentsForParent.isNotEmpty()) {
            val studentNames = studentsForParent.joinToString(", ") { s ->
                "${s.primaryName()} (${ClassLevels.shortLabel(s.classLevel)}, Roll ${s.rollNumber})"
            }
            if (isBangla) {
                appendLine("শিক্ষার্থী: $studentNames")
            } else {
                appendLine("Student: $studentNames")
            }
        }
        appendLine()
        appendLine(body.trim())
        appendLine()
        append(closingSignature.trim())
    }

    fun sendSmsToRecipients(context: Context, phones: List<String>, message: String) {
        val validPhones = phones.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val uriString = if (validPhones.isNotEmpty()) {
            "smsto:${validPhones.joinToString(";")}"
        } else {
            "smsto:"
        }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse(uriString)
            putExtra("sms_body", message)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No SMS app available on device.", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendToParentPreferredApp(
        context: Context,
        singlePhone: String?,
        message: String,
        preferredPlatform: String = MessagingPlatforms.WHATSAPP
    ) {
        if (MessagingPlatforms.normalize(preferredPlatform) == MessagingPlatforms.IMO) {
            sendTextViaImo(context, singlePhone, message)
        } else {
            sendWhatsAppToParentOrBroadcast(context, singlePhone, message)
        }
    }

    fun sendTextViaImo(context: Context, singlePhone: String?, message: String) {
        copyPhoneForBackup(context, singlePhone, platformLabel = "imo")
        for (pkg in IMO_PACKAGES) {
            val imoIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage(pkg)
            }
            try {
                context.startActivity(imoIntent)
                return
            } catch (_: Exception) {
                // try next imo package variant
            }
        }
        Toast.makeText(
            context,
            "imo app not found — choose a messaging app.",
            Toast.LENGTH_SHORT
        ).show()
        shareGeneric(context, message, chooserTitle = "Send via imo / Messaging")
    }

    fun sendWhatsAppToParentOrBroadcast(context: Context, singlePhone: String?, message: String) {
        if (!singlePhone.isNullOrBlank()) {
            val waNumber = normalizeBdPhoneForWhatsApp(singlePhone)
            if (waNumber.isNotBlank()) {
                val uri = Uri.parse("https://wa.me/$waNumber?text=${Uri.encode(message)}")
                for (pkg in WHATSAPP_PACKAGES) {
                    val directIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                        setPackage(pkg)
                    }
                    try {
                        context.startActivity(directIntent)
                        return
                    } catch (_: Exception) {
                        // try next
                    }
                }
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    return
                } catch (_: Exception) {
                    // Fall through to ACTION_SEND
                }
            }
        }

        for (pkg in WHATSAPP_PACKAGES) {
            val waIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage(pkg)
            }
            try {
                context.startActivity(waIntent)
                return
            } catch (_: Exception) {
                // try next
            }
        }
        shareGeneric(context, message)
    }

    private fun copyPhoneForBackup(
        context: Context,
        rawPhone: String?,
        platformLabel: String = "WhatsApp"
    ): String? {
        if (rawPhone.isNullOrBlank()) return null
        val waNumber = normalizeBdPhoneForWhatsApp(rawPhone).ifBlank { rawPhone.trim() }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Parent $platformLabel Number", rawPhone.trim()))
        Toast.makeText(
            context,
            "Opening $platformLabel for $rawPhone (copied to clipboard)",
            Toast.LENGTH_SHORT
        ).show()
        return waNumber
    }

    fun sendFileToPreferredApp(
        context: Context,
        fileUri: Uri,
        mimeType: String,
        messageText: String,
        targetPhoneForClipboard: String? = null,
        preferredPlatform: String = MessagingPlatforms.WHATSAPP
    ) {
        val isImo = MessagingPlatforms.normalize(preferredPlatform) == MessagingPlatforms.IMO
        val platformLabel = if (isImo) "imo" else "WhatsApp"
        val waNumber = copyPhoneForBackup(context, targetPhoneForClipboard, platformLabel)
        val jid = if (!isImo) {
            waNumber?.filter { it.isDigit() }?.takeIf { it.isNotBlank() }?.let { "$it@s.whatsapp.net" }
        } else null
        val targetPackages = if (isImo) IMO_PACKAGES else WHATSAPP_PACKAGES

        for (pkg in targetPackages) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, fileUri)
                if (messageText.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, messageText)
                }
                if (jid != null) {
                    putExtra("jid", jid)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage(pkg)
            }
            try {
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // try next package
            }
        }

        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, fileUri)
            if (messageText.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, messageText)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(fallback, "Send File via $platformLabel / Messaging"))
        }.onFailure {
            Toast.makeText(context, "No app available to share this file.", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendFileViaWhatsApp(
        context: Context,
        fileUri: Uri,
        mimeType: String,
        messageText: String,
        targetPhoneForClipboard: String? = null
    ) {
        sendFileToPreferredApp(
            context = context,
            fileUri = fileUri,
            mimeType = mimeType,
            messageText = messageText,
            targetPhoneForClipboard = targetPhoneForClipboard,
            preferredPlatform = MessagingPlatforms.WHATSAPP
        )
    }

    fun sendMultipleFilesToPreferredApp(
        context: Context,
        fileUris: List<Uri>,
        mimeType: String = "*/*",
        messageText: String = "",
        targetPhoneForClipboard: String? = null,
        preferredPlatform: String = MessagingPlatforms.WHATSAPP
    ) {
        if (fileUris.isEmpty()) return
        if (fileUris.size == 1) {
            sendFileToPreferredApp(
                context = context,
                fileUri = fileUris.first(),
                mimeType = mimeType,
                messageText = messageText,
                targetPhoneForClipboard = targetPhoneForClipboard,
                preferredPlatform = preferredPlatform
            )
            return
        }
        val isImo = MessagingPlatforms.normalize(preferredPlatform) == MessagingPlatforms.IMO
        val platformLabel = if (isImo) "imo" else "WhatsApp"
        val waNumber = copyPhoneForBackup(context, targetPhoneForClipboard, platformLabel)
        val jid = if (!isImo) {
            waNumber?.filter { it.isDigit() }?.takeIf { it.isNotBlank() }?.let { "$it@s.whatsapp.net" }
        } else null
        val targetPackages = if (isImo) IMO_PACKAGES else WHATSAPP_PACKAGES
        val urisArray = ArrayList<Uri>(fileUris)

        for (pkg in targetPackages) {
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType.ifBlank { "*/*" }
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, urisArray)
                if (messageText.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, messageText)
                }
                if (jid != null) {
                    putExtra("jid", jid)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage(pkg)
            }
            try {
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // try next package
            }
        }

        val fallback = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mimeType.ifBlank { "*/*" }
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, urisArray)
            if (messageText.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, messageText)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(fallback, "Send Files via $platformLabel / Messaging"))
        }.onFailure {
            Toast.makeText(context, "No app available to share these files.", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendMultipleFilesViaWhatsApp(
        context: Context,
        fileUris: List<Uri>,
        mimeType: String = "*/*",
        messageText: String = "",
        targetPhoneForClipboard: String? = null
    ) {
        sendMultipleFilesToPreferredApp(
            context = context,
            fileUris = fileUris,
            mimeType = mimeType,
            messageText = messageText,
            targetPhoneForClipboard = targetPhoneForClipboard,
            preferredPlatform = MessagingPlatforms.WHATSAPP
        )
    }

    fun shareGeneric(context: Context, message: String, chooserTitle: String = "Send Message to Parents") {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
        }.onFailure {
            Toast.makeText(context, "No messaging app available on device.", Toast.LENGTH_SHORT).show()
        }
    }
}
