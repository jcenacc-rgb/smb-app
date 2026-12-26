package com.example.data.drive

import android.accounts.Account
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.data.model.ClassLevels
import com.example.data.model.SchoolDefaults
import com.example.data.model.StudentRecord
import com.example.export.ReportExporter
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.AccountPicker
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String, val accountEmail: String) : DriveAuthOutcome
    data class NeedsConsent(val pendingIntent: PendingIntent) : DriveAuthOutcome
    data class Failure(val message: String) : DriveAuthOutcome
}

data class DrivePhotoUploadResult(
    val fileId: String,
    val folderId: String,
    val accountEmail: String
)

data class DriveConnectionTestResult(
    val ok: Boolean,
    val accountEmail: String = "",
    val folderId: String = "",
    val storageSummary: String = "",
    val message: String = ""
)

object GoogleDrivePhotoService {

    const val TARGET_OWNER_EMAIL = SchoolDefaults.DRIVE_PHOTO_OWNER_EMAIL
    private const val PREFS_NAME = "my_school_drive_prefs"
    private const val KEY_CONNECTED_EMAIL = "connected_drive_email"
    private const val KEY_ACCESS_TOKEN = "cached_drive_access_token"
    private const val KEY_TOKEN_EXPIRY_MS = "cached_drive_token_expiry_ms"

    private val DRIVE_FILE_SCOPE = Scope("https://www.googleapis.com/auth/drive.file")
    private val EMAIL_SCOPE = Scope("https://www.googleapis.com/auth/userinfo.email")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savedConnectedEmail(context: Context): String =
        prefs(context).getString(KEY_CONNECTED_EMAIL, "")?.trim().orEmpty()

    fun getValidCachedToken(context: Context): String? {
        val p = prefs(context)
        val token = p.getString(KEY_ACCESS_TOKEN, "")?.trim().orEmpty()
        val exp = p.getLong(KEY_TOKEN_EXPIRY_MS, 0L)
        if (token.isBlank() || System.currentTimeMillis() >= exp - 60_000L) return null
        return token
    }

    private fun saveTokenAndEmail(context: Context, token: String, email: String) {
        prefs(context).edit()
            .putString(KEY_ACCESS_TOKEN, token)
            // Short-lived OAuth access tokens typically live 60 minutes
            .putLong(KEY_TOKEN_EXPIRY_MS, System.currentTimeMillis() + 50L * 60L * 1000L)
            .apply {
                if (email.isNotBlank()) putString(KEY_CONNECTED_EMAIL, email.trim())
            }
            .apply()
    }

    fun clearCachedAuth(context: Context) {
        prefs(context).edit().clear().apply()
    }

