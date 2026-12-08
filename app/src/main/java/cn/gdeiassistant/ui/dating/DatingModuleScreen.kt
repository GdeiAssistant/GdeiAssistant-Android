package cn.gdeiassistant.ui.dating

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.DatingArea
import cn.gdeiassistant.model.DatingProfileCard
import cn.gdeiassistant.model.DatingProfileDetail
import cn.gdeiassistant.model.LocalizedProfileCatalog
import cn.gdeiassistant.model.ProfileFormSupport
import cn.gdeiassistant.ui.components.AppTopBar
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.showEmptyState
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanInfoRow
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanPillChip
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagShape
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.LingnanUnderlineTabs
import cn.gdeiassistant.ui.components.SocialFormFieldLabel
import cn.gdeiassistant.ui.components.SocialLoadMoreFooter
import cn.gdeiassistant.ui.components.SocialPublishFab
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeHeroImageGallery
import cn.gdeiassistant.ui.components.TradeImagePreviewDialog
import cn.gdeiassistant.ui.components.TradeLoadingPane
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.components.TradeSelectedPhotoStrip
import cn.gdeiassistant.ui.components.TradeThumbnailBox
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.navigation.Routes
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatingScreen(navController: NavHostController) {
    val viewModel: DatingFeedViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.DATING_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.DATING_REFRESH_FLAG] = false
            }
        }
    }

    val areaEntries = DatingArea.entries
    val areaLabels = areaEntries.map { datingAreaLabel(it) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = "",
                onBackClick = navController::popBackStack,
                actions = {
                    TextButton(onClick = { navController.navigate(Routes.datingCenter()) }) {
                        Text(
                            text = stringResource(R.string.dating_center_entry_title),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.dating_feed_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            SocialPublishFab(
                icon = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.dating_publish_title),
                onClick = { navController.navigate(Routes.DATING_PUBLISH) }
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isLoading && state.profiles.isNotEmpty(),
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LingnanPageHeader(
                        subtitle = stringResource(R.string.dating_v4_eyebrow),
                        title = stringResource(R.string.dating_title)
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.dating_feed_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    LingnanUnderlineTabs(
                        labels = areaLabels,
                        selectedIndex = areaEntries.indexOf(state.selectedArea).coerceAtLeast(0),
                        onSelect = { index -> viewModel.selectArea(areaEntries[index]) }
                    )
                }
                when {
                    state.isLoading && state.profiles.isEmpty() -> {
                        item { TradeLoadingPane() }
                    }
                    state.isErrorState && state.profiles.isEmpty() -> {
                        item {
                            TradeErrorState(
                                message = state.error,
                                retryLabel = stringResource(R.string.social_v4_retry),
                                onRetry = viewModel::refresh,
                                icon = Icons.Rounded.People
                            )
                        }
                    }
                    showEmptyState(state.profiles, state.hasMore, state.isLoading, state.isErrorState) -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp)
                            ) {
                                EmptyState(
                                    icon = Icons.Rounded.People,
                                    category = EmptyCategory.Community,
                                    message = stringResource(R.string.dating_feed_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item(key = "dating_feed_retry_banner") {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                        items(state.profiles, key = { it.id }) { item ->
                            DatingFeedCard(
                                item = item,
                                onClick = { navController.navigate(Routes.datingDetail(item.id)) }
                            )
                        }
                        if (state.hasMore || state.isLoadMoreErrorState) {
                            item(key = "dating_feed_load_more") {
                                SocialLoadMoreFooter(
                                    hasMore = state.hasMore,
                                    isLoadingMore = state.isLoadingMore,
                                    hasError = state.isLoadMoreErrorState,
                                    errorMessage = state.loadMoreError,
                                    loadMoreLabel = stringResource(R.string.social_v4_load_more),
                                    loadingMoreLabel = stringResource(R.string.social_v4_loading_more),
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onLoadMore = viewModel::loadMore
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatingDetailScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: DatingDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var pickContent by rememberSaveable { mutableStateOf("") }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is DatingModuleEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
                DatingModuleEvent.Submitted -> Unit
            }
        }
    }

    val detail = state.detail

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = "",
                onBackClick = navController::popBackStack,
                actions = {
                    IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.dating_feed_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                state.isLoading && detail == null -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            TradeLoadingPane()
                        }
                    }
                }
                state.isErrorState && detail == null -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            TradeErrorState(
                                message = state.error,
                                retryLabel = stringResource(R.string.social_v4_retry),
                                onRetry = viewModel::refresh,
                                icon = Icons.Rounded.People
                            )
                        }
                    }
                }
                detail == null -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .padding(horizontal = 20.dp)
                        ) {
                            EmptyState(
                                icon = Icons.Rounded.People,
                                category = EmptyCategory.LoadError,
                                message = stringResource(R.string.dating_detail_missing),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                else -> {
                    if (state.isErrorState) {
                        item(key = "dating_detail_retry_banner") {
                            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                    }
                    detail.profile.imageUrl?.takeIf { it.isNotBlank() }?.let { imageUrl ->
                        item {
                            TradeHeroImageGallery(
                                imageUrls = listOf(imageUrl),
                                contentDescription = detail.profile.nickname,
                                onImageClick = { url -> previewImageUrl = url }
                            )
                        }
                    }
                    item {
                        DatingDetailBody(
                            detail = detail,
                            onPublisherClick = detail.profile.authorId?.let { authorId ->
                                { navController.navigate(Routes.socialUser(authorId)) }
                            }
                        )
                    }
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            DatingContactCard(detail = detail)
                        }
                    }
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            DatingPickCard(
                                detail = detail,
                                content = pickContent,
                                onContentChange = { pickContent = it },
                                onSubmit = { viewModel.submitPick(pickContent) },
                                isSubmitting = state.isSubmitting
                            )
                        }
                    }
                }
            }
        }
    }

    TradeImagePreviewDialog(
        imageUrl = previewImageUrl,
        contentDescription = detail?.profile?.nickname.orEmpty(),
        onDismiss = { previewImageUrl = null }
    )
}

