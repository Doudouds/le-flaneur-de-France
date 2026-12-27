package fr.pierresdefrance.data

import fr.pierresdefrance.domain.AddressSuggestions
import fr.pierresdefrance.domain.Position
import io.ktor.client.HttpClient
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

/** Only the typed query is sent, without GPS or a persistent search history. */
class IgnAddressSearch internal constructor(private val client: HttpClient) : AddressSearch {
    override suspend fun search(query: String): List<AddressPlace> = coroutineScope {
        // A short place prefix should suggest towns as well as similarly named streets.
        if (AddressSuggestions.includeTowns(query)) {
            val general=async { request(query) }
            val towns=async {
                try { request(query,"municipality") }
                catch(e: CancellationException) { throw e }
                catch(_: Exception) { emptyList() }
            }
            AddressSuggestions.merge(general.await(), towns.await())
        } else request(query)
    }
    private suspend fun request(query: String, type: String? = null) = withContext(Dispatchers.Default) {
        val params = buildMap {
            put("q", query.trim())
            put("index", "address")
            put("limit", AddressSuggestions.LIMIT.toString())
            put("autocomplete", "1")
            if (type != null) put("type", type)
        }
        parse(client.fetchJson("https://data.geopf.fr/geocodage/search", params))
    }

    companion object {
        fun parse(json: String) = parse(Json.parseToJsonElement(json).jsonObject)

        private fun parse(root: JsonObject): List<AddressPlace> {
            val places = root.getValue("features").jsonArray.mapNotNull { item ->
                val feature = item as? JsonObject ?: return@mapNotNull null
                val geometry = feature.obj("geometry") ?: return@mapNotNull null
                if (geometry.text("type") != "Point") return@mapNotNull null
                val coords = geometry.array("coordinates") ?: return@mapNotNull null
                fun coordinate(i: Int) = (coords.getOrNull(i) as? JsonPrimitive)?.doubleOrNull
                val lon = coordinate(0) ?: return@mapNotNull null
                val lat = coordinate(1) ?: return@mapNotNull null
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
                val properties = feature.obj("properties") ?: return@mapNotNull null
                val label = properties.text("label").trim()
                if (label.isBlank()) return@mapNotNull null
                AddressPlace(label, properties.text("context"), Position(lat, lon), properties.text("type"))
            }
            return AddressSuggestions.merge(places)
        }
    }
}
