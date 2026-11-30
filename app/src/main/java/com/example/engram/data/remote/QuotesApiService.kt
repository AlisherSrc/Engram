package com.example.engram.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit REST API interface connecting Presque Vu to the DummyJSON Quotes API
 * to discover curated literary and philosophical quotes for the Wordsmith Lexicon.
 */
interface QuotesApiService {

    /**
     * Fetches a paginated collection of quotes.
     * Example: GET https://dummyjson.com/quotes?limit=20&skip=0
     */
    @GET("quotes")
    suspend fun getQuotes(
        @Query("limit") limit: Int = DEFAULT_PAGE_SIZE,
        @Query("skip") skip: Int = 0
    ): QuotesPageDto

    /**
     * Fetches a randomized selection of quotes for quick literary inspiration.
     * Example: GET https://dummyjson.com/quotes/random/15
     */
    @GET("quotes/random/{count}")
    suspend fun getRandomQuotes(
        @Path("count") count: Int = DEFAULT_RANDOM_COUNT
    ): List<QuoteDto>

    companion object {
        const val BASE_URL = "https://dummyjson.com/"
        const val DEFAULT_PAGE_SIZE = 20
        const val DEFAULT_RANDOM_COUNT = 15
    }
}
