package fr.pierresdefrance.data

import android.content.Context
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp

private class AndroidMetadata(private val context: Context) : MetadataStore {
    private fun prefs(namespace: String) = context.getSharedPreferences(namespace, Context.MODE_PRIVATE)

    override fun read(namespace: String, key: String) = prefs(namespace).getString(key, null)

    override fun write(namespace: String, key: String, value: String) {
        prefs(namespace).edit().putString(key, value).apply()
    }
}

fun androidServices(context: Context) = HeritageServices(
    HttpClient(OkHttp) { configureHeritage() }, AndroidMetadata(context.applicationContext)
)

fun androidServices(context: Context, engine: HttpClientEngine) = HeritageServices(
    HttpClient(engine) { configureHeritage() }, AndroidMetadata(context.applicationContext)
)