@Composable
fun DatingPublishScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: DatingPublishViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val fieldColors = lingnanTextFieldColors()
    var nickname by rememberSaveable { mutableStateOf("") }
    var hometown by rememberSaveable { mutableStateOf("") }
    var qq by rememberSaveable { mutableStateOf("") }
    var wechat by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var selectedGrade by rememberSaveable { mutableIntStateOf(1) }
    var selectedArea by rememberSaveable { mutableStateOf(DatingArea.GIRL) }
    var selectedFaculty by rememberSaveable { mutableStateOf(ProfileFormSupport.UnselectedOption) }
    var selectedImage by remember { mutableStateOf<Uri?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImage = uri
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is DatingModuleEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
                DatingModuleEvent.Submitted -> {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(Routes.DATING_REFRESH_FLAG, true)
                    navController.popBackStack()
                }
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.dating_title),
                title = stringResource(R.string.dating_publish_title)
            )
        }
        item {
            Text(
                text = stringResource(R.string.dating_publish_page_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            DatingSelectionSection(
                title = stringResource(R.string.dating_publish_area_label)
            ) {
                DatingArea.entries.forEach { area ->
                    LingnanPillChip(
                        text = datingAreaLabel(area),
                        selected = selectedArea == area,
                        onClick = { selectedArea = area },
                        surfaceUnselected = true
                    )
                }
            }
        }
        item {
            DatingSelectionSection(
                title = stringResource(R.string.dating_publish_grade_label)
            ) {
                (1..4).forEach { grade ->
                    LingnanPillChip(
                        text = datingGradeLabel(grade),
                        selected = selectedGrade == grade,
                        onClick = { selectedGrade = grade },
                        surfaceUnselected = true
                    )
                }
            }
        }
        item {
            DatingSelectionSection(
                title = stringResource(R.string.dating_publish_faculty_label)
            ) {
                state.facultyOptions.forEach { faculty ->
                    LingnanPillChip(
                        text = LocalizedProfileCatalog.localizeFacultyName(faculty),
                        selected = selectedFaculty == faculty,
                        onClick = { selectedFaculty = faculty },
                        surfaceUnselected = true
                    )
                }
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.dating_publish_nickname_label)) },
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = hometown,
                    onValueChange = { hometown = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.dating_publish_hometown_label)) },
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = qq,
                    onValueChange = { qq = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.dating_publish_qq_label)) },
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = wechat,
                    onValueChange = { wechat = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.dating_publish_wechat_label)) },
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    label = { Text(text = stringResource(R.string.dating_publish_content_label)) },
                    shape = LingnanFieldShape,
                    colors = fieldColors
                )
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SocialFormFieldLabel(text = stringResource(R.string.dating_publish_photo_label))
                TradeSelectedPhotoStrip(
                    uris = listOfNotNull(selectedImage),
                    maxCount = 1,
                    enabled = !state.isSubmitting,
                    addContentDescription = stringResource(R.string.dating_publish_pick_image),
                    removeContentDescription = stringResource(R.string.social_v4_remove_image),
                    onAddClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemove = { selectedImage = null }
                )
                AnimatedContent(
                    targetState = selectedImage,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "dating_publish_image"
                ) { image ->
                    Text(
                        text = image?.let { queryDisplayName(context, it) }
                            ?: stringResource(R.string.dating_publish_image_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            TintButton(
                text = if (state.isSubmitting) {
                    stringResource(R.string.dating_publish_submitting)
                } else {
                    stringResource(R.string.dating_publish_submit)
                },
                onClick = {
                    viewModel.submit(
                        nickname = nickname,
                        grade = selectedGrade,
                        area = selectedArea,
                        faculty = selectedFaculty,
                        hometown = hometown,
                        qq = qq,
                        wechat = wechat,
                        content = content,
                        image = selectedImage
                    )
                },
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DatingFeedCard(
    item: DatingProfileCard,
    onClick: () -> Unit
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            TradeThumbnailBox(
                imageModel = item.imageUrl,
                contentDescription = item.nickname,
                width = 84.dp,
                height = 104.dp,
                shape = LingnanTagShape
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.nickname,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    LingnanStatusTag(
                        text = datingAreaLabel(item.area),
                        tone = LingnanTagTone.PRIMARY
                    )
                }
                Text(
                    text = "${item.grade} · ${LocalizedProfileCatalog.localizeFacultyName(item.faculty)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.dating_hometown_prefix, item.hometown),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.content,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DatingDetailBody(
    detail: DatingProfileDetail,
    onPublisherClick: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LingnanStatusTag(
            text = datingAreaLabel(detail.profile.area),
            tone = LingnanTagTone.PRIMARY
        )
        Text(
            text = detail.profile.nickname,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 23.sp,
                lineHeight = 31.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "${detail.profile.grade} · ${LocalizedProfileCatalog.localizeFacultyName(detail.profile.faculty)} · ${stringResource(R.string.dating_hometown_prefix, detail.profile.hometown)}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = detail.profile.content,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, lineHeight = 26.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (onPublisherClick != null) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onPublisherClick)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.dating_view_publisher),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun DatingContactCard(detail: DatingProfileDetail) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        LingnanSectionTitle(title = stringResource(R.string.dating_detail_contact_title))
        Spacer(modifier = Modifier.height(8.dp))
        if (detail.isContactVisible) {
            val qq = detail.qq?.takeIf { it.isNotBlank() }
            val wechat = detail.wechat?.takeIf { it.isNotBlank() }
            if (qq != null) {
                LingnanInfoRow(
                    label = "QQ",
                    value = qq,
                    showBottomDivider = wechat != null
                )
            }
            if (wechat != null) {
                LingnanInfoRow(
                    label = stringResource(R.string.dating_publish_wechat_label),
                    value = wechat,
                    showBottomDivider = false
                )
            }
            if (qq == null && wechat == null) {
                Text(
                    text = stringResource(R.string.dating_detail_contact_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text(
                text = stringResource(R.string.dating_detail_contact_hidden),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DatingPickCard(
    detail: DatingProfileDetail,
    content: String,
    onContentChange: (String) -> Unit,
    onSubmit: () -> Unit,
    isSubmitting: Boolean
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        LingnanSectionTitle(title = stringResource(R.string.dating_pick_title))
        Spacer(modifier = Modifier.height(10.dp))
        when {
            detail.profile.isMine -> {
                Text(
                    text = stringResource(R.string.dating_pick_self_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            detail.isContactVisible -> {
                Text(
                    text = stringResource(R.string.dating_pick_contact_visible_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            detail.isPickNotAvailable -> {
                Text(
                    text = stringResource(R.string.dating_pick_existing_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                OutlinedTextField(
                    value = content,
                    onValueChange = onContentChange,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    label = { Text(text = stringResource(R.string.dating_pick_label)) },
                    shape = LingnanFieldShape,
                    colors = lingnanTextFieldColors()
                )
                Spacer(modifier = Modifier.height(12.dp))
                TintButton(
                    text = if (isSubmitting) {
                        stringResource(R.string.dating_pick_submitting)
                    } else {
                        stringResource(R.string.dating_pick_submit)
                    },
                    onClick = onSubmit,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DatingSelectionSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SocialFormFieldLabel(text = title)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun datingAreaLabel(area: DatingArea): String {
    return when (area) {
        DatingArea.GIRL -> stringResource(R.string.dating_area_girl)
        DatingArea.BOY -> stringResource(R.string.dating_area_boy)
    }
}

@Composable
private fun datingGradeLabel(grade: Int): String {
    return when (grade) {
        1 -> stringResource(R.string.dating_grade_one)
        2 -> stringResource(R.string.dating_grade_two)
        3 -> stringResource(R.string.dating_grade_three)
        else -> stringResource(R.string.dating_grade_four)
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
    cursor?.use {
        val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && it.moveToFirst()) {
            return it.getString(index).orEmpty()
        }
    }
    return uri.lastPathSegment.orEmpty()
}
