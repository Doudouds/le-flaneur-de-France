package fr.pierresdefrance.ui

import fr.pierresdefrance.data.*
import fr.pierresdefrance.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoveryPresenterTest {
    private val point = Position(48.0, 2.0)
    private val place = AddressPlace("Tours", "37", point, "municipality")
    private val region = DiscoveryRegion("24", "Centre-Val de Loire")

    private inner class Catalogue : MonumentSource, DiscoveryDraws {
        val searches = mutableListOf<Pair<String, Int>>()
        val draws = mutableListOf<Pair<String?, String?>>()
        val viewports = mutableListOf<Bounds>()
        var startDelay = 0L
        var positionRequests = 0

        override suspend fun total(): Int {
            delay(startDelay)
            return 51
        }

        override suspend fun search(text: String, offset: Int): List<MonumentRow> {
            searches.add(text to offset)
            return (offset until minOf(offset + Search.PAGE_SIZE, 51)).map {
                MonumentRow(it.toLong(), text, "Tours", "37", 1)
            }
        }

        override suspend fun nearby(origin: Position, force: Boolean) =
            Nearby(origin, 2.0, 1, listOf(MonumentRow(7, "Proche", "Tours", "37", 1, 0.1)), 0)

        override suspend fun map(bounds: Bounds, zoom: Double): MapResult {
            viewports.add(bounds)
            return MapResult(bounds, 12, false, emptyList())
        }

        override suspend fun mapChoices(id: Long) = (1L..id).map { MapChoice(it, "Lieu", "", "", "PA$it") }
        override suspend fun detail(id: Long) = monument.copy(id = id)
        override suspend fun regions() = listOf(region)
        override suspend fun draw(regionCode: String?, previous: String?): MonumentDetail {
            draws.add(regionCode to previous)
            return monument
        }
    }

    private val monument = MonumentDetail(
        id = 1, latitude = 48.0, longitude = 2.0, reference = "PA00000001", name = "Lieu",
        alternativeName = "", address = "", commune = "Tours", insee = "", department = "37",
        departmentName = "", region = "", protection = "", protectionDates = "", protectionDetails = "",
        category = "", description = "Texte local", history = "", period = "", copyright = "",
        shortDescription = "", descriptionSource = "Synthèse", historySource = "", popUrl = "",
        wikipediaUrl = "https://fr.wikipedia.org/wiki/Lieu", imageUrl = "", imagePageUrl = "",
        imageAuthor = "", imageLicense = "", imageLicenseUrl = "", scoreSource = "", scoreEvidence = "",
        coordinateStatus = "", searchName = "", searchText = "", importance = 1, notoriety = 1,
        globalScore = 1, visualLevel = 1,
    )

    private fun TestScope.presenter(catalogue: Catalogue, owner: CoroutineScope = this) =
        DiscoveryPresenter(
            scope = owner, repository = catalogue, discovery = catalogue,
            addresses = AddressSearch { delay(100); listOf(place.copy(label = it)) },
            currentPosition = { catalogue.positionRequests++; point },
            regionAt = { region.code },
            resolveImage = { delay(100); HeritageImage("photo", "", "", "", "") },
            resolveText = { delay(100); WikipediaDescription("Texte distant", "Lieu", it.wikipediaUrl, 1) },
            elapsedMillis = { currentTime },
        )

    @Test fun rapidSearchAndPaginationUseOnlyTheLastQuery() = runTest {
        val source = Catalogue()
        val ui = presenter(source)
        runCurrent()
        ui.search("Tou")
        advanceTimeBy(150)
        ui.search("Tours")
        advanceTimeBy(199)
        assertTrue(ui.state.value.searching)
        assertEquals(1, source.searches.size)
        advanceUntilIdle()
        assertTrue(ui.state.value.hasMore)
        ui.more()
        ui.more()
        advanceUntilIdle()
        assertEquals(listOf("" to 0, "Tours" to 0, "Tours" to 50), source.searches)
        assertEquals(51, ui.state.value.rows.distinctBy { it.id }.size)
        assertFalse(ui.state.value.hasMore)
    }

    @Test fun lateInitialPageCannotOverwriteSearch() = runTest {
        val source = Catalogue().apply { startDelay = 500 }
        val ui = presenter(source)
        ui.search("Tours")
        advanceUntilIdle()
        assertFalse(ui.state.value.loading)
        assertEquals("Tours", ui.state.value.rows.first().name)
    }

    @Test fun chosenPlaceSurvivesForegroundRefreshAndClearingSearch() = runTest {
        val source = Catalogue()
        val ui = presenter(source)
        ui.editAddress("Par")
        advanceTimeBy(360)
        ui.editAddress("Tours")
        advanceUntilIdle()
        assertEquals(listOf(place), ui.state.value.addressResults)
        ui.usePlace(place)
        ui.locate(center = false)
        advanceUntilIdle()
        assertEquals(0, source.positionRequests)
        assertEquals(place.position, ui.state.value.focus)
        assertEquals(place.zoom, ui.state.value.focusZoom)
        ui.search("Église")
        advanceUntilIdle()
        ui.search("")
        advanceUntilIdle()
        assertEquals("Proche", ui.state.value.rows.single().name)
        assertFalse(ui.state.value.hasMore)
    }

    @Test fun mapUpdatesAreDebouncedAndDismissCancelsEnrichment() = runTest {
        val source = Catalogue()
        val ui = presenter(source)
        val bounds = Bounds(47.0, 1.0, 49.0, 3.0)
        ui.viewport(bounds.padded(), 10.0)
        ui.viewport(bounds, 12.0)
        advanceUntilIdle()
        assertEquals(listOf(bounds), source.viewports)
        ui.selectOnMap(2)
        runCurrent()
        assertEquals(2, ui.state.value.mapChoices.size)
        ui.selectOnMap(1)
        runCurrent()
        assertEquals("Texte local", ui.state.value.detail?.description)
        ui.dismiss()
        advanceUntilIdle()
        assertNull(ui.state.value.detail)
        assertNull(ui.state.value.image)
        assertNull(ui.state.value.selectedId)
    }

    @Test fun drawKeepsItsHistoryAndReusesOnlyRecentPositions() = runTest {
        val source = Catalogue()
        val ui = presenter(source)
        ui.openDiscovery()
        advanceUntilIdle()
        ui.openDiscovery()
        assertEquals("Texte distant", ui.state.value.draw.detail?.description)
        assertEquals("photo", ui.state.value.draw.image?.url)
        ui.changeDrawScope(DrawScope.CurrentRegion)
        repeat(2) {
            ui.drawMonument()
            advanceUntilIdle()
        }
        assertEquals(1, source.positionRequests)
        assertEquals(3, source.draws.size)
        assertEquals(region.code to monument.reference, source.draws.last())
        advanceTimeBy(60_000)
        ui.drawMonument()
        advanceUntilIdle()
        assertEquals(2, source.positionRequests)
    }

    @Test fun cancellingOwnerDoesNotPublishAnErrorOrLateResults() = runTest {
        val owner = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))
        val ui = presenter(Catalogue().apply { startDelay = 500 }, owner)
        ui.select(1)
        runCurrent()
        val last = ui.state.value
        owner.cancel()
        advanceUntilIdle()
        assertEquals(last, ui.state.value)
    }
}
