package cn.gdeiassistant.scheduleimport

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonPrimitive

interface ImportUi {
    fun toast(message: String)
    fun alert(title: String, content: String, confirmText: String?, cancelText: String?, answer: (Boolean) -> Unit)
    fun prompt(title: String, tip: String, defaultText: String, validator: String?, answer: (String?) -> Unit)
    fun select(title: String, items: List<String>, selected: Int, answer: (Int?) -> Unit)
}

data class BridgeReply(
    val id: Int,
    val value: JsonElement = JsonNull.INSTANCE,
    val error: ImportError? = null,
)

/** One instance per import attempt. Calls and UI callbacks run on the same thread. */
class ImportBridge(private val ui: ImportUi, private val onComplete: (ImportSession) -> Unit) {
    var session = ImportSession()
        private set
    private var dialogPending = false

    fun call(method: String, argsJson: String, promiseId: Int, reply: (BridgeReply) -> Unit) {
        var settled = false
        fun finish(result: BridgeReply) {
            if (!settled) {
                settled = true
                reply(result)
            }
        }
        try {
            validate(!session.completed, ImportError.COMPLETED)
            validate(method.length <= 64 && promiseId >= 0)
            val qualified = method.removePrefix("window.")
            val name = qualified.substringAfterLast('.')
            val sync = name == "showToast" || name == "notifyTaskCompletion"
            val suffix = if (sync) "Bridge" else "BridgePromise"
            if (qualified != name && qualified != "Android$suffix.$name" && qualified != "shiguang$suffix.$name") {
                fail(ImportError.UNKNOWN_METHOD)
            }
            val args = parseJson(argsJson).array(4)
            if (name == "showToast") {
                validate(args.size() == 1)
                ui.toast(args[0].text())
                finish(BridgeReply(promiseId))
                return
            }
            validate(!dialogPending, ImportError.BUSY)
            when (name) {
                "notifyTaskCompletion" -> {
                    validate(args.size() == 0)
                    session = session.copy(completed = true)
                    onComplete(session)
                    finish(BridgeReply(promiseId))
                }
                "showAlert", "showPrompt", "showSingleSelection" -> {
                    dialogPending = true
                    try {
                        dialog(name, args) { value, error ->
                            if (!settled) {
                                dialogPending = false
                                finish(BridgeReply(promiseId, value, error))
                            }
                        }
                    } catch (e: ImportFailure) {
                        dialogPending = false
                        throw e
                    }
                }
                "saveImportedCourses", "savePresetTimeSlots", "saveCourseConfig", "saveComboSchedule" -> {
                    validate(args.size() == 1)
                    val payload = args[0].text(MAX_JSON)
                    session = save(name, payload)
                    finish(BridgeReply(promiseId, JsonPrimitive(true)))
                }
                else -> fail(ImportError.UNKNOWN_METHOD)
            }
        } catch (e: ImportFailure) {
            finish(BridgeReply(promiseId, error = e.reason))
        }
    }

    private fun save(name: String, payload: String): ImportSession = when (name) {
        "saveImportedCourses" -> session.copy(courses = parseCourses(payload))
        "savePresetTimeSlots" -> {
            validate(session.comboSchedule == null, ImportError.BASE_LOCKED)
            session.copy(timeSlots = parseSlots(payload))
        }
        "saveCourseConfig" -> session.copy(config = parseConfig(payload, session.config))
        "saveComboSchedule" -> session.copy(comboSchedule = parseCombo(payload, session.timeSlots))
        else -> fail(ImportError.UNKNOWN_METHOD)
    }

    private fun dialog(name: String, args: JsonArray, answer: (JsonElement, ImportError?) -> Unit) {
        validate(args.size() >= 2)
        val title = args[0].text()
        when (name) {
            "showAlert" -> {
                val confirm = if (args.size() >= 3) args[2].text() else null
                val cancel = if (args.size() == 4) args[3].text() else null
                ui.alert(title, args[1].text(), confirm, cancel) { answer(JsonPrimitive(it), null) }
            }
            "showPrompt" -> {
                validate(args.size() >= 3)
                val validator = if (args.size() == 4) args[3].optionalText() else null
                ui.prompt(title, args[1].text(), args[2].text(), validator) {
                    when {
                        it == null -> answer(JsonNull.INSTANCE, null)
                        it.length > 4096 -> answer(JsonNull.INSTANCE, ImportError.TOO_LARGE)
                        else -> answer(JsonPrimitive(it), null)
                    }
                }
            }
            "showSingleSelection" -> {
                validate(args.size() <= 3)
                val items = parseJson(args[1].text(MAX_JSON)).array(256).map { it.text() }
                val selected = if (args.size() == 3) args[2].integer() else -1
                validate(items.isNotEmpty() && selected in -1 until items.size)
                ui.select(title, items, selected) {
                    when {
                        it == null -> answer(JsonNull.INSTANCE, null)
                        it !in items.indices -> answer(JsonNull.INSTANCE, ImportError.INVALID_ARGUMENT)
                        else -> answer(JsonPrimitive(it), null)
                    }
                }
            }
        }
    }
}
