package fr.pierresdefrance.domain

import java.text.Normalizer
import java.util.Locale

object Search {
    fun normalize(text: String): String = Normalizer.normalize(text.lowercase(Locale.ROOT).replace("œ","oe").replace("æ","ae"),Normalizer.Form.NFKD)
        .replace(Regex("\\p{M}+"),"").replace(Regex("[^a-z0-9]+")," ").trim()
    fun match(text: String)=normalize(text).split(' ').filter { it.isNotBlank() }.take(12).joinToString(" ") { "$it*" }
}
