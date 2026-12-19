package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.GuardianRepository
import com.example.data.local.GuardianPreferences
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsForLanguage
import com.example.ui.screens.GuardianHomeScaffold
import com.example.ui.screens.GuardianLoginScreen
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.ShikkhaKhataTheme
import com.example.ui.viewmodel.GuardianViewModel
import com.example.util.NetworkMonitor
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings

private fun provideFirestore(context: Context): FirebaseFirestore {
    val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
    val db = FirebaseFirestore.getInstance(databaseId)
    try {
        db.firestoreSettings = firestoreSettings {
            setLocalCacheSettings(
                persistentCacheSettings {
                    setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                }
            )
        }
    } catch (_: Exception) {
        // Firestore settings already initialized in this process
    }
    return db
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GuardianCompanionApp()
        }
    }
}

@Composable
fun GuardianCompanionApp() {
    val context = LocalContext.current
    val db = remember(context) { provideFirestore(context) }
    val repository = remember(db, context) {
        GuardianRepository(
            db = db,
            isOnlineProvider = { NetworkMonitor.isCurrentlyOnline(context.applicationContext) }
        )
    }
    val viewModel: GuardianViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                GuardianViewModel(
                    repository = repository,
                    appContext = context.applicationContext
                )
            }
        }
    )

    val session by viewModel.session.collectAsStateWithLifecycle()
    val loginState by viewModel.loginState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var appLanguage by remember {
        mutableStateOf(AppLanguage.fromCode(GuardianPreferences.loadLanguageCode(context)))
    }
    var themePalette by remember {
        mutableStateOf(AppThemePalette.fromKey(GuardianPreferences.loadThemePaletteKey(context)))
    }
    val appStrings = remember(appLanguage) { stringsForLanguage(appLanguage) }

    val toggleLanguage: () -> Unit = {
        val next = if (appLanguage == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
        appLanguage = next
        GuardianPreferences.saveLanguageCode(context, next.code)
    }
    val updatePalette: (AppThemePalette) -> Unit = { pal ->
        themePalette = pal
        GuardianPreferences.saveThemePaletteKey(context, pal.key)
    }

    ShikkhaKhataTheme(palette = themePalette) {
        CompositionLocalProvider(
            LocalAppLanguage provides appLanguage,
            LocalAppStrings provides appStrings
        ) {
            if (!session.isLoggedIn) {
                GuardianLoginScreen(
                    defaultSchoolId = GuardianPreferences.loadLastEnteredSchoolId(context),
                    loginState = loginState,
                    feedbackMessage = uiState.feedbackMessage,
                    onToggleLanguage = toggleLanguage,
                    onClearError = viewModel::clearLoginError,
                    onSignIn = viewModel::signIn
                )
            } else {
                GuardianHomeScaffold(
                    uiState = uiState,
                    currentPalette = themePalette,
                    onToggleLanguage = toggleLanguage,
                    onSelectPalette = updatePalette,
                    onSelectChild = viewModel::selectChild,
                    onNavigate = viewModel::navigateTo,
                    onSetLessonFilter = viewModel::setLessonFilter,
                    onSelectExam = viewModel::selectExam,
                    onSelectSchoolInfoTab = viewModel::selectSchoolInfoSubTab,
                    onMarkNoticeRead = viewModel::markNoticeRead,
                    onExportPdf = { exam ->
                        viewModel.exportAndShareMarksheetPdf(
                            context = context,
                            exam = exam,
                            isBangla = appLanguage == AppLanguage.BN
                        )
                    },
                    onClearFeedback = viewModel::clearFeedback,
                    onLogout = { viewModel.logout() }
                )
            }
        }
    }
}
