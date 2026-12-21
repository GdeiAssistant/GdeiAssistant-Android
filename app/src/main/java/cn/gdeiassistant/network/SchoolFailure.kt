package cn.gdeiassistant.network

// Older backends send only a localized message for these two failures.
private val disabledMessages = setOf(
    "该功能未启用", "該功能未啟用", "呢個功能未開放",
    "This feature is not enabled", "この機能は有効になっていません", "이 기능은 아직 활성화되지 않았습니다"
)

internal fun Throwable?.isSchoolFeatureDisabled(): Boolean =
    this is AppException && when (errorCode) {
        "FEATURE_NOT_ENABLED" -> true
        null -> code == -1 && message in disabledMessages
        else -> false
    }

private val unavailableGradeYearMessages = setOf(
    "当前学年暂不可查询", "當前學年暫時無法查詢", "暫時查唔到今個學年嘅成績",
    "Grades are not available for the current academic year",
    "現在の学年の成績はまだ照会できません", "현재 학년의 성적은 아직 조회할 수 없습니다"
)

internal fun Throwable.isCurrentGradeYearUnavailable(): Boolean =
    this is AppException && when (errorCode) {
        "ACADEMIC_YEAR_UNAVAILABLE" -> true
        null -> code == -1 && message in unavailableGradeYearMessages
        else -> false
    }
