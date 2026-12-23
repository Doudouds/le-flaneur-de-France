package fr.pierresdefrance.domain

internal expect fun decompose(text: String): String

data class CatalogueQuery(val sql: String, val arguments: List<Any>)

object Search {
    const val PAGE_SIZE = 50
    private val marks = Regex("\\p{M}+")
    private val separators = Regex("[^a-z0-9]+")

    fun normalize(text: String): String {
        val folded = text.lowercase().replace("œ", "oe").replace("æ", "ae")
        return decompose(folded).replace(marks, "").replace(separators, " ").trim()
    }

    private fun prefixes(normalized: String) = normalized.split(' ')
        .filter { it.isNotBlank() }.take(12).joinToString(" ") { "$it*" }

    fun match(text: String) = prefixes(normalize(text))

    fun catalogue(text: String, offset: Int = 0): CatalogueQuery {
        val normalized = normalize(text)
        val projection = "SELECT m.id,m.name,m.commune,m.department,m.visualLevel AS level,NULL AS distance"
        val page = "LIMIT $PAGE_SIZE OFFSET ?"
        if (normalized.isEmpty()) return CatalogueQuery(
            "$projection FROM monument_list m ORDER BY m.searchName,m.id $page",
            listOf(offset)
        )
        // Restrict the relevance sort to FTS candidates and bind all user input.
        return CatalogueQuery(
            """$projection FROM monument_fts f JOIN monument_list m ON m.id=f.docid
               WHERE monument_fts MATCH ?
               ORDER BY CASE WHEN m.searchName=? THEN 0 WHEN m.searchName GLOB ? THEN 1 ELSE 2 END,
                        m.globalScore DESC,m.searchName,m.id $page""".trimIndent(),
            listOf(prefixes(normalized), normalized, "$normalized*", offset)
        )
    }
}
