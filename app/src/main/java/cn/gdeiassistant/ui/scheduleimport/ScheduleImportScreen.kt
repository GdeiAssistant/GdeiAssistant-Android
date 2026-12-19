package cn.gdeiassistant.ui.scheduleimport

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.scheduleimport.ImportPhase
import cn.gdeiassistant.scheduleimport.ImportProblem
import cn.gdeiassistant.scheduleimport.ScheduleAdapter
import cn.gdeiassistant.scheduleimport.ScheduleImportViewModel
import cn.gdeiassistant.scheduleimport.webImportController
import cn.gdeiassistant.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** UI-only facts that must survive activity recreation within the import route. */
@HiltViewModel
class ImportScreenFlags @Inject constructor() : ViewModel() {
    /** An attempt ended because the activity was recreated, not because the student cancelled it. */
    var interrupted by mutableStateOf(false)
}

/**
 * One route for the whole import flow. The view model state decides the step; this host only maps
 * back presses and user actions onto view model calls.
 */
@Composable
fun ScheduleImportScreen(navController: NavHostController) {
    val viewModel: ScheduleImportViewModel = hiltViewModel()
    val flags: ImportScreenFlags = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val step = state.step()
    // The adapter chosen on the school step until its WebView exists and the attempt has started.
    var launching by remember { mutableStateOf<ScheduleAdapter?>(null) }
    var lastOpened by rememberSaveable { mutableStateOf<String?>(null) }
    var showTrust by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var lastPrompt by remember { mutableStateOf<Pair<String, String>?>(null) }
    val snackbar = remember { SnackbarHostState() }
    // The WebView of the current attempt, used only to walk the school site's history on back.
    var pageView by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(step) {
        if (step == ImportStep.DONE) {
            navController.navigate(Routes.LOCAL_HOME) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
        if (step != ImportStep.REVIEW) confirmDiscard = false
        if (step != ImportStep.SCHOOL && step != ImportStep.PAGE) flags.interrupted = false
    }

    val toast = state.toast
    LaunchedEffect(toast) {
        if (toast != null) {
            snackbar.showSnackbar(toast.message)
            toast.dismiss()
        }
    }

    BackHandler(enabled = state.backAction() != ImportBack.LEAVE) {
        // Navigating back reloads through ImportWebView, which revokes the bridge on page start.
        when (state.backAction(canGoBackInPage = pageView?.canGoBack() == true)) {
            ImportBack.PAGE_BACK -> pageView?.goBack()
            ImportBack.TO_SEARCH -> viewModel.search(state.query)
            ImportBack.CANCEL_ATTEMPT -> viewModel.cancel()
            ImportBack.CONFIRM_DISCARD -> confirmDiscard = true
            ImportBack.LEAVE, ImportBack.IGNORE -> Unit
        }
    }
    val leave: () -> Unit = { navController.popBackStack() }

    val school = state.school
    val pageAdapter = launching ?: state.adapter
    when {
        school != null && pageAdapter != null && (launching != null || step == ImportStep.PAGE) -> ImportPageContent(
            schoolName = school.name,
            adapterName = pageAdapter.name,
            isUnencrypted = if (launching != null) pageAdapter.isUnencrypted else state.isUnencrypted,
            isRunning = state.phase == ImportPhase.RUNNING,
            pageRefused = state.phase == ImportPhase.PAGE && state.error == ImportProblem.PAGE_REFUSED,
            snackbar = snackbar,
            onAttach = { view ->
                val adapter = launching
                if (adapter != null) {
                    launching = null
                    flags.interrupted = false
                    pageView = view
                    viewModel.start(adapter.id, webImportController(view))
                } else {
                    // A page without its own attempt cannot reach the bridge; return to the school.
                    viewModel.cancel()
                }
            },
            onDetach = { byConfigurationChange ->
                val phase = viewModel.state.value.phase
                if (byConfigurationChange && (phase == ImportPhase.PAGE || phase == ImportPhase.RUNNING)) {
                    flags.interrupted = true
                }
                pageView = null
                viewModel.detachPage()
            },
            onRun = viewModel::runAdapter,
            onClose = viewModel::cancel,
            onShowTrust = { showTrust = true }
        )
        step == ImportStep.SCHOOL && school != null -> ImportSchoolContent(
            school = school,
            problem = state.visibleProblem(),
            interrupted = flags.interrupted && state.error == ImportProblem.CANCELLED,
            onChoose = { launching = it },
            onShowTrust = { showTrust = true },
            onBack = { viewModel.search(state.query) }
        )
        step == ImportStep.REVIEW || step == ImportStep.DONE -> state.review?.let { review ->
            ImportReviewContent(
                source = listOfNotNull(school?.name, state.adapter?.name?.takeIf { it.isNotBlank() })
                    .joinToString(" · "),
                review = review,
                saving = state.phase == ImportPhase.SAVING,
                problem = state.visibleProblem(),
                onSave = viewModel::save,
                onDiscard = { confirmDiscard = true }
            )
        }
        else -> ImportSearchContent(
            step = step,
            query = state.query,
            results = state.results,
            problem = state.visibleProblem(),
            openingId = lastOpened,
            onQueryChange = viewModel::search,
            onOpen = { lastOpened = it.id; viewModel.openSchool(it.id) },
            onRetryIndex = viewModel::loadIndex,
            onRetryOpen = { lastOpened?.let(viewModel::openSchool) },
            onBack = leave
        )
    }

    state.dialog?.let { dialog ->
        ImportBridgeDialog(dialog = dialog, previousPrompt = lastPrompt, onPromptShown = { lastPrompt = it })
    }
    if (confirmDiscard) {
        DiscardDialog(
            onConfirm = {
                confirmDiscard = false
                viewModel.discard()
            },
            onDismiss = { confirmDiscard = false }
        )
    }
    if (showTrust) {
        TrustDialog(onDismiss = { showTrust = false })
    }
}
