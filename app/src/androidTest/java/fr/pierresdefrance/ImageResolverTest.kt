package fr.pierresdefrance

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import fr.pierresdefrance.data.*
import io.ktor.client.engine.mock.*
import io.ktor.client.request.HttpRequestData
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ImageResolverTest {
    @Test fun cancellationStopsTheCallAndDoesNotCacheAMiss() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = context.getSharedPreferences("commons-metadata-v1", Context.MODE_PRIVATE)
        val db = MonumentDatabase.open(context)
        val ref = "PA99999991"
        val started = CompletableDeferred<HttpRequestData>()
        val cancelled = CompletableDeferred<Unit>()
        val lateResponse = CompletableDeferred<String>()
        val engine = MockEngine { request ->
            started.complete(request)
            try {
                respond(lateResponse.await())
            } catch (e: CancellationException) {
                cancelled.complete(Unit)
                throw e
            }
        }
        val services = androidServices(context, engine)
        cache.edit().remove(ref).commit()
        try {
            val repo = MonumentRepository(db)
            val monument = repo.detail(repo.search("PA00088801").single().id)!!
                .copy(reference=ref, imageUrl="", imageLicense="")
            val loading = async { services.images.resolve(monument) }
            val request = withTimeout(5000) { started.await() }
            assertEquals(HERITAGE_USER_AGENT, request.headers["User-Agent"])
            assertEquals("commons.wikimedia.org", request.url.host)
            assertEquals("insource:\"$ref\"", request.url.parameters["gsrsearch"])
            loading.cancelAndJoin()
            withTimeout(5000) { cancelled.await() }
            assertFalse("An abandoned request is not a negative cache entry", cache.contains(ref))
            lateResponse.complete("{}")
            assertFalse(cache.contains(ref))
        } finally {
            services.close()
            engine.close()
            db.close()
            cache.edit().remove(ref).commit()
        }
    }

    @Test fun successfulImageAndEmptySearchAreCached()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val cache=context.getSharedPreferences("commons-metadata-v1",Context.MODE_PRIVATE)
        val db=MonumentDatabase.open(context)
        val refs=listOf("PA99999992","PA99999993")
        for(ref in refs) cache.edit().remove(ref).commit()
        val engine = MockEngine { request ->
            val ref = refs.first()
            respond(if (request.url.parameters["gsrsearch"]?.contains(ref) != true) "{}" else """{"query":{"pages":{"1":{
                    "revisions":[{"slots":{"main":{"*":"{{Mérimée|$ref}}"}}}],
                    "imageinfo":[{"mime":"image/jpeg","thumburl":"https://example.org/thumb.jpg",
                    "descriptionurl":"https://commons.wikimedia.org/wiki/File:Example.jpg",
                    "extmetadata":{"LicenseShortName":{"value":"CC BY-SA 4.0"},
                    "Artist":{"value":"<b>Photographer</b>"},"LicenseUrl":{"value":"https://creativecommons.org/licenses/by-sa/4.0/"}}}]
                }}}}""")
        }
        val services = androidServices(context, engine)
        try {
            val repo=MonumentRepository(db)
            val base=repo.detail(repo.search("PA00088801").single().id)!!.copy(imageUrl="",imageLicense="")
            for ((index, ref) in refs.withIndex()) {
                val monument = base.copy(reference=ref)
                val image = withTimeout(5000) { services.images.resolve(monument) }
                if(index==0) { assertEquals("Photographer",image!!.author); assertEquals("CC BY-SA 4.0",image.license) }
                else assertNull(image)
                assertEquals(image, services.images.resolve(monument))
                assertEquals("The second visit should use the metadata cache", index + 1, engine.requestHistory.size)
            }
        } finally {
            services.close()
            engine.close()
            db.close()
            for(ref in refs) cache.edit().remove(ref).commit()
        }
    }
}
