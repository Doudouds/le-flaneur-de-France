package fr.pierresdefrance.domain

import fr.pierresdefrance.data.AddressPlace
import fr.pierresdefrance.data.DiscoveryRegion

object AddressSuggestions {
    const val LIMIT = 5
    const val MAX_LENGTH = 200
    private val townPrefix = Regex("[\\p{L}-]{3,6}")
    private val streetWords = setOf("rue", "avenue", "route", "chemin", "impasse", "place", "quai")

    fun canSearch(query: String) = query.trim().length >= 3

    fun includeTowns(query: String) =
        townPrefix.matches(query.trim()) && query.lowercase() !in streetWords

    fun merge(general: List<AddressPlace>, towns: List<AddressPlace> = emptyList()) =
        (towns.take(2) + general).distinctBy { it.label to it.position }.take(LIMIT)
}

fun drawCandidates(
    regions: Map<DiscoveryRegion, List<String>>,
    regionCode: String?,
    previous: String?
): List<String> {
    val references = if (regionCode == null) regions.values.flatten()
        else regions.entries.firstOrNull { it.key.code == regionCode }?.value.orEmpty()
    return references.filterNot { it == previous }.shuffled()
}

class NearbyFilter(private val origin: Position, private val radius: Double) {
    private val matches = mutableListOf<Pair<Long, Double>>()
    val count get() = matches.size

    fun consider(id: Long, position: Position) {
        val distance = Geo.distance(origin, position)
        if (distance <= radius) matches.add(id to distance)
    }

    fun closest() = matches.sortedWith(
        compareBy<Pair<Long, Double>> { it.second }.thenBy { it.first }
    ).take(200)
}
