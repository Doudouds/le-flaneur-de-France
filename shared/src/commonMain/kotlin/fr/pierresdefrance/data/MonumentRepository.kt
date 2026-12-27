package fr.pierresdefrance.data

import androidx.room.RoomRawQuery
import fr.pierresdefrance.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.time.TimeSource

class MonumentRepository(database: MonumentDatabase) : MonumentSource {
    private val dao = database.monuments()
    private val clock = TimeSource.Monotonic.markNow()
    private var mapCache: MapResult? = null
    private var nearbyCache: Nearby? = null

    override suspend fun detail(id: Long) = dao.detail(id)
    override suspend fun mapChoices(id: Long) = dao.mapChoices(id)
    override suspend fun total() = dao.total()

    private fun query(sql: String, args: List<Any>) = RoomRawQuery(sql) { statement ->
        args.forEachIndexed { index, value ->
            val slot = index + 1
            when (value) {
                is String -> statement.bindText(slot, value)
                is Int -> statement.bindLong(slot, value.toLong())
                is Long -> statement.bindLong(slot, value)
                is Double -> statement.bindDouble(slot, value)
                else -> error("Unsupported catalogue parameter at index $slot")
            }
        }
    }

    private fun areaQuery(bounds: Bounds, columns: String, limit: String = ""): RoomRawQuery {
        val parts = bounds.parts()
        val where = parts.joinToString(" OR ") {
            "(latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ?)"
        }
        return query("SELECT $columns FROM monuments WHERE ($where) $limit",
            parts.flatMap { listOf(it.south, it.north, it.west, it.east) })
    }

    override suspend fun map(bounds: Bounds, zoom: Double): MapResult = withContext(Dispatchers.Default) {
        val level = (floor(zoom).toInt() + 3).coerceIn(3, 18)
        mapCache?.takeIf { it.level == level && it.bounds.contains(bounds) }?.let { return@withContext it }
        val padded = bounds.padded()
        var points = if (zoom < 11) emptyList() else dao.mapItems(areaQuery(padded,
            "id,latitude,longitude,globalScore AS importance,1 AS count,visualLevel", "LIMIT 6001"))
        val aggregate = zoom < 11 || points.size > 6000
        if (aggregate) {
            points = padded.parts().flatMap { b ->
                val (x0, y1) = Geo.tile(Position(b.south, b.west), level)
                val (x1, y0) = Geo.tile(Position(b.north, b.east), level)
                dao.mapItems(query(
                    """SELECT c.majorId AS id,c.latitude,c.longitude,c.importance,c.count,m.visualLevel
                       FROM map_cells c JOIN monuments m ON m.id=c.majorId
                       WHERE c.level=? AND c.x BETWEEN ? AND ? AND c.y BETWEEN ? AND ?""",
                    listOf(level, x0, x1, y0, y1)))
            }.distinct()
        }
        MapResult(padded, level, aggregate, points).also { mapCache = it }
    }

    override suspend fun search(text: String, offset: Int): List<MonumentRow> {
        val page = Search.catalogue(text, offset)
        return dao.rows(query(page.sql, page.arguments))
    }

    private suspend fun candidates(origin: Position, radius: Double): NearbyFilter {
        val filter = NearbyFilter(origin, radius)
        val area = Geo.bounds(origin, radius)
        for (point in dao.coordinates(areaQuery(area, "id,latitude,longitude"))) {
            filter.consider(point.id, Position(point.latitude, point.longitude))
        }
        return filter
    }

    override suspend fun nearby(origin: Position, force: Boolean): Nearby = withContext(Dispatchers.Default) {
        nearbyCache?.takeIf {
            !force && Geo.reuseNearby(it.origin, origin, clock.elapsedNow().inWholeMilliseconds - it.computedAt)
        }?.let { return@withContext it }
        lateinit var selected: NearbyFilter
        val radius = Geo.chooseRadius { r -> candidates(origin, r).also { selected = it }.count }
        val sorted = selected.closest()
        val byId = if (sorted.isEmpty()) emptyMap() else dao.rows(query(
            """SELECT id,name,commune,department,visualLevel AS level,NULL AS distance
               FROM monument_list WHERE id IN (${sorted.joinToString(",") { "?" }})""",
            sorted.map { it.first })).associateBy { it.id }
        val rows = sorted.mapNotNull { (id, distance) -> byId[id]?.copy(distance = distance) }
        Nearby(origin, radius, selected.count, rows, clock.elapsedNow().inWholeMilliseconds)
            .also { nearbyCache = it }
    }
}
