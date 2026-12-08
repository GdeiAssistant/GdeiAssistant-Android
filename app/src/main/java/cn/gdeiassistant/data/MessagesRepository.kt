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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Interaction unread state shared by every page. [readVersion] increases on each local read event
 * (single read, read all, session clear), so observers see a change even when [count] stays the same.
 */
data class InteractionUnreadState(val count: Int = 0, val readVersion: Long = 0L)

@Singleton
class MessagesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val messageApi: MessageApi
) {

    private val unreadEpoch = AtomicLong(0L)
    private val unreadRequestSeq = AtomicLong(0L)
    private var unreadAppliedSeq = 0L
    private val _unreadState = MutableStateFlow(InteractionUnreadState())
    val unreadState: StateFlow<InteractionUnreadState> = _unreadState.asStateFlow()

    // Read markers recorded after a given readVersion; guarded by synchronized(this).
    private var allReadVersion = 0L
    private val readIdVersions = HashMap<String, Long>()

    /**
     * Re-applies read events newer than [sinceVersion] to [items] fetched when the read version was
     * [sinceVersion]. Returns the items and the read version they now reflect.
     */
    fun applyReadMarkers(items: List<InteractionMessage>, sinceVersion: Long): Pair<List<InteractionMessage>, Long> {
        val result: Pair<List<InteractionMessage>, Long> = synchronized(this) {
            val current = _unreadState.value.readVersion
            if (current <= sinceVersion) {
                items to current
            } else {
                val updated = items.map { item ->
                    if (!item.isRead && (allReadVersion > sinceVersion || (readIdVersions[item.id] ?: 0L) > sinceVersion)) {
                        item.copy(isRead = true)
                    } else {
                        item
                    }
                }
                updated to current
            }
        }
        return result
    }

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
        val epoch = unreadEpoch.get()
        val seq = unreadRequestSeq.incrementAndGet()
        safeApiCall { messageApi.getUnreadCount() }
            .map { (it ?: 0).coerceAtLeast(0) }
            .onSuccess { count ->
                // An older request must not overwrite the answer of a newer one that returned first.
                synchronized(this@MessagesRepository) {
                    if (unreadEpoch.get() == epoch && seq > unreadAppliedSeq) {
                        unreadAppliedSeq = seq
                        _unreadState.value = _unreadState.value.copy(count = count)
                    }
                }
            }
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
            .onSuccess {
                synchronized(this@MessagesRepository) {
                    unreadEpoch.incrementAndGet()
                    val version = _unreadState.value.readVersion + 1
                    readIdVersions[id] = version
                    _unreadState.value = InteractionUnreadState((_unreadState.value.count - 1).coerceAtLeast(0), version)
                }
            }
    }

    suspend fun markAllRead(): Result<Unit> = withContext(Dispatchers.IO) {
        safeJsonResultCall { messageApi.markAllRead() }
            .onSuccess {
                synchronized(this@MessagesRepository) {
                    unreadEpoch.incrementAndGet()
                    val version = _unreadState.value.readVersion + 1
                    allReadVersion = version
                    readIdVersions.clear()
                    _unreadState.value = InteractionUnreadState(0, version)
                }
            }
    }

    fun clearSessionState() {
        synchronized(this) {
            unreadEpoch.incrementAndGet()
            allReadVersion = 0L
            readIdVersions.clear()
            _unreadState.value = InteractionUnreadState(0, _unreadState.value.readVersion + 1)
        }
    }
}
