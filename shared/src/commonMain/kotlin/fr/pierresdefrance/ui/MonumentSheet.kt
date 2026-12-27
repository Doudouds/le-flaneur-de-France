package fr.pierresdefrance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import kotlinx.serialization.json.*
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import fr.pierresdefrance.data.*

@Composable
fun MonumentSheet(
    m: MonumentDetail,
    image: HeritageImage?,
    onOpenLink: (String) -> Unit,
    onDirections: (MonumentDetail) -> Unit,
    onMap: () -> Unit,
) {
    val context=LocalPlatformContext.current
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=24.dp).padding(bottom=36.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Box(Modifier.fillMaxWidth().height(215.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer),contentAlignment=Alignment.Center) {
            @Composable fun placeholder() {
                Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp,Alignment.CenterVertically)) {
                    Icon(HeritageIcons.Monument,null,Modifier.size(54.dp),tint=MaterialTheme.colorScheme.secondary)
                    Text("Un lieu, une histoire",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.secondary)
                }
            }
            if(image==null) placeholder() else SubcomposeAsyncImage(
                model=ImageRequest.Builder(context).data(image.url).size(1000,600)
                    .httpHeaders(NetworkHeaders.Builder().set("User-Agent",HERITAGE_USER_AGENT).build())
                    .build(),contentDescription="Photographie de ${m.name}",
                modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop,loading={placeholder()},error={placeholder()})
        }
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(m.name,style=MaterialTheme.typography.headlineMedium)
            Text("${communeLabel(m.commune)} · ${m.departmentName}",color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text("★".repeat(m.visualLevel)+"☆".repeat(3-m.visualLevel),color=MaterialTheme.colorScheme.secondary)
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Score("Protection",m.importance,Modifier.weight(1f))
            Score("Rayonnement",m.notoriety,Modifier.weight(1f))
            Score("Indice",m.globalScore,Modifier.weight(1f))
        }
        if(m.notoriety < 0)
            Text("Note provisoire : rayonnement non mesuré. Une étoile ne signifie pas un faible intérêt.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Protection patrimoniale et rayonnement encyclopédique. Deux étoiles à partir de 55, trois à partir de 75. Ce repère ne mesure ni la qualité de visite ni l’accessibilité.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick={ onDirections(m) },enabled=m.latitude!=null && m.longitude!=null,modifier=Modifier.fillMaxWidth().height(52.dp)) {
            Icon(HeritageIcons.Directions,null); Spacer(Modifier.width(8.dp));Text("Itinéraire")
        }
        if(m.latitude==null) Text("La position de ce monument n’est pas renseignée ou reste à vérifier.",style=MaterialTheme.typography.bodySmall)
        if(m.description.isNotBlank()) {
            Text("Le lieu",style=MaterialTheme.typography.titleLarge); Text(m.description)
            Text("Source : ${m.descriptionSource}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if(m.history.isNotBlank() && m.history!=m.description) {
            Text("Au fil du temps",style=MaterialTheme.typography.titleLarge); Text(m.history)
            Text("Source : ${m.historySource}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider()
        Text("Un patrimoine protégé",style=MaterialTheme.typography.titleLarge)
        if(m.commune.contains(';')) Text("Communes : ${m.commune.replace(";",", ")}",style=MaterialTheme.typography.bodyMedium)
        for(text in listOf(m.protection,m.protectionDates,m.period,m.address).filter { it.isNotBlank() }) Text(text)
        if(m.protectionDetails.isNotBlank()) Text(m.protectionDetails,style=MaterialTheme.typography.bodyMedium)
        TextButton(onClick={onOpenLink(m.popUrl)}) { Text("Voir la fiche officielle POP ↗") }
        if(m.wikipediaUrl.isNotBlank()) TextButton(onClick={onOpenLink(m.wikipediaUrl)}) { Text("Lire sur Wikipédia ↗") }
        val ratingSource=remember(m.scoreEvidence) {
            runCatching { Json.parseToJsonElement(m.scoreEvidence).jsonObject["wikidata"]?.jsonPrimitive?.contentOrNull.orEmpty() }.getOrDefault("")
                .takeIf { it.startsWith("https://www.wikidata.org/wiki/Q") }
        }
        if(ratingSource!=null) TextButton(onClick={onOpenLink(ratingSource)}) { Text("Source du rayonnement ↗") }
        if(m.descriptionSource.startsWith("Wikipédia")) {
            TextButton(onClick={onOpenLink(m.wikipediaUrl.substringBefore('#').substringBefore('?')+"?action=history")}) { Text("Contributeurs et historique du texte ↗") }
            TextButton(onClick={onOpenLink("https://creativecommons.org/licenses/by-sa/4.0/deed.fr")}) { Text("Licence du texte Wikipédia ↗") }
        }
        if(m.latitude!=null) OutlinedButton(onClick=onMap,modifier=Modifier.fillMaxWidth()) { Text("Voir sur la carte") }
        image?.let {
            Text("Photo : ${it.author.ifBlank { "auteur indiqué sur la source" }} · ${it.license}",style=MaterialTheme.typography.bodySmall)
            TextButton(onClick={onOpenLink(it.page)}) { Text("Source de la photographie ↗") }
            if(it.licenseUrl.isNotBlank()) TextButton(onClick={onOpenLink(it.licenseUrl)}) { Text("Licence de la photographie ↗") }
        }
        Text("${m.reference} · Ministère de la Culture\nScores : ${m.scoreSource}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun Score(label: String,value: Int,modifier: Modifier) {
    Surface(modifier,shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Text(if(value < 0) "—" else "$value",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Medium)
            Text(label,style=MaterialTheme.typography.labelSmall)
        }
    }
}
