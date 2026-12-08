package cn.gdeiassistant.ui.social

import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.data.SocialChatImageCache
import cn.gdeiassistant.data.SocialChatImageSupport
import cn.gdeiassistant.data.SocialRepository
import cn.gdeiassistant.data.SocialSessionCoordinator
import cn.gdeiassistant.model.ChatMessage
import cn.gdeiassistant.model.ChatMessageType
import cn.gdeiassistant.model.ChatSendStatus
import cn.gdeiassistant.model.Conversation
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.DmPolicy
import cn.gdeiassistant.model.SocialPage
import cn.gdeiassistant.model.SocialRealtimeEvent
import cn.gdeiassistant.model.SocialRelationship
import cn.gdeiassistant.model.SocialUser
import cn.gdeiassistant.network.AppException
import cn.gdeiassistant.network.SocialRealtimeManager
import cn.gdeiassistant.network.api.BlockStateDto
import cn.gdeiassistant.network.api.ChatMessageDto
import cn.gdeiassistant.network.api.ConversationDto
import cn.gdeiassistant.network.api.ConversationReadDto
import cn.gdeiassistant.network.api.CreateConversationRequest
import cn.gdeiassistant.network.api.MarkReadRequest
import cn.gdeiassistant.network.api.SendMessageRequest
import cn.gdeiassistant.network.api.SocialApi
import cn.gdeiassistant.network.api.SocialPageDto
import cn.gdeiassistant.network.api.SocialPrivacyDto
import cn.gdeiassistant.network.api.SocialUnreadDto
import cn.gdeiassistant.network.api.SocialUserDto
import cn.gdeiassistant.ui.awaitViewModelIdle
import cn.gdeiassistant.ui.awaitViewModelJobsExcept
import cn.gdeiassistant.ui.cancelAndJoinViewModelScope
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.snapshotViewModelJobs
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    private val viewModels = TrackedViewModels()

    private lateinit var context: Context
    private lateinit var tempCacheDir: File
    private lateinit var chatImageCache: SocialChatImageCache
    private lateinit var sessionManager: SessionManager
    private lateinit var socialSessionCoordinator: SocialSessionCoordinator
    private lateinit var realtimeManager: SocialRealtimeManager
    private lateinit var unreadTotalFlow: MutableStateFlow<Int>
    private lateinit var sessionVersionFlow: MutableStateFlow<Long>
    private lateinit var realtimeEventsFlow: MutableSharedFlow<SocialRealtimeEvent>

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        tempCacheDir = Files.createTempDirectory("chat-vm-test").toFile()
        context = mock()
        whenever(context.getString(any())).thenReturn("fallback")
        whenever(context.cacheDir).thenReturn(tempCacheDir)
        chatImageCache = SocialChatImageCache(context)

        sessionManager = mock()
        whenever(sessionManager.currentToken()).thenReturn("token-a")
        whenever(sessionManager.currentUsername()).thenReturn("user-a")

        unreadTotalFlow = MutableStateFlow(0)
        sessionVersionFlow = MutableStateFlow(0L)
        socialSessionCoordinator = mock()
        whenever(socialSessionCoordinator.unreadTotal).thenReturn(unreadTotalFlow)
        whenever(socialSessionCoordinator.sessionVersion).thenReturn(sessionVersionFlow)

        realtimeEventsFlow = MutableSharedFlow(extraBufferCapacity = 16)
        realtimeManager = mock()
        whenever(realtimeManager.events).thenReturn(realtimeEventsFlow)
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
        tempCacheDir.deleteRecursively()
        Dispatchers.resetMain()
    }

    private fun peerDto() = SocialUserDto(
        id = "peer-1",
        nickname = "林同学",
        relationship = "MUTUAL",
        canMessage = true
    )

    private fun conversationDto(
        canSend: Boolean = true,
        reason: String? = null,
        imageEnabled: Boolean = true
    ) = ConversationDto(
        id = "conv-1",
        peer = peerDto(),
        updatedAt = "2026-12-07 10:00",
        unreadCount = 0,
        lastReadSeq = "1",
        canSend = canSend,
        sendPermissionReason = reason,
        imageMessagingEnabled = imageEnabled
    )

    private fun messageDto(
        id: String = "m-1",
        seq: String = "1",
        senderId: String = "self-1",
        clientMessageId: String = "client-1",
        content: String = "你好"
    ) = ChatMessageDto(
        id = id,
        conversationId = "conv-1",
        seq = seq,
        senderId = senderId,
        clientMessageId = clientMessageId,
        content = content,
        createdAt = "2026-12-07 10:00",
        type = "TEXT"
    )

    private fun fakeSocialApi(
        onGetMe: suspend () -> DataJsonResult<SocialUserDto> = {
            DataJsonResult(success = true, code = 200, data = SocialUserDto(id = "self-1", nickname = "我", relationship = "SELF"))
        },
        onGetConversation: suspend (id: String) -> DataJsonResult<ConversationDto> = {
            DataJsonResult(success = true, code = 200, data = conversationDto())
        },
        onGetConversations: suspend (cursor: String?, limit: Int?) -> DataJsonResult<SocialPageDto<ConversationDto>> = { _, _ ->
            DataJsonResult(success = true, code = 200, data = SocialPageDto(items = listOf(conversationDto())))
        },
        onGetMessages: suspend (id: String, beforeSeq: String?, afterSeq: String?, limit: Int?) -> DataJsonResult<SocialPageDto<ChatMessageDto>> = { _, _, _, _ ->
            DataJsonResult(success = true, code = 200, data = SocialPageDto(items = emptyList()))
        },
        onSendMessage: suspend (id: String, body: SendMessageRequest) -> DataJsonResult<ChatMessageDto> = { _, body ->
            DataJsonResult(
                success = true,
                code = 200,
                data = messageDto(
                    id = "srv-${body.clientMessageId}",
                    seq = "2",
                    clientMessageId = body.clientMessageId,
                    content = body.content
                )
            )
        },
        onGetPrivacy: suspend () -> DataJsonResult<SocialPrivacyDto> = {
            DataJsonResult(success = true, code = 200, data = SocialPrivacyDto(dmPolicy = "MUTUAL"))
        },
        onUpdatePrivacy: suspend (body: SocialPrivacyDto) -> DataJsonResult<SocialPrivacyDto> = { body ->
            DataJsonResult(success = true, code = 200, data = body)
        }
    ): SocialApi = object : SocialApi {
        override suspend fun getMe(): DataJsonResult<SocialUserDto> = onGetMe()

        override suspend fun searchUsers(query: String?, cursor: String?, limit: Int?): DataJsonResult<SocialPageDto<SocialUserDto>> =
            DataJsonResult(success = true, code = 200, data = SocialPageDto(items = emptyList()))

        override suspend fun getUser(id: String): DataJsonResult<SocialUserDto> =
            DataJsonResult(success = true, code = 200, data = peerDto())

        override suspend fun getRelationships(id: String, kind: String, cursor: String?, limit: Int?): DataJsonResult<SocialPageDto<SocialUserDto>> =
            DataJsonResult(success = true, code = 200, data = SocialPageDto(items = emptyList()))

        override suspend fun follow(id: String): DataJsonResult<SocialUserDto> =
            DataJsonResult(success = true, code = 200, data = peerDto())

        override suspend fun unfollow(id: String): DataJsonResult<SocialUserDto> =
            DataJsonResult(success = true, code = 200, data = peerDto())

        override suspend fun block(id: String): DataJsonResult<BlockStateDto> =
            DataJsonResult(success = true, code = 200, data = BlockStateDto(blocked = true))

        override suspend fun unblock(id: String): DataJsonResult<BlockStateDto> =
            DataJsonResult(success = true, code = 200, data = BlockStateDto(blocked = false))

        override suspend fun getBlocks(cursor: String?, limit: Int?): DataJsonResult<SocialPageDto<SocialUserDto>> =
            DataJsonResult(success = true, code = 200, data = SocialPageDto(items = emptyList()))

        override suspend fun getPrivacy(): DataJsonResult<SocialPrivacyDto> = onGetPrivacy()

        override suspend fun updatePrivacy(body: SocialPrivacyDto): DataJsonResult<SocialPrivacyDto> = onUpdatePrivacy(body)

        override suspend fun getUnread(): DataJsonResult<SocialUnreadDto> =
            DataJsonResult(success = true, code = 200, data = SocialUnreadDto(total = 0))

        override suspend fun createConversation(body: CreateConversationRequest): DataJsonResult<ConversationDto> =
            DataJsonResult(success = true, code = 200, data = conversationDto())

        override suspend fun getConversations(cursor: String?, limit: Int?): DataJsonResult<SocialPageDto<ConversationDto>> =
            onGetConversations(cursor, limit)

        override suspend fun getConversation(id: String): DataJsonResult<ConversationDto> = onGetConversation(id)

        override suspend fun getMessages(
            id: String,
            beforeSeq: String?,
            afterSeq: String?,
            limit: Int?
        ): DataJsonResult<SocialPageDto<ChatMessageDto>> = onGetMessages(id, beforeSeq, afterSeq, limit)

        override suspend fun sendMessage(id: String, body: SendMessageRequest): DataJsonResult<ChatMessageDto> =
            onSendMessage(id, body)

        override suspend fun sendImageMessage(
            id: String,
            clientMessageId: RequestBody,
            image: MultipartBody.Part
        ): DataJsonResult<ChatMessageDto> = DataJsonResult(success = false, code = 500, message = "unused")

        override suspend fun markRead(id: String, body: MarkReadRequest): DataJsonResult<ConversationReadDto> =
            DataJsonResult(success = true, code = 200, data = ConversationReadDto(body.lastReadSeq, 0))
    }

    private fun createChatViewModel(repository: SocialRepository): ChatViewModel = viewModels.track(ChatViewModel(
        socialRepository = repository,
        socialSessionCoordinator = socialSessionCoordinator,
        chatImageCache = chatImageCache,
        sessionManager = sessionManager,
        realtimeManager = realtimeManager,
        savedStateHandle = SavedStateHandle(mapOf(Routes.SOCIAL_CONVERSATION_ID to "conv-1")),
        context = context
    ))

    /**
     * The chat and conversation-list view models poll with delay(10s/30s) on Main. runTest drives
     * Main's scheduler while the body waits in real time, which would fast-forward that polling
     * into a busy loop that consumes the fake API's call sequence. A separate scheduler keeps the
     * view-model coroutines running eagerly (Unconfined Main) but never advances their delays.
     */
    private fun runChatTest(body: suspend TestScope.() -> Unit) =
        runTest(StandardTestDispatcher(TestCoroutineScheduler())) { body() }

    @Test
    fun lateCannotSendAppliesAndLaterFailedRequestDoesNotUndoIt() = runChatTest {
        val convCalls = AtomicInteger(0)
        val lateCannotSendStarted = CompletableDeferred<Unit>()
        val lateCannotSendGate = CompletableDeferred<Unit>()
        val staleCanSendStarted = CompletableDeferred<Unit>()
        val staleCanSendGate = CompletableDeferred<Unit>()

        val viewModel = createChatViewModel(
            SocialRepository(
                context,
                fakeSocialApi(
                    onGetConversation = {
                        when (convCalls.incrementAndGet()) {
                            // 1: initial load allows sending
                            1 -> DataJsonResult(success = true, code = 200, data = conversationDto(canSend = true))
                            // 2: in-flight query that will arrive LATE with canSend=false
                            2 -> {
                                lateCannotSendStarted.complete(Unit)
                                lateCannotSendGate.await()
                                DataJsonResult(
                                    success = true,
                                    code = 200,
                                    data = conversationDto(canSend = false, reason = "对方仅允许互关发送私信")
                                )
                            }
                            // 3: newer query resolves first with canSend=true
                            3 -> DataJsonResult(success = true, code = 200, data = conversationDto(canSend = true))
                            // 4: later failed request must NOT undo canSend=false
                            4 -> DataJsonResult(success = false, code = 500, message = "网络异常")
                            // 5: stale canSend=true behind call 6 (canSend=false)
                            5 -> {
                                staleCanSendStarted.complete(Unit)
                                staleCanSendGate.await()
                                DataJsonResult(success = true, code = 200, data = conversationDto(canSend = true))
                            }
                            else -> DataJsonResult(
                                success = true,
                                code = 200,
                                data = conversationDto(canSend = false, reason = "已拉黑")
                            )
                        }
                    }
                )
            )
        )
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.selfId == "self-1" && it.conversation?.canSend == true } }
            }
            val persistentJobs = viewModel.snapshotViewModelJobs()

            // Start call 2 (will resolve late with canSend=false)
            viewModel.refreshAll()
            withContext(Dispatchers.Default) { withTimeout(5_000) { lateCannotSendStarted.await() } }

            // Start call 3 (resolves first with canSend=true)
            viewModel.refreshAll()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.conversation?.canSend == true } }
            }

            // Release late call 2 -> fail closed: canSend must become false!
            lateCannotSendGate.complete(Unit)
            viewModel.awaitViewModelJobsExcept(persistentJobs)
            assertFalse(viewModel.state.value.conversation?.canSend ?: true)
            assertEquals("对方仅允许互关发送私信", viewModel.state.value.conversation?.sendPermissionReason)

            // Call 4 fails -> must NOT undo canSend=false!
            viewModel.refreshAll()
            viewModel.awaitViewModelJobsExcept(persistentJobs)
            assertFalse(viewModel.state.value.conversation?.canSend ?: true)

            // Call 5 (stale canSend=true) behind call 6 (newer canSend=false) -> stale canSend=true is ignored!
            viewModel.refreshAll()
            withContext(Dispatchers.Default) { withTimeout(5_000) { staleCanSendStarted.await() } }
            viewModel.refreshAll()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.conversation?.sendPermissionReason == "已拉黑" } }
            }
            staleCanSendGate.complete(Unit)
            viewModel.awaitViewModelJobsExcept(persistentJobs)
            assertFalse(viewModel.state.value.conversation?.canSend ?: true)
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    @Test
    fun cannotSendAnswerAppliesBeforeMessageListAndBlocksRetry() = runChatTest {
        val convCalls = AtomicInteger(0)
        val msgCalls = AtomicInteger(0)
        val sendCalls = AtomicInteger(0)
        val messagesGate = CompletableDeferred<Unit>()
        val viewModel = createChatViewModel(
            SocialRepository(
                context,
                fakeSocialApi(
                    onGetConversation = {
                        DataJsonResult(
                            success = true,
                            code = 200,
                            data = if (convCalls.incrementAndGet() == 1) conversationDto(canSend = true)
                            else conversationDto(canSend = false, reason = "对方已关闭私信")
                        )
                    },
                    onGetMessages = { _, _, _, _ ->
                        if (msgCalls.incrementAndGet() >= 2) messagesGate.await()
                        DataJsonResult(success = true, code = 200, data = SocialPageDto(items = emptyList()))
                    },
                    onSendMessage = { _, _ ->
                        sendCalls.incrementAndGet()
                        DataJsonResult(success = false, code = 500, message = "网络异常")
                    }
                )
            )
        )
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.selfId == "self-1" && it.conversation?.canSend == true } }
            }
            val persistentJobs = viewModel.snapshotViewModelJobs()
            viewModel.updateDraft("你好")
            viewModel.send()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { s -> s.messages.any { it.sendStatus == ChatSendStatus.FAILED } } }
            }
            assertEquals(1, sendCalls.get())
            val failed = viewModel.state.value.messages.first { it.sendStatus == ChatSendStatus.FAILED }

            // The permission answer returns canSend=false while the message list is still pending.
            viewModel.refreshAll()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { it.conversation?.canSend == false } }
            }
            assertTrue(viewModel.state.value.isLoading)

            viewModel.retry(failed)
            assertEquals(1, sendCalls.get())

            messagesGate.complete(Unit)
            viewModel.awaitViewModelJobsExcept(persistentJobs)
            assertEquals(1, sendCalls.get())
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    @Test
    fun bindingAnotherConversationClearsDraftAndKeepsPendingSelfIdLookup() = runChatTest {
        val meCalls = AtomicInteger(0)
        val meGate = CompletableDeferred<Unit>()
        val sentTo = java.util.Collections.synchronizedList(mutableListOf<String>())
        val viewModel = createChatViewModel(
            SocialRepository(
                context,
                fakeSocialApi(
                    onGetMe = {
                        if (meCalls.incrementAndGet() == 1) meGate.await()
                        DataJsonResult(success = true, code = 200, data = SocialUserDto(id = "self-1", nickname = "我", relationship = "SELF"))
                    },
                    onSendMessage = { id, body ->
                        sentTo += id
                        DataJsonResult(success = true, code = 200, data = messageDto(id = "srv-1", seq = "2", clientMessageId = body.clientMessageId, content = body.content))
                    }
                )
            )
        )
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.conversation != null } }
            }
            val persistentJobs = viewModel.snapshotViewModelJobs()
            viewModel.updateDraft("给A的草稿")

            // Two-pane switch while getMe() is still pending.
            viewModel.bindConversation("conv-2")
            assertEquals("", viewModel.state.value.draft)
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.conversation != null } }
            }
            assertEquals("", viewModel.state.value.draft)

            // The pending lookup job is part of the baseline, so wait for the state it must write.
            meGate.complete(Unit)
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { it.selfId == "self-1" } }
            }

            // The old draft is not sent to the new recipient; a freshly typed message is.
            viewModel.send()
            viewModel.awaitViewModelJobsExcept(persistentJobs)
            assertTrue(sentTo.isEmpty())
            viewModel.updateDraft("给B")
            viewModel.send()
            viewModel.awaitViewModelJobsExcept(persistentJobs)
            assertEquals(listOf("conv-2"), sentTo.toList())
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    // Review 4: the self id lookup failed once; the user's tap on send must be continued when the
    // retried lookup succeeds. Without the continuation send() only fetches the id and returns, so
    // nothing is ever sent and the draft stays untouched.
    @Test
    fun sendWithMissingSelfIdFetchesItAndThenSendsTheText() = runChatTest {
        val meCalls = AtomicInteger(0)
        val sentBodies = java.util.Collections.synchronizedList(mutableListOf<String>())
        val viewModel = createChatViewModel(
            SocialRepository(
                context,
                fakeSocialApi(
                    onGetMe = {
                        if (meCalls.incrementAndGet() == 1) {
                            DataJsonResult(success = false, code = 500, message = "me failed")
                        } else {
                            DataJsonResult(success = true, code = 200, data = SocialUserDto(id = "self-1", nickname = "我", relationship = "SELF"))
                        }
                    },
                    onSendMessage = { _, body ->
                        sentBodies += body.content
                        DataJsonResult(success = true, code = 200, data = messageDto(id = "srv-1", seq = "2", clientMessageId = body.clientMessageId, content = body.content))
                    }
                )
            )
        )
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.conversation?.canSend == true } }
            }
            assertNull(viewModel.state.value.selfId)

            viewModel.updateDraft("补查后发送")
            viewModel.send()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { it.messages.any { m -> m.sendStatus == ChatSendStatus.SENT } } }
            }
            assertEquals("self-1", viewModel.state.value.selfId)
            assertEquals(listOf("补查后发送"), sentBodies.toList())
            assertEquals("", viewModel.state.value.draft)
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    // Review 4 (image): confirming a prepared image with a missing self id must upload it after the
    // lookup succeeds. Without the continuation sendImageMessage is never called.
    @Test
    fun confirmImageWithMissingSelfIdFetchesItAndThenUploads() = runChatTest {
        val repository: SocialRepository = mock()
        val peer = SocialUser(id = "peer-1", nickname = "对方", relationship = SocialRelationship.MUTUAL, canMessage = true)
        whenever(repository.getMe()).thenReturn(
            Result.failure(AppException("me failed", code = 500)),
            Result.success(SocialUser(id = "self-1", nickname = "我", relationship = SocialRelationship.SELF))
        )
        whenever(repository.getMessages(any(), anyOrNull(), anyOrNull(), any())).thenReturn(Result.success(SocialPage(emptyList())))
        whenever(repository.getConversation("conv-1")).thenReturn(
            Result.success(Conversation(id = "conv-1", peer = peer, updatedAt = "2026-12-07 10:00", canSend = true, imageMessagingEnabled = true))
        )
        whenever(repository.prepareChatImage(any())).thenReturn(
            Result.success(SocialChatImageSupport.PreparedImage(bytes = byteArrayOf(1, 2, 3, 4), width = 10, height = 10, sha256 = "abc"))
        )
        whenever(repository.sendImageMessage(any(), any(), any(), any(), any())).thenReturn(
            Result.failure(AppException("上传失败", code = 500))
        )
        val viewModel = createChatViewModel(repository)
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.conversation?.canSend == true } }
            }
            assertNull(viewModel.state.value.selfId)
            viewModel.onImagePicked(mock<Uri>())
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isPreparingImage && it.imagePreviewClientId != null } }
            }

            viewModel.confirmSendImage()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { it.messages.any { m -> m.sendStatus == ChatSendStatus.FAILED } } }
            }
            assertEquals("self-1", viewModel.state.value.selfId)
            verify(repository, org.mockito.kotlin.times(1)).sendImageMessage(any(), any(), any(), any(), any())
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    @Test
    fun failedTextSendRetriesWithSameClientIdAndPrivacyRestrictedDeniesLocally() = runChatTest {
        val sendCalls = AtomicInteger(0)
        val seenClientIds = java.util.Collections.synchronizedList(mutableListOf<String>())
        val serverRestricted = java.util.concurrent.atomic.AtomicBoolean(false)
        val viewModel = createChatViewModel(
            SocialRepository(
                context,
                fakeSocialApi(
                    // Once the server rejects a send as PRIVACY_RESTRICTED, the refreshed
                    // conversation it returns must say the same (a real server would).
                    onGetConversation = {
                        DataJsonResult(
                            success = true,
                            code = 200,
                            data = if (serverRestricted.get()) {
                                conversationDto(canSend = false, reason = "对方限制了私信")
                            } else {
                                conversationDto()
                            }
                        )
                    },
                    onSendMessage = { _, body ->
                        seenClientIds.add(body.clientMessageId)
                        when (sendCalls.incrementAndGet()) {
                            1 -> DataJsonResult(success = false, code = 500, message = "临时发送失败")
                            2 -> DataJsonResult(
                                success = true,
                                code = 200,
                                data = messageDto(
                                    id = "srv-2",
                                    seq = "2",
                                    clientMessageId = body.clientMessageId,
                                    content = body.content
                                )
                            )
                            else -> {
                                serverRestricted.set(true)
                                DataJsonResult(
                                    success = false,
                                    code = 403,
                                    message = "对方限制了私信",
                                    errorCode = "PRIVACY_RESTRICTED"
                                )
                            }
                        }
                    }
                )
            )
        )
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.selfId == "self-1" && it.conversation?.canSend == true } }
            }

            // First send fails -> message marked FAILED and keeps clientMessageId.
            viewModel.updateDraft("你好广二师")
            viewModel.send()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isSending && it.messages.any { m -> m.sendStatus == ChatSendStatus.FAILED } } }
            }
            val failedMessage = viewModel.state.value.messages.single { it.sendStatus == ChatSendStatus.FAILED }

            // Retry failed message -> succeeds with exact same clientMessageId.
            viewModel.retry(failedMessage)
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { it.messages.any { m -> m.id == "srv-2" && m.sendStatus == ChatSendStatus.SENT } } }
            }
            assertEquals(2, seenClientIds.size)
            assertEquals(seenClientIds[0], seenClientIds[1])

            // PRIVACY_RESTRICTED denies locally and preserves draft; subsequent retry is blocked locally!
            viewModel.updateDraft("受限消息")
            viewModel.send()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isSending && it.conversation?.canSend == false } }
            }
            assertEquals("受限消息", viewModel.state.value.draft)
            val restrictedFailed = viewModel.state.value.messages.single { it.sendStatus == ChatSendStatus.FAILED }
            val callsBeforeBlockedRetry = sendCalls.get()
            viewModel.retry(restrictedFailed)
            assertEquals(callsBeforeBlockedRetry, sendCalls.get())
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    @Test
    fun imagePickConfirmAndImageRetryAllCheckSendPermission() = runChatTest {
        val repository: SocialRepository = mock()
        val peer = SocialUser(id = "peer-1", nickname = "对方", relationship = SocialRelationship.MUTUAL, canMessage = true)
        val allowedConversation = Conversation(
            id = "conv-1",
            peer = peer,
            updatedAt = "2026-12-07 10:00",
            canSend = true,
            imageMessagingEnabled = true
        )
        val deniedConversation = allowedConversation.copy(canSend = false, sendPermissionReason = "禁止私信")
        whenever(repository.getMe()).thenReturn(Result.success(SocialUser(id = "self-1", nickname = "我", relationship = SocialRelationship.SELF)))
        whenever(repository.getMessages(any(), anyOrNull(), anyOrNull(), any())).thenReturn(Result.success(SocialPage(emptyList())))
        whenever(repository.getConversation("conv-1")).thenReturn(
            Result.success(allowedConversation),
            Result.success(deniedConversation)
        )
        val jpegBytes = byteArrayOf(1, 2, 3, 4)
        whenever(repository.prepareChatImage(any())).thenReturn(
            Result.success(SocialChatImageSupport.PreparedImage(bytes = jpegBytes, width = 10, height = 10, sha256 = "abc"))
        )
        whenever(repository.sendImageMessage(any(), any(), any(), any(), any())).thenReturn(
            Result.failure(AppException("上传失败", code = 500))
        )

        val viewModel = createChatViewModel(repository)
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.selfId == "self-1" && it.conversation?.canSend == true } }
            }

            // Prepare image while allowed, then refresh flips canSend=false BEFORE confirmSendImage -> confirmSendImage must NOT upload!
            val uri: Uri = mock()
            viewModel.onImagePicked(uri)
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isPreparingImage && it.imagePreviewClientId != null } }
            }
            viewModel.refreshAll()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.conversation?.canSend == false } }
            }

            viewModel.confirmSendImage()
            verify(repository, never()).sendImageMessage(any(), any(), any(), any(), any())

            // onImagePicked while canSend=false must NOT prepare a second image.
            viewModel.cancelImagePreview()
            viewModel.onImagePicked(uri)
            verify(repository, org.mockito.kotlin.times(1)).prepareChatImage(any())

            // Retry on a failed image message while canSend=false must NOT upload.
            val failedImage = ChatMessage(
                id = "local-img-1",
                conversationId = "conv-1",
                seq = "",
                senderId = "self-1",
                clientMessageId = "img-1",
                content = "",
                createdAt = "",
                sendStatus = ChatSendStatus.FAILED,
                type = ChatMessageType.IMAGE
            )
            viewModel.retry(failedImage)
            verify(repository, never()).sendImageMessage(any(), any(), any(), any(), any())
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    @Test
    fun conversationListLatestRequestWinsPreservesItemsAndClearsOnSessionSwitch() = runChatTest {
        val calls = AtomicInteger(0)
        val staleStarted = CompletableDeferred<Unit>()
        val staleGate = CompletableDeferred<Unit>()
        val viewModel = viewModels.track(ConversationListViewModel(
            socialRepository = SocialRepository(
                context,
                fakeSocialApi(
                    onGetConversations = { _, _ ->
                        when (calls.incrementAndGet()) {
                            1 -> DataJsonResult(
                                success = true,
                                code = 200,
                                data = SocialPageDto(items = listOf(conversationDto()))
                            )
                            2 -> DataJsonResult(success = false, code = 500, message = "会话刷新失败")
                            3 -> {
                                staleStarted.complete(Unit)
                                staleGate.await()
                                DataJsonResult(
                                    success = true,
                                    code = 200,
                                    data = SocialPageDto(items = listOf(conversationDto().copy(id = "stale-conv")))
                                )
                            }
                            else -> DataJsonResult(
                                success = true,
                                code = 200,
                                data = SocialPageDto(items = listOf(conversationDto().copy(id = "fresh-conv")))
                            )
                        }
                    }
                )
            ),
            socialSessionCoordinator = socialSessionCoordinator,
            realtimeManager = realtimeManager,
            context = context
        ))
        try {
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.firstOrNull()?.id == "conv-1" } }
            }
            val persistentJobs = viewModel.snapshotViewModelJobs()

            // Failed refresh keeps existing conversations and shows error for retry banner.
            viewModel.refresh()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.error != null } }
            }
            assertEquals(listOf("conv-1"), viewModel.state.value.items.map { it.id })
            assertEquals("会话刷新失败", viewModel.state.value.error)

            // Latest request wins over stale in-flight request.
            viewModel.refresh()
            withContext(Dispatchers.Default) { withTimeout(5_000) { staleStarted.await() } }
            viewModel.refresh()
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { !it.isLoading && it.items.firstOrNull()?.id == "fresh-conv" } }
            }
            staleGate.complete(Unit)
            viewModel.awaitViewModelJobsExcept(persistentJobs)
            assertEquals(listOf("fresh-conv"), viewModel.state.value.items.map { it.id })
            assertNull(viewModel.state.value.error)

            // Session change clears conversation list and unread total.
            sessionVersionFlow.value = 2L
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { viewModel.state.first { it.items.isEmpty() } }
            }
            assertEquals(0, viewModel.state.value.unreadTotal)
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    @Test
    fun dmPrivacyRefreshWhileSavingCannotLeaveStaleValueAfterSaveConfirms() = runChatTest {
        val getCalls = AtomicInteger(0)
        val getReturned = CompletableDeferred<Unit>()
        val getGate = CompletableDeferred<Unit>()
        val viewModel = viewModels.track(SocialDmPrivacyViewModel(
            socialRepository = SocialRepository(
                context,
                fakeSocialApi(
                    onGetPrivacy = {
                        val isRefreshDuringSave = getCalls.incrementAndGet() >= 2
                        if (isRefreshDuringSave) getGate.await()
                        DataJsonResult(success = true, code = 200, data = SocialPrivacyDto(dmPolicy = "ALL"))
                            .also { if (isRefreshDuringSave) getReturned.complete(Unit) }
                    },
                    onUpdatePrivacy = { body ->
                        // Save confirms only after a (wrongly started) refresh has returned the old value.
                        withTimeoutOrNull(300) { getReturned.await() }
                        DataJsonResult(success = true, code = 200, data = body)
                    }
                )
            ),
            context = context
        ))
        try {
        viewModel.awaitViewModelIdle()
        assertTrue(viewModel.state.value.isLoaded)

        viewModel.select(DmPolicy.NONE)
        viewModel.save()
        // Refresh pressed while the save is in flight reads the old value ALL.
        viewModel.refresh()
        getGate.complete(Unit)
        viewModel.awaitViewModelIdle()

        assertEquals(DmPolicy.NONE, viewModel.state.value.dmPolicy)
        assertFalse(viewModel.state.value.isSaving)
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }

    @Test
    fun dmPrivacyDefaultsNeverSavedAfterFailedLoadAndSaveInvalidatesInFlightQuery() = runChatTest {
        val getCalls = AtomicInteger(0)
        val updateCalls = AtomicInteger(0)
        val staleGetStarted = CompletableDeferred<Unit>()
        val staleGetGate = CompletableDeferred<Unit>()

        val viewModel = viewModels.track(SocialDmPrivacyViewModel(
            socialRepository = SocialRepository(
                context,
                fakeSocialApi(
                    onGetPrivacy = {
                        when (getCalls.incrementAndGet()) {
                            1 -> DataJsonResult(success = false, code = 500, message = "读取失败")
                            2 -> DataJsonResult(success = true, code = 200, data = SocialPrivacyDto(dmPolicy = "FOLLOWING"))
                            else -> {
                                staleGetStarted.complete(Unit)
                                staleGetGate.await()
                                DataJsonResult(success = true, code = 200, data = SocialPrivacyDto(dmPolicy = "ALL"))
                            }
                        }
                    },
                    onUpdatePrivacy = { body ->
                        updateCalls.incrementAndGet()
                        DataJsonResult(success = true, code = 200, data = body)
                    }
                )
            ),
            context = context
        ))
        try {
        viewModel.awaitViewModelIdle()
        assertFalse(viewModel.state.value.isLoaded)

        // Cannot edit or save defaults while unloaded.
        viewModel.select(DmPolicy.NONE)
        viewModel.save()
        viewModel.awaitViewModelIdle()
        assertEquals(0, updateCalls.get())
        assertEquals(DmPolicy.MUTUAL, viewModel.state.value.dmPolicy)

        // Load real setting.
        viewModel.refresh()
        viewModel.awaitViewModelIdle()
        assertTrue(viewModel.state.value.isLoaded)
        assertEquals(DmPolicy.FOLLOWING, viewModel.state.value.dmPolicy)

        // Start an in-flight getPrivacy() that would return ALL, then save NONE -> save invalidates in-flight query!
        viewModel.refresh()
        withContext(Dispatchers.Default) { withTimeout(5_000) { staleGetStarted.await() } }
        viewModel.select(DmPolicy.NONE)
        viewModel.save()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { viewModel.state.first { !it.isSaving && it.dmPolicy == DmPolicy.NONE } }
        }
        staleGetGate.complete(Unit)
        viewModel.awaitViewModelIdle()

        assertEquals(1, updateCalls.get())
        assertEquals(DmPolicy.NONE, viewModel.state.value.dmPolicy)
        } finally {
            viewModel.cancelAndJoinViewModelScope()
        }
    }
}
