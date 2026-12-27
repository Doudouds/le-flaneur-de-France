package fr.pierresdefrance.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class HeritageServicesTest {
    private class Store : MetadataStore {
        val entries = mutableMapOf<String, String>()
        override fun read(namespace: String, key: String) = entries["$namespace:$key"]
        override fun write(namespace: String, key: String, value: String) {
            entries["$namespace:$key"] = value
        }
    }

    private val store = Store()
    private var time = 1_000L

    private suspend fun exercise(engine: MockEngine, block: suspend (HeritageServices) -> Unit) {
        val services = HeritageServices(HttpClient(engine) { configureHeritage() }, store) { time }
        try {
            block(services)
        } finally {
            services.close()
            engine.close()
        }
    }

    @Test fun addressSearchMergesTownsAndNeverStoresQueries() = runTest {
        val engine = MockEngine { request ->
            val town = request.url.parameters["type"] == "municipality"
            val label = if (town) "Évry" else "Rue d’Évry"
            respond("""{"features":[{"geometry":{"type":"Point","coordinates":[2,48]},
                "properties":{"label":"$label","type":"street"}}]}""")
        }
        exercise(engine) {
            assertEquals(listOf("Évry", "Rue d’Évry"), it.addresses.search("Évry").map { place -> place.label })
            assertEquals(2, engine.requestHistory.size)
            for (request in engine.requestHistory) {
                assertEquals("data.geopf.fr", request.url.host)
                assertEquals("Évry", request.url.parameters["q"])
                assertEquals(HERITAGE_USER_AGENT, request.headers["User-Agent"])
            }
            assertTrue(store.entries.isEmpty())
        }
    }

    @Test fun municipalityOutageKeepsGeneralResults() = runTest {
        exercise(MockEngine { request ->
            if (request.url.parameters["type"] != null) respond("down", HttpStatusCode.ServiceUnavailable)
            else respond("""{"features":[{"geometry":{"type":"Point","coordinates":[2,48]},
                "properties":{"label":"Rue de Paris"}}]}""")
        }) {
            assertEquals("Rue de Paris", it.addresses.search("Paris").single().label)
        }
    }

    @Test fun wikipediaRetainsStaleTextOnErrorAndRetriesAfterFiveMinutes() = runTest {
        val link = "https://fr.wikipedia.org/wiki/Caf%C3%A9_+_Parc#Histoire"
        val engine = MockEngine {
            if (time == 1_000L) respond("""{"query":{"pages":[{"ns":0,"title":"Café + Parc",
                "extract":"Texte","fullurl":"$link","lastrevid":42}]}}""")
            else respond("""{"error":{"code":"maxlag"}}""")
        }
        exercise(engine) {
            assertNull(it.wikipedia.lookup("https://example.org/wiki/Test"))
            assertTrue(engine.requestHistory.isEmpty())
            val description = assertNotNull(it.wikipedia.lookup(link))
            assertEquals("Café + Parc", engine.requestHistory.single().url.parameters["titles"])
            assertEquals(42L, description.revision)
            assertEquals(description, it.wikipedia.lookup(link))
            assertEquals(1, engine.requestHistory.size)
            time += WEEK
            assertEquals(description, it.wikipedia.lookup(link))
            assertEquals(description, it.wikipedia.lookup(link))
            assertEquals(2, engine.requestHistory.size)
            time += 300_000
            assertEquals(description, it.wikipedia.lookup(link))
            assertEquals(3, engine.requestHistory.size)
        }
    }

    @Test fun commonsChecksReferenceAndRightsBeforeCaching() = runTest {
        val ref = "PA00088801"
        fun page(refs: String, license: String) = """{"revisions":[{"slots":{"main":{"*":"$refs"}}}],
            "imageinfo":[{"mime":"image/jpeg","thumburl":"https://example.org/photo.jpg",
            "extmetadata":{"LicenseShortName":{"value":"$license"},
            "Artist":{"value":"<b>A &amp; B</b>"}}}]}"""
        val engine = MockEngine {
            respond("""{"query":{"pages":{"a":${page("$ref PA00000001", "CC0")},
                "b":${page(ref, "CC BY-NC 4.0")},"c":${page(ref, "CC BY-SA 4.0")}}} }""")
        }
        exercise(engine) {
            val image = assertNotNull(it.images.lookup(ref))
            assertEquals("CC BY-SA 4.0", image.license)
            assertEquals("A & B", image.author)
            assertEquals(image, it.images.lookup(ref))
            assertEquals(1, engine.requestHistory.size)
        }
    }

    @Test fun commonsErrorAndEmptyResultHaveDifferentLifetimes() = runTest {
        val engine = MockEngine {
            if (time == 1_000L) respond("offline", HttpStatusCode.BadGateway) else respond("{}")
        }
        exercise(engine) {
            val ref = "PA00088801"
            assertNull(it.images.lookup(ref))
            time += 3_599_999L
            assertNull(it.images.lookup(ref))
            assertEquals(1, engine.requestHistory.size)
            time++
            assertNull(it.images.lookup(ref))
            time += WEEK - 1
            assertNull(it.images.lookup(ref))
            assertEquals(2, engine.requestHistory.size)
            time++
            assertNull(it.images.lookup(ref))
            assertEquals(3, engine.requestHistory.size)
        }
    }
}
