package cn.gdeiassistant.ui.profile

import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.data.UserPreferencesRepository
import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.ui.cancelViewModelScope
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class AppearanceViewModelTest {

    private val viewModels = TrackedViewModels()

    private val testDispatcher = StandardTestDispatcher()
    @get:Rule val mainDispatcher = MainDispatcherRule(testDispatcher)
    private val workingDir: Path = Path.of(System.getProperty("user.dir")).toAbsolutePath()

    private lateinit var userPreferencesRepository: UserPreferencesRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var themeModeFlow: MutableStateFlow<String>
    private lateinit var fontScaleFlow: MutableStateFlow<Int>
    private lateinit var localeFlow: MutableStateFlow<String>

    @Before
    fun setUp() {
        themeModeFlow = MutableStateFlow(UserPreferencesRepository.THEME_SYSTEM)
        fontScaleFlow = MutableStateFlow(1)
        localeFlow = MutableStateFlow("zh-CN")

        userPreferencesRepository = mock()
        settingsRepository = mock()
        whenever(userPreferencesRepository.themeMode).thenReturn(themeModeFlow)
        whenever(userPreferencesRepository.fontScaleStep).thenReturn(fontScaleFlow)
        whenever(settingsRepository.locale).thenReturn(localeFlow)
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
    }

    @Test
    fun themeAndFontScaleOptionsApplyImmediatelyThroughViewModel() = runTest(testDispatcher) {
        val viewModel = viewModels.track(AppearanceViewModel(userPreferencesRepository, settingsRepository))
        val collectJob = launch {
            viewModel.themeMode.collect {}
        }
        val fontCollectJob = launch {
            viewModel.fontScaleStep.collect {}
        }
        try {
            advanceUntilIdle()
            assertEquals(UserPreferencesRepository.THEME_SYSTEM, viewModel.themeMode.value)
            assertEquals(1, viewModel.fontScaleStep.value)

            listOf(
                UserPreferencesRepository.THEME_SYSTEM,
                UserPreferencesRepository.THEME_LIGHT,
                UserPreferencesRepository.THEME_DARK
            ).forEach { mode ->
                viewModel.setThemeMode(mode)
                advanceUntilIdle()
                verify(userPreferencesRepository).setThemeMode(mode)
                themeModeFlow.value = mode
                advanceUntilIdle()
                assertEquals(mode, viewModel.themeMode.value)
            }

            (0..3).forEach { step ->
                viewModel.setFontScaleStep(step)
                advanceUntilIdle()
                verify(userPreferencesRepository).setFontScaleStep(step)
                fontScaleFlow.value = step
                advanceUntilIdle()
                assertEquals(step, viewModel.fontScaleStep.value)
            }
        } finally {
            collectJob.cancel()
            fontCollectJob.cancel()
            viewModel.cancelViewModelScope()
        }
    }

    @Test
    fun languageOptionsKeepExactOrderLabelsAndApplyImmediately() = runTest(testDispatcher) {
        assertEquals(
            listOf(
                SupportedLanguageOption("zh-CN", "简体中文"),
                SupportedLanguageOption("zh-HK", "繁體中文（港澳）"),
                SupportedLanguageOption("zh-TW", "繁體中文（台灣）"),
                SupportedLanguageOption("en", "English"),
                SupportedLanguageOption("ja", "日本語"),
                SupportedLanguageOption("ko", "한국어")
            ),
            supportedLanguageOptions
        )

        val viewModel = viewModels.track(AppearanceViewModel(userPreferencesRepository, settingsRepository))
        // The locale StateFlow only follows its source while it has a subscriber (WhileSubscribed),
        // exactly like the screen that collects it; first() alone would read the stale initial value.
        val localeJob = launch { viewModel.locale.collect {} }
        try {
            advanceUntilIdle()
            supportedLanguageOptions.forEach { option ->
                viewModel.setLocale(option.code)
                advanceUntilIdle()
                verify(settingsRepository).setLocale(option.code)
                localeFlow.value = option.code
                advanceUntilIdle()
                assertEquals(option.code, viewModel.locale.value)
            }
        } finally {
            localeJob.cancel()
            viewModel.cancelViewModelScope()
        }
    }

    @Test
    fun messagesMeAndSettingsEntriesRemainWired() {
        val messagesSource = readSource("app/src/main/java/cn/gdeiassistant/ui/messages/MessagesScreen.kt")
        val profileSource = readSource("app/src/main/java/cn/gdeiassistant/ui/profile/ProfileScreen.kt")
        val settingsSource = readSource("app/src/main/java/cn/gdeiassistant/ui/profile/ProfileSettingsScreen.kt")
        val privacySource = readSource("app/src/main/java/cn/gdeiassistant/ui/profile/PrivacySettingsScreen.kt")

        // Messages entries
        listOf(
            "Routes.socialChat",
            "Routes.SOCIAL_SEARCH",
            "Routes.INTERACTION_LIST",
            "Routes.NOTICE_LIST",
            "Routes.NEWS",
            "Routes.noticeDetail",
            "Routes.newsDetail",
            "viewModel::markAllRead",
            "viewModel.markMessageRead"
        ).forEach { token ->
            assertTrue("Expected MessagesScreen to keep $token wired", messagesSource.contains(token))
        }

        // Me / Profile entries
        listOf("Routes.PROFILE_AVATAR", "Routes.PROFILE_SETTINGS", "Routes.socialRelations").forEach { token ->
            assertTrue("Expected ProfileScreen to keep $token wired", profileSource.contains(token))
        }

        // Settings entries
        listOf(
            "Routes.APPEARANCE",
            "Routes.PROFILE_PRIVACY",
            "Routes.PROFILE_LOGIN_RECORDS",
            "Routes.PROFILE_BIND_PHONE",
            "Routes.PROFILE_BIND_EMAIL",
            "Routes.PROFILE_DOWNLOAD_DATA",
            "Routes.PROFILE_DELETE_ACCOUNT",
            "Routes.PROFILE_FEEDBACK",
            "Routes.ABOUT",
            "viewModel::logout",
            "viewModel::setQuickAuthEnabled",
            "viewModel.revokeCampusCredentialConsent()",
            "viewModel.deleteCampusCredential()",
            "state.canUseDemoMode",
            "state.canChangeNetworkEnvironment"
        ).forEach { token ->
            assertTrue("Expected ProfileSettingsScreen to keep $token wired", settingsSource.contains(token))
            assertFalse("$token belongs to the settings page only", profileSource.contains(token))
        }

        // Privacy entries
        listOf(
            "Routes.SOCIAL_DM_PRIVACY",
            "Routes.SOCIAL_BLOCKS",
            "profile.privacy.dm",
            "profile.privacy.blocks",
            "viewModel::save"
        ).forEach { token ->
            assertTrue("Expected PrivacySettingsScreen to keep $token wired", privacySource.contains(token))
        }
    }

    private fun readSource(relativePath: String): String {
        val directPath = workingDir.resolve(relativePath)
        val resolved = if (Files.exists(directPath)) directPath else workingDir.parent?.resolve(relativePath) ?: directPath
        return String(Files.readAllBytes(resolved), StandardCharsets.UTF_8)
    }
}
