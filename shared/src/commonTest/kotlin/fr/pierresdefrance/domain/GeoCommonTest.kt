package fr.pierresdefrance.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeoCommonTest {
    @Test
    fun searchCrossesAntimeridian() {
        val center = Position(0.0, 179.9)
        assertEquals(22.24, Geo.distance(center, Position(0.0, -179.9)), 0.01)
        val parts = Geo.bounds(center, 50.0).parts()
        assertEquals(2, parts.size)
        assertEquals(180.0, parts.first().east)
        assertEquals(-180.0, parts.last().west)
        assertTrue(parts.last().contains(Bounds(0.0, -179.9, 0.0, -179.9)))
    }

    @Test
    fun polarSearchCoversAllLongitudes() {
        val area = Geo.bounds(Position(89.99, 2.0), 5.0)
        assertEquals(90.0, area.north)
        assertEquals(-180.0, area.west)
        assertEquals(180.0, area.east)
        assertEquals(7 to 0, Geo.tile(Position(90.0, 180.0), 3))
    }

    @Test
    fun nearbyResultsExpireAtTwoMinutes() {
        val point = Position(48.0, 2.0)
        assertTrue(Geo.reuseNearby(point, point, 119_999))
        assertFalse(Geo.reuseNearby(point, point, 120_000))
        assertFalse(Geo.reuseNearby(point, Position(48.01, 2.0), 0))
    }
}
