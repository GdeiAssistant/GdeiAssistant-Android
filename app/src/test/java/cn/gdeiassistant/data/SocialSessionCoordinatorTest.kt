package cn.gdeiassistant.data

import cn.gdeiassistant.network.SocialRealtimeManager
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class SocialSessionCoordinatorTest {

    @Test
    fun refreshUnreadWithoutSessionClearsInteractionUnreadState() {
        val sessionManager: SessionManager = mock()
        whenever(sessionManager.currentToken()).thenReturn(null)
        whenever(sessionManager.currentUsername()).thenReturn(null)
        val messagesRepository: MessagesRepository = mock()
        val coordinator = SocialSessionCoordinator(
            sessionManager = sessionManager,
            socialRepository = mock(),
            messagesRepository = messagesRepository,
            realtimeManager = mock<SocialRealtimeManager>(),
            chatImageCache = mock()
        )

        coordinator.refreshUnread()

        // Without the fix the interaction unread count and read markers survive session loss.
        verify(messagesRepository).clearSessionState()
    }
}
