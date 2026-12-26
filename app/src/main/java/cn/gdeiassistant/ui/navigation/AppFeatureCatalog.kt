package cn.gdeiassistant.ui.navigation

import androidx.annotation.StringRes
import cn.gdeiassistant.R

enum class AppFeatureGroup(@StringRes val titleRes: Int) {
    STUDY(R.string.home_feature_group_study),
    LIFE(R.string.home_feature_group_life),
    SOCIAL(R.string.home_feature_group_social)
}

data class AppFeature(
    val route: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val group: AppFeatureGroup
)

object AppFeatureCatalog {

    val features: List<AppFeature> = listOf(
        // ── 学业 ──
        AppFeature(Routes.SCHEDULE, R.string.menu_schedule, R.string.feature_schedule_subtitle, AppFeatureGroup.STUDY),
        AppFeature(Routes.GRADE, R.string.menu_grade, R.string.feature_grade_subtitle, AppFeatureGroup.STUDY),
        AppFeature(Routes.CET, R.string.cet_title, R.string.feature_cet_subtitle, AppFeatureGroup.STUDY),
        AppFeature(Routes.GRADUATE_EXAM, R.string.graduate_exam_title, R.string.feature_graduate_exam_subtitle, AppFeatureGroup.STUDY),
        AppFeature(Routes.PE, R.string.pe_title, R.string.feature_pe_subtitle, AppFeatureGroup.STUDY),
        AppFeature(Routes.EVALUATE, R.string.evaluate_title, R.string.feature_evaluate_subtitle, AppFeatureGroup.STUDY),
        AppFeature(Routes.SPARE, R.string.spare_title, R.string.feature_spare_subtitle, AppFeatureGroup.STUDY),
        AppFeature(Routes.LIBRARY, R.string.menu_library, R.string.feature_library_subtitle, AppFeatureGroup.STUDY),
        // ── 生活服务 ──
        AppFeature(Routes.CARD, R.string.menu_card, R.string.feature_card_subtitle, AppFeatureGroup.LIFE),
        AppFeature(Routes.ELECTRICITY_FEES, R.string.electricity_title, R.string.electricity_subtitle_short, AppFeatureGroup.LIFE),
        AppFeature(Routes.YELLOW_PAGE, R.string.yellow_page_title, R.string.yellow_page_subtitle_short, AppFeatureGroup.LIFE),
        AppFeature(Routes.DELIVERY, R.string.delivery_title, R.string.feature_delivery_subtitle, AppFeatureGroup.LIFE),
        AppFeature(Routes.MARKETPLACE, R.string.marketplace_title, R.string.feature_marketplace_subtitle, AppFeatureGroup.LIFE),
        AppFeature(Routes.LOST_FOUND, R.string.lost_found_title, R.string.feature_lost_found_subtitle, AppFeatureGroup.LIFE),
        // ── 校园社交 ──
        AppFeature(Routes.TOPIC, R.string.topic_title, R.string.feature_topic_subtitle, AppFeatureGroup.SOCIAL),
        AppFeature(Routes.EXPRESS, R.string.express_title, R.string.feature_express_subtitle, AppFeatureGroup.SOCIAL),
        AppFeature(Routes.SECRET, R.string.secret_title, R.string.feature_secret_subtitle, AppFeatureGroup.SOCIAL),
        AppFeature(Routes.DATING, R.string.dating_title, R.string.feature_dating_subtitle, AppFeatureGroup.SOCIAL),
        AppFeature(Routes.PHOTOGRAPH, R.string.photograph_title, R.string.feature_photograph_subtitle, AppFeatureGroup.SOCIAL)
    )
}
