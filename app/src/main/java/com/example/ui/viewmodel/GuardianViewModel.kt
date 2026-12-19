package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.GuardianAuthResult
import com.example.data.firebase.GuardianDashboardSnapshot
import com.example.data.firebase.GuardianRepository
import com.example.data.local.GuardianPreferences
import com.example.data.local.GuardianSession
import com.example.data.model.ExamTermConfig
import com.example.data.model.HolidayCalendarEvaluator
import com.example.data.model.PinSecurityHelper
import com.example.data.model.StudentRecord
import com.example.export.GuardianMarksheetPdfExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class GuardianSection {
    HOME,
    LESSON_DIARY,
    PROFILE,
    ATTENDANCE,
    RESULTS,
    GUIDANCE,
    SCHOOL_INFO
}

enum class LessonDateFilter {
    TODAY,
    YESTERDAY,
    ALL
}

enum class SchoolInfoSubTab {
    NOTICES,
    ROUTINE,
    HOLIDAYS,
    DIRECTORY
}

sealed interface GuardianLoginUiState {
    data object Idle : GuardianLoginUiState
    data object Loading : GuardianLoginUiState
    data class Error(val messageBn: String, val messageEn: String) : GuardianLoginUiState
    data class Pending(val messageBn: String, val messageEn: String) : GuardianLoginUiState
    data class LockedOut(val lockedUntilMs: Long) : GuardianLoginUiState
}

data class GuardianMainUiState(
    val snapshot: GuardianDashboardSnapshot = GuardianDashboardSnapshot(),
    val selectedChildId: String = "",
    val activeSection: GuardianSection = GuardianSection.HOME,
    val lessonFilter: LessonDateFilter = LessonDateFilter.TODAY,
    val selectedExamId: String = "",
    val schoolInfoSubTab: SchoolInfoSubTab = SchoolInfoSubTab.NOTICES,
    val readNoticeIds: Set<String> = emptySet(),
    val isExportingPdf: Boolean = false,
    val feedbackMessage: String? = null
) {
    val selectedChild: StudentRecord?
        get() = snapshot.children.firstOrNull { it.id == selectedChildId }
            ?: snapshot.children.firstOrNull()

    val unreadNoticesCount: Int
        get() = snapshot.notices.count { it.id.isNotBlank() && it.id !in readNoticeIds }
}

