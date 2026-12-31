package fr.pierresdefrance.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import fr.pierresdefrance.data.*
import fr.pierresdefrance.domain.Position
import kotlinx.coroutines.*

/** Catalogue-only host for platforms that do not yet provide a native map or GPS. */
@Composable
fun CatalogueApp(
    selection: String,
    openDatabase: suspend () -> MonumentDatabase,
    createServices: () -> HeritageServices,
) {
    var presenter by remember { mutableStateOf<DiscoveryPresenter?>(null) }
    var failure by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        try {
            val db = openDatabase()
            try {
                val services = createServices()
                try {
                    coroutineScope {
                        val draws = withContext(Dispatchers.Default) { BundledDraws(selection, db.monuments()) }
                        presenter = DiscoveryPresenter(
                            scope = this,
                            repository = MonumentRepository(db),
                            addresses = services.addresses,
                            discovery = draws,
                            currentPosition = { null },
                            regionAt = { null },
                            resolveImage = services.images::resolve,
                            resolveText = services.wikipedia::resolve,
                        )
                        awaitCancellation()
                    }
                } finally {
                    services.close()
                }
            } finally {
                db.close()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failure = true
        }
    }

    val session = presenter
    val state = session?.state?.collectAsState()?.value
    Surface(Modifier.fillMaxSize()) {
        when {
            failure || state?.fatal == true -> Column(
                Modifier.safeContentPadding().padding(24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text("Le catalogue local n’a pas pu être ouvert.")
                Button(onClick = { presenter = null; failure = false; attempt++ }) { Text("Réessayer") }
            }
            session == null || state == null || state.loading ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Le flâneur de France", style = MaterialTheme.typography.headlineMedium)
                        CircularProgressIndicator()
                        Text("Préparation du catalogue local…")
                    }
                }
            else -> CatalogueContent(session, state)
        }
    }
}

@Composable
private fun CatalogueContent(session: DiscoveryPresenter, state: DiscoveryState) {
    val links = LocalUriHandler.current
    val snackbar = remember { SnackbarHostState() }
    var discover by remember { mutableStateOf(false) }
    val open: (String) -> Unit = { url ->
        if (url.startsWith("https://") || url.startsWith("http://")) {
            try {
                links.openUri(url)
            } catch (_: Exception) {
                session.message("Ce lien n’a pas pu être ouvert.")
            }
        }
    }
    val showMap: (Position) -> Unit = { open(appleMapsLink(it)) }
    val directions: (MonumentDetail) -> Unit = { m ->
        m.positionOrNull()?.let { open(appleMapsLink(it, route = true)) }
    }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); session.message(null) }
    }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, bottomBar = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            NavigationBarItem(selected = !discover, onClick = { discover = false },
                icon = { Icon(Icons.AutoMirrored.Filled.List, null) }, label = { Text("Liste") })
            NavigationBarItem(selected = discover, onClick = { discover = true },
                icon = { Icon(HeritageIcons.Monument, null) }, label = { Text("Découvrir") })
        }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            if (discover) {
                LaunchedEffect(Unit) { session.openDiscovery() }
                DrawScreen(state.draw, session::changeDrawScope, session::drawMonument,
                    open, directions, allowCurrentRegion = false, onMap = showMap)
            } else {
                MonumentList(state, session::search, session::select, session::more)
            }
        }
    }
    MonumentSheets(state, session::select, session::dismiss, open, directions, showMap)
}

internal fun appleMapsLink(position: Position, route: Boolean = false): String {
    val parameter = if (route) "daddr" else "ll"
    return "https://maps.apple.com/?$parameter=${position.latitude},${position.longitude}"
}
