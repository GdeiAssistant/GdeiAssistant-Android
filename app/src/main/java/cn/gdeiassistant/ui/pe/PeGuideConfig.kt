package cn.gdeiassistant.ui.pe

/**
 * Single configuration constant for the school's external PE fitness-test system URL
 * (matches `VITE_PE_EXTERNAL_URL` default in `GdeiAssistant/frontend/src/views/pe/PeIndex.vue`).
 */
object PeGuideConfig {
    const val EXTERNAL_URL: String =
        "https://open.weixin.qq.com/connect/oauth2/authorize" +
            "?appid=wxa2d196aa4b8a7600" +
            "&redirect_uri=http%3A%2F%2F5itsn.com%2FWeixin%2FOAuth2%2FUserInfoCallback" +
            "&response_type=code" +
            "&scope=snsapi_userinfo" +
            "&state=TestUrlTestResult" +
            "&connect_redirect=1#wechat_redirect"
}
