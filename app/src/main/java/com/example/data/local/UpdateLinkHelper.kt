package com.example.data.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object UpdateLinkHelper {

    private val DRIVE_FILE_PATH_REGEX = Regex(
        """^https?://drive\.google\.com/file/d/([a-zA-Z0-9_-]+)""",
        RegexOption.IGNORE_CASE
    )
    private val DRIVE_ID_QUERY_REGEX = Regex(
        """[?&]id=([a-zA-Z0-9_-]+)""",
        RegexOption.IGNORE_CASE
    )

    fun normalizeWebUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val lower = trimmed.lowercase()
        return when {
            lower.startsWith("https://") ||
                lower.startsWith("http://") ||
                lower.startsWith("market://") -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> ""
        }
    }

    fun isGoogleDriveShareUrl(raw: String): Boolean {
        val normalized = normalizeWebUrl(raw)
        return normalized.contains("drive.google.com/", ignoreCase = true)
    }

    fun isWebsiteUpdatePortalUrl(raw: String): Boolean {
        val normalized = normalizeWebUrl(raw).lowercase()
        if (normalized.isBlank()) return false
        return normalized.contains("?update=") ||
            normalized.contains("&update=") ||
            normalized.contains("#update") ||
            normalized.endsWith("/update") ||
            normalized.contains("/update?")
    }

    fun isLikelyApkOrReleaseHost(raw: String): Boolean {
        val normalized = normalizeWebUrl(raw).lowercase()
        if (normalized.isBlank()) return false
        return normalized.endsWith(".apk") ||
            normalized.contains(".apk?") ||
            normalized.contains("drive.google.com/") ||
            normalized.contains("drive.usercontent.google.com/") ||
            normalized.contains("dropbox.com/") ||
            normalized.contains("github.com/") ||
            normalized.contains("githubusercontent.com/") ||
            normalized.contains("appdistribution.firebase") ||
            normalized.contains("play.google.com/") ||
            normalized.startsWith("market://") ||
            isWebsiteUpdatePortalUrl(raw)
    }

    fun toDirectDownloadUrl(raw: String): String {
        val normalized = normalizeWebUrl(raw)
        if (normalized.isBlank()) return ""

        DRIVE_FILE_PATH_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.let { fileId ->
            return "https://drive.google.com/uc?export=download&id=$fileId"
        }

        if (normalized.contains("drive.google.com/", ignoreCase = true)) {
            DRIVE_ID_QUERY_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.let { fileId ->
                return "https://drive.google.com/uc?export=download&id=$fileId"
            }
        }

        if (normalized.contains("dropbox.com/", ignoreCase = true)) {
            return when {
                normalized.contains("dl=0", ignoreCase = true) ->
                    normalized.replace("dl=0", "dl=1", ignoreCase = true)
                !normalized.contains("dl=1", ignoreCase = true) ->
                    if (normalized.contains('?')) "$normalized&dl=1" else "$normalized?dl=1"
                else -> normalized
            }
        }

        return normalized
    }

    fun generateShareableUpdateUrl(raw: String, schoolId: String = "139783"): String {
        val clean = toDirectDownloadUrl(raw)
        if (clean.isBlank()) return ""
        val lower = clean.lowercase()
        val isDirectBinaryOrStore = lower.endsWith(".apk") ||
            lower.contains(".apk?") ||
            lower.contains("drive.google.com/") ||
            lower.contains("dropbox.com/") ||
            lower.contains("github.com/") ||
            lower.contains("play.google.com/") ||
            lower.startsWith("market://")
        if (isDirectBinaryOrStore) return clean
        val sep = if (clean.contains('?')) '&' else '?'
        return when {
            lower.contains("update=") -> clean
            schoolId.isNotBlank() -> "${clean}${sep}update=1&schoolId=${Uri.encode(schoolId)}"
            else -> "${clean}${sep}update=1"
        }
    }

    fun openUrlInBrowser(context: Context, rawUrl: String, preferDirectDownload: Boolean = true): Boolean {
        val target = if (preferDirectDownload) toDirectDownloadUrl(rawUrl) else normalizeWebUrl(rawUrl)
        if (target.isBlank()) {
            Toast.makeText(context, "Invalid update web address.", Toast.LENGTH_SHORT).show()
            return false
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                val chooser = Intent.createChooser(intent, "Open Update Link").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                true
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    "No browser app found to open update link.",
                    Toast.LENGTH_LONG
                ).show()
                false
            }
        }
    }
}
