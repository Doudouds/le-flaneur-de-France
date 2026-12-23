package fr.pierresdefrance.data

import fr.pierresdefrance.domain.Position
import fr.pierresdefrance.domain.AddressSuggestions
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Debounced address suggestions: no GPS is sent, no address history is stored. */
class IgnAddressSearch: AddressSearch {
    private val client=OkHttpClient.Builder().callTimeout(12,TimeUnit.SECONDS).build()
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
    private suspend fun request(query: String,type: String?=null): List<AddressPlace> = withContext(Dispatchers.IO) {
        val url="https://data.geopf.fr/geocodage/search".toHttpUrl().newBuilder()
            .addQueryParameter("q",query.trim()).addQueryParameter("index","address")
            .addQueryParameter("limit",AddressSuggestions.LIMIT.toString()).addQueryParameter("autocomplete","1")
            .apply { if(type!=null) addQueryParameter("type",type) }.build()
        val call=client.newCall(Request.Builder().url(url).header("User-Agent",HERITAGE_USER_AGENT).build())
        val body=suspendCancellableCoroutine<String> { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object: Callback {
                override fun onFailure(call: Call,e: IOException) {
                    if(continuation.isActive) continuation.resumeWithException(e)
                }
                override fun onResponse(call: Call,response: Response) {
                    response.use {
                        try {
                            if(!it.isSuccessful) throw IOException("Geocoder HTTP ${it.code}")
                            val text=it.body?.string() ?: throw IOException("Empty geocoder response")
                            if(continuation.isActive) continuation.resume(text)
                        } catch(e: Exception) { if(continuation.isActive) continuation.resumeWithException(e) }
                    }
                }
            })
        }
        parse(body)
    }
    companion object {
        fun parse(json: String): List<AddressPlace> {
            val features=JSONObject(json).getJSONArray("features")
            val places = (0 until features.length()).mapNotNull { index ->
                val feature=features.optJSONObject(index) ?: return@mapNotNull null
                val geometry=feature.optJSONObject("geometry") ?: return@mapNotNull null
                if(geometry.optString("type")!="Point") return@mapNotNull null
                val coords=geometry.optJSONArray("coordinates") ?: return@mapNotNull null
                val lon=coords.optDouble(0); val lat=coords.optDouble(1)
                if(!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
                val properties=feature.optJSONObject("properties") ?: return@mapNotNull null
                val label=properties.optString("label").trim()
                if(label.isBlank()) return@mapNotNull null
                AddressPlace(label,properties.optString("context"),Position(lat,lon),properties.optString("type"))
            }
            return AddressSuggestions.merge(places)
        }
    }
}