    suspend fun switchAccount(context: Context) {
        clearCachedAuth(context)
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    fun buildGoogleAccountChooserIntent(): Intent =
        AccountPicker.newChooseAccountIntent(
            AccountPicker.AccountChooserOptions.Builder()
                .setAllowableAccountsTypes(listOf("com.google"))
                .setAlwaysShowAccountPicker(true)
                .build()
        )

    suspend fun authorizeDrive(
        context: Context,
        forceRefresh: Boolean = false,
        preferredEmail: String? = null
    ): DriveAuthOutcome {
        val cleanPreferred = preferredEmail?.trim().orEmpty()
        if (!forceRefresh) {
            val cached = getValidCachedToken(context)
            val savedEmail = savedConnectedEmail(context)
            val matchesPreferred = cleanPreferred.isBlank() || savedEmail.equals(cleanPreferred, ignoreCase = true)
            if (!cached.isNullOrBlank() && savedEmail.isNotBlank() && matchesPreferred) {
                return DriveAuthOutcome.Authorized(cached, savedEmail)
            }
        }
        return withContext(Dispatchers.Main) {
            try {
                val effectiveAccountEmail = cleanPreferred.ifBlank {
                    if (!forceRefresh) savedConnectedEmail(context) else ""
                }
                val requestBuilder = AuthorizationRequest.builder()
                    .setRequestedScopes(listOf(DRIVE_FILE_SCOPE, EMAIL_SCOPE))
                if (effectiveAccountEmail.isNotBlank()) {
                    requestBuilder.setAccount(Account(effectiveAccountEmail, "com.google"))
                }
                val request = requestBuilder.build()
                val result = suspendCancellableCoroutine { cont ->
                    Identity.getAuthorizationClient(context)
                        .authorize(request)
                        .addOnSuccessListener { res -> cont.resume(res) }
                        .addOnFailureListener { err -> cont.resumeWithException(err) }
                }
                if (result.hasResolution()) {
                    val pi = result.pendingIntent
                    if (pi != null) {
                        DriveAuthOutcome.NeedsConsent(pi)
                    } else {
                        DriveAuthOutcome.Failure("Google Drive consent screen could not be opened.")
                    }
                } else {
                    val token = result.accessToken
                    if (token.isNullOrBlank()) {
                        DriveAuthOutcome.Failure("Google Drive did not return an access token.")
                    } else {
                        val email = withContext(Dispatchers.IO) { fetchUserEmail(token) }
                            .ifBlank { effectiveAccountEmail }
                            .ifBlank { savedConnectedEmail(context) }
                        saveTokenAndEmail(context, token, email)
                        DriveAuthOutcome.Authorized(token, email)
                    }
                }
            } catch (e: ApiException) {
                val detail = when (e.statusCode) {
                    10 -> "OAuth SHA-1 mismatch (Code 10). If using a Release APK, add its SHA-1 to Google Cloud Android OAuth Client (project 830937566053)."
                    7 -> "Network error contacting Google Play Services (Code 7)."
                    12500, 12501 -> "Google Drive access was blocked or cancelled (Code ${e.statusCode}). Make sure the Gmail account is listed in Google Cloud OAuth Test Users or the OAuth app is published."
                    else -> "Google Auth failed (Code ${e.statusCode}): ${e.message ?: "Unknown error"}"
                }
                DriveAuthOutcome.Failure(detail)
            } catch (e: Exception) {
                DriveAuthOutcome.Failure(e.message ?: "Google Drive authorization failed.")
            }
        }
    }

    suspend fun handleConsentIntentResult(
        context: Context,
        data: Intent?,
        fallbackEmail: String? = null
    ): DriveAuthOutcome {
        return withContext(Dispatchers.IO) {
            try {
                val result = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    DriveAuthOutcome.Failure("Authorization did not return a Google Drive token. Ensure Google Drive API is enabled & account has access in Google Cloud Test Users.")
                } else {
                    val email = fetchUserEmail(token)
                        .ifBlank { fallbackEmail?.trim().orEmpty() }
                        .ifBlank { savedConnectedEmail(context) }
                    saveTokenAndEmail(context, token, email)
                    DriveAuthOutcome.Authorized(token, email)
                }
            } catch (e: ApiException) {
                val detail = when (e.statusCode) {
                    10 -> "OAuth SHA-1 mismatch (Code 10) for this APK signing key."
                    12500 -> "Google Drive consent failed (Code 12500). In Google Cloud Console (project 830937566053), enable Google Drive API and add this Gmail account to OAuth Test Users."
                    12501 -> "Authorization cancelled or blocked by Google OAuth screen (Code 12501)."
                    else -> "Google Drive consent error (Code ${e.statusCode}): ${e.message ?: "Denied"}"
                }
                DriveAuthOutcome.Failure(detail)
            } catch (e: Exception) {
                DriveAuthOutcome.Failure(e.message ?: "Google Drive consent failed.")
            }
        }
    }

