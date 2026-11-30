package com.example.engram.data.remote

import com.example.engram.model.RemoteQuote
import com.example.engram.model.RemoteQuotesPage
import com.google.gson.annotations.SerializedName

/**
 * Retrofit/Gson DTO matching the paginated response from:
 * GET https://dummyjson.com/quotes?limit={limit}&skip={skip}
 */
data class QuotesPageDto(
    @SerializedName("quotes")
    val quotes: List<QuoteDto> = emptyList(),
    @SerializedName("total")
    val total: Int = 0,
    @SerializedName("skip")
    val skip: Int = 0,
    @SerializedName("limit")
    val limit: Int = 0
)

/**
 * Retrofit/Gson DTO matching an individual quote entry in the DummyJSON Quotes API.
 */
data class QuoteDto(
    @SerializedName("id")
    val id: Int,
    @SerializedName("quote")
    val quote: String,
    @SerializedName("author")
    val author: String?
)

fun QuoteDto.toDomain(): RemoteQuote = RemoteQuote(
    id = id,
    quote = quote.trim(),
    author = author?.trim().takeUnless { it.isNullOrBlank() } ?: "Unknown Author"
)

fun QuotesPageDto.toDomain(): RemoteQuotesPage = RemoteQuotesPage(
    quotes = quotes.map { it.toDomain() },
    total = total,
    skip = skip,
    limit = limit
)
