package cn.gdeiassistant.data

import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.event.GlobalEventManager
import cn.gdeiassistant.network.SocialRealtimeManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class SocialSessionCoordinatorTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private var coordinator: SocialSessionCoordinator? = null

    @Before fun setUp() {
        // Initialize Main.immediate on this thread before the private IO collector can race teardown.
        GlobalEventManager.events
    }

    @After fun tearDown() {
        // The init block starts a collector on a private scope; cancel it so it does not outlive the test.
        coordinator?.close()
    }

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
        this.coordinator = coordinator

        coordinator.refreshUnread()

        // Without the fix the interaction unread count and read markers survive session loss.
        verify(messagesRepository).clearSessionState()
    }
}
