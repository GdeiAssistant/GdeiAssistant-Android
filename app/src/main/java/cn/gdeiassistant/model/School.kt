package cn.gdeiassistant.model

/** Wire format. A partial catalogue must never cause a login to target another school. */
data class SchoolDto(
    val id: String? = null,
    val name: String? = null,
    val capabilities: List<String?>? = null,
    val isDefault: Boolean = false,
    val experimental: Boolean = false
)

data class SessionSchool(
    val id: String = DEFAULT_ID,
    val capabilities: Set<String> = emptySet()
) {
    val isDefault get() = id == DEFAULT_ID
    val hasAcademic get() = isDefault || "academic" in capabilities

    companion object {
        const val DEFAULT_ID = "gdei"
    }
}

data class LoginSchool(
    val school: SessionSchool,
    val name: String,
    val experimental: Boolean
)

fun normalizeSchools(rows: List<SchoolDto?>): List<LoginSchool> {
    val schools = rows.mapNotNull { row ->
        if (row == null) return@mapNotNull null
        val id = row.id?.takeIf { it.isNotBlank() && it != "demo" } ?: return@mapNotNull null
        if (row.isDefault != (id == SessionSchool.DEFAULT_ID)) return@mapNotNull null
        LoginSchool(
            SessionSchool(id, row.capabilities.orEmpty().filterNotNull().toSet()),
            row.name?.trim()?.ifEmpty { id } ?: id,
            row.experimental
        )
    }.distinctBy { it.school.id }
    return schools.takeIf { list -> list.any { it.school.isDefault } }.orEmpty()
}
