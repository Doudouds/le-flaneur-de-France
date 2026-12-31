package fr.pierresdefrance.data

import fr.pierresdefrance.domain.drawCandidates
import kotlinx.serialization.json.*

/** The bundled selection already lists the regions in French display order. */
internal class BundledDraws(selection: String, private val dao: MonumentDao) : DiscoveryDraws {
    private val data = Json.parseToJsonElement(selection).jsonObject
    private val references = data.getValue("regions").jsonArray.associate { item ->
        val region = item.jsonObject
        DiscoveryRegion(region.text("code"), region.text("name")) to
            region.getValue("references").jsonArray.map { it.jsonPrimitive.content }
    }

    override suspend fun regions() = references.keys.toList()

    override suspend fun draw(regionCode: String?, previous: String?): MonumentDetail? {
        for (reference in drawCandidates(references, regionCode, previous)) {
            val monument = dao.detailByReference(reference) ?: continue
            val extra = data.obj("descriptions")?.obj(reference) ?: return monument
            return monument.copy(description = extra.text("text"), descriptionSource = extra.text("source"))
        }
        return null
    }
}
