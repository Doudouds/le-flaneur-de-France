package fr.pierresdefrance.ui

import fr.pierresdefrance.data.*
import fr.pierresdefrance.domain.Position

data class DiscoveryState(
    val loading: Boolean=true,val total: Int=0,val map: MapResult?=null,
    val position: Position?=null,val focus: Position?=null,val focusSerial: Int=0,
    val focusZoom: Double=15.5,val exploration: AddressPlace?=null,val nearbyLoading: Boolean=false,
    val addressQuery: String="",val addressResults: List<AddressPlace> = emptyList(),
    val addressSearching: Boolean=false,val addressMessage: String?=null,
    val nearby: Nearby?=null,val query: String="",val rows: List<MonumentRow> = emptyList(),
    val searching: Boolean=false,val hasMore: Boolean=false,
    val detail: MonumentDetail?=null,val selectedId: Long?=null,val detailLoading: Boolean=false,
    val image: HeritageImage?=null,val locating: Boolean=false,val message: String?=null,
    val fatal: Boolean=false,
    val mapChoices: List<MapChoice> = emptyList(),
    val draw: MonumentDrawState = MonumentDrawState(),
)

sealed interface DrawScope {
    data object France : DrawScope
    data object CurrentRegion : DrawScope
    data class Region(val region: DiscoveryRegion) : DrawScope
}

data class MonumentDrawState(
    val scope: DrawScope = DrawScope.France,
    val regions: List<DiscoveryRegion> = emptyList(),
    val detail: MonumentDetail? = null,
    val image: HeritageImage? = null,
    val loading: Boolean = false,
    val error: String? = null,
)
