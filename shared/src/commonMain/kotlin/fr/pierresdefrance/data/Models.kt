package fr.pierresdefrance.data

import fr.pierresdefrance.domain.Bounds
import fr.pierresdefrance.domain.Position

data class MonumentMapItem(val id: Long,val latitude: Double,val longitude: Double,val importance: Int,val count: Int=1,val visualLevel: Int=1)
data class MonumentRow(val id: Long,val name: String,val commune: String,val department: String,val level: Int,val distance: Double?=null)
data class Nearby(val origin: Position,val radius: Double,val count: Int,val rows: List<MonumentRow>,val computedAt: Long)
data class MapResult(val bounds: Bounds,val level: Int,val aggregated: Boolean,val items: List<MonumentMapItem>)
data class MapChoice(val id: Long,val name: String,val commune: String,val address: String,val reference: String)

data class DiscoveryRegion(val code: String, val name: String)

data class HeritageImage(val url: String,val page: String,val author: String,val license: String,val licenseUrl: String)

data class WikipediaDescription(val text: String,val title: String,val url: String,val revision: Long) {
    val source: String get()="Wikipédia — « $title » — contributeurs, CC BY-SA 4.0"+
        if(revision>0) " — version $revision" else ""
}

data class AddressPlace(val label: String,val context: String,val position: Position,val type: String) {
    val zoom: Double get()=if(type=="municipality") 12.5 else 15.5
}

fun interface AddressSearch { suspend fun search(query: String): List<AddressPlace> }
