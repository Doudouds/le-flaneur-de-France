package fr.pierresdefrance.domain

import fr.pierresdefrance.data.AddressPlace
import fr.pierresdefrance.data.DiscoveryRegion
import kotlin.test.*

class SearchTest {
    @Test fun normalizationAndPrefixes() {
        assertEquals("chateau coeur ae 12", Search.normalize("ChA\u0302teau, CŒUR Æ １２"))
        assertEquals("mont* saint* mich*", Search.match("Mont-Saint-Mich"))
        assertEquals(12, Search.match("mot ".repeat(15)).count { it == '*' })
    }

    @Test fun catalogueBindsInputAndPaginates() {
        val page = Search.catalogue("Église d’Avignon", 50)
        assertEquals(listOf<Any>("eglise* d* avignon*", "eglise d avignon", "eglise d avignon*", 50), page.arguments)
        assertFalse("avignon" in page.sql)
        assertTrue("LIMIT 50 OFFSET ?" in page.sql)
        assertEquals(Search.catalogue("", 100), Search.catalogue("*\"'", 100))
        assertEquals(listOf<Any>(100), Search.catalogue("", 100).arguments)
    }

    @Test fun regionAndPreviousDraw() {
        val regions = mapOf(DiscoveryRegion("01", "A") to listOf("a", "b"),
            DiscoveryRegion("02", "B") to listOf("c"))
        assertEquals(listOf("b"), drawCandidates(regions, "01", "a"))
        assertEquals(setOf("a", "c"), drawCandidates(regions, null, "b").toSet())
        assertTrue(drawCandidates(regions, "99", null).isEmpty())
    }

    @Test fun nearbyCountAndStableOrder() {
        val center = Position(48.0, 2.0)
        val filter = NearbyFilter(center, 1.0)
        filter.consider(0, Position(48.1, 2.0))
        for (id in 201L downTo 1L) filter.consider(id, center)
        filter.consider(202, Position(48.001, 2.0))
        assertEquals(202, filter.count)
        assertEquals((1L..200L).toList(), filter.closest().map { it.first })
    }

    @Test fun addressPriorities() {
        assertFalse(AddressSuggestions.canSearch(" eu "))
        assertTrue(AddressSuggestions.includeTowns("Évry"))
        assertFalse(AddressSuggestions.includeTowns("RUE"))
        val places = (1..7).map { AddressPlace("$it", "", Position(48.0, 2.0), "municipality") }
        val results = AddressSuggestions.merge(places, places.reversed())
        assertEquals(listOf("7", "6", "1", "2", "3"), results.map { it.label })
        assertEquals(1, AddressSuggestions.merge(places.take(1), places.take(1)).size)
    }
}
