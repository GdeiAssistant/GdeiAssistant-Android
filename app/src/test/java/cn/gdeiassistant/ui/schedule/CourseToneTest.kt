package cn.gdeiassistant.ui.schedule

import cn.gdeiassistant.model.Schedule
import org.junit.Assert.assertEquals
import org.junit.Test

class CourseToneTest {

    @Test
    fun aCourseKeepsOneColourAndColoursRepeatAfterEight() {
        val names = (1..9).map { "课程$it" }
        val courses = names.mapIndexed { index, name -> Schedule(scheduleName = name, column = index % 7, row = index) } +
            Schedule(scheduleName = "课程1", column = 6, row = 9)

        val tones = courseToneIndexes(courses)

        assertEquals(names.toSet(), tones.keys)
        assertEquals(8, tones.values.toSet().size)
        assertEquals(0, tones["课程1"])
    }
}
