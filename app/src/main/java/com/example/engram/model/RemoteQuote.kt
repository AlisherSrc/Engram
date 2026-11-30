package com.example.engram.model

/**
 * Domain model representing a curated literary or philosophical quote
 * retrieved from the remote REST API for discovery and optional saving
 * into the user's local Wordsmith Lexicon.
 */
data class RemoteQuote(
    val id: Int,
    val quote: String,
    val author: String
) {
    /**
     * Concise title generated when importing this quote into the local Wordsmith Lexicon.
     */
    val suggestedTitle: String
        get() {
            val cleanAuthor = author.trim().ifEmpty { "Unknown Author" }
            val openingWords = quote
                .trim()
                .split(Regex("\\s+"))
                .take(4)
                .joinToString(" ")
                .trimEnd(',', ';', ':', '.', '!', '?')
            return if (openingWords.isNotEmpty()) {
                "$cleanAuthor: $openingWords…"
            } else {
                "$cleanAuthor — Quote #$id"
            }
        }

    /**
     * Word count of the quote body, useful for reading/memorization cues.
     */
    val wordCount: Int
        get() = quote.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    /**
     * Semantic lexicon tag inferred from the quote text for consistent categorization.
     */
    val suggestedTag: String
        get() {
            val lower = quote.lowercase()
            return when {
                listOf("mind", "thought", "memory", "think", "dream", "imagine").any { lower.contains(it) } -> "#Philosophy"
                listOf("star", "sky", "night", "light", "shadow", "wind", "sea", "fire").any { lower.contains(it) } -> "#Atmosphere"
                listOf("book", "word", "write", "story", "poem", "language").any { lower.contains(it) } -> "#Literature"
                else -> "#Wisdom"
            }
        }
}

/**
 * Paginated domain response returned by [com.example.engram.data.repository.QuotesRepository].
 */
data class RemoteQuotesPage(
    val quotes: List<RemoteQuote>,
    val total: Int,
    val skip: Int,
    val limit: Int
) {
    val hasMore: Boolean
        get() = skip + quotes.size < total
}
