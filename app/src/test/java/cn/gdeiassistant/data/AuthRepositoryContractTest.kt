package cn.gdeiassistant.data

import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.model.CampusCredentialConsentMetadata
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.LoginRequest
import cn.gdeiassistant.model.UserLoginResult
import cn.gdeiassistant.model.SessionSchool
import cn.gdeiassistant.model.SchoolDto
import com.google.gson.Gson
import cn.gdeiassistant.network.AppException
import cn.gdeiassistant.network.api.AuthApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Contract tests for [AuthRepository]: verifies that the repository correctly maps
 * [AuthApi] responses to [Result] and delegates token persistence to [SessionManager].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthRepositoryContractTest {

    private val testDispatcher = StandardTestDispatcher()
    @get:Rule val mainDispatcher = MainDispatcherRule(testDispatcher)
    private lateinit var authApi: AuthApi
    private lateinit var sessionManager: SessionManager
    private lateinit var authRepository: AuthRepository

    @Before
    fun setUp() {
        authApi = mock()
        sessionManager = mock()
        authRepository = AuthRepository(
            context = mock(),
            authApi = authApi,
            sessionManager = sessionManager
        )
    }

    @Test
    fun loginSuccessTokenIsSavedAndResultIsSuccess() = runTest(testDispatcher) {
        val token = "eyJhbGciOiJIUzI1NiJ9.test.signature"
        whenever(authApi.login(any())).thenReturn(
            DataJsonResult(success = true, code = 200, data = UserLoginResult(token = token))
        )

        val result = authRepository.login("testuser", "password123")

        assertTrue("Expected success result", result.isSuccess)
        verify(sessionManager).saveToken(token, "testuser")
    }

    @Test
    fun loginSuccessTrimsUsernameBeforeSaving() = runTest(testDispatcher) {
        val token = "valid-token"
        whenever(authApi.login(any())).thenReturn(
            DataJsonResult(success = true, code = 200, data = UserLoginResult(token = token))
        )

        authRepository.login("  testuser  ", "password")

        verify(sessionManager).saveToken(token, "testuser")
    }

    @Test
    fun loginServerRejectionReturnsFailureWithBackendMessage() = runTest(testDispatcher) {
        whenever(authApi.login(any())).thenReturn(
            DataJsonResult(
                success = false,
                code = 401,
                message = "用户名或密码错误"
            )
        )

        val result = authRepository.login("testuser", "wrongpassword")

        assertTrue("Expected failure result", result.isFailure)
        val exception = result.exceptionOrNull()
        assertTrue("Exception should be AppException", exception is AppException)
        assertEquals("用户名或密码错误", exception?.message)
    }

    @Test
    fun loginApiCallIncludesUsernameAndPassword() = runTest(testDispatcher) {
        whenever(authApi.login(any())).thenReturn(
            DataJsonResult(success = true, code = 200, data = UserLoginResult(token = "tok"))
        )

        authRepository.login("alice", "s3cret")

        verify(authApi).login(LoginRequest(username = "alice", password = "s3cret"))
    }

    @Test
    fun loginApiCallIncludesConsentMetadataWhenProvided() = runTest(testDispatcher) {
        whenever(authApi.login(any())).thenReturn(
            DataJsonResult(success = true, code = 200, data = UserLoginResult(token = "tok"))
        )

        authRepository.login(
            username = "alice",
            password = "s3cret",
            consentMetadata = CampusCredentialConsentMetadata(
                scene = "LOGIN",
                policyDate = "2026-04-25",
                effectiveDate = "2026-05-11"
            )
        )

        verify(authApi).login(
            eq(
                LoginRequest(
                    username = "alice",
                    password = "s3cret",
                    campusCredentialConsent = true,
                    consentScene = "LOGIN",
                    policyDate = "2026-04-25",
                    effectiveDate = "2026-05-11"
                )
            )
        )
    }

    @Test
    fun optionalCatalogueFailureFallsBackAndDefaultJsonIsUnchanged() = runTest(testDispatcher) {
        whenever(authApi.schools()).thenReturn(
            DataJsonResult(success = false, message = "offline"),
            DataJsonResult(success = true, data = listOf(SchoolDto(id = "gdei", isDefault = true)))
        )
        assertTrue(authRepository.schools().isEmpty())
        assertTrue(authRepository.schools().single().school.isDefault)
        assertEquals("""{"username":"student","password":"pw"}""", Gson().toJson(LoginRequest("student", "pw")))
    }

    @Test
    fun scopesTheRequestButNeverPrefixesTheUsername() = runTest(testDispatcher) {
        val school = SessionSchool("other", setOf("academic"))
        whenever(authApi.login(any())).thenReturn(DataJsonResult(success = true, data = UserLoginResult("token")))
        authRepository.login("student", "pw", school = school)
        verify(authApi).login(LoginRequest("student", "pw", schoolId = "other"))
        verify(sessionManager).saveToken("token", "student", school)
    }
}
