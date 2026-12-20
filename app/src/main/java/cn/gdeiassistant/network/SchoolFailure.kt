package cn.gdeiassistant.network

// LegacyCampus throws the no-argument FeatureNotEnabledException. The handler sends
// HTTP 200, success=false and a localized feature.disabled message with neither code.
// Keep this match narrow. Other uncoded business failures must still be actionable.
private val disabledMessages = setOf(
    "该功能未启用", "該功能未啟用", "呢個功能未開放",
    "This feature is not enabled", "この機能は有効になっていません", "이 기능은 아직 활성화되지 않았습니다"
)

internal fun Throwable?.isSchoolFeatureDisabled(): Boolean =
    this is AppException && code == -1 && errorCode == null && message in disabledMessages

// NotAvailableConditionException uses the same uncoded envelope for grade.currentYearUnavailable.
private val unavailableGradeYearMessages = setOf(
    "当前学年暂不可查询", "當前學年暫時無法查詢", "暫時查唔到今個學年嘅成績",
    "Grades are not available for the current academic year",
    "現在の学年の成績はまだ照会できません", "현재 학년의 성적은 아직 조회할 수 없습니다"
)

internal fun Throwable.isCurrentGradeYearUnavailable(): Boolean =
    this is AppException && code == -1 && errorCode == null && message in unavailableGradeYearMessages
