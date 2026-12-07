package cn.gdeiassistant.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AllInbox
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.ui.graphics.vector.ImageVector
import cn.gdeiassistant.R

enum class AppFeatureGroup(
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int
) {
    STUDY(
        titleRes = R.string.home_feature_group_study,
        subtitleRes = R.string.home_feature_group_study_subtitle
    ),
    LIFE(
        titleRes = R.string.home_feature_group_life,
        subtitleRes = R.string.home_feature_group_life_subtitle
    ),
    SOCIAL(
        titleRes = R.string.home_feature_group_social,
        subtitleRes = R.string.home_feature_group_social_subtitle
    )
}

data class AppFeature(
    val route: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val icon: ImageVector,
    val group: AppFeatureGroup
)

object AppFeatureCatalog {

    val features: List<AppFeature> = listOf(
        // ── 学业 ──
        AppFeature(Routes.SCHEDULE, R.string.menu_schedule, R.string.feature_schedule_subtitle, Icons.Rounded.CalendarMonth, AppFeatureGroup.STUDY),
        AppFeature(Routes.GRADE, R.string.menu_grade, R.string.feature_grade_subtitle, Icons.Rounded.School, AppFeatureGroup.STUDY),
        AppFeature(Routes.CET, R.string.cet_title, R.string.feature_cet_subtitle, Icons.Rounded.Quiz, AppFeatureGroup.STUDY),
        AppFeature(Routes.GRADUATE_EXAM, R.string.graduate_exam_title, R.string.feature_graduate_exam_subtitle, Icons.AutoMirrored.Rounded.MenuBook, AppFeatureGroup.STUDY),
        AppFeature(Routes.PE, R.string.pe_title, R.string.feature_pe_subtitle, Icons.Rounded.FitnessCenter, AppFeatureGroup.STUDY),
        AppFeature(Routes.EVALUATE, R.string.evaluate_title, R.string.feature_evaluate_subtitle, Icons.Rounded.Star, AppFeatureGroup.STUDY),
        AppFeature(Routes.SPARE, R.string.spare_title, R.string.feature_spare_subtitle, Icons.Rounded.EventSeat, AppFeatureGroup.STUDY),
        AppFeature(Routes.LIBRARY, R.string.menu_library, R.string.feature_library_subtitle, Icons.Rounded.AutoStories, AppFeatureGroup.STUDY),
        // ── 生活服务 ──
        AppFeature(Routes.CARD, R.string.menu_card, R.string.feature_card_subtitle, Icons.Rounded.CreditCard, AppFeatureGroup.LIFE),
        AppFeature(Routes.DATA_CENTER, R.string.data_center_title, R.string.feature_data_center_subtitle, Icons.Rounded.Bolt, AppFeatureGroup.LIFE),
        AppFeature(Routes.YELLOW_PAGE, R.string.yellow_page_title, R.string.yellow_page_subtitle_short, Icons.Rounded.Phone, AppFeatureGroup.LIFE),
        AppFeature(Routes.DELIVERY, R.string.delivery_title, R.string.feature_delivery_subtitle, Icons.Rounded.LocalShipping, AppFeatureGroup.LIFE),
        AppFeature(Routes.MARKETPLACE, R.string.marketplace_title, R.string.feature_marketplace_subtitle, Icons.Rounded.Storefront, AppFeatureGroup.LIFE),
        AppFeature(Routes.LOST_FOUND, R.string.lost_found_title, R.string.feature_lost_found_subtitle, Icons.Rounded.FindInPage, AppFeatureGroup.LIFE),
        // ── 校园社交 ──
        AppFeature(Routes.TOPIC, R.string.topic_title, R.string.feature_topic_subtitle, Icons.Rounded.Tag, AppFeatureGroup.SOCIAL),
        AppFeature(Routes.EXPRESS, R.string.express_title, R.string.feature_express_subtitle, Icons.Rounded.AllInbox, AppFeatureGroup.SOCIAL),
        AppFeature(Routes.SECRET, R.string.secret_title, R.string.feature_secret_subtitle, Icons.Rounded.Campaign, AppFeatureGroup.SOCIAL),
        AppFeature(Routes.DATING, R.string.dating_title, R.string.feature_dating_subtitle, Icons.Rounded.People, AppFeatureGroup.SOCIAL),
        AppFeature(Routes.PHOTOGRAPH, R.string.photograph_title, R.string.feature_photograph_subtitle, Icons.Rounded.PhotoCamera, AppFeatureGroup.SOCIAL)
    )

    val highlightedFeatures: List<AppFeature>
        get() = features.take(4)

    fun featuresFor(group: AppFeatureGroup): List<AppFeature> {
        return features.filter { it.group == group }
    }
}
