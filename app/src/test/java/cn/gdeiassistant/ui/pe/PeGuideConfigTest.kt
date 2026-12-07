package cn.gdeiassistant.ui.pe

import cn.gdeiassistant.ui.home.HomeFeatureIcons
import cn.gdeiassistant.ui.navigation.AppFeatureCatalog
import cn.gdeiassistant.ui.navigation.AppFeatureGroup
import cn.gdeiassistant.ui.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeGuideConfigTest {

    @Test
    fun externalUrlMatchesWebPeWeChatOAuthDefault() {
        assertEquals(
            "https://open.weixin.qq.com/connect/oauth2/authorize" +
                "?appid=wxa2d196aa4b8a7600" +
                "&redirect_uri=http%3A%2F%2F5itsn.com%2FWeixin%2FOAuth2%2FUserInfoCallback" +
                "&response_type=code" +
                "&scope=snsapi_userinfo" +
                "&state=TestUrlTestResult" +
                "&connect_redirect=1#wechat_redirect",
            PeGuideConfig.EXTERNAL_URL
        )
        assertTrue(PeGuideConfig.EXTERNAL_URL.startsWith("https://open.weixin.qq.com/"))
        assertTrue(PeGuideConfig.EXTERNAL_URL.endsWith("#wechat_redirect"))
    }

    @Test
    fun peEntryIsRegisteredInStudyServiceGroupWithHomeIcon() {
        val feature = AppFeatureCatalog.features.firstOrNull { it.route == Routes.PE }
        assertNotNull("PE entry must be registered in AppFeatureCatalog", feature)
        assertEquals(AppFeatureGroup.SERVICE, feature?.group)
        assertNotNull("PE entry must have a HomeFeatureIcons vector", HomeFeatureIcons.forRoute(Routes.PE))
    }
}
