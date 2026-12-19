package cn.gdeiassistant.scheduleimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WarehouseYamlTest {
    private fun rows(text: String) = WarehouseYaml(text).rows("adapters")

    @Test
    fun commentsIndentEscapesAndLiteralBlock() {
        val text = """
            # Test
            adapters: # header
            - name: "A \"quoted\" # name" # comment
              category: GENERAL_TOOL
              description: |
                First line
                Second: # literal
            - name: "B"
              description: "line\nnext"
        """.trimIndent()
        assertEquals(listOf(
            mapOf("name" to "A \"quoted\" # name", "category" to "GENERAL_TOOL",
                "description" to "First line\nSecond: # literal\n"),
            mapOf("name" to "B", "description" to "line\nnext"),
        ), rows(text.replace("\n", "\r\n")))
        assertEquals(emptyList<Map<String, String>>(), rows("adapters: []\n  # disabled"))
    }

    @Test
    fun blockEndsAtNextField() {
        val text = "\uFEFF# header\nadapters:\n  - body: |\n      one\n\n        two\n    id: A"
        assertEquals(listOf(mapOf("body" to "one\n\n  two\n", "id" to "A")), rows(text))
    }

    @Test
    fun unsupportedOrAmbiguousYamlIsRejected() {
        for (bad in listOf(
            "schools:\n", "adapters:\n", "adapters: []\n- key: A", "adapters:\n  key: A",
            "adapters:\n- key: []", "adapters:\n- key: A\n  key: B", "adapters:\n- key: \"A\" junk",
            "adapters:\n- key: A\n   name: B", "adapters:\n- key: \"open", "adapters:\n- key: &ref",
            "adapters:\n- key: 'single'", "adapters:\n- key: A # comment", "adapters:\n- key: \"\\x\"",
        )) {
            assertThrows(ImportFailure::class.java) { rows(bad) }
        }
    }
}
