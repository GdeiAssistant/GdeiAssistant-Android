package cn.gdeiassistant.data

import cn.gdeiassistant.network.requireRemoteId
import cn.gdeiassistant.network.cancellableRunCatching
import cn.gdeiassistant.model.SecretComment
import cn.gdeiassistant.model.SecretDetail
import cn.gdeiassistant.model.SecretDraft
import cn.gdeiassistant.model.SecretDraftMode
import cn.gdeiassistant.model.SecretPost
import cn.gdeiassistant.model.SecretVoiceDraft
import cn.gdeiassistant.network.api.SecretApi
import cn.gdeiassistant.network.api.SecretCommentDto
import cn.gdeiassistant.network.api.SecretPostDto
import cn.gdeiassistant.network.safeApiCall
import cn.gdeiassistant.network.safeJsonResultCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

data class SecretPostsPage(
    val items: List<SecretPost>,
    val nextStart: Int,
    val hasMore: Boolean
)

/**
 * [commentsError] is set whenever the dedicated comments request failed. [detail.comments] then
 * holds the embedded list as fallback content (possibly empty), which is not authoritative.
 */
data class SecretDetailResult(
    val detail: SecretDetail,
    val commentsError: Throwable? = null
)

@Singleton
class SecretRepository @Inject constructor(
    private val secretApi: SecretApi
) {

    companion object {
        const val PAGE_SIZE = 20
        const val MAX_FILTERED_PAGE_SCANS = 5
    }

    suspend fun getPosts(start: Int = 0, size: Int = PAGE_SIZE): Result<List<SecretPost>> =
        getPostsPage(start = start, size = size).map { it.items }

    suspend fun getPostsPage(start: Int = 0, size: Int = PAGE_SIZE): Result<SecretPostsPage> =
        loadVisiblePage(start = start, size = size) { cursor ->
            safeApiCall { secretApi.getPosts(start = cursor, size = size) }
        }

    suspend fun getMyPosts(start: Int = 0, size: Int = PAGE_SIZE): Result<List<SecretPost>> =
        getMyPostsPage(start = start, size = size).map { it.items }

    suspend fun getMyPostsPage(start: Int = 0, size: Int = PAGE_SIZE): Result<SecretPostsPage> =
        loadVisiblePage(start = start, size = size) { cursor ->
            safeApiCall { secretApi.getMyPosts(start = cursor, size = size) }
        }

    /**
     * Records with state == 2 are dropped, so a raw page can come back with no visible item while
     * more pages exist. Keep reading (bounded) until something is visible or the list ends; if the
     * bound is hit, hasMore stays true and the UI offers load-more instead of an empty state.
     */
    private suspend fun loadVisiblePage(
        start: Int,
        size: Int,
        fetch: suspend (cursor: Int) -> Result<List<SecretPostDto>?>
    ): Result<SecretPostsPage> = withContext(Dispatchers.IO) {
        var cursor = start
        var hasMore = true
        var attempts = 0
        while (hasMore && attempts < MAX_FILTERED_PAGE_SCANS) {
            attempts++
            val raw = fetch(cursor).getOrElse { return@withContext Result.failure(it) }.orEmpty()
            cursor += raw.size
            hasMore = raw.size >= size
            val items = runCatching {
                raw
                    .filter { (it.state ?: 0) != 2 }
                    .map(::mapPost)
                    .sortedByDescending { it.createdAt }
            }.getOrElse { return@withContext Result.failure(it) }
            if (items.isNotEmpty()) {
                return@withContext Result.success(SecretPostsPage(items, cursor, hasMore))
            }
        }
        Result.success(SecretPostsPage(emptyList(), cursor, hasMore))
    }

    suspend fun getDetail(id: String): Result<SecretDetailResult> = withContext(Dispatchers.IO) {
        cancellableRunCatching {
            coroutineScope {
                val detailDeferred = async { safeApiCall { secretApi.getDetail(id) } }
                val commentsDeferred = async { safeApiCall { secretApi.getComments(id) } }
                val dto = detailDeferred.await().getOrThrow()
                    ?: error("Secret detail not found")
                val commentsResult = commentsDeferred.await()
                val fetched = commentsResult.getOrNull()
                val embedded = dto.secretCommentList
                // A failed comments request is always reported; the embedded list is only fallback.
                val commentsFailed = fetched == null && commentsResult.isFailure
                val comments = fetched ?: embedded
                SecretDetailResult(
                    detail = SecretDetail(
                        post = mapPost(dto),
                        content = dto.content.orEmpty(),
                        comments = comments.orEmpty().map(::mapComment)
                    ),
                    commentsError = if (commentsFailed) commentsResult.exceptionOrNull() else null
                )
            }
        }
    }

    suspend fun submitComment(id: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall { secretApi.submitComment(id = id, comment = content) }
    }

    suspend fun setLike(id: String, liked: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall { secretApi.setLike(id = id, like = if (liked) 1 else 0) }
    }

    suspend fun publish(draft: SecretDraft): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall {
            secretApi.publish(
                theme = draft.themeId.toString().toPlainBody(),
                content = draft.content?.trim()?.takeIf(String::isNotBlank)?.toPlainBody(),
                type = (if (draft.mode == SecretDraftMode.TEXT) "0" else "1").toPlainBody(),
                timer = (if (draft.timerEnabled) "1" else "0").toPlainBody(),
                voice = draft.voice?.toVoicePart()
            )
        }
    }

    private fun mapPost(dto: SecretPostDto): SecretPost {
        val type = dto.type ?: 0
        val content = dto.content.orEmpty().ifBlank { dto.voiceURL.orEmpty() }
        return SecretPost(
            id = requireRemoteId(dto.id),
            username = dto.username.orEmpty(),
            themeId = (dto.theme ?: 1).coerceIn(1, 12),
            title = if (type == 0) content.take(18) else "",
            summary = if (type == 0) content.take(48) else "",
            createdAt = dto.publishTime.orEmpty(),
            likeCount = dto.likeCount ?: 0,
            commentCount = dto.commentCount ?: 0,
            isLiked = (dto.liked ?: 0) == 1,
            type = type,
            timer = dto.timer ?: 0,
            state = dto.state ?: 0,
            voiceUrl = dto.voiceURL?.trim()?.ifBlank { null }
        )
    }

    private fun mapComment(dto: SecretCommentDto): SecretComment {
        return SecretComment(
            id = requireRemoteId(dto.id),
            authorName = dto.username.orEmpty(),
            content = dto.comment.orEmpty(),
            createdAt = dto.publishTime.orEmpty(),
            avatarTheme = (dto.avatarTheme ?: 1).coerceIn(1, 12)
        )
    }

    private fun String.toPlainBody(): RequestBody = toRequestBody("text/plain".toMediaTypeOrNull())

    private fun SecretVoiceDraft.toVoicePart(): MultipartBody.Part {
        return MultipartBody.Part.createFormData(
            "voice",
            fileName.ifBlank { "voice_post" },
            bytes.toRequestBody(mimeType.toMediaTypeOrNull())
        )
    }
}
