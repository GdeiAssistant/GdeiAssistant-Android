package cn.gdeiassistant.data

import cn.gdeiassistant.event.GlobalEvent
import cn.gdeiassistant.event.GlobalEventManager
import cn.gdeiassistant.model.SocialUnreadCount
import cn.gdeiassistant.network.SocialRealtimeManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 社交会话协调：登录后建立单连接，前台恢复 REST 补拉未读，退出时清理。
 * 异步未读回写前校验当前 token，登出/换号后不写旧结果。
 */
@Singleton
class SocialSessionCoordinator @Inject constructor(
    private val sessionManager: SessionManager,
    private val socialRepository: SocialRepository,
    private val messagesRepository: MessagesRepository,
    private val realtimeManager: SocialRealtimeManager,
    private val chatImageCache: SocialChatImageCache
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val unreadMutable = MutableStateFlow(0)
    val unreadTotal: StateFlow<Int> = unreadMutable.asStateFlow()
    private val refreshTokenRef = AtomicReference<String?>(null)
    private val activeTokenRef = AtomicReference(sessionManager.currentToken())
    private val unreadRequestSeq = AtomicLong(0L)
    private val sessionVersionMutable = MutableStateFlow(0L)
    val sessionVersion: StateFlow<Long> = sessionVersionMutable.asStateFlow()

    /** Cancels the coordinator's private scope; the Application-scoped production instance never calls this. */
    internal fun close() {
        scope.cancel()
    }

    init {
        scope.launch {
            GlobalEventManager.events.collect { event ->
                if (event is GlobalEvent.Unauthorized) {
                    onLogout()
                }
            }
        }
    }

    fun onLoginSuccess() {
        if (!sessionManager.hasActiveSession()) return
        clearImagesOnTokenChange()
        realtimeManager.start()
        refreshUnread()
    }

    fun onEnterForeground() {
        if (!sessionManager.hasActiveSession()) return
        clearImagesOnTokenChange()
        realtimeManager.onEnterForeground()
        refreshUnread()
    }

    fun onEnterBackground() {
        realtimeManager.onEnterBackground()
    }

    fun onLogout() {
        unreadRequestSeq.incrementAndGet()
        activeTokenRef.set(null)
        sessionVersionMutable.value += 1
        refreshTokenRef.set(null)
        unreadMutable.value = 0
        messagesRepository.clearSessionState()
        realtimeManager.onLogout()
        chatImageCache.clearAll()
    }

    private fun clearImagesOnTokenChange() {
        val token = sessionManager.currentToken()
        if (activeTokenRef.getAndSet(token) != token) {
            unreadRequestSeq.incrementAndGet()
            sessionVersionMutable.value += 1
            refreshTokenRef.set(null)
            unreadMutable.value = 0
            messagesRepository.clearSessionState()
            chatImageCache.clearAll()
        }
    }

    fun refreshUnread() {
        val token = sessionManager.currentToken()?.takeIf(String::isNotBlank)
        val username = sessionManager.currentUsername()?.takeIf(String::isNotBlank)
        if (token == null || username == null) {
            unreadRequestSeq.incrementAndGet()
            refreshTokenRef.set(null)
            unreadMutable.value = 0
            messagesRepository.clearSessionState()
            return
        }
        val requestKey = "$username|$token"
        val requestSeq = unreadRequestSeq.incrementAndGet()
        refreshTokenRef.set(requestKey)
        scope.launch {
            socialRepository.getUnread()
                .onSuccess { count: SocialUnreadCount ->
                    val stillSameAccount =
                        unreadRequestSeq.get() == requestSeq &&
                            refreshTokenRef.get() == requestKey &&
                            sessionManager.currentToken() == token &&
                            sessionManager.currentUsername() == username
                    if (stillSameAccount) {
                        unreadMutable.value = count.total
                    }
                }
        }
    }
}
