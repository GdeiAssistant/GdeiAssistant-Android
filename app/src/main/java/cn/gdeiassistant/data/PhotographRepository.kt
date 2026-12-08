package cn.gdeiassistant.data

import cn.gdeiassistant.network.requireRemoteId
import cn.gdeiassistant.network.cancellableRunCatching
import android.content.Context
import android.net.Uri
import cn.gdeiassistant.R
import cn.gdeiassistant.model.PhotographCategory
import cn.gdeiassistant.model.PhotographCommentItem
import cn.gdeiassistant.model.PhotographPost
import cn.gdeiassistant.model.PhotographPostDetail
import cn.gdeiassistant.model.PhotographStats
import cn.gdeiassistant.network.api.PhotographApi
import cn.gdeiassistant.network.api.PhotographCommentDto
import cn.gdeiassistant.network.api.PhotographPostDto
import cn.gdeiassistant.network.safeApiCall
import cn.gdeiassistant.network.safeJsonResultCall
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhotographRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val photographApi: PhotographApi
) {

    suspend fun getStats(): Result<PhotographStats> = withContext(Dispatchers.IO) {
        cancellableRunCatching {
            coroutineScope {
                val photosDeferred = async { safeApiCall { photographApi.getPhotoCount() } }
                val commentsDeferred = async { safeApiCall { photographApi.getCommentCount() } }
                val likesDeferred = async { safeApiCall { photographApi.getLikeCount() } }
                PhotographStats(
                    // A failed sub-request fails the whole call; it must not read as a real zero.
                    photoCount = photosDeferred.await().getOrThrow() ?: 0,
                    commentCount = commentsDeferred.await().getOrThrow() ?: 0,
                    likeCount = likesDeferred.await().getOrThrow() ?: 0
                )
            }
        }
    }

    companion object {
        const val PAGE_SIZE = 20
    }

    suspend fun getPosts(
        category: PhotographCategory,
        start: Int = 0,
        size: Int = PAGE_SIZE
    ): Result<List<PhotographPost>> = withContext(Dispatchers.IO) {
        safeApiCall { photographApi.getPosts(type = category.rawValue, start = start, size = size) }
            .mapCatching { items ->
                items.orEmpty()
                    .map(::mapPost)
                    .sortedByDescending { it.createdAt }
            }
    }

    suspend fun getMyPosts(
        start: Int = 0,
        size: Int = 50
    ): Result<List<PhotographPost>> = withContext(Dispatchers.IO) {
        safeApiCall { photographApi.getMyPosts(start = start, size = size) }
            .mapCatching { items ->
                items.orEmpty()
                    .map(::mapPost)
                    .sortedByDescending { it.createdAt }
            }
    }

    suspend fun getDetail(postId: String): Result<PhotographPostDetail> = withContext(Dispatchers.IO) {
        safeApiCall { photographApi.getDetail(postId) }
            .mapCatching { dto ->
                val item = dto ?: throw IllegalStateException(context.getString(R.string.photograph_detail_missing))
                val detail = mapDetail(item)
                if (detail.imageUrls.isNotEmpty() || detail.post.photoCount <= 0) {
                    detail
                } else {
                    val resolvedImages = resolveImageUrls(postId = postId, count = detail.post.photoCount)
                    detail.copy(
                        post = detail.post.copy(firstImageUrl = detail.post.firstImageUrl ?: resolvedImages.firstOrNull()),
                        imageUrls = resolvedImages.ifEmpty { detail.imageUrls }
                    )
                }
            }
    }

    suspend fun getComments(postId: String): Result<List<PhotographCommentItem>> = withContext(Dispatchers.IO) {
        safeApiCall { photographApi.getComments(postId) }
            .mapCatching { items ->
                items.orEmpty()
                    .map(::mapComment)
                    .sortedByDescending { it.createdAt }
            }
    }

    suspend fun submitComment(postId: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall { photographApi.submitComment(id = postId, comment = content) }
    }

    suspend fun like(postId: String): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall { photographApi.like(postId) }
    }

    suspend fun publish(
        title: String,
        content: String,
        category: PhotographCategory,
        images: List<Uri>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall {
            val parts = images.mapIndexed { index, uri -> uriToPart(uri = uri, index = index + 1) }
            photographApi.publish(
                title = title.toRequestBody(),
                content = content.toRequestBody(),
                type = category.publishType.toString().toRequestBody(),
                images = parts
            )
        }
    }

    private suspend fun resolveImageUrls(postId: String, count: Int): List<String> {
        if (count <= 0) return emptyList()
        val urls = mutableListOf<String>()
        for (index in 1..count) {
            val url = safeApiCall { photographApi.getImage(id = postId, index = index) }.getOrNull()
            if (!url.isNullOrBlank()) {
                urls += url
            }
        }
        return urls
    }

    private fun mapPost(dto: PhotographPostDto): PhotographPost {
        val imageUrls = dto.imageUrls.orEmpty().filter { it.isNotBlank() }
        val firstImage = dto.firstImageUrl?.trim()?.ifBlank { null } ?: imageUrls.firstOrNull()
        val photoCount = maxOf(dto.count ?: 0, imageUrls.size, if (firstImage == null) 0 else 1)
        return PhotographPost(
            id = requireRemoteId(dto.id),
            title = dto.title.orEmpty().ifBlank { context.getString(R.string.photograph_default_title) },
            contentPreview = dto.content.orEmpty().ifBlank {
                context.getString(R.string.photograph_default_content)
            }.take(60),
            authorName = dto.username.orEmpty().ifBlank { context.getString(R.string.photograph_default_author) },
            authorId = dto.authorId?.trim()?.takeIf(String::isNotBlank),
            createdAt = dto.createTime.orEmpty().ifBlank { context.getString(R.string.common_just_now) },
            likeCount = dto.likeCount ?: 0,
            commentCount = dto.commentCount ?: 0,
            photoCount = photoCount,
            firstImageUrl = firstImage,
            isLiked = (dto.liked ?: 0) == 1,
            category = PhotographCategory.fromRemote(dto.type)
        )
    }

    private fun mapDetail(dto: PhotographPostDto): PhotographPostDetail {
        val post = mapPost(dto)
        val imageUrls = dto.imageUrls.orEmpty().filter { it.isNotBlank() }
        return PhotographPostDetail(
            post = post,
            content = dto.content.orEmpty().ifBlank { context.getString(R.string.photograph_default_content) },
            imageUrls = if (imageUrls.isEmpty()) listOfNotNull(post.firstImageUrl) else imageUrls,
            comments = dto.photographCommentList.orEmpty().map(::mapComment)
        )
    }

    private fun mapComment(dto: PhotographCommentDto): PhotographCommentItem {
        return PhotographCommentItem(
            id = requireRemoteId(dto.commentId),
            photoId = dto.photoId?.toString(),
            authorName = dto.nickname.orEmpty()
                .ifBlank { dto.username.orEmpty().ifBlank { context.getString(R.string.photograph_default_comment_author) } },
            content = dto.comment.orEmpty().ifBlank { context.getString(R.string.photograph_default_comment) },
            createdAt = dto.createTime.orEmpty().ifBlank { context.getString(R.string.common_just_now) }
        )
    }

    private fun uriToPart(uri: Uri, index: Int): MultipartBody.Part {
        return SocialChatImageSupport.prepareUploadPart(
            context = context,
            uri = uri,
            partName = "image$index",
            fallbackPrefix = "photograph",
            readErrorMessage = context.getString(R.string.photograph_publish_read_failed)
        )
    }

    private fun String.toRequestBody() = toRequestBody("text/plain".toMediaTypeOrNull())
}
