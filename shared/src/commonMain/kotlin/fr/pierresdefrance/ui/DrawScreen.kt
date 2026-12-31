package fr.pierresdefrance.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.pierresdefrance.data.MonumentDetail
import fr.pierresdefrance.domain.Position

private fun DrawScope.label(): String = when (this) {
    DrawScope.France -> "France entière"
    DrawScope.CurrentRegion -> "Ma région actuelle"
    is DrawScope.Region -> region.name
}

@Composable
fun DrawScreen(
    state: MonumentDrawState,
    onScope: (DrawScope) -> Unit,
    onDraw: () -> Unit,
    onOpenLink: (String) -> Unit,
    onDirections: (MonumentDetail) -> Unit,
    allowCurrentRegion: Boolean = true,
    onMap: (Position) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal=24.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Découvrir un monument", style=MaterialTheme.typography.headlineMedium)
                Text("Laissez le hasard vous faire découvrir un monument de France",
                    style=MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        OutlinedButton(onClick={menuOpen=true},enabled=!state.loading,modifier=Modifier.fillMaxWidth()) {
                            Text(state.scope.label(),Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                            Icon(Icons.Default.ArrowDropDown,null)
                        }
                        DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false},
                            modifier=Modifier.heightIn(max=360.dp)) {
                            val scopes = buildList<DrawScope> {
                                add(DrawScope.France)
                                if (allowCurrentRegion) add(DrawScope.CurrentRegion)
                                state.regions.forEach { add(DrawScope.Region(it)) }
                            }
                            scopes.forEach { scope ->
                                DropdownMenuItem(text={Text(scope.label())},onClick={
                                    menuOpen=false
                                    onScope(scope)
                                })
                            }
                        }
                    }
                    Button(onClick=onDraw,enabled=!state.loading) {
                        Icon(Icons.Default.Refresh,null,Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Flâner")
                    }
                }
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                state.error?.let { Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error) }
            }
            state.detail?.let { monument ->
                Box(Modifier.weight(1f)) {
                    key(monument.reference) {
                        MonumentSheet(monument, state.image, onOpenLink, onDirections) {
                            monument.positionOrNull()?.let(onMap)
                        }
                    }
                }
            }
        }
    }
}
