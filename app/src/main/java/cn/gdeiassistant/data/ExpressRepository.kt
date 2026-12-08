package cn.gdeiassistant.data

import cn.gdeiassistant.network.requireRemoteId
import cn.gdeiassistant.model.ExpressCommentItem
import cn.gdeiassistant.model.ExpressDraft
import cn.gdeiassistant.model.ExpressGender
import cn.gdeiassistant.model.ExpressPost
import cn.gdeiassistant.model.ExpressPostDetail
import cn.gdeiassistant.network.api.ExpressApi
import cn.gdeiassistant.network.api.ExpressCommentDto
import cn.gdeiassistant.network.api.ExpressPostDto
import cn.gdeiassistant.network.safeApiCall
import cn.gdeiassistant.network.safeJsonResultCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExpressRepository @Inject constructor(
    private val expressApi: ExpressApi
) {

    companion object {
        const val PAGE_SIZE = 20
    }

    suspend fun getPosts(
        keyword: String? = null,
        start: Int = 0,
        size: Int = PAGE_SIZE
    ): Result<List<ExpressPost>> = withContext(Dispatchers.IO) {
        val normalizedKeyword = keyword?.trim().orEmpty()
        val result = if (normalizedKeyword.isBlank()) {
            safeApiCall { expressApi.getPosts(start = start, size = size) }
        } else {
            safeApiCall { expressApi.searchPosts(keyword = normalizedKeyword, start = start, size = size) }
        }
        result
            .mapCatching { items ->
                items.orEmpty()
                    .map(::mapPost)
                    .sortedByDescending { it.publishTime }
            }
    }

    suspend fun getMyPosts(
        start: Int = 0,
        size: Int = 50
    ): Result<List<ExpressPost>> = withContext(Dispatchers.IO) {
        safeApiCall { expressApi.getMyPosts(start = start, size = size) }
            .mapCatching { items ->
                items.orEmpty()
                    .map(::mapPost)
                    .sortedByDescending { it.publishTime }
            }
    }

    suspend fun getDetail(id: String): Result<ExpressPostDetail> = withContext(Dispatchers.IO) {
        safeApiCall { expressApi.getDetail(id) }
            .mapCatching { dto ->
                val item = dto ?: error("Express detail not found")
                ExpressPostDetail(
                    post = mapPost(item),
                    realName = item.realname?.trim()?.ifBlank { null },
                    content = item.content.orEmpty()
                )
            }
    }

    suspend fun getComments(id: String): Result<List<ExpressCommentItem>> = withContext(Dispatchers.IO) {
        safeApiCall { expressApi.getComments(id) }
            .mapCatching { items ->
                items.orEmpty()
                    .map(::mapComment)
                    .sortedByDescending { it.publishTime }
            }
    }

    suspend fun submitComment(id: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall { expressApi.submitComment(id = id, comment = content) }
    }

    suspend fun like(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall { expressApi.like(id) }
    }

    suspend fun guess(id: String, name: String): Result<Boolean> = withContext(Dispatchers.IO) {
        safeApiCall { expressApi.guess(id = id, name = name) }
            .mapCatching { it == true }
    }

    suspend fun publish(draft: ExpressDraft): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall {
            expressApi.publish(
                nickname = draft.nickname.trim(),
                realName = draft.realName?.trim()?.takeIf(String::isNotBlank),
                selfGender = draft.selfGender.remoteValue,
                targetName = draft.targetName.trim(),
                content = draft.content.trim(),
                personGender = draft.targetGender.remoteValue
            )
        }
    }

    private fun mapPost(dto: ExpressPostDto): ExpressPost {
        val preview = dto.content.orEmpty().take(72)
        return ExpressPost(
            id = requireRemoteId(dto.id),
            nickname = dto.nickname.orEmpty().ifBlank { dto.username.orEmpty() },
            authorId = dto.authorId?.trim()?.takeIf(String::isNotBlank),
            targetName = dto.name.orEmpty(),
            contentPreview = preview,
            publishTime = dto.publishTime.orEmpty(),
            likeCount = dto.likeCount ?: 0,
            commentCount = dto.commentCount ?: 0,
            guessCount = dto.guessSum ?: 0,
            correctGuessCount = dto.guessCount ?: 0,
            isLiked = dto.liked == true,
            canGuess = dto.canGuess == true,
            selfGender = ExpressGender.fromRemote(dto.selfGender),
            targetGender = ExpressGender.fromRemote(dto.personGender)
        )
    }

    private fun mapComment(dto: ExpressCommentDto): ExpressCommentItem {
        return ExpressCommentItem(
            id = requireRemoteId(dto.id),
            authorName = dto.nickname.orEmpty().ifBlank { dto.username.orEmpty() },
            content = dto.comment.orEmpty(),
            publishTime = dto.publishTime.orEmpty()
        )
    }
}
