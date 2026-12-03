package org.tcftrainer.app.content

/**
 * V1 word counter for whitespace-delimited tokens containing at least one letter or digit.
 * This is a learner-facing guardrail, not a claim of official TCF score calculation.
 */
object WordCounter {
    private val whitespace = Regex("\\s+")

    fun count(text: String): Int = text.trim()
        .takeIf(String::isNotEmpty)
        ?.split(whitespace)
        ?.count { token -> token.any(Char::isLetterOrDigit) }
        ?: 0
}
