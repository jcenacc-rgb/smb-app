package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.model.StudentRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Stores student and school photographs locally on the phone (`filesDir/school_local_photos`)
 * instead of uploading heavy Base64 payloads to Firestore.
 */
object LocalPhotoStore {

    private const val ROOT_DIR = "school_local_photos"
    private val thumbnailCache = LruCache<String, ImageBitmap>(260)
    private val fullPhotoCache = LruCache<String, ImageBitmap>(24)
    private val schoolPhotoCache = LruCache<String, ImageBitmap>(8)
    private val teacherPhotoCache = LruCache<String, ImageBitmap>(60)
    private val schoolLifeCache = LruCache<String, ImageBitmap>(36)
    private val missingLocalPhotoKeys = java.util.Collections.newSetFromMap(
        java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    )
    private val refreshedDriveFileIds = java.util.concurrent.ConcurrentHashMap<String, String>()
    @OptIn(ExperimentalCoroutinesApi::class)
    private val photoPrefetchDispatcher = Dispatchers.IO.limitedParallelism(2)

    private fun safeSegment(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9._-]+"), "_").trim('_').ifBlank { "default" }

    private fun photoCacheKey(schoolId: String, student: StudentRecord): String {
        val stuPart = if (student.id.isNotBlank()) safeSegment(student.id) else studentFallbackKey(student)
        return "${safeSegment(schoolId)}__$stuPart"
    }

    fun isKnownMissingLocalPhoto(schoolId: String, student: StudentRecord): Boolean {
        if (student.photoBase64.isNotBlank()) return false
        return missingLocalPhotoKeys.contains(photoCacheKey(schoolId, student))
    }

    fun getCachedStudentThumbnail(schoolId: String, student: StudentRecord, maxDimPx: Int = 160): ImageBitmap? {
        val baseKey = photoCacheKey(schoolId, student)
        return thumbnailCache.get("${baseKey}__$maxDimPx") ?: fullPhotoCache.get(baseKey)
    }

    fun getCachedFullStudentPhoto(schoolId: String, student: StudentRecord): ImageBitmap? =
        fullPhotoCache.get(photoCacheKey(schoolId, student))

    fun getCachedSchoolPhotoBitmap(schoolId: String): ImageBitmap? =
        schoolPhotoCache.get(safeSegment(schoolId))

    private fun invalidateStudentCaches(schoolId: String, student: StudentRecord) {
        val baseKey = photoCacheKey(schoolId, student)
        missingLocalPhotoKeys.remove(baseKey)
        fullPhotoCache.remove(baseKey)
        thumbnailCache.snapshot().keys
            .filter { it.startsWith("${baseKey}__") }
            .forEach { thumbnailCache.remove(it) }
    }

    private fun decodeDownsampledBitmap(bytes: ByteArray, maxDimPx: Int): ImageBitmap? = runCatching {
        if (bytes.isEmpty()) return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxDimPx > 0 && maxSide > maxDimPx) {
            while ((maxSide / (sampleSize * 2)) >= maxDimPx) {
                sampleSize *= 2
            }
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
    }.getOrNull()

    private fun schoolDir(context: Context, schoolId: String): File =
        File(File(context.applicationContext.filesDir, ROOT_DIR), safeSegment(schoolId)).apply { mkdirs() }

    private fun studentsDir(context: Context, schoolId: String): File =
        File(schoolDir(context, schoolId), "students").apply { mkdirs() }

    private fun schoolPhotoFile(context: Context, schoolId: String): File =
        File(schoolDir(context, schoolId), "school_banner_or_logo.jpg")

    fun studentFallbackKey(student: StudentRecord): String {
        val cls = safeSegment(student.classLevel)
        val roll = safeSegment(student.rollNumber.trimStart('0').ifBlank { student.rollNumber })
        val name = safeSegment(student.primaryName())
        return "yr_${student.academicYear}_${cls}_${roll}_${name}"
    }