    private fun fetchUserEmail(accessToken: String): String {
        return runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v3/userinfo")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val body = resp.body?.string().orEmpty()
                JSONObject(body).optString("email", "").trim()
            }
        }.getOrDefault("")
    }

    private fun parseDriveHttpError(code: Int, rawBody: String, actionLabel: String): String {
        val errObj = runCatching { JSONObject(rawBody).optJSONObject("error") }.getOrNull()
        val apiMsg = errObj?.optString("message", "")?.trim().orEmpty()
        val firstReason = errObj?.optJSONArray("errors")?.optJSONObject(0)?.optString("reason", "")?.trim().orEmpty()
        return when {
            code == 401 -> "Google Drive token expired/revoked (401). Please tap Connect / Sync again."
            firstReason == "accessNotConfigured" || apiMsg.contains("Google Drive API has not been used", ignoreCase = true) ||
                apiMsg.contains("is disabled", ignoreCase = true) ->
                "Google Drive API (drive.googleapis.com) is NOT enabled on project gen-lang-client-0998631791 (830937566053). Enable 'Google Drive API' in Google Cloud Console, then retry."
            code == 403 && (firstReason == "insufficientPermissions" || apiMsg.contains("insufficient", ignoreCase = true)) ->
                "Missing Google Drive file permission (403). Tap 'Switch / Connect Drive' and allow Google Drive file access."
            apiMsg.isNotBlank() -> "$actionLabel ($code): $apiMsg"
            else -> "$actionLabel ($code): ${rawBody.take(220)}"
        }
    }

    suspend fun testDriveConnection(
        context: Context,
        accessToken: String,
        accountEmail: String,
        schoolId: String,
        existingRootFolderId: String = ""
    ): DriveConnectionTestResult = withContext(Dispatchers.IO) {
        try {
            val aboutReq = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/about?fields=user(emailAddress),storageQuota(limit,usage)")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            var resolvedEmail = accountEmail
            var quotaSummary = ""
            httpClient.newCall(aboutReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    if (resp.code == 401 || resp.code == 403) clearCachedAuth(context)
                    return@withContext DriveConnectionTestResult(
                        ok = false,
                        accountEmail = accountEmail,
                        message = parseDriveHttpError(resp.code, body, "Drive test failed")
                    )
                }
                val json = JSONObject(body)
                val userEmail = json.optJSONObject("user")?.optString("emailAddress", "").orEmpty().trim()
                if (userEmail.isNotBlank()) resolvedEmail = userEmail
                val quota = json.optJSONObject("storageQuota")
                val limitBytes = quota?.optString("limit", "")?.toLongOrNull() ?: 0L
                val usageBytes = quota?.optString("usage", "")?.toLongOrNull() ?: 0L
                if (limitBytes > 0L) {
                    val freeGb = ((limitBytes - usageBytes).coerceAtLeast(0L)) / (1024.0 * 1024.0 * 1024.0)
                    val usedGb = usageBytes / (1024.0 * 1024.0 * 1024.0)
                    quotaSummary = String.format("%.2f GB used • %.2f GB free", usedGb, freeGb)
                }
            }

            val folderRes = ensureSchoolFolder(accessToken, schoolId, existingRootFolderId)
            folderRes.fold(
                onSuccess = { folderId ->
                    DriveConnectionTestResult(
                        ok = true,
                        accountEmail = resolvedEmail,
                        folderId = folderId,
                        storageSummary = quotaSummary,
                        message = "Google Drive connected for $resolvedEmail! Folder MySchool_Photos_$schoolId is ready."
                    )
                },
                onFailure = { err ->
                    DriveConnectionTestResult(
                        ok = false,
                        accountEmail = resolvedEmail,
                        message = err.message ?: "Could not create/open school photo folder in Drive."
                    )
                }
            )
        } catch (e: Exception) {
            DriveConnectionTestResult(
                ok = false,
                accountEmail = accountEmail,
                message = e.message ?: "Drive connection test failed."
            )
        }
    }

    suspend fun ensureSchoolFolder(
        accessToken: String,
        schoolId: String,
        existingFolderId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (existingFolderId.isNotBlank()) {
                val checkReq = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files/$existingFolderId?fields=id,trashed")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                httpClient.newCall(checkReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        if (!json.optBoolean("trashed", false) && json.optString("id").isNotBlank()) {
                            return@runCatching existingFolderId
                        }
                    }
                }
            }

            val folderName = "MySchool_Photos_${schoolId.trim().ifBlank { "default" }}"
            findOrCreateFolder(accessToken, folderName, parentId = null)
        }
    }

    private fun findOrCreateFolder(accessToken: String, folderName: String, parentId: String?): String {
        val safeName = folderName.replace("'", "\\'")
        val parentClause = if (parentId.isNullOrBlank()) "" else " and '$parentId' in parents"
        val query = "name='$safeName' and mimeType='application/vnd.google-apps.folder' and trashed=false$parentClause"
        val encodedQ = URLEncoder.encode(query, "UTF-8")
        val searchReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?q=$encodedQ&fields=files(id,name)&pageSize=5")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(searchReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) {
                val files = JSONObject(body).optJSONArray("files")
                if (files != null && files.length() > 0) {
                    val foundId = files.getJSONObject(0).optString("id", "")
                    if (foundId.isNotBlank()) return foundId
                }
            } else if (resp.code == 401 || resp.code == 403) {
                throw IllegalStateException(parseDriveHttpError(resp.code, body, "Drive folder access error"))
            }
        }

        val meta = JSONObject().apply {
            put("name", folderName)
            put("mimeType", "application/vnd.google-apps.folder")
            if (!parentId.isNullOrBlank()) {
                put("parents", JSONArray().put(parentId))
            }
        }
        val createReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(meta.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(createReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(parseDriveHttpError(resp.code, body, "Drive folder error"))
            }
            val id = JSONObject(body).optString("id", "")
            require(id.isNotBlank()) { "Drive did not return folder ID." }
            return id
        }
    }

    suspend fun uploadStudentPhoto(
        accessToken: String,
        accountEmail: String,
        schoolId: String,
        student: StudentRecord,
        jpegBytes: ByteArray,
        existingRootFolderId: String
    ): Result<DrivePhotoUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rootFolderId = ensureSchoolFolder(accessToken, schoolId, existingRootFolderId).getOrThrow()
            val classFolderName = ClassLevels.shortLabel(student.classLevel).ifBlank { student.classLevel }
            val classFolderId = findOrCreateFolder(accessToken, "${student.academicYear}_$classFolderName", rootFolderId)

            val cleanStudentName = student.primaryName()
                .ifBlank { "Student" }
                .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
                .trim('_')
                .take(40)
            val cleanRoll = student.rollNumber.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "00" }
            val fileName = "${cleanStudentName}_${classFolderName}_Roll${cleanRoll}.jpg"

            val existingFileId = student.drivePhotoFileId.trim()
            val uploadedId = if (existingFileId.isNotBlank()) {
                val meta = JSONObject().put("name", fileName)
                val body = MultipartBody.Builder()
                    .setType("multipart/related".toMediaType())
                    .addPart(meta.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .addPart(jpegBytes.toRequestBody("image/jpeg".toMediaType()))
                    .build()
                val patchReq = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=multipart&fields=id")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(body)
                    .build()
                val patched = httpClient.newCall(patchReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        JSONObject(resp.body?.string().orEmpty()).optString("id", existingFileId)
                    } else null
                }
                patched ?: createMultipartPhoto(accessToken, classFolderId, fileName, jpegBytes)
            } else {
                createMultipartPhoto(accessToken, classFolderId, fileName, jpegBytes)
            }

            // Allow multi-device teachers, website, and Govt portal preview via Drive file link
            // while the authorized school Google Drive account owns & can delete it anytime.
            grantAnyoneReaderPermission(accessToken, uploadedId)

            DrivePhotoUploadResult(
                fileId = uploadedId,
                folderId = rootFolderId,
                accountEmail = accountEmail.ifBlank { TARGET_OWNER_EMAIL }
            )
        }
    }

    private fun createMultipartPhoto(
        accessToken: String,
        parentFolderId: String,
        fileName: String,
        jpegBytes: ByteArray
    ): String {
        val meta = JSONObject().apply {
            put("name", fileName)
            put("mimeType", "image/jpeg")
            put("parents", JSONArray().put(parentFolderId))
        }
        val body = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(meta.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .addPart(jpegBytes.toRequestBody("image/jpeg".toMediaType()))
            .build()
        val req = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(body)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val respStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(parseDriveHttpError(resp.code, respStr, "Drive upload failed"))
            }
            val id = JSONObject(respStr).optString("id", "")
            require(id.isNotBlank()) { "Drive upload returned empty fileId." }
            return id
        }
    }

    private fun grantAnyoneReaderPermission(accessToken: String, fileId: String) {
        runCatching {
            val perm = JSONObject()
                .put("role", "reader")
                .put("type", "anyone")
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId/permissions")
                .header("Authorization", "Bearer $accessToken")
                .post(perm.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().close()
        }
    }

    suspend fun deletePhoto(accessToken: String, fileId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (fileId.isBlank()) return@runCatching
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) {
                    throw IllegalStateException("Drive delete failed (${resp.code})")
                }
            }
        }
    }

    suspend fun downloadPhotoBytes(
        fileId: String,
        optionalAccessToken: String? = null
    ): ByteArray? = withContext(Dispatchers.IO) {
        if (fileId.isBlank()) return@withContext null
        if (!optionalAccessToken.isNullOrBlank()) {
            val authBytes = runCatching {
                val req = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                    .header("Authorization", "Bearer $optionalAccessToken")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.bytes() else null
                }
            }.getOrNull()
            if (authBytes != null && isValidImageBytes(authBytes)) return@withContext authBytes
        }

        val publicUrls = listOf(
            "https://drive.google.com/uc?export=download&id=$fileId",
            "https://lh3.googleusercontent.com/d/$fileId=s0",
            "https://lh3.googleusercontent.com/d/$fileId=w600"
        )
        for (url in publicUrls) {
            val bytes = runCatching {
                val req = Request.Builder().url(url).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.bytes() else null
                }
            }.getOrNull()
            if (bytes != null && isValidImageBytes(bytes)) return@withContext bytes
        }
        null
    }

    private fun isValidImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 100) return false
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        return opts.outWidth > 0 && opts.outHeight > 0
    }

    fun extractDriveFileId(rawUrlOrId: String): String {
        val clean = rawUrlOrId.trim()
        if (clean.isBlank()) return ""
        Regex("""/d/([a-zA-Z0-9_-]{12,})""").find(clean)?.groupValues?.getOrNull(1)?.let { return it }
        Regex("""[?&]id=([a-zA-Z0-9_-]{12,})""").find(clean)?.groupValues?.getOrNull(1)?.let { return it }
        if (Regex("""^[a-zA-Z0-9_-]{20,}$""").matches(clean)) return clean
        return ""
    }

    suspend fun uploadTeacherPhoto(
        accessToken: String,
        accountEmail: String,
        schoolId: String,
        teacherKey: String,
        teacherName: String,
        existingDriveUrl: String,
        jpegBytes: ByteArray,
        existingRootFolderId: String
    ): Result<DrivePhotoUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rootFolderId = ensureSchoolFolder(accessToken, schoolId, existingRootFolderId).getOrThrow()
            val teachersFolderId = findOrCreateFolder(accessToken, "Teachers", rootFolderId)
            val cleanName = teacherName
                .ifBlank { "Teacher" }
                .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
                .trim('_')
                .take(40)
            val cleanKey = teacherKey.replace(Regex("[^a-zA-Z0-9_-]+"), "_").take(24)
            val fileName = "Teacher_${cleanName}_${cleanKey}.jpg"

            val existingFileId = extractDriveFileId(existingDriveUrl)
            val uploadedId = if (existingFileId.isNotBlank()) {
                val meta = JSONObject().put("name", fileName)
                val body = MultipartBody.Builder()
                    .setType("multipart/related".toMediaType())
                    .addPart(meta.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .addPart(jpegBytes.toRequestBody("image/jpeg".toMediaType()))
                    .build()
                val patchReq = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=multipart&fields=id")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(body)
                    .build()
                val patched = httpClient.newCall(patchReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        JSONObject(resp.body?.string().orEmpty()).optString("id", existingFileId)
                    } else null
                }
                patched ?: createMultipartPhoto(accessToken, teachersFolderId, fileName, jpegBytes)
            } else {
                createMultipartPhoto(accessToken, teachersFolderId, fileName, jpegBytes)
            }

            grantAnyoneReaderPermission(accessToken, uploadedId)

            DrivePhotoUploadResult(
                fileId = uploadedId,
                folderId = rootFolderId,
                accountEmail = accountEmail.ifBlank { TARGET_OWNER_EMAIL }
            )
        }
    }

    suspend fun downloadImageUrlOrDriveBytes(
        rawUrlOrId: String,
        optionalAccessToken: String? = null
    ): ByteArray? = withContext(Dispatchers.IO) {
        val clean = rawUrlOrId.trim()
        if (clean.isBlank()) return@withContext null
        val driveId = extractDriveFileId(clean)
        if (driveId.isNotBlank()) {
            downloadPhotoBytes(driveId, optionalAccessToken)?.let { return@withContext it }
        }
        if (clean.startsWith("http://") || clean.startsWith("https://")) {
            val direct = runCatching {
                val req = Request.Builder().url(clean).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.bytes() else null
                }
            }.getOrNull()
            if (direct != null && isValidImageBytes(direct)) return@withContext direct
        }
        null
    }

    fun directViewUrl(fileId: String): String =
        if (fileId.isBlank()) "" else "https://drive.google.com/file/d/$fileId/view"

    fun publicLh3Url(fileId: String): String =
        if (fileId.isBlank()) "" else "https://lh3.googleusercontent.com/d/${fileId.trim()}"

    fun compressJpegUnder150Kb(sourceBytes: ByteArray, maxWidthOrHeight: Int = 1280, maxBytes: Int = 148 * 1024): ByteArray {
        if (sourceBytes.isEmpty()) return sourceBytes
        val decoded = BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size) ?: return sourceBytes
        val ratio = maxOf(decoded.width, decoded.height).toFloat() / maxWidthOrHeight.toFloat()
        val scaled = if (ratio > 1f) {
            val w = (decoded.width / ratio).toInt().coerceAtLeast(1)
            val h = (decoded.height / ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true)
        } else {
            decoded
        }
        var quality = 86
        var outBytes: ByteArray
        do {
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            outBytes = baos.toByteArray()
            quality -= 8
        } while (outBytes.size > maxBytes && quality >= 28)
        if (scaled != decoded) scaled.recycle()
        decoded.recycle()
        return outBytes
    }

    suspend fun uploadSchoolLifePhoto(
        accessToken: String,
        accountEmail: String,
        schoolId: String,
        photoTitle: String,
        eventDate: String,
        sourceBytes: ByteArray,
        existingRootFolderId: String
    ): Result<DrivePhotoUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rootFolderId = ensureSchoolFolder(accessToken, schoolId, existingRootFolderId).getOrThrow()
            val schoolLifeFolderId = findOrCreateFolder(accessToken, "SchoolLife", rootFolderId)
            val jpegBytes = compressJpegUnder150Kb(sourceBytes)
            val cleanTitle = photoTitle
                .ifBlank { "SchoolLife" }
                .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
                .trim('_')
                .take(40)
            val cleanDate = eventDate.replace(Regex("[^0-9_-]"), "").take(16).ifBlank { "event" }
            val fileName = "${cleanDate}_${cleanTitle}_${System.currentTimeMillis() % 10000}.jpg"
            val uploadedId = createMultipartPhoto(accessToken, schoolLifeFolderId, fileName, jpegBytes)
            grantAnyoneReaderPermission(accessToken, uploadedId)
            DrivePhotoUploadResult(
                fileId = uploadedId,
                folderId = rootFolderId,
                accountEmail = accountEmail.ifBlank { TARGET_OWNER_EMAIL }
            )
        }
    }

    /**
     * Compresses any student photo to a crisp <= 95 KB 300x400 passport JPEG
     * ready for Bangladesh Govt Stipend / Cub Scout portal upload, and saves it to Pictures/MySchool_Portals.
     */
    fun savePortalPhotoToDevicePictures(
        context: Context,
        student: StudentRecord,
        sourceBytes: ByteArray
    ): Result<Uri> = runCatching {
        val decoded = BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size)
            ?: throw IllegalStateException("Could not decode photo.")
        val scaled = Bitmap.createScaledBitmap(decoded, 300, 400, true)
        var quality = 88
        var outBytes: ByteArray
        do {
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            outBytes = baos.toByteArray()
            quality -= 10
        } while (outBytes.size > 95 * 1024 && quality >= 35)
        if (scaled != decoded) scaled.recycle()
        decoded.recycle()

        val cleanName = student.primaryName()
            .ifBlank { "Student" }
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .trim('_')
            .take(36)
        val cleanClass = ClassLevels.shortLabel(student.classLevel).replace(" ", "")
        val cleanRoll = student.rollNumber.trim().ifBlank { "00" }
        val fileName = "${cleanName}_${cleanClass}_Roll${cleanRoll}_Portal.jpg"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MySchool_Portals")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore image entry.")
            resolver.openOutputStream(uri)?.use { it.write(outBytes) }
                ?: throw IllegalStateException("Could not write portal photo.")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            ReportExporter.writeCacheFileAndGetUri(context, fileName, outBytes)
        }
    }

    /**
     * Saves an already-adapted, website-specific portal JPEG byte array (e.g. 300x300 < 95 KB or
     * 300x380 < 98 KB or < 50 KB) into `Pictures/MySchool_Portals` without re-scaling or losing quality.
     */
    fun saveAdaptedPortalJpegToDevicePictures(
        context: Context,
        student: StudentRecord,
        adaptedJpegBytes: ByteArray,
        width: Int,
        height: Int,
        portalTag: String = "Portal"
    ): Result<Uri> = runCatching {
        require(adaptedJpegBytes.isNotEmpty()) { "Adapted portal photo is empty." }
        val cleanName = student.primaryName()
            .ifBlank { "Student" }
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .trim('_')
            .take(36)
        val cleanClass = ClassLevels.shortLabel(student.classLevel).replace(" ", "")
        val cleanRoll = student.rollNumber.trim().ifBlank { "00" }
        val cleanTag = portalTag.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "Portal" }
        val stamp = (System.currentTimeMillis() % 100_000L)
        val fileName = "${cleanName}_${cleanClass}_Roll${cleanRoll}_${width}x${height}_${cleanTag}_$stamp.jpg"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MySchool_Portals")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore image entry.")
            resolver.openOutputStream(uri)?.use { it.write(adaptedJpegBytes) }
                ?: throw IllegalStateException("Could not write portal photo.")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            ReportExporter.writeCacheFileAndGetUri(context, fileName, adaptedJpegBytes)
        }
    }
}
