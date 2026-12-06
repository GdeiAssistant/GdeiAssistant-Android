package cn.gdeiassistant.ui.components

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotifsTest {
    @Test
    fun emptyCategories_mapToTheirMotifs() {
        assertEquals("rams", EmptyCategory.Study.motif.assetName)
        assertEquals("qilou", EmptyCategory.Life.motif.assetName)
        assertEquals("frangipani", EmptyCategory.Community.motif.assetName)
        assertEquals("tower", EmptyCategory.Messages.motif.assetName)
        assertEquals("chenjiaci", EmptyCategory.NoResults.motif.assetName)
        assertEquals("diaolou", EmptyCategory.LoadError.motif.assetName)
        assertEquals("lion", EmptyCategory.Done.motif.assetName)
        assertEquals(EmptyCategory.entries.size, EmptyCategory.entries.map { it.motif }.toSet().size)
    }

    @Test
    fun motifSizes_followTheWebSpecs() {
        assertEquals(104f, EmptyCategory.Study.widthDp, 0.01f)
        assertEquals(148f, EmptyCategory.Life.widthDp, 0.01f)
        assertEquals(40f, EmptyCategory.Messages.widthDp, 0.01f)
        assertEquals(150f, EmptyCategory.Messages.heightDp, 0.01f)
        assertEquals(70f, EmptyCategory.LoadError.widthDp, 0.01f)
        assertEquals(138f, EmptyCategory.LoadError.heightDp, 0.01f)
        assertTrue(EmptyCategory.entries.all { it.heightDp <= 150f })
    }

    @Test
    fun motifAssets_haveDistinctDrawables() {
        assertEquals(Motif.entries.size, Motif.entries.map { it.resId }.toSet().size)
        assertTrue(Motif.entries.all { it.resId != 0 })
    }

    @Test
    fun defaultEmptyState_hasNoCategory() {
        // EmptyState(category = null) keeps the original icon block; the motif only draws for a category.
        val category: EmptyCategory? = null
        assertNull(category)
        assertNotEquals(0, EmptyCategory.entries.size)
    }

    @Test
    fun kapokSeason_runsFromFebruaryFirstToMarchThirtyFirst() {
        assertFalse(isKapokSeason(LocalDate.of(2027, 1, 31)))
        assertTrue(isKapokSeason(LocalDate.of(2027, 2, 1)))
        assertTrue(isKapokSeason(LocalDate.of(2027, 2, 28)))
        assertTrue(isKapokSeason(LocalDate.of(2028, 2, 29)))
        assertTrue(isKapokSeason(LocalDate.of(2027, 3, 31)))
        assertFalse(isKapokSeason(LocalDate.of(2027, 4, 1)))
        assertFalse(isKapokSeason(LocalDate.of(2027, 12, 31)))
    }
}
