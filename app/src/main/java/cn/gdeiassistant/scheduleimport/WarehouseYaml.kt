package cn.gdeiassistant.scheduleimport

/** A single sequence of flat string maps, matching scripts/schedule_import.py. */
internal class WarehouseYaml(text: String) {
    private val lines = text.trimStart('\uFEFF').lines()
    private var next = 0

    private fun skipComments() {
        while (next < lines.size) {
            val line = lines[next].trimStart()
            if (line.isNotEmpty() && !line.startsWith('#')) break
            next++
        }
    }

    fun rows(root: String): List<Map<String, String>> {
        skipComments()
        validate(next < lines.size)
        val header = lines[next++]
        if (root == "adapters" && header.trim() == "adapters: []") {
            skipComments()
            validate(next == lines.size)
            return emptyList()
        }
        validate(header.substringBefore('#').trim() == "$root:")
        val result = mutableListOf<MutableMap<String, String>>()
        val field = Regex("""( *)(- )?([\p{L}\p{N}_]+): *(.*)""")
        var indent = -1
        while (true) {
            skipComments()
            if (next == lines.size) break
            val match = field.matchEntire(lines[next++]) ?: fail(ImportError.INVALID_ARGUMENT)
            val (spaces, marker, key, raw) = match.destructured
            if (marker.isNotEmpty()) {
                if (indent < 0) indent = spaces.length
                result.add(mutableMapOf())
            }
            validate(indent >= 0 && spaces.length == indent + (if (marker.isEmpty()) 2 else 0))
            validate(key !in result.last())
            result.last()[key] = scalar(raw, indent)
        }
        validate(result.isNotEmpty())
        return result
    }

    private fun scalar(raw: String, indent: Int): String {
        if (raw.startsWith('"')) {
            var i = 1
            while (i < raw.length) {
                when (raw[i++]) {
                    '\\' -> i++
                    '"' -> {
                        val tail = raw.substring(i).trimStart()
                        validate(tail.isEmpty() || tail.startsWith('#'))
                        return parseJson(raw.substring(0, i)).text(MAX_JSON)
                    }
                }
            }
            fail(ImportError.INVALID_ARGUMENT)
        }
        val token = raw.trim()
        if (token != "|") {
            validate(token.matches(Regex("[A-Za-z0-9_-]+")))
            return token
        }
        val start = next
        val prefix = " ".repeat(indent + 3)
        while (next < lines.size && (lines[next].isBlank() || lines[next].startsWith(prefix))) next++
        val block = lines.subList(start, next)
        val width = block.filterNot { it.isBlank() }.minOfOrNull { it.takeWhile { c -> c == ' ' }.length } ?: 0
        return block.joinToString("\n") { it.drop(width) }.trimEnd('\n') + "\n"
    }
}
