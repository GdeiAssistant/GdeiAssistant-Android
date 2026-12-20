package cn.gdeiassistant.data

import android.content.Context
import cn.gdeiassistant.model.SessionSchool
import cn.gdeiassistant.util.TokenUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

@Singleton
class SessionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val accessTokenRef = AtomicReference(TokenUtils.GetUserAccessToken(context))
    private val usernameRef = AtomicReference(resolveUsername(accessTokenRef.get(), null))
    private val activeSchool = MutableStateFlow(
        accessTokenRef.get()?.takeIf(String::isNotBlank)?.let {
            TokenUtils.GetSessionSchool(context) ?: SessionSchool()
        }
    )
    val school = activeSchool.asStateFlow()

    fun currentSchool(): SessionSchool? = activeSchool.value

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()
    private val cookieLock = Any()

    val cookieJar: CookieJar by lazy {
        object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                synchronized(cookieLock) {
                    val storedCookies = cookieStore[url.host]?.toMutableList() ?: mutableListOf()
                    cookies.forEach { cookie ->
                        storedCookies.removeAll {
                            it.name == cookie.name &&
                                it.domain == cookie.domain &&
                                it.path == cookie.path
                        }
                        if (cookie.expiresAt >= System.currentTimeMillis()) {
                            storedCookies += cookie
                        }
                    }
                    if (storedCookies.isEmpty()) {
                        cookieStore.remove(url.host)
                    } else {
                        cookieStore[url.host] = storedCookies
                    }
                }
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                synchronized(cookieLock) {
                    val now = System.currentTimeMillis()
                    val storedCookies = cookieStore[url.host].orEmpty()
                    // Only expiry removes stored cookies; path/Secure matching is request-specific.
                    val validCookies = storedCookies.filter { cookie ->
                        cookie.expiresAt >= now
                    }
                    if (validCookies.size != storedCookies.size) {
                        if (validCookies.isEmpty()) {
                            cookieStore.remove(url.host)
                        } else {
                            cookieStore[url.host] = validCookies.toMutableList()
                        }
                    }
                    return validCookies.filter { it.matches(url) }
                }
            }
        }
    }

    fun hasActiveSession(): Boolean = !currentToken().isNullOrBlank()

    fun currentToken(): String? {
        return accessTokenRef.get()
            ?.takeIf(String::isNotBlank)
            ?: TokenUtils.GetUserAccessToken(context)?.also(accessTokenRef::set)
    }

    fun currentUsername(): String? {
        return usernameRef.get()
            ?.takeIf(String::isNotBlank)
            ?: resolveUsername(currentToken(), null)?.also(usernameRef::set)
    }

    @Synchronized
    fun saveToken(accessToken: String, username: String? = null, school: SessionSchool = SessionSchool()) {
        TokenUtils.SaveUserToken(accessToken, context, school)
        accessTokenRef.set(accessToken)
        val principal = if (school.isDefault) username else TokenUtils.GetAccessTokenUsername(accessToken) ?: username
        usernameRef.set(resolveUsername(accessToken, principal))
        activeSchool.value = school
    }

    @Synchronized
    fun clearTokens() {
        TokenUtils.ClearUserToken(context)
        accessTokenRef.set(null)
        usernameRef.set(null)
        activeSchool.value = null
        clearCookies()
    }

    @Synchronized
    fun clearTokensIfCurrent(requestToken: String?): Boolean {
        if (requestToken.isNullOrBlank() || requestToken != currentToken()) return false
        clearTokens()
        return true
    }

    fun clearCookies() {
        synchronized(cookieLock) {
            cookieStore.clear()
        }
    }

    private fun resolveUsername(accessToken: String?, username: String?): String? {
        return username?.trim()?.takeIf(String::isNotBlank)
            ?: TokenUtils.GetAccessTokenUsername(accessToken)
    }
}
