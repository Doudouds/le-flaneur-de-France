package fr.pierresdefrance.domain

import platform.Foundation.*

@Suppress("CAST_NEVER_SUCCEEDS")
internal actual fun decompose(text: String): String =
    (text as NSString).decomposedStringWithCompatibilityMapping
