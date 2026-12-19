package cn.gdeiassistant.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList as AndroidLocaleList
import android.view.ContextThemeWrapper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import cn.gdeiassistant.BuildConfig
import cn.gdeiassistant.R
import cn.gdeiassistant.data.MessagesRepository
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.data.SocialSessionCoordinator
import cn.gdeiassistant.data.UserPreferencesRepository
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import cn.gdeiassistant.model.AppLocaleSupport
import cn.gdeiassistant.scheduleimport.LocalModeRepository
import cn.gdeiassistant.ui.theme.GdeiAssistantTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_UI_USE_MOCK = "cn.gdeiassistant.extra.UI_USE_MOCK"
        const val EXTRA_UI_LOCALE = "cn.gdeiassistant.extra.UI_LOCALE"
        const val EXTRA_UI_CLEAR_SESSION = "cn.gdeiassistant.extra.UI_CLEAR_SESSION"
        const val EXTRA_UI_INITIAL_ROUTE = "cn.gdeiassistant.extra.UI_INITIAL_ROUTE"
        const val EXTRA_UI_SEED_TOKEN = "cn.gdeiassistant.extra.UI_SEED_TOKEN"
        const val EXTRA_UI_SEED_USERNAME = "cn.gdeiassistant.extra.UI_SEED_USERNAME"
        private const val STATE_LOCAL_MODE = "cn.gdeiassistant.state.LOCAL_MODE"
        private const val LOCAL_MODE_DECISION_MS = 1_500L
    }

    @Inject
    lateinit var sessionManager: SessionManager

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var socialSessionCoordinator: SocialSessionCoordinator

    @Inject
    lateinit var messagesRepository: MessagesRepository

    @Inject
    lateinit var localModeRepository: LocalModeRepository

    // Start destination choice between login and local mode; null until decided.
    private val localStart = MutableStateFlow<Boolean?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition { localStart.value == null }
        enableEdgeToEdge()
        actionBar?.hide()

        val uiTestUseMock = BuildConfig.DEBUG && intent?.getBooleanExtra(EXTRA_UI_USE_MOCK, false) == true
        val uiTestLocale = if (BuildConfig.DEBUG) {
            intent?.getStringExtra(EXTRA_UI_LOCALE)?.trim().orEmpty()
        } else {
            ""
        }
        val uiTestClearSession = BuildConfig.DEBUG && intent?.getBooleanExtra(EXTRA_UI_CLEAR_SESSION, false) == true
        val uiTestInitialRoute = if (BuildConfig.DEBUG) {
            intent?.getStringExtra(EXTRA_UI_INITIAL_ROUTE)?.trim().orEmpty()
        } else {
            ""
        }
        val uiTestSeedToken = if (BuildConfig.DEBUG) {
            intent?.getStringExtra(EXTRA_UI_SEED_TOKEN)?.trim().orEmpty()
        } else {
            ""
        }
        val uiTestSeedUsername = if (BuildConfig.DEBUG) {
            intent?.getStringExtra(EXTRA_UI_SEED_USERNAME)?.trim().orEmpty()
        } else {
            ""
        }

        if (uiTestClearSession) {
            sessionManager.clearTokens()
        }
        if (uiTestSeedToken.isNotEmpty()) {
            sessionManager.saveToken(
                accessToken = uiTestSeedToken,
                username = uiTestSeedUsername.ifBlank { "gdeiassistant" }
            )
        }
        val initialContentLocale = if (uiTestLocale.isNotEmpty()) {
            AppLocaleSupport.normalizeLocale(uiTestLocale)
        } else {
            AppLocaleSupport.currentLocale()
        }
        AppLocaleSupport.setCurrentLocale(initialContentLocale)
        Locale.setDefault(AppLocaleSupport.localeObject(initialContentLocale))

        if (uiTestUseMock || uiTestLocale.isNotEmpty()) {
            runBlocking {
                if (uiTestUseMock) {
                    settingsRepository.setMockModeEnabled(true)
                }
                if (uiTestLocale.isNotEmpty()) {
                    settingsRepository.setLocale(initialContentLocale)
                }
            }
        }

        lifecycleScope.launch { userPreferencesRepository.clearLegacyCampusAccent() }

        decideLocalStart(savedInstanceState)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                settingsRepository.locale.collect { locale ->
                    AppLocaleSupport.setCurrentLocale(locale)
                    val currentAppLocales = AppCompatDelegate.getApplicationLocales()
                    val newLocales = LocaleListCompat.forLanguageTags(locale)
                    if (currentAppLocales != newLocales) {
                        AppCompatDelegate.setApplicationLocales(newLocales)
                    }
                }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                socialSessionCoordinator.onEnterForeground()
                try {
                    awaitCancellation()
                } finally {
                    socialSessionCoordinator.onEnterBackground()
                }
            }
        }

        setContent {
            val hasActiveSession = remember { sessionManager.hasActiveSession() }
            val localMode by localStart.collectAsStateWithLifecycle()
            val themeMode by userPreferencesRepository.themeMode
                .collectAsStateWithLifecycle(initialValue = UserPreferencesRepository.THEME_SYSTEM)
            val fontScale by userPreferencesRepository.fontScale
                .collectAsStateWithLifecycle(initialValue = 1.0f)
            val locale by settingsRepository.locale
                .collectAsStateWithLifecycle(initialValue = initialContentLocale)
            val dmUnreadCount by socialSessionCoordinator.unreadTotal
                .collectAsStateWithLifecycle(initialValue = 0)
            val interactionUnreadState by messagesRepository.unreadState.collectAsStateWithLifecycle()
            val interactionUnreadCount = interactionUnreadState.count
            val totalUnreadCount = (dmUnreadCount + interactionUnreadCount).coerceAtLeast(0)
            val baseDensity = LocalDensity.current
            val baseConfiguration = LocalConfiguration.current
            val localizedContext = remember(locale, baseConfiguration) {
                localizedContext(locale, baseConfiguration)
            }
            val localizedConfiguration = remember(localizedContext) {
                configurationSnapshot(localizedContext)
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfiguration,
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale * fontScale
                )
            ) {
                GdeiAssistantTheme(themeMode = themeMode) {
                    localMode?.let { startLocal ->
                        GdeiAssistantApp(
                            initialRoute = uiTestInitialRoute.ifBlank { null },
                            hasActiveSession = hasActiveSession,
                            messagesUnreadCount = totalUnreadCount,
                            localMode = startLocal
                        )
                    }
                }
            }
        }
    }

    /** An account session always wins; otherwise a readable local timetable opens local mode. */
    private fun decideLocalStart(savedInstanceState: Bundle?) {
        val restored = savedInstanceState?.takeIf { it.containsKey(STATE_LOCAL_MODE) }
        if (restored != null) {
            localStart.value = restored.getBoolean(STATE_LOCAL_MODE)
            return
        }
        if (sessionManager.hasActiveSession()) {
            localStart.value = false
            return
        }
        lifecycleScope.launch {
            localStart.value = withTimeoutOrNull(LOCAL_MODE_DECISION_MS) {
                localModeRepository.isLocalMode.first()
            } ?: false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        localStart.value?.let { outState.putBoolean(STATE_LOCAL_MODE, it) }
    }

    private fun localizedContext(locale: String, sourceConfiguration: Configuration): Context {
        val normalizedLocale = AppLocaleSupport.normalizeLocale(locale)
        val configuration = Configuration(sourceConfiguration)
        val localeObject = AppLocaleSupport.localeObject(normalizedLocale)
        configuration.setLocale(localeObject)
        configuration.setLocales(AndroidLocaleList(localeObject))
        return ContextThemeWrapper(this, R.style.AppTheme).apply {
            applyOverrideConfiguration(configuration)
        }
    }

    private fun configurationSnapshot(context: Context): Configuration = Configuration(context.resources.configuration)
}
