package fr.pierresdefrance.data

import com.mohamedrejeb.ksoup.entities.KsoupEntities
import io.ktor.client.HttpClient
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

class ImageResolver internal constructor(
    private val client: HttpClient,
    private val cache: MetadataCache
) {
    suspend fun resolve(m: MonumentDetail): HeritageImage? {
        if (m.imageUrl.isNotBlank() && m.imageLicense.isNotBlank()) {
            return HeritageImage(m.imageUrl, m.imagePageUrl, m.imageAuthor, m.imageLicense, m.imageLicenseUrl)
        }
        return lookup(m.reference)
    }

    internal suspend fun lookup(reference: String): HeritageImage? = withContext(Dispatchers.Default) {
        val stored = cache.read(reference)
        if (cache.fresh(stored)) return@withContext stored.text("url").takeIf { it.isNotBlank() }?.let {
            HeritageImage(it, stored.text("page"), stored.text("author"), stored.text("license"), stored.text("licenseUrl"))
        }
        val params=mapOf("action" to "query","format" to "json","generator" to "search",
            "gsrsearch" to "insource:\"$reference\"","gsrnamespace" to "6","gsrlimit" to "3",
            "prop" to "imageinfo|revisions","iiprop" to "url|mime|extmetadata","iiurlwidth" to "900",
            "rvprop" to "content","rvslots" to "main")
        val result = try {
            parse(client.fetchJson("https://commons.wikimedia.org/w/api.php", params), reference)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            cache.save(reference, 3_600_000L, JsonObject(emptyMap()))
            return@withContext null
        }
        cache.save(reference, WEEK, buildJsonObject {
            result?.let {
                put("url", it.url)
                put("page", it.page)
                put("author", it.author)
                put("license", it.license)
                put("licenseUrl", it.licenseUrl)
            }
        })
        result
    }

    private fun parse(root: JsonObject, reference: String): HeritageImage? {
        val pages = root.obj("query")?.obj("pages") ?: return null
        for (item in pages.values) {
            val page = item as? JsonObject ?: continue
            val revision = page.array("revisions")?.firstOrNull() as? JsonObject ?: continue
            val content = revision.obj("slots")?.obj("main")?.text("*") ?: continue
            val refs = Regex("PA[0-9AB]{8}").findAll(content).map { it.value }.toSet()
            if (refs != setOf(reference)) continue
            val info = page.array("imageinfo")?.firstOrNull() as? JsonObject ?: continue
            if (info.text("mime") !in setOf("image/jpeg", "image/png", "image/webp")) continue
            val metadata = info.obj("extmetadata") ?: continue
            fun value(key: String): String {
                val html = metadata.obj(key)?.text("value").orEmpty()
                return KsoupEntities.decodeHtml(html.replace(Regex("<[^>]*>"), "")).trim()
            }
            val license = value("LicenseShortName")
            val lower = license.lowercase()
            if (listOf("nc", "nd", "fair use", "gfdl", "copyright").any { it in lower }) continue
            if ("cc0" !in lower && "public domain" !in lower &&
                !Regex("cc[- ]by(?:[- ]sa)? [1-4]\\.0").containsMatchIn(lower)) continue
            val url = info.text("thumburl")
            if (!url.startsWith("https://")) continue
            return HeritageImage(url, info.text("descriptionurl"), value("Artist").ifBlank { value("Credit") },
                license, value("LicenseUrl"))
        }
        return null
    }
}
