package cn.gdeiassistant.data

import cn.gdeiassistant.network.requireRemoteId
import android.content.Context
import android.net.Uri
import cn.gdeiassistant.R
import cn.gdeiassistant.model.TopicDraft
import cn.gdeiassistant.model.TopicPost
import cn.gdeiassistant.model.TopicPostDetail
import cn.gdeiassistant.network.api.TopicApi
import cn.gdeiassistant.network.api.TopicPostDto
import cn.gdeiassistant.network.safeApiCall
import cn.gdeiassistant.network.safeJsonResultCall
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TopicRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val topicApi: TopicApi
) {

    companion object {
        const val PAGE_SIZE = 20
    }

    suspend fun getPosts(
        keyword: String? = null,
        start: Int = 0,
        size: Int = PAGE_SIZE
    ): Result<List<TopicPost>> = withContext(Dispatchers.IO) {
        val normalizedKeyword = keyword?.trim().orEmpty()
        val result = if (normalizedKeyword.isBlank()) {
            safeApiCall { topicApi.getPosts(start = start, size = size) }
        } else {
            safeApiCall { topicApi.searchPosts(keyword = normalizedKeyword, start = start, size = size) }
        }
        result
            .mapCatching { items ->
                items.orEmpty()
                    .map(::mapPost)
                    .sortedByDescending { it.publishedAt }
            }
    }

    suspend fun getMyPosts(
        start: Int = 0,
        size: Int = 50
    ): Result<List<TopicPost>> = withContext(Dispatchers.IO) {
        safeApiCall { topicApi.getMyPosts(start = start, size = size) }
            .mapCatching { items ->
                items.orEmpty()
                    .map(::mapPost)
                    .sortedByDescending { it.publishedAt }
            }
    }

    suspend fun getDetail(id: String): Result<TopicPostDetail> = withContext(Dispatchers.IO) {
        safeApiCall { topicApi.getDetail(id) }
            .mapCatching { dto ->
                val item = dto ?: error("Topic detail not found")
                val post = mapPost(item)
                val explicitImages = item.imageUrls.orEmpty().filter { it.isNotBlank() }
                val imageUrls = if (explicitImages.isNotEmpty()) {
                    explicitImages
                } else {
                    resolveImageUrls(id, post.imageCount)
                }
                TopicPostDetail(
                    post = post.copy(firstImageUrl = post.firstImageUrl ?: imageUrls.firstOrNull()),
                    content = item.content.orEmpty(),
                    imageUrls = if (imageUrls.isEmpty()) listOfNotNull(post.firstImageUrl) else imageUrls
                )
            }
    }

    suspend fun like(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall { topicApi.like(id) }
    }

    suspend fun publish(draft: TopicDraft, images: List<Uri>): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall {
            topicApi.publish(
                topic = draft.topic.trim().toPlainBody(),
                content = draft.content.trim().toPlainBody(),
                images = images.map(::uriToPart)
            )
        }
    }

    private suspend fun resolveImageUrls(id: String, count: Int): List<String> {
        if (count <= 0) return emptyList()
        val result = mutableListOf<String>()
        for (index in 1..count) {
            val url = safeApiCall { topicApi.getImage(id = id, index = index) }.getOrNull()
            if (!url.isNullOrBlank()) {
                result += url
            }
        }
        return result
    }

    private fun mapPost(dto: TopicPostDto): TopicPost {
        val content = dto.content.orEmpty()
        val imageUrls = dto.imageUrls.orEmpty().filter { it.isNotBlank() }
        val firstImage = dto.firstImageUrl?.trim()?.ifBlank { null } ?: imageUrls.firstOrNull()
        val imageCount = maxOf(dto.count ?: 0, imageUrls.size, if (firstImage == null) 0 else 1)
        return TopicPost(
            id = requireRemoteId(dto.id),
            topic = dto.topic.orEmpty(),
            contentPreview = content.take(64),
            authorName = dto.username.orEmpty(),
            authorId = dto.authorId?.trim()?.takeIf(String::isNotBlank),
            publishedAt = dto.publishTime.orEmpty(),
            likeCount = dto.likeCount ?: 0,
            imageCount = imageCount,
            firstImageUrl = firstImage,
            isLiked = dto.liked == true
        )
    }

    private fun uriToPart(uri: Uri): MultipartBody.Part {
        val prepared = try {
            SocialChatImageSupport.prepareJpeg(context, uri)
        } catch (error: IllegalArgumentException) {
            if (error.message == "image_unreadable") {
                throw IllegalStateException(context.getString(R.string.topic_publish_read_failed), error)
            }
            throw error
        }
        val fileName = SocialChatImageSupport.resolveJpegFileName(context, uri, "topic")
        return MultipartBody.Part.createFormData(
            "images",
            fileName,
            prepared.bytes.toRequestBody(prepared.contentType.toMediaTypeOrNull())
        )
    }

    private fun String.toPlainBody() = toRequestBody("text/plain".toMediaTypeOrNull())
}
