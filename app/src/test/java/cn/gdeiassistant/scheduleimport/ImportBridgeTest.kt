package cn.gdeiassistant.scheduleimport

import com.google.gson.JsonArray
import com.google.gson.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportBridgeTest {
    private class Ui : ImportUi {
        var message = ""
        var confirmed = true
        var input: String? = "value"
        var choice: Int? = 0
        var validatorName: String? = null
        var buttons: List<String?> = emptyList()
        var delayed = false
        var pending: ((Boolean) -> Unit)? = null

        override fun toast(message: String) {
            this.message = message
        }

        override fun alert(title: String, content: String, confirmText: String?, cancelText: String?, answer: (Boolean) -> Unit) {
            assertEquals(listOf("Title", "Body"), listOf(title, content))
            buttons = listOf(confirmText, cancelText)
            if (delayed) pending = answer else answer(confirmed)
        }

        override fun prompt(title: String, tip: String, defaultText: String, validator: String?, answer: (String?) -> Unit) {
            assertEquals(listOf("Title", "Hint", "Default"), listOf(title, tip, defaultText))
            validatorName = validator
            answer(input)
        }

        override fun select(title: String, items: List<String>, selected: Int, answer: (Int?) -> Unit) {
            assertEquals("Title", title)
            assertEquals(listOf("A", "B"), items)
            assertTrue(selected == -1 || selected == 1)
            answer(choice)
        }
    }

    private val ui = Ui()
    private val completed = mutableListOf<ImportSession>()
    private val bridge = ImportBridge(ui) { completed.add(it) }
    private val alert = """["Title","Body","OK"]"""
    private val prompt = """["Title","Hint","Default","check"]"""
    private val selection = """["Title","[\"A\",\"B\"]",-1]"""

    private fun call(name: String, args: String = "[]", core: ImportBridge = bridge): BridgeReply {
        val results = mutableListOf<BridgeReply>()
        core.call(name, args, 17) { results.add(it) }
        return results.single().also { assertEquals(17, it.id) }
    }

    private fun payload(data: String) = JsonArray().apply { add(data) }.toString()

    @Test
    fun bothAliasesDriveEveryMethodAndCompleteOnce() {
        for (prefix in listOf("window.shiguang", "Android")) {
            val core = ImportBridge(ui) { completed.add(it) }
            val sync = prefix + "Bridge."
            val async = prefix + "BridgePromise."
            ui.message = ""
            assertNull(call(sync + "showToast", """["Hi"]""", core).error)
            assertEquals("Hi", ui.message)
            assertTrue(call(async + "showAlert", alert, core).value.asBoolean)
            assertEquals("value", call(async + "showPrompt", prompt, core).value.asString)
            assertEquals("check", ui.validatorName)
            assertEquals(0, call(async + "showSingleSelection", selection, core).value.asInt)
            for ((name, data) in listOf(
                "saveImportedCourses" to "[$COURSE]", "saveCourseConfig" to "{}",
                "savePresetTimeSlots" to "[$SLOT]", "saveComboSchedule" to COMBO,
            )) assertEquals(BridgeReply(17, JsonPrimitive(true)), call(async + name, payload(data), core))
            assertFalse(core.session.completed)
            assertNull(call(sync + "notifyTaskCompletion", core = core).error)
            val result = completed.last()
            assertTrue(result.completed)
            assertEquals("Math", result.courses.single().name)
            assertEquals(20, result.config?.semesterTotalWeeks)
            assertEquals(result.timeSlots, result.comboSchedule?.publicSchedules?.single()?.timeSlots)
            assertEquals(ImportError.COMPLETED, call(sync + "notifyTaskCompletion", core = core).error)
            assertEquals(ImportError.COMPLETED, call(async + "saveImportedCourses", payload("[]"), core).error)
            assertEquals(result, core.session)
        }
        assertEquals(2, completed.size)
    }

    @Test
    fun acceptsWarehouseDialogVariants() {
        assertTrue(call("showAlert", """["Title","Body"]""").value.asBoolean)
        assertEquals(listOf(null, null), ui.buttons)
        assertTrue(call("showAlert", """["Title","Body","OK","Cancel"]""").value.asBoolean)
        assertEquals(listOf("OK", "Cancel"), ui.buttons)
        assertEquals(0, call("showSingleSelection", selection.replace(",-1", "")).value.asInt)
    }

    @Test
    fun cancellationsResolveAndInvalidAnswersReject() {
        ui.confirmed = false
        ui.input = null
        ui.choice = null
        assertFalse(call("showAlert", alert).value.asBoolean)
        assertEquals(BridgeReply(17), call("showPrompt", """["Title","Hint","Default",null]"""))
        assertNull(ui.validatorName)
        assertEquals(BridgeReply(17), call("showSingleSelection", selection.replace("-1", "1")))
        ui.choice = 2
        assertEquals(ImportError.INVALID_ARGUMENT, call("showSingleSelection", selection).error)
        ui.input = "x".repeat(4097)
        assertEquals(ImportError.TOO_LARGE, call("showPrompt", prompt).error)
    }

    @Test
    fun deferredDialogRepliesExactlyOnceAndBlocksCompletion() {
        ui.delayed = true
        val replies = mutableListOf<BridgeReply>()
        bridge.call("showAlert", alert, 42) { replies.add(it) }
        assertTrue(replies.isEmpty())
        assertEquals(ImportError.BUSY, call("notifyTaskCompletion").error)
        assertEquals(ImportError.BUSY, call("showPrompt", prompt).error)
        ui.pending!!.invoke(true)
        ui.pending!!.invoke(false)
        assertEquals(listOf(BridgeReply(42, JsonPrimitive(true))), replies)
        assertNull(call("notifyTaskCompletion").error)
    }

    @Test
    fun rejectsUnknownMethodsWrongArgumentsAndMalformedCalls() {
        for (method in listOf("unknown", "AndroidBridge.showPrompt", "other.showToast", "shiguangBridgePromise.showToast")) {
            assertEquals(ImportError.UNKNOWN_METHOD, call(method).error)
        }
        assertEquals(ImportError.MALFORMED_JSON, call("showToast", "[").error)
        assertEquals(ImportError.TOO_LARGE, call("showToast", " ".repeat(MAX_JSON + 1)).error)
        assertEquals(ImportError.INVALID_ARGUMENT, call("notifyTaskCompletion", "[1]").error)
        assertEquals(ImportError.INVALID_ARGUMENT, call("showToast", "[null]").error)
        assertEquals(ImportError.INVALID_ARGUMENT, call("showAlert", "[1,2]").error)
        assertEquals(ImportError.INVALID_ARGUMENT, call("saveCourseConfig", "[{}]").error)
        assertEquals(ImportError.MALFORMED_JSON, call("saveCourseConfig", payload("{")).error)
        for (bad in listOf(selection.replace("-1", "2"), selection.replace("-1", "-2"),
            """["Title","[]",-1]""", """["Title","[1]",0]""", """["Title",[],0]""", """["Title","{",0]""")) {
            assertTrue(call("showSingleSelection", bad).error != null)
        }
        val many = JsonArray().apply { repeat(257) { add("item") } }
        val args = JsonArray().apply { add("Title"); add(many.toString()); add(-1) }
        assertEquals(ImportError.TOO_LARGE, call("showSingleSelection", args.toString()).error)
        assertEquals(ImportSession(), bridge.session)
    }

    @Test
    fun invalidBatchesDoNotMutateSessionOrLockBase() {
        assertEquals(ImportError.MISSING_BASE, call("saveComboSchedule", payload(COMBO)).error)
        assertNull(call("saveImportedCourses", payload("[$COURSE]")).error)
        assertNull(call("savePresetTimeSlots", payload("[$SLOT]")).error)
        assertNull(call("saveCourseConfig", payload("""{"semesterTotalWeeks":18}""")).error)
        val before = bridge.session
        for ((name, data) in listOf(
            "saveImportedCourses" to "[$COURSE,$COURSE,{}]",
            "savePresetTimeSlots" to "[$SLOT,$SECOND,{}]",
            "saveCourseConfig" to """{"semesterTotalWeeks":10,"firstDayOfWeek":9}""",
            "saveComboSchedule" to """{"publicSchedules":[$TEMPLATE,{}]}""",
        )) {
            assertTrue(call(name, payload(data)).error != null)
            assertEquals(before, bridge.session)
        }
        assertNull(call("savePresetTimeSlots", payload("[$SLOT,$SECOND]")).error)
        assertNull(call("saveComboSchedule", payload(COMBO)).error)
        val locked = bridge.session
        assertEquals(ImportError.BASE_LOCKED, call("savePresetTimeSlots", payload("[$SLOT]")).error)
        assertEquals(locked, bridge.session)
    }
}
