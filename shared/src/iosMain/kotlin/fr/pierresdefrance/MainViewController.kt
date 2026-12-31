package fr.pierresdefrance

import androidx.compose.ui.window.ComposeUIViewController
import fr.pierresdefrance.data.iosServices
import fr.pierresdefrance.data.openIosCatalogue
import fr.pierresdefrance.ui.CatalogueApp
import fr.pierresdefrance.ui.HeritageTheme
import platform.UIKit.UIViewController

fun mainViewController(selection: String): UIViewController = ComposeUIViewController {
    HeritageTheme {
        CatalogueApp(selection, ::openIosCatalogue, ::iosServices)
    }
}
