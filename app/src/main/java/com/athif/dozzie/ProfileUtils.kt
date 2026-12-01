package com.athif.dozzie

/**
 * Returns the first word of [displayName], trimmed of surrounding whitespace.
 * Falls back to an empty string when [displayName] is blank.
 *
 * "John"        -> "John"
 * "John Smith"  -> "John"
 * "  John  "    -> "John"
 * ""            -> ""
 */
internal fun firstNameFrom(displayName: String): String =
    displayName.trim().substringBefore(' ').trim()