class GuardianViewModel(
    private val repository: GuardianRepository,
    private val appContext: Context
) : ViewModel() {

    private val _session = MutableStateFlow(GuardianPreferences.loadSession(appContext))
    val session: StateFlow<GuardianSession> = _session.asStateFlow()

    private val _loginState = MutableStateFlow<GuardianLoginUiState>(GuardianLoginUiState.Idle)
    val loginState: StateFlow<GuardianLoginUiState> = _loginState.asStateFlow()

    private val _uiState = MutableStateFlow(
        GuardianMainUiState(
            selectedChildId = _session.value.selectedChildId
        )
    )
    val uiState: StateFlow<GuardianMainUiState> = _uiState.asStateFlow()

    private var dashboardJob: Job? = null

    init {
        if (_session.value.isLoggedIn) {
            startDashboardStream(_session.value)
        }
    }

    fun clearLoginError() {
        _loginState.value = GuardianLoginUiState.Idle
    }

    fun signIn(rawSchoolId: String, rawPhone: String, rawPin: String) {
        if (_loginState.value is GuardianLoginUiState.Loading) return
        _loginState.value = GuardianLoginUiState.Loading

        viewModelScope.launch {
            val lockout = GuardianPreferences.loadPinFailureState(appContext, rawSchoolId, rawPhone)
            when (
                val res = repository.signInGuardian(
                    rawSchoolId = rawSchoolId,
                    rawPhone = rawPhone,
                    rawPin = rawPin,
                    localLockedUntilMs = lockout.lockedUntilMs
                )
            ) {
                is GuardianAuthResult.Success -> {
                    GuardianPreferences.clearPinFailureState(appContext, rawSchoolId, rawPhone)
                    GuardianPreferences.saveSession(
                        context = appContext,
                        schoolId = res.resolvedSchoolId,
                        guardianPhone = res.normalizedPhone,
                        guardianName = res.guardianName,
                        verifiedStudentIds = res.verifiedStudentIds,
                        sessionVersion = res.sessionVersion
                    )
                    val updated = GuardianPreferences.loadSession(appContext)
                    _session.value = updated
                    _loginState.value = GuardianLoginUiState.Idle
                    startDashboardStream(updated)
                }
                is GuardianAuthResult.PendingApproval -> {
                    _loginState.value = GuardianLoginUiState.Pending(res.messageBn, res.messageEn)
                }
                is GuardianAuthResult.LockedOut -> {
                    _loginState.value = GuardianLoginUiState.LockedOut(res.lockedUntilMs)
                }
                is GuardianAuthResult.Error -> {
                    if (res.messageEn.contains("Incorrect mobile number or PIN", ignoreCase = true)) {
                        val nextLock = GuardianPreferences.recordPinFailure(appContext, rawSchoolId, rawPhone)
                        if (PinSecurityHelper.isLockoutActive(nextLock.lockedUntilMs)) {
                            _loginState.value = GuardianLoginUiState.LockedOut(nextLock.lockedUntilMs)
                            return@launch
                        }
                    }
                    _loginState.value = GuardianLoginUiState.Error(res.messageBn, res.messageEn)
                }
            }
        }
    }

    private fun startDashboardStream(currentSession: GuardianSession) {
        dashboardJob?.cancel()
        val scopeKey = "${currentSession.schoolId}_${currentSession.guardianPhone}"
        val readIds = GuardianPreferences.loadReadNoticeIds(appContext, scopeKey)
        _uiState.update { it.copy(readNoticeIds = readIds) }

        dashboardJob = viewModelScope.launch {
            repository.observeGuardianDashboard(
                schoolId = currentSession.schoolId,
                guardianPhone = currentSession.guardianPhone,
                localSessionVersion = currentSession.sessionVersion
            )
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            snapshot = it.snapshot.copy(
                                isLoaded = true,
                                errorMessage = e.localizedMessage
                            )
                        )
                    }
                }
                .collect { snap ->
                    if (snap.sessionInvalidated) {
                        logout("সেশন মেয়াদোত্তীর্ণ হয়েছে — অনুগ্রহ করে পুনরায় লগইন করুন।")
                        return@collect
                    }
                    _uiState.update { prev ->
                        val resolvedChildId = when {
                            snap.children.any { it.id == prev.selectedChildId } -> prev.selectedChildId
                            else -> snap.children.firstOrNull()?.id.orEmpty()
                        }
                        val resolvedExamId = when {
                            snap.publishedExams.any { it.examId == prev.selectedExamId } -> prev.selectedExamId
                            else -> snap.publishedExams.lastOrNull()?.examId
                                ?: snap.examConfigs.firstOrNull()?.examId.orEmpty()
                        }
                        prev.copy(
                            snapshot = snap,
                            selectedChildId = resolvedChildId,
                            selectedExamId = resolvedExamId
                        )
                    }
                }
        }
    }

    fun selectChild(childId: String) {
        GuardianPreferences.saveSelectedChildId(appContext, childId)
        _uiState.update { it.copy(selectedChildId = childId) }
    }

    fun navigateTo(section: GuardianSection) {
        _uiState.update { it.copy(activeSection = section) }
    }

    fun setLessonFilter(filter: LessonDateFilter) {
        _uiState.update { it.copy(lessonFilter = filter) }
    }

    fun selectExam(examId: String) {
        _uiState.update { it.copy(selectedExamId = examId) }
    }

    fun selectSchoolInfoSubTab(subTab: SchoolInfoSubTab) {
        _uiState.update { it.copy(schoolInfoSubTab = subTab) }
    }

    fun markNoticeRead(noticeId: String) {
        if (noticeId.isBlank()) return
        val cur = _session.value
        val scopeKey = "${cur.schoolId}_${cur.guardianPhone}"
        GuardianPreferences.markNoticeRead(appContext, scopeKey, noticeId)
        _uiState.update { it.copy(readNoticeIds = it.readNoticeIds + noticeId) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun exportAndShareMarksheetPdf(
        context: Context,
        exam: ExamTermConfig,
        isBangla: Boolean
    ) {
        val state = _uiState.value
        val child = state.selectedChild ?: return
        if (!exam.publishedForGuardians) {
            _uiState.update {
                it.copy(
                    feedbackMessage = if (isBangla) {
                        "এই পরীক্ষার ফলাফল এখনো প্রকাশিত হয়নি।"
                    } else {
                        "This term's results have not been published yet."
                    }
                )
            }
            return
        }
        if (state.isExportingPdf) return
        _uiState.update { it.copy(isExportingPdf = true) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val highest = state.snapshot.highestByExamAndSubject[exam.examId].orEmpty()
                    val meritPair = state.snapshot.meritRankByChildAndExam[child.id]?.get(exam.examId)
                    GuardianMarksheetPdfExporter.generateMarksheetPdf(
                        context = context,
                        student = child,
                        exam = exam,
                        allExamConfigs = state.snapshot.examConfigs,
                        highestBySubjectId = highest,
                        meritRank = meritPair?.first,
                        totalClassStudents = meritPair?.second,
                        schoolProfile = state.snapshot.teacherProfileForPdf,
                        isBangla = isBangla
                    )
                }
            }
            _uiState.update { it.copy(isExportingPdf = false) }
            result.onSuccess { pdfFile ->
                GuardianMarksheetPdfExporter.sharePdfFile(
                    context = context,
                    file = pdfFile,
                    chooserTitle = if (isBangla) "একাডেমিক মার্কশিট শেয়ার / খুলুন" else "Share / Open Marksheet PDF"
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        feedbackMessage = if (isBangla) {
                            "পিডিএফ তৈরি করা যায়নি: ${err.localizedMessage ?: "ত্রুটি"}"
                        } else {
                            "Could not generate PDF: ${err.localizedMessage ?: "Error"}"
                        }
                    )
                }
            }
        }
    }

    fun logout(optionalMessage: String? = null) {
        dashboardJob?.cancel()
        dashboardJob = null
        GuardianPreferences.clearSession(appContext)
        _session.value = GuardianPreferences.loadSession(appContext)
        _uiState.value = GuardianMainUiState(feedbackMessage = optionalMessage)
        _loginState.value = GuardianLoginUiState.Idle
    }

    companion object {
        fun yesterdayDhakaIso(nowMs: Long = System.currentTimeMillis()): String {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka"), Locale.US)
            cal.timeInMillis = nowMs
            cal.add(Calendar.DAY_OF_YEAR, -1)
            return HolidayCalendarEvaluator.formatCalIso(cal)
        }
    }
}
