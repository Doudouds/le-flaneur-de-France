package fr.pierresdefrance.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import platform.Foundation.NSUserDefaults

private object IosMetadata : MetadataStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    override fun read(namespace: String, key: String) = defaults.stringForKey("$namespace:$key")

    override fun write(namespace: String, key: String, value: String) {
        defaults.setObject(value, forKey = "$namespace:$key")
    }
}

fun iosServices() = HeritageServices(HttpClient(Darwin) { configureHeritage() }, IosMetadata)
