package cn.gdeiassistant.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Type scale for the home page and the timetable (see docs/design.md).
 *
 * The approved web design uses a closed set of sizes: 13, 15, 16, 18, 20, 22 and 28 (24 on phones).
 * These styles carry only size, weight, line height and tabular numerals; colours always come from
 * [MaterialTheme.colorScheme]. Chinese body copy keeps the design's roughly 1.7 line height.
 */
object HomeScheduleType {
    val sectionLabel = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = TabularNumbers
    )
    val caption = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = TabularNumbers
    )
    val secondary = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = TabularNumbers
    )
    val body = TextStyle(
        fontSize = 16.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.Normal
    )
    val courseName = TextStyle(
        fontSize = 18.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold
    )
    val roomCode = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = TabularNumbers
    )
    val sectionNumber = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = TabularNumbers
    )
    val sectionTitle = TextStyle(
        fontSize = 22.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.SemiBold
    )

    fun homeTitle(compact: Boolean): TextStyle = TextStyle(
        fontSize = if (compact) 24.sp else 28.sp,
        lineHeight = if (compact) 33.sp else 38.sp,
        fontWeight = FontWeight.SemiBold
    )

    /** The English timetable grid uses 14sp so long course names keep their word shape. */
    fun timetableCourseName(english: Boolean): TextStyle = courseName.copy(
        fontSize = if (english) 14.sp else 15.sp,
        lineHeight = if (english) 19.sp else 21.sp
    )
}
