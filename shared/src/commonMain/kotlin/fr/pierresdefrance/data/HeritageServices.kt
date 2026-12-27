package fr.pierresdefrance.data

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.*
import kotlin.time.Clock

const val HERITAGE_USER_AGENT = "LesPierresDeFrance/0.3 (https://github.com/Doudouds/le-flaneur-de-France)"

internal interface MetadataStore {
    fun read(namespace: String, key: String): String?
    fun write(namespace: String, key: String, value: String)
}

internal fun io.ktor.client.HttpClientConfig<*>.configureHeritage() {
    expectSuccess = true
    install(HttpTimeout) {
        requestTimeoutMillis = 12_000
        connectTimeoutMillis = 8_000
        socketTimeoutMillis = 8_000
    }
}

@OptIn(kotlin.time.ExperimentalTime::class)
class HeritageServices internal constructor(
    private val client: HttpClient,
    store: MetadataStore,
    now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {
    val addresses = IgnAddressSearch(client)
    val images = ImageResolver(client, MetadataCache(store, "commons-metadata-v1", now))
    val wikipedia = WikipediaDescriptions(client, MetadataCache(store, "wikipedia-descriptions-v1", now))

    fun close() = client.close()
}

internal suspend fun HttpClient.fetchJson(endpoint: String, params: Map<String, String>): JsonObject {
    val response = get(endpoint) {
        header("User-Agent", HERITAGE_USER_AGENT)
        params.forEach { (name, value) -> parameter(name, value) }
    }
    val root = Json.parseToJsonElement(response.bodyAsText()).jsonObject
    check("error" !in root) { "API error" }
    return root
}

internal fun JsonObject.obj(key: String) = get(key) as? JsonObject
internal fun JsonObject.array(key: String) = get(key) as? JsonArray
internal fun JsonObject.text(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()
internal const val WEEK = 604_800_000L

internal class MetadataCache(
    private val store: MetadataStore,
    private val namespace: String,
    private val now: () -> Long
) {
    fun read(key: String): JsonObject {
        val raw = store.read(namespace, key)
        return raw?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }
            ?: JsonObject(emptyMap())
    }

    fun fresh(entry: JsonObject) = (entry.text("expires").toLongOrNull() ?: 0L) > now()

    suspend fun save(key: String, ttl: Long, entry: JsonObject) {
        val value = JsonObject(entry + ("expires" to JsonPrimitive(now() + ttl)))
        currentCoroutineContext().ensureActive()
        store.write(namespace, key, value.toString())
    }
}
