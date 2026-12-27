package fr.pierresdefrance.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.pierresdefrance.data.MonumentDetail
import fr.pierresdefrance.domain.Position

enum class Tab { MAP, LIST, DISCOVER, HELP }

@Composable
fun DiscoveryNavigation(tab: Tab, onTab: (Tab) -> Unit) {
    NavigationBar(containerColor=MaterialTheme.colorScheme.surface) {
        NavigationBarItem(selected=tab==Tab.MAP,onClick={onTab(Tab.MAP)},icon={Icon(HeritageIcons.Map,null)},label={Text("Carte")})
        NavigationBarItem(selected=tab==Tab.LIST,onClick={onTab(Tab.LIST)},icon={Icon(Icons.AutoMirrored.Filled.List,null)},label={Text("Liste")})
        NavigationBarItem(selected=tab==Tab.DISCOVER,onClick={onTab(Tab.DISCOVER)},icon={Icon(HeritageIcons.Monument,null)},label={Text("Découvrir")})
        NavigationBarItem(selected=tab==Tab.HELP,onClick={onTab(Tab.HELP)},icon={Icon(Icons.Default.Info,null)},label={Text("Aide")})
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonumentSheets(
    state: DiscoveryState,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
    onOpenLink: (String) -> Unit,
    onDirections: (MonumentDetail) -> Unit,
    onMap: (Position) -> Unit,
) {
    if(state.mapChoices.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest=onDismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            Text("${state.mapChoices.size} monuments à cet endroit",Modifier.padding(24.dp),style=MaterialTheme.typography.titleLarge)
            LazyColumn(Modifier.fillMaxWidth().heightIn(max=420.dp),contentPadding=PaddingValues(bottom=24.dp)) {
                items(state.mapChoices,key={it.id}) { choice ->
                    Column(Modifier.fillMaxWidth().clickable { onSelect(choice.id) }.padding(horizontal=24.dp,vertical=16.dp)) {
                        Text(choice.name,style=MaterialTheme.typography.titleMedium)
                        Text(listOf(choice.address,choice.commune).filter { it.isNotBlank() }.joinToString(" · "),style=MaterialTheme.typography.bodyMedium)
                        Text(choice.reference,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    if(state.selectedId!=null) {
        ModalBottomSheet(onDismissRequest=onDismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            if(state.detailLoading) Box(Modifier.fillMaxWidth().height(180.dp),contentAlignment=Alignment.Center) { CircularProgressIndicator() }
            else state.detail?.let { m ->
                MonumentSheet(m, state.image, onOpenLink, onDirections) {
                    m.positionOrNull()?.let(onMap)
                }
            } ?: Text("Cette notice est indisponible.",Modifier.padding(24.dp))
        }
    }
}
