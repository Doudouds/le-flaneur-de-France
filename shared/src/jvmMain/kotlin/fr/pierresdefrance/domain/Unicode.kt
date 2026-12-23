package fr.pierresdefrance.domain

import java.text.Normalizer

internal actual fun decompose(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFKD)
