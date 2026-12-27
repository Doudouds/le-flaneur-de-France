package fr.pierresdefrance.data

import io.ktor.client.HttpClient
import io.ktor.http.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

class WikipediaDescriptions internal constructor(
    private val client: HttpClient,
    private val cache: MetadataCache
) {
    suspend fun resolve(m: MonumentDetail) = lookup(m.wikipediaUrl)

    internal suspend fun lookup(link: String): WikipediaDescription? = withContext(Dispatchers.Default) {
        val url = runCatching { Url(link) }.getOrNull() ?: return@withContext null
        if (url.host != "fr.wikipedia.org" || !url.encodedPath.startsWith("/wiki/")) return@withContext null
        val stored = cache.read(link)
        val previous = stored.text("text").takeIf { it.isNotBlank() }?.let {
            WikipediaDescription(it, stored.text("title"), stored.text("url"), stored.text("revision").toLongOrNull() ?: 0)
        }
        if (cache.fresh(stored)) return@withContext previous
        try {
            val title = url.encodedPath.removePrefix("/wiki/").decodeURLPart().replace('_', ' ')
            val root = client.fetchJson("https://fr.wikipedia.org/w/api.php", mapOf(
                "action" to "query", "format" to "json", "formatversion" to "2", "redirects" to "1",
                "prop" to "extracts|pageprops|info", "inprop" to "url", "exintro" to "1",
                "explaintext" to "1", "titles" to title, "maxlag" to "5"
            ))
            val description = parse(root)
            cache.save(link, WEEK, buildJsonObject {
                description?.let {
                    put("text", it.text)
                    put("title", it.title)
                    put("url", it.url)
                    put("revision", it.revision)
                }
            })
            description
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep the previous introduction during a transient outage.
            cache.save(link, 300_000L, stored)
            previous
        }
    }

    companion object {
        fun parse(json: String) = parse(Json.parseToJsonElement(json).jsonObject)

        private fun parse(root: JsonObject): WikipediaDescription? {
            val page = root.obj("query")?.array("pages")?.singleOrNull() as? JsonObject ?: return null
            if ("missing" in page || page.text("ns") != "0" ||
                page.obj("pageprops")?.containsKey("disambiguation") == true) return null
            val text = page.text("extract").trim()
            val url = page.text("fullurl")
            if (text.isBlank() || !url.startsWith("https://fr.wikipedia.org/wiki/")) return null
            return WikipediaDescription(text, page.text("title"), url, page.text("lastrevid").toLongOrNull() ?: 0)
        }
    }
}
