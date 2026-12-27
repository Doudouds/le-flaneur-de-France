package fr.pierresdefrance.data

import fr.pierresdefrance.domain.Bounds
import fr.pierresdefrance.domain.Position

interface MonumentSource {
    suspend fun total(): Int
    suspend fun search(text: String, offset: Int = 0): List<MonumentRow>
    suspend fun detail(id: Long): MonumentDetail?
    suspend fun mapChoices(id: Long): List<MapChoice>
    suspend fun map(bounds: Bounds, zoom: Double): MapResult
    suspend fun nearby(origin: Position, force: Boolean = false): Nearby
}

interface DiscoveryDraws {
    suspend fun regions(): List<DiscoveryRegion>
    suspend fun draw(regionCode: String?, previous: String?): MonumentDetail?
}
