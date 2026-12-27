package fr.pierresdefrance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import fr.pierresdefrance.data.*
import kotlin.math.roundToInt

@Composable
fun MonumentList(
    state: DiscoveryState,
    onSearch: (String) -> Unit,
    onSelect: (Long) -> Unit,
    onMore: () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal=20.dp,vertical=18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("À découvrir",style=MaterialTheme.typography.headlineLarge)
                OutlinedTextField(value=state.query,onValueChange=onSearch,modifier=Modifier.fillMaxWidth(),singleLine=true,
                    placeholder={Text("Rechercher un monument")},leadingIcon={Icon(Icons.Default.Search,null)},
                    trailingIcon={if(state.query.isNotEmpty()) IconButton(onClick={onSearch("")}) {Icon(Icons.Default.Close,"Effacer la recherche")}},
                    shape=RoundedCornerShape(16.dp))
                Text(when { state.query.isNotBlank()->"Recherche dans toute la France"
                    state.exploration!=null->"Autour de ${state.exploration.label}" +
                        (state.nearby?.let { " · moins de ${it.radius.toInt()} km · par distance" } ?: " · chargement…")
                    state.nearby!=null->"Autour de vous · moins de ${state.nearby.radius.toInt()} km · par distance"
                    else->"Toute la France · par nom · localisation facultative" },style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if(state.searching) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=24.dp)) {
                if(state.rows.isEmpty() && !state.searching) item {
                    Column(Modifier.fillMaxWidth().padding(32.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Icon(HeritageIcons.Monument,null,Modifier.size(42.dp),tint=MaterialTheme.colorScheme.secondary)
                        Text(if(state.query.isBlank()) "Aucun monument dans ce rayon. Essayez une recherche nationale." else "Aucun résultat. Essayez un nom ou une commune.")
                    }
                }
                items(state.rows,key={it.id}) { row ->
                    Row(Modifier.fillMaxWidth().clickable {onSelect(row.id)}.padding(horizontal=20.dp,vertical=15.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainer),contentAlignment=Alignment.Center) {
                            Icon(HeritageIcons.Monument,null,tint=MaterialTheme.colorScheme.primary)
                        }
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Text(row.name,style=MaterialTheme.typography.titleMedium)
                            Text("${communeLabel(row.commune)} · ${row.department}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("★".repeat(row.level),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.secondary)
                        }
                        row.distance?.let { Text(distanceLabel(it),style=MaterialTheme.typography.labelMedium) }
                        Icon(HeritageIcons.Chevron,null,tint=MaterialTheme.colorScheme.outline)
                    }
                    HorizontalDivider(Modifier.padding(start=82.dp,end=20.dp),color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.5f))
                }
                if(state.hasMore) item {
                    TextButton(onClick=onMore,enabled=!state.searching,modifier=Modifier.fillMaxWidth()) { Text("Afficher la suite") }
                }
                if(state.query.isBlank() && state.nearby!=null && state.nearby.count>200) item {
                    Text("Les 200 monuments les plus proches sont affichés. Recherchez un nom pour élargir votre découverte.",Modifier.padding(20.dp),style=MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

internal fun distanceLabel(km: Double): String {
    if (km < 1) return "${(km * 1000).toInt()} m"
    val tenths = (km * 10).roundToInt()
    return "${tenths / 10},${tenths % 10} km"
}

internal fun communeLabel(value: String): String {
    val communes=value.split(';').map { it.trim() }.filter { it.isNotBlank() }.distinct()
    return if(communes.size<=1) value else "${communes.first()} et ${communes.size-1} autre${if(communes.size==2) "" else "s"} commune${if(communes.size==2) "" else "s"}"
}
