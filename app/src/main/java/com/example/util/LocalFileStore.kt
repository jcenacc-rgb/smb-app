package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class LocalSchoolFile(
    val id: String,
    val displayName: String,
    val storedFileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAtMs: Long
)

/**
 * Stores circular PDFs, documents, and attachments strictly on the local phone's private filesDir
 * so zero bytes are uploaded to Firebase or the cloud server.
 */
object LocalFileStore {
    private const val ROOT_DIR = "local_school_files"
    private const val INDEX_FILE = "files_index.json"

    private fun sanitizeSchoolDirName(schoolId: String): String =
        schoolId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "default" }

    private fun schoolDir(context: Context, schoolId: String): File =
        File(File(context.applicationContext.filesDir, ROOT_DIR), sanitizeSchoolDirName(schoolId)).apply {
            if (!exists()) mkdirs()
        }

    private fun indexFile(context: Context, schoolId: String): File =
        File(schoolDir(context, schoolId), INDEX_FILE)

    fun listFiles(context: Context, schoolId: String): List<LocalSchoolFile> {
        val dir = schoolDir(context, schoolId)
        val idx = indexFile(context, schoolId)
        if (!idx.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(idx.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val stored = obj.optString("storedFileName", "")
                    if (stored.isBlank()) continue
                    val target = File(dir, stored)
                    if (!target.exists()) continue
                    add(
                        LocalSchoolFile(
                            id = obj.optString("id", stored),
                            displayName = obj.optString("displayName", stored),
                            storedFileName = stored,
                            mimeType = obj.optString("mimeType", "*/*"),
                            sizeBytes = obj.optLong("sizeBytes", target.length()),
                            addedAtMs = obj.optLong("addedAtMs", target.lastModified())
                        )
                    )
                }
            }.sortedByDescending { it.addedAtMs }
        }.getOrDefault(emptyList())
    }

    private fun saveIndex(context: Context, schoolId: String, items: List<LocalSchoolFile>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("displayName", item.displayName)
                put("storedFileName", item.storedFileName)
                put("mimeType", item.mimeType)
                put("sizeBytes", item.sizeBytes)
                put("addedAtMs", item.addedAtMs)
            })
        }
        indexFile(context, schoolId).writeText(arr.toString())
    }

    fun importFromUri(context: Context, schoolId: String, uri: Uri): LocalSchoolFile? {
        val appCtx = context.applicationContext
        val resolver = appCtx.contentResolver
        var rawName = ""
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) rawName = cursor.getString(idx).orEmpty()
                }
            }
        }
        val mime = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: "*/*"
        val extFallback = when {
            mime == "application/pdf" -> "pdf"
            mime.startsWith("image/png") -> "png"
            mime.startsWith("image/") -> "jpg"
            mime.contains("wordprocessingml") -> "docx"
            mime.contains("spreadsheetml") -> "xlsx"
            else -> "bin"
        }
        val cleanDisplayName = rawName.trim().ifBlank { "school_file_${System.currentTimeMillis()}.$extFallback" }
        val fileId = "lf_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val safeStorageName = "${fileId}_${cleanDisplayName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")}".take(120)
        val destFile = File(schoolDir(appCtx, schoolId), safeStorageName)

        return runCatching {
            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            val entry = LocalSchoolFile(
                id = fileId,
                displayName = cleanDisplayName,
                storedFileName = safeStorageName,
                mimeType = mime,
                sizeBytes = destFile.length(),
                addedAtMs = System.currentTimeMillis()
            )
            val updated = listFiles(appCtx, schoolId).filterNot { it.id == fileId } + entry
            saveIndex(appCtx, schoolId, updated)
            entry
        }.getOrNull()
    }

    fun deleteFile(context: Context, schoolId: String, fileId: String) {
        val appCtx = context.applicationContext
        val dir = schoolDir(appCtx, schoolId)
        val current = listFiles(appCtx, schoolId)
        val target = current.firstOrNull { it.id == fileId }
        if (target != null) {
            runCatching { File(dir, target.storedFileName).delete() }
        }
        saveIndex(appCtx, schoolId, current.filterNot { it.id == fileId })
    }

    fun getContentUri(context: Context, schoolId: String, item: LocalSchoolFile): Uri? {
        val appCtx = context.applicationContext
        val file = File(schoolDir(appCtx, schoolId), item.storedFileName)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(appCtx, "${appCtx.packageName}.fileprovider", file)
        }.getOrNull()
    }

    fun formatSize(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${(bytes / 1024.0).toInt().coerceAtLeast(1)} KB"
        else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
