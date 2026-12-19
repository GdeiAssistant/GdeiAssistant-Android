package cn.gdeiassistant.scheduleimport

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.IOException
import java.io.StringReader

enum class ImportError {
    MALFORMED_JSON, TOO_LARGE, INVALID_ARGUMENT, INVALID_COURSE, INVALID_TIME,
    INVALID_SLOTS, INVALID_CONFIG, INVALID_COMBO, MISSING_BASE, BASE_LOCKED,
    UNKNOWN_METHOD, COMPLETED, BUSY,
}

class ImportFailure(val reason: ImportError) : IllegalArgumentException(reason.name)

internal const val MAX_JSON = 524288
internal fun fail(reason: ImportError): Nothing = throw ImportFailure(reason)

internal fun validate(condition: Boolean, reason: ImportError = ImportError.INVALID_ARGUMENT) {
    if (!condition) fail(reason)
}

// Strict JSON without Gson's implicit string/number coercions or duplicate-key replacement.
internal fun parseJson(text: String): JsonElement = parseBoundedJson(text, MAX_JSON, 65536)

internal fun parseBoundedJson(text: String, maxChars: Int, maxNodes: Int): JsonElement {
    validate(text.length <= maxChars, ImportError.TOO_LARGE)
    val reader = JsonReader(StringReader(text))
    reader.setStrictness(Strictness.STRICT)
    reader.setNestingLimit(16)
    var remaining = maxNodes
    fun read(): JsonElement {
        validate(--remaining >= 0, ImportError.TOO_LARGE)
        return when (reader.peek()) {
            JsonToken.BEGIN_OBJECT -> {
                reader.beginObject()
                val obj = JsonObject()
                while (reader.hasNext()) {
                    val key = reader.nextName()
                    validate(!obj.has(key), ImportError.MALFORMED_JSON)
                    obj.add(key, read())
                }
                reader.endObject()
                obj
            }
            JsonToken.BEGIN_ARRAY -> {
                reader.beginArray()
                val array = JsonArray()
                while (reader.hasNext()) array.add(read())
                reader.endArray()
                array
            }
            JsonToken.STRING -> JsonPrimitive(reader.nextString())
            JsonToken.NUMBER -> JsonPrimitive(reader.nextString().toBigDecimal())
            JsonToken.BOOLEAN -> JsonPrimitive(reader.nextBoolean())
            JsonToken.NULL -> {
                reader.nextNull()
                JsonNull.INSTANCE
            }
            else -> fail(ImportError.MALFORMED_JSON)
        }
    }
    return try {
        val result = read()
        validate(reader.peek() == JsonToken.END_DOCUMENT, ImportError.MALFORMED_JSON)
        result
    } catch (_: IOException) {
        fail(ImportError.MALFORMED_JSON)
    } catch (_: NumberFormatException) {
        fail(ImportError.MALFORMED_JSON)
    }
}

internal fun JsonElement?.obj() = this as? JsonObject ?: fail(ImportError.INVALID_ARGUMENT)

internal fun JsonElement?.array(limit: Int): JsonArray {
    val array = this as? JsonArray ?: fail(ImportError.INVALID_ARGUMENT)
    validate(array.size() <= limit, ImportError.TOO_LARGE)
    return array
}

internal fun JsonElement?.text(limit: Int = 4096): String {
    if (this !is JsonPrimitive || !isString) fail(ImportError.INVALID_ARGUMENT)
    validate(asString.length <= limit, ImportError.TOO_LARGE)
    return asString
}

internal fun JsonElement?.optionalText(): String? = if (this == null || isJsonNull) null else text()

internal fun JsonElement?.integer(): Int {
    if (this !is JsonPrimitive || !isNumber) fail(ImportError.INVALID_ARGUMENT)
    return asString.toIntOrNull() ?: fail(ImportError.INVALID_ARGUMENT)
}
