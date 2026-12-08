package cn.gdeiassistant.data

import cn.gdeiassistant.network.SocialRealtimeManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class SocialSessionCoordinatorTest {

    private var coordinator: SocialSessionCoordinator? = null

    // The coordinator touches GlobalEventManager, whose scope binds to Dispatchers.Main.immediate
    // on first use; without a test Main the singleton fails to initialize for the whole JVM.
    @Before fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After fun tearDown() {
        // The init block starts a collector on a private scope; cancel it so it does not outlive the test.
        coordinator?.let {
            val field = SocialSessionCoordinator::class.java.getDeclaredField("scope")
            field.isAccessible = true
            (field.get(it) as CoroutineScope).cancel()
        }
        Dispatchers.resetMain()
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
