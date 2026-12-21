package cn.gdeiassistant.data

import android.content.Context
import cn.gdeiassistant.R
import cn.gdeiassistant.model.CampusCredentialConsentMetadata
import cn.gdeiassistant.model.LoginRequest
import cn.gdeiassistant.model.LoginSchool
import cn.gdeiassistant.model.SessionSchool
import cn.gdeiassistant.model.UserLoginResult
import cn.gdeiassistant.model.normalizeSchools
import cn.gdeiassistant.network.api.AuthApi
import cn.gdeiassistant.network.safeApiCall
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 登录认证仓库：调用 AuthApi，持久化 Token。
 */
@Singleton
class AuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authApi: AuthApi,
    private val sessionManager: SessionManager
) {

    suspend fun schools(): List<LoginSchool> = withContext(Dispatchers.IO) {
        normalizeSchools(safeApiCall { authApi.schools() }.getOrNull().orEmpty())
    }

    suspend fun login(
        username: String,
        password: String,
        consentMetadata: CampusCredentialConsentMetadata? = null,
        school: SessionSchool = SessionSchool()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        safeApiCall {
            authApi.login(
                LoginRequest(
                    username = username,
                    password = password,
                    campusCredentialConsent = consentMetadata?.let { true },
                    consentScene = consentMetadata?.scene,
                    policyDate = consentMetadata?.policyDate,
                    effectiveDate = consentMetadata?.effectiveDate,
                    schoolId = school.id.takeUnless { school.isDefault }
                )
            )
        }.mapCatching { response ->
            val data: UserLoginResult = response
                ?: throw IllegalStateException(context.getString(R.string.service_unavailable))
            val token = data.token
                ?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException(context.getString(R.string.service_unavailable))
            // The JWT contains the backend principal for scoped accounts. Never prefix the login input.
            sessionManager.saveToken(token, username.trim(), school)
            Unit
        }
    }
}