    private fun studentFileCandidates(context: Context, schoolId: String, student: StudentRecord): List<File> {
        val dir = studentsDir(context, schoolId)
        return buildList {
            if (student.id.isNotBlank()) {
                add(File(dir, "${safeSegment(student.id)}.jpg"))
            }
            add(File(dir, "${studentFallbackKey(student)}.jpg"))
        }
    }

    fun hasLocalStudentPhoto(context: Context, schoolId: String, student: StudentRecord): Boolean =
        studentFileCandidates(context, schoolId, student).any { it.exists() && it.length() > 0L }

    fun saveStudentPhotoBytes(
        context: Context,
        schoolId: String,
        student: StudentRecord,
        bytes: ByteArray
    ): Boolean {
        if (bytes.isEmpty()) return false
        return runCatching {
            studentFileCandidates(context, schoolId, student).forEach { target ->
                target.writeBytes(bytes)
            }
            invalidateStudentCaches(schoolId, student)
            true
        }.getOrDefault(false)
    }

    fun saveStudentPhotoBase64(
        context: Context,
        schoolId: String,
        student: StudentRecord,
        base64: String
    ): Boolean {
        if (base64.isBlank()) {
            deleteStudentPhoto(context, schoolId, student)
            return false
        }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            saveStudentPhotoBytes(context, schoolId, student, bytes)
        } catch (_: Exception) {
            false
        }
    }

    fun deleteStudentPhoto(context: Context, schoolId: String, student: StudentRecord) {
        studentFileCandidates(context, schoolId, student).forEach { file ->
            if (file.exists()) {
                runCatching { file.delete() }
            }
        }
        invalidateStudentCaches(schoolId, student)
    }

    /**
     * Reads student photo bytes from local device storage.
     * If a legacy Firestore photoBase64 exists and is not yet cached locally, caches it onto the phone transparently.
     */
    fun loadStudentPhotoBytes(context: Context, schoolId: String, student: StudentRecord): ByteArray? {
        val existing = studentFileCandidates(context, schoolId, student).firstOrNull { it.exists() && it.length() > 0L }
        if (existing != null) {
            return runCatching { existing.readBytes() }.getOrNull()
        }
        if (student.photoBase64.isNotBlank()) {
            val bytes = runCatching { Base64.decode(student.photoBase64, Base64.DEFAULT) }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                studentFileCandidates(context, schoolId, student).forEach { target ->
                    runCatching { target.writeBytes(bytes) }
                }
                return bytes
            }
        }
        return null
    }

    fun loadStudentPhotoBase64(context: Context, schoolId: String, student: StudentRecord): String {
        val bytes = loadStudentPhotoBytes(context, schoolId, student) ?: return ""
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun loadStudentPhotoBitmap(context: Context, schoolId: String, student: StudentRecord): ImageBitmap? {
        val cacheKey = photoCacheKey(schoolId, student)
        fullPhotoCache.get(cacheKey)?.let { return it }
        val bytes = loadStudentPhotoBytes(context, schoolId, student) ?: return null
        val bmp = runCatching {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
        if (bmp != null) fullPhotoCache.put(cacheKey, bmp)
        return bmp
    }

    suspend fun loadStudentThumbnailAsync(
        context: Context,
        schoolId: String,
        student: StudentRecord,
        maxDimPx: Int = 160
    ): ImageBitmap? {
        val baseKey = photoCacheKey(schoolId, student)
        val thumbKey = "${baseKey}__$maxDimPx"
        thumbnailCache.get(thumbKey)?.let { return it }
        fullPhotoCache.get(baseKey)?.let { return it }
        if (student.photoBase64.isBlank() && missingLocalPhotoKeys.contains(baseKey)) {
            return null
        }
        return withContext(Dispatchers.IO) {
            val bytes = loadStudentPhotoBytes(context, schoolId, student)
                ?: student.photoBase64.takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { Base64.decode(raw, Base64.DEFAULT) }.getOrNull()
                }
            if (bytes == null || bytes.isEmpty()) {
                if (student.photoBase64.isBlank()) {
                    missingLocalPhotoKeys.add(baseKey)
                }
                return@withContext null
            }
            val bmp = decodeDownsampledBitmap(bytes, maxDimPx)
            if (bmp != null) {
                missingLocalPhotoKeys.remove(baseKey)
                thumbnailCache.put(thumbKey, bmp)
            }
            bmp
        }
    }

    /**
     * Searches thoroughly for any existing photo saved along with [student]:
     * 1) Local files by student.id or fallback key in [schoolId]
     * 2) Legacy Firestore `photoBase64`
     * 3) Matching year/class/roll file inside [schoolId]/students (e.g. if student name changed)
     * 4) Previous/other local school room folders in `filesDir/school_local_photos/`
     */
    fun findExistingStudentPhotoBytes(
        context: Context,
        schoolId: String,
        student: StudentRecord,
        extraSchoolIds: List<String> = emptyList()
    ): ByteArray? {
        loadStudentPhotoBytes(context, schoolId, student)?.let { return it }

        val clsSeg = safeSegment(student.classLevel)
        val rollSeg = safeSegment(student.rollNumber.trimStart('0').ifBlank { student.rollNumber })
        val rawRollSeg = safeSegment(student.rollNumber)
        val yearPrefix = "yr_${student.academicYear}_${clsSeg}_"
        val currentDir = studentsDir(context, schoolId)
        val rollMatch = currentDir.listFiles()?.firstOrNull { f ->
            if (!f.isFile || f.length() <= 0L || !f.name.endsWith(".jpg")) return@firstOrNull false
            val n = f.name
            n.startsWith("${yearPrefix}${rollSeg}_") || n.startsWith("${yearPrefix}${rawRollSeg}_")
        }
        if (rollMatch != null) {
            val bytes = runCatching { rollMatch.readBytes() }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                saveStudentPhotoBytes(context, schoolId, student, bytes)
                return bytes
            }
        }

        val rootDir = File(context.applicationContext.filesDir, ROOT_DIR)
        val extraDirs = buildList {
            extraSchoolIds.map { safeSegment(it) }.distinct().forEach { seg ->
                if (seg != safeSegment(schoolId)) {
                    add(File(File(rootDir, seg), "students"))
                }
            }
            rootDir.listFiles()?.forEach { dir ->
                if (dir.isDirectory && dir.name != safeSegment(schoolId)) {
                    add(File(dir, "students"))
                }
            }
        }.distinct()

        for (dir in extraDirs) {
            if (!dir.exists()) continue
            val candidateNames = buildList {
                if (student.id.isNotBlank()) add("${safeSegment(student.id)}.jpg")
                add("${studentFallbackKey(student)}.jpg")
            }
            for (name in candidateNames) {
                val f = File(dir, name)
                if (f.exists() && f.length() > 0L) {
                    val bytes = runCatching { f.readBytes() }.getOrNull()
                    if (bytes != null && bytes.isNotEmpty()) {
                        saveStudentPhotoBytes(context, schoolId, student, bytes)
                        return bytes
                    }
                }
            }
        }
        return null
    }

    fun hasAnyExistingPhoto(
        context: Context,
        schoolId: String,
        student: StudentRecord,
        extraSchoolIds: List<String> = emptyList()
    ): Boolean {
        if (hasLocalStudentPhoto(context, schoolId, student) || student.photoBase64.isNotBlank()) {
            return true
        }
        val bytes = findExistingStudentPhotoBytes(context, schoolId, student, extraSchoolIds)
        return bytes != null && bytes.isNotEmpty()
    }

    /**
     * Fast batch counter used by Settings to count unsynced local photos without calling
     * File.listFiles() per student.
     */
    fun countPendingLocalPhotos(
        context: Context,
        schoolId: String,
        students: List<StudentRecord>,
        extraSchoolIds: List<String> = emptyList()
    ): Int {
        val unsynced = students.filter { it.drivePhotoFileId.isBlank() }
        if (unsynced.isEmpty()) return 0

        val currentDir = studentsDir(context, schoolId)
        val currentFiles = currentDir.list()?.toHashSet().orEmpty()
        val rootDir = File(context.applicationContext.filesDir, ROOT_DIR)
        val currentSeg = safeSegment(schoolId)
        val extraDirs = buildList {
            extraSchoolIds.map { safeSegment(it) }.distinct().forEach { seg ->
                if (seg != currentSeg) add(File(File(rootDir, seg), "students"))
            }
            rootDir.listFiles()?.forEach { dir ->
                if (dir.isDirectory && dir.name != currentSeg) add(File(dir, "students"))
            }
        }.distinct()
        val extraFileSets = extraDirs.mapNotNull { dir ->
            dir.list()?.toHashSet()?.takeIf { it.isNotEmpty() }
        }

        return unsynced.count { stu ->
            if (stu.photoBase64.isNotBlank()) return@count true
            val idName = if (stu.id.isNotBlank()) "${safeSegment(stu.id)}.jpg" else null
            val fbName = "${studentFallbackKey(stu)}.jpg"
            if ((idName != null && idName in currentFiles) || fbName in currentFiles) return@count true
            val clsSeg = safeSegment(stu.classLevel)
            val rollSeg = safeSegment(stu.rollNumber.trimStart('0').ifBlank { stu.rollNumber })
            val rawRollSeg = safeSegment(stu.rollNumber)
            val yearPrefix = "yr_${stu.academicYear}_${clsSeg}_"
            if (currentFiles.any { name ->
                    name.endsWith(".jpg") && (name.startsWith("${yearPrefix}${rollSeg}_") || name.startsWith("${yearPrefix}${rawRollSeg}_"))
                }
            ) {
                return@count true
            }
            extraFileSets.any { set -> (idName != null && idName in set) || fbName in set }
        }
    }

    /**
     * Loads student photo locally first; if missing on this device and `drivePhotoFileId` is set,
     * downloads from Google Drive, caches locally for offline/PDF use, and returns the ImageBitmap.
     */
    suspend fun ensureStudentPhotoBitmapAsync(
        context: Context,
        schoolId: String,
        student: StudentRecord
    ): ImageBitmap? {
        getCachedFullStudentPhoto(schoolId, student)?.let { return it }
        val localBmp = withContext(Dispatchers.IO) {
            loadStudentPhotoBitmap(context, schoolId, student)
        }
        if (localBmp != null) return localBmp
        val fileId = student.drivePhotoFileId.trim()
        if (fileId.isBlank()) return null
        val token = com.example.data.drive.GoogleDrivePhotoService.getValidCachedToken(context)
        val bytes = com.example.data.drive.GoogleDrivePhotoService.downloadPhotoBytes(fileId, token)
            ?: return null
        withContext(Dispatchers.IO) {
            saveStudentPhotoBytes(context, schoolId, student, bytes)
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()?.also { bmp ->
                fullPhotoCache.put(photoCacheKey(schoolId, student), bmp)
            }
        }
    }

    suspend fun ensureStudentPhotoBytesAsync(
        context: Context,
        schoolId: String,
        student: StudentRecord
    ): ByteArray? {
        loadStudentPhotoBytes(context, schoolId, student)?.let { return it }
        val fileId = student.drivePhotoFileId.trim()
        if (fileId.isBlank()) return null
        val token = com.example.data.drive.GoogleDrivePhotoService.getValidCachedToken(context)
        val bytes = com.example.data.drive.GoogleDrivePhotoService.downloadPhotoBytes(fileId, token)
            ?: return null
        saveStudentPhotoBytes(context, schoolId, student, bytes)
        return bytes
    }

    /**
     * Silently checks and refreshes a student's photo from Google Drive in the background
     * without clearing or flashing any currently displayed cached bitmap.
     * Skips repeated network fetches for the same `(schoolId, student, drivePhotoFileId)` in-session.
     */
    suspend fun refreshStudentPhotoFromDriveSilently(
        context: Context,
        schoolId: String,
        student: StudentRecord
    ): ImageBitmap? {
        val fileId = student.drivePhotoFileId.trim()
        if (schoolId.isBlank() || fileId.isBlank()) return null
        val cacheKey = photoCacheKey(schoolId, student)
        if (refreshedDriveFileIds[cacheKey] == fileId) return null
        return withContext(photoPrefetchDispatcher) {
            currentCoroutineContext().ensureActive()
            val token = com.example.data.drive.GoogleDrivePhotoService.getValidCachedToken(context)
            val remoteBytes = com.example.data.drive.GoogleDrivePhotoService.downloadPhotoBytes(fileId, token)
                ?: return@withContext null
            currentCoroutineContext().ensureActive()
            refreshedDriveFileIds[cacheKey] = fileId
            val existingBytes = loadStudentPhotoBytes(context, schoolId, student)
            if (existingBytes != null && existingBytes.contentEquals(remoteBytes)) {
                return@withContext null
            }
            saveStudentPhotoBytes(context, schoolId, student, remoteBytes)
            runCatching {
                BitmapFactory.decodeByteArray(remoteBytes, 0, remoteBytes.size)?.asImageBitmap()
            }.getOrNull()?.also { bmp ->
                missingLocalPhotoKeys.remove(cacheKey)
                fullPhotoCache.put(cacheKey, bmp)
                decodeDownsampledBitmap(remoteBytes, 160)?.let { thumb ->
                    thumbnailCache.put("${cacheKey}__160", thumb)
                }
            }
        }
    }

    /**
     * Prefetches ONLY adjacent student photos in `[centerIndex - 2, centerIndex + 2]`
     * on a bounded IO dispatcher (max 2 concurrent jobs). Exits immediately when cancelled.
     */
    suspend fun prefetchAdjacentPhotos(
        context: Context,
        schoolId: String,
        students: List<StudentRecord>,
        centerIndex: Int
    ) {
        if (schoolId.isBlank() || students.isEmpty() || centerIndex !in students.indices) return
        val start = (centerIndex - 2).coerceAtLeast(0)
        val end = (centerIndex + 2).coerceAtMost(students.lastIndex)
        val targets = (start..end)
            .filter { it != centerIndex }
            .sortedBy { kotlin.math.abs(it - centerIndex) }
            .map { students[it] }
        withContext(photoPrefetchDispatcher) {
            for (target in targets) {
                currentCoroutineContext().ensureActive()
                if (getCachedFullStudentPhoto(schoolId, target) != null) continue
                val localFull = loadStudentPhotoBitmap(context, schoolId, target)
                if (localFull == null && target.drivePhotoFileId.isNotBlank()) {
                    ensureStudentPhotoBitmapAsync(context, schoolId, target)
                }
            }
        }
    }

    fun saveSchoolPhotoBase64(context: Context, schoolId: String, base64: String): Boolean {
        val file = schoolPhotoFile(context, schoolId)
        schoolPhotoCache.remove(safeSegment(schoolId))
        if (base64.isBlank()) {
            if (file.exists()) runCatching { file.delete() }
            return false
        }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            if (bytes.isEmpty()) return false
            file.writeBytes(bytes)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun deleteSchoolPhoto(context: Context, schoolId: String) {
        schoolPhotoCache.remove(safeSegment(schoolId))
        val file = schoolPhotoFile(context, schoolId)
        if (file.exists()) runCatching { file.delete() }
    }

    fun hasSchoolPhoto(context: Context, schoolId: String): Boolean {
        val file = schoolPhotoFile(context, schoolId)
        return file.exists() && file.length() > 0L
    }

    fun loadSchoolPhotoBitmap(context: Context, schoolId: String): ImageBitmap? {
        val key = safeSegment(schoolId)
        schoolPhotoCache.get(key)?.let { return it }
        val file = schoolPhotoFile(context, schoolId)
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            val bytes = file.readBytes()
            decodeDownsampledBitmap(bytes, 1024)
        }.getOrNull()?.also { bmp ->
            schoolPhotoCache.put(key, bmp)
        }
    }

    suspend fun loadSchoolPhotoBitmapAsync(context: Context, schoolId: String): ImageBitmap? {
        getCachedSchoolPhotoBitmap(schoolId)?.let { return it }
        return withContext(Dispatchers.IO) {
            loadSchoolPhotoBitmap(context, schoolId)
        }
    }

    private fun teachersDir(context: Context, schoolId: String): File =
        File(schoolDir(context, schoolId), "teachers").apply { mkdirs() }

    private fun teacherPhotoFile(context: Context, schoolId: String, teacherKey: String): File =
        File(teachersDir(context, schoolId), "${safeSegment(teacherKey)}.jpg")

    private fun teacherCacheKey(schoolId: String, member: com.example.data.model.SchoolTeacherMember): String {
        val signature = "${member.photoDriveUrl.trim()}|${member.photoBase64.take(24)}".hashCode()
        return "${safeSegment(schoolId)}__${safeSegment(member.stablePhotoKey())}__$signature"
    }

    fun getCachedTeacherPhoto(
        schoolId: String,
        member: com.example.data.model.SchoolTeacherMember
    ): ImageBitmap? = teacherPhotoCache.get(teacherCacheKey(schoolId, member))

    fun invalidateTeacherCache(
        schoolId: String,
        member: com.example.data.model.SchoolTeacherMember
    ) {
        val prefix = "${safeSegment(schoolId)}__${safeSegment(member.stablePhotoKey())}__"
        teacherPhotoCache.snapshot().keys
            .filter { it.startsWith(prefix) }
            .forEach { teacherPhotoCache.remove(it) }
    }

    fun saveTeacherPhotoBytes(
        context: Context,
        schoolId: String,
        teacherKey: String,
        bytes: ByteArray
    ): Boolean {
        if (bytes.isEmpty()) return false
        return runCatching {
            teacherPhotoFile(context, schoolId, teacherKey).writeBytes(bytes)
            val prefix = "${safeSegment(schoolId)}__${safeSegment(teacherKey)}__"
            teacherPhotoCache.snapshot().keys
                .filter { it.startsWith(prefix) }
                .forEach { teacherPhotoCache.remove(it) }
            true
        }.getOrDefault(false)
    }

    fun deleteTeacherPhoto(context: Context, schoolId: String, teacherKey: String) {
        val file = teacherPhotoFile(context, schoolId, teacherKey)
        if (file.exists()) runCatching { file.delete() }
        val prefix = "${safeSegment(schoolId)}__${safeSegment(teacherKey)}__"
        teacherPhotoCache.snapshot().keys
            .filter { it.startsWith(prefix) }
            .forEach { teacherPhotoCache.remove(it) }
    }

    fun loadTeacherPhotoBytes(
        context: Context,
        schoolId: String,
        member: com.example.data.model.SchoolTeacherMember
    ): ByteArray? {
        if (member.photoBase64.isNotBlank()) {
            val decoded = runCatching { Base64.decode(member.photoBase64, Base64.DEFAULT) }.getOrNull()
            if (decoded != null && decoded.isNotEmpty()) {
                return decoded
            }
        }
        val local = teacherPhotoFile(context, schoolId, member.stablePhotoKey())
        if (local.exists() && local.length() > 0L) {
            return runCatching { local.readBytes() }.getOrNull()
        }
        return null
    }

    suspend fun ensureTeacherPhotoBytesAsync(
        context: Context,
        schoolId: String,
        member: com.example.data.model.SchoolTeacherMember
    ): ByteArray? {
        loadTeacherPhotoBytes(context, schoolId, member)?.let { return it }
        val url = member.photoDriveUrl.trim()
        if (url.isBlank()) return null
        val token = com.example.data.drive.GoogleDrivePhotoService.getValidCachedToken(context)
        val bytes = com.example.data.drive.GoogleDrivePhotoService.downloadImageUrlOrDriveBytes(url, token)
            ?: return null
        withContext(Dispatchers.IO) {
            saveTeacherPhotoBytes(context, schoolId, member.stablePhotoKey(), bytes)
        }
        return bytes
    }

    suspend fun ensureTeacherPhotoBitmapAsync(
        context: Context,
        schoolId: String,
        member: com.example.data.model.SchoolTeacherMember,
        maxDimPx: Int = 280
    ): ImageBitmap? {
        val key = teacherCacheKey(schoolId, member)
        teacherPhotoCache.get(key)?.let { return it }
        val bytes = withContext(Dispatchers.IO) {
            ensureTeacherPhotoBytesAsync(context, schoolId, member)
        } ?: return null
        return withContext(Dispatchers.IO) {
            decodeDownsampledBitmap(bytes, maxDimPx)?.also { bmp ->
                teacherPhotoCache.put(key, bmp)
            }
        }
    }

    private fun schoolLifeDir(context: Context, schoolId: String): File =
        File(schoolDir(context, schoolId), "school_life").apply { mkdirs() }

    private fun schoolLifeFile(context: Context, schoolId: String, photoId: String): File =
        File(schoolLifeDir(context, schoolId), "${safeSegment(photoId)}.jpg")

    fun saveSchoolLifePhotoBytes(context: Context, schoolId: String, photoId: String, bytes: ByteArray): Boolean {
        if (bytes.isEmpty() || photoId.isBlank()) return false
        return runCatching {
            schoolLifeFile(context, schoolId, photoId).writeBytes(bytes)
            schoolLifeCache.remove("${safeSegment(schoolId)}__${safeSegment(photoId)}")
            true
        }.getOrDefault(false)
    }

    suspend fun ensureSchoolLifePhotoBitmapAsync(
        context: Context,
        schoolId: String,
        photoId: String,
        driveFileId: String,
        imageUrl: String,
        maxDimPx: Int = 960
    ): ImageBitmap? {
        val key = "${safeSegment(schoolId)}__${safeSegment(photoId.ifBlank { driveFileId.ifBlank { imageUrl.hashCode().toString() } })}"
        schoolLifeCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val localFile = if (photoId.isNotBlank()) schoolLifeFile(context, schoolId, photoId) else null
            val localBytes = if (localFile != null && localFile.exists() && localFile.length() > 0L) {
                runCatching { localFile.readBytes() }.getOrNull()
            } else null
            val bytes = localBytes ?: run {
                val token = com.example.data.drive.GoogleDrivePhotoService.getValidCachedToken(context)
                val target = driveFileId.trim().ifBlank { imageUrl.trim() }
                val downloaded = com.example.data.drive.GoogleDrivePhotoService.downloadImageUrlOrDriveBytes(target, token)
                    ?: if (imageUrl.isNotBlank() && imageUrl.trim() != target) {
                        com.example.data.drive.GoogleDrivePhotoService.downloadImageUrlOrDriveBytes(imageUrl.trim(), token)
                    } else null
                if (downloaded != null && downloaded.isNotEmpty() && photoId.isNotBlank()) {
                    runCatching { localFile?.writeBytes(downloaded) }
                }
                downloaded
            }
            if (bytes == null || bytes.isEmpty()) return@withContext null
            decodeDownsampledBitmap(bytes, maxDimPx)?.also { bmp ->
                schoolLifeCache.put(key, bmp)
            }
        }
    }

    fun migrateSchoolPhotos(context: Context, sourceSchoolId: String, targetSchoolId: String) {
        val srcId = safeSegment(sourceSchoolId)
        val dstId = safeSegment(targetSchoolId)
        if (srcId == dstId) return
        val srcRoot = schoolDir(context, sourceSchoolId)
        if (!srcRoot.exists()) return
        val dstRoot = schoolDir(context, targetSchoolId)
        runCatching {
            srcRoot.walkTopDown().forEach { srcFile ->
                if (srcFile.isFile) {
                    val rel = srcFile.relativeTo(srcRoot).path
                    val dstFile = File(dstRoot, rel)
                    dstFile.parentFile?.mkdirs()
                    if (!dstFile.exists() || dstFile.length() == 0L) {
                        srcFile.copyTo(dstFile, overwrite = true)
                    }
                }
            }
        }
    }
}
