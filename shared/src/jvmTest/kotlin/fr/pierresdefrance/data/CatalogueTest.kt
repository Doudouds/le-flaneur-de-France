package fr.pierresdefrance.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import fr.pierresdefrance.domain.Bounds
import fr.pierresdefrance.domain.Position
import fr.pierresdefrance.ui.appleMapsLink
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class CatalogueTest {
    @Test fun bundledDriverReadsRealCatalogue() = runBlocking {
        val temp = createTempDirectory("flaneur-room").toFile()
        try {
            val copy = File(System.getProperty("catalogue")).copyTo(File(temp, "monuments.db"))
            val db = Room.databaseBuilder<MonumentDatabase>(name = copy.absolutePath)
                .setDriver(BundledSQLiteDriver()).build()
            try {
                val repo = MonumentRepository(db)
                assertEquals(46760, repo.total())
                val selection = File(System.getProperty("catalogue")).resolveSibling("discovery_selection.json")
                val draws = BundledDraws(selection.readText(), db.monuments())
                assertEquals(18, draws.regions().size)
                for (region in draws.regions()) {
                    val chosen = assertNotNull(draws.draw(region.code, null))
                    assertTrue(chosen.description.isNotBlank())
                    assertTrue(chosen.descriptionSource.isNotBlank())
                }
                assertNull(draws.draw("unknown", null))
                val row = repo.search("PA00088801").single()
                val detail = assertNotNull(repo.detail(row.id))
                assertEquals("PA00088801", detail.reference)
                assertEquals(detail, db.monuments().detailByReference(detail.reference))
                assertEquals(detail.visualLevel, row.level)
                assertNull(row.distance)
                assertTrue(repo.search("chÂmbord").isNotEmpty())
                assertEquals(50, repo.search("", 50).size)
                assertTrue(repo.mapChoices(row.id).any { it.id == row.id })
                val national = repo.map(Bounds(41.0, -5.5, 51.6, 10.0), 4.6)
                assertTrue(national.aggregated && national.items.any { it.count > 1 })
                val city = repo.map(Bounds(48.85, 2.28, 48.86, 2.30), 16.0)
                assertFalse(city.aggregated)
                assertEquals(1, city.items.single { it.id == row.id }.count)
                val point = Position(48.858, 2.294)
                assertEquals("https://maps.apple.com/?ll=48.858,2.294", appleMapsLink(point))
                assertEquals("https://maps.apple.com/?daddr=48.858,2.294", appleMapsLink(point, route = true))
                val nearby = repo.nearby(assertNotNull(detail.positionOrNull()))
                assertTrue(nearby.rows.any { it.id == row.id && it.distance == 0.0 })
                assertTrue(repo.nearby(Position(0.0, 0.0)).rows.isEmpty())
            } finally {
                db.close()
            }
        } finally {
            temp.deleteRecursively()
        }
        Unit
    }
}
