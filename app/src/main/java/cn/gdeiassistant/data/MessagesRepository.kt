package cn.gdeiassistant.data

import android.content.Context
import cn.gdeiassistant.R
import cn.gdeiassistant.model.InteractionMessage
import cn.gdeiassistant.model.MessageUnreadCounts
import cn.gdeiassistant.network.api.MessageApi
import cn.gdeiassistant.network.safeApiCall
import cn.gdeiassistant.network.safeJsonResultCall
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MessagesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val messageApi: MessageApi
) {

    suspend fun getInteractionMessages(start: Int = 0, size: Int = 20): Result<List<InteractionMessage>> = withContext(Dispatchers.IO) {
        safeApiCall {
            messageApi.getInteractionMessages(start = start.coerceAtLeast(0), size = size.coerceAtLeast(1))
        }.mapCatching { items ->
            items.orEmpty().mapNotNull { dto ->
                val id = dto.id?.trim()?.takeIf(String::isNotEmpty) ?: return@mapNotNull null
                val title = dto.title?.trim().orEmpty()
                val content = dto.content?.trim().orEmpty()
                InteractionMessage(
                    id = id,
                    module = dto.module?.trim(),
                    type = dto.type?.trim(),
                    title = title.ifBlank { context.getString(R.string.messages_interaction_title) },
                    content = content.ifBlank { context.getString(R.string.messages_interaction_default_content) },
                    createdAt = dto.createdAt?.trim().orEmpty().ifBlank { context.getString(R.string.common_just_now) },
                    isRead = dto.isRead == true,
                    targetType = dto.targetType?.trim(),
                    targetId = dto.targetId?.trim(),
                    targetSubId = dto.targetSubId?.trim()
                )
            }
        }
    }

    suspend fun getUnreadCount(): Result<Int> = withContext(Dispatchers.IO) {
        safeApiCall { messageApi.getUnreadCount() }
            .map { (it ?: 0).coerceAtLeast(0) }
    }

    suspend fun getCategoryUnreadCounts(): Result<MessageUnreadCounts> = withContext(Dispatchers.IO) {
        safeApiCall { messageApi.getCategoryUnreadCounts() }
            .map { dto ->
                MessageUnreadCounts(
                    interaction = (dto?.interaction ?: 0).coerceAtLeast(0),
                    service = (dto?.service ?: 0).coerceAtLeast(0)
                )
            }
    }

    suspend fun markMessageRead(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall { messageApi.markMessageRead(id) }
    }

    suspend fun markAllRead(): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall { messageApi.markAllRead() }
    }
}
