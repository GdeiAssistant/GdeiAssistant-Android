package cn.gdeiassistant.ui.secret

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import cn.gdeiassistant.ui.components.ReloadForTranslation

/** The detail beside the feed; switching to the original or back reloads both. */
@Composable
internal fun secretDetailPane(feed: SecretViewModel): SecretDetailViewModel {
    val detail: SecretDetailViewModel = hiltViewModel()
    ReloadForTranslation {
        feed.refresh()
        if (detail.state.value.detail != null) detail.refresh()
    }
    return detail
}
