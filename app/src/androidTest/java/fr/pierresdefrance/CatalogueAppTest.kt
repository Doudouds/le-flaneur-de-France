package fr.pierresdefrance

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import fr.pierresdefrance.data.MonumentDatabase
import fr.pierresdefrance.data.androidServices
import fr.pierresdefrance.data.open
import fr.pierresdefrance.ui.CatalogueApp
import fr.pierresdefrance.ui.HeritageTheme
import org.junit.Rule
import org.junit.Test

/** Exercise the catalogue-only Compose entry point with Android platform adapters. */
class CatalogueAppTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun browseRegionsAndOpenAnOfflineCatalogueEntry() {
        val context = ui.activity.applicationContext
        val selection = context.assets.open("discovery_selection.json").bufferedReader().use { it.readText() }
        ui.runOnUiThread {
            ui.activity.setContent {
                HeritageTheme {
                    CatalogueApp(selection, { MonumentDatabase.open(context) }, { androidServices(context) })
                }
            }
        }
        fun waitFor(text: String) = ui.waitUntil(30_000) {
            ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        waitFor("Rechercher un monument")
        ui.onNodeWithText("Carte").assertDoesNotExist()
        ui.onNodeWithText("Découvrir").performClick()
        waitFor("Itinéraire")
        ui.onNodeWithText("France entière").performClick()
        ui.onNodeWithText("Ma région actuelle").assertDoesNotExist()
        ui.onNodeWithText("Mayotte").performScrollTo().performClick()
        ui.onNodeWithText("Flâner").performClick()
        ui.waitUntil(15_000) {
            ui.onAllNodesWithText("PA976", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Liste").performClick()
        ui.onNodeWithText("Rechercher un monument").performTextInput("PA00088801")
        waitFor("Tour Eiffel")
        ui.onNodeWithText("Tour Eiffel").performClick()
        waitFor("Itinéraire")
        ui.onNodeWithText("Itinéraire").assertIsEnabled()
        ui.onNodeWithText("Voir sur la carte").performScrollTo().assertIsDisplayed()
    }
}
