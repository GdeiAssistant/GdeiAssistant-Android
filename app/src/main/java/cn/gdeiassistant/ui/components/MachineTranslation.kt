package cn.gdeiassistant.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavBackStackEntry
import cn.gdeiassistant.R
import cn.gdeiassistant.network.PageTranslation
import cn.gdeiassistant.network.TranslationPages

val LocalTranslationPages = staticCompositionLocalOf { TranslationPages() }

@Stable
private class PageTranslationControl(val page: PageTranslation) {
    var reload by mutableStateOf<(() -> Unit)?>(null)
}

private val LocalPageTranslation = staticCompositionLocalOf<PageTranslationControl?> { null }

/** Lives as long as the page's other view models, so a page in the back stack keeps its choice. */
private class PageTranslationOwner(private val pages: TranslationPages, private val entryId: String) : ViewModel() {
    override fun onCleared() = pages.forget(entryId)
}

/** Registers during composition: the first page sends its requests before any effect runs. */
@Composable
fun TrackOpenPage(navController: NavController) {
    val pages = LocalTranslationPages.current
    val listener = remember(navController, pages) {
        NavController.OnDestinationChangedListener { controller, _, _ ->
            controller.currentBackStackEntry?.let { pages.open(it.id) }
        }.also(navController::addOnDestinationChangedListener)
    }
    DisposableEffect(navController, listener) {
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
}

@Composable
fun ProvidePageTranslation(entry: NavBackStackEntry, content: @Composable () -> Unit) {
    val pages = LocalTranslationPages.current
    viewModel(viewModelStoreOwner = entry) { PageTranslationOwner(pages, entry.id) }
    val control = remember(pages, entry.id) { PageTranslationControl(pages.of(entry.id)) }
    CompositionLocalProvider(LocalPageTranslation provides control, content = content)
}

/**
 * Makes the translation notice of this page work: [reload] fetches its texts again, after the
 * reader switched to the original or back, or after the app language changed. Of two nested ones
 * the inner is used while it is shown.
 */
@Composable
fun ReloadForTranslation(reload: () -> Unit) {
    val control = LocalPageTranslation.current ?: return
    val latestReload by rememberUpdatedState(reload)
    DisposableEffect(control) {
        val own = { latestReload() }
        val outer = control.reload
        control.reload = own
        onDispose { if (control.reload === own) control.reload = outer }
    }
    LaunchedEffect(control) {
        if (control.page.takeOutdated()) control.reload?.invoke()
    }
}

/** [ReloadForTranslation] around a whole screen, with the view model that the screen itself uses. */
@Composable
inline fun <reified VM : ViewModel> ReloadsForTranslation(
    noinline reload: (VM) -> Unit,
    content: @Composable () -> Unit
) {
    val viewModel: VM = hiltViewModel()
    ReloadForTranslation { reload(viewModel) }
    content()
}

/** Says that the page holds machine translated text and lets the reader switch to the original. */
@Composable
fun TranslationNotice(modifier: Modifier = Modifier) {
    val control = LocalPageTranslation.current ?: return
    val view by control.page.view.collectAsStateWithLifecycle()
    val reload = control.reload
    if (!view.translated || reload == null) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(
                if (view.original) R.string.translation_original else R.string.translation_machine
            ),
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(
            onClick = {
                control.page.toggleOriginal()
                reload()
            }
        ) {
            Text(
                text = stringResource(
                    if (view.original) R.string.translation_show_translation else R.string.translation_show_original
                ),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
