package com.example.engram.data.repository

import com.example.engram.data.remote.QuotesApiService
import com.example.engram.data.remote.toDomain
import com.example.engram.model.RemoteQuote
import com.example.engram.model.RemoteQuotesPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Repository contract abstracting remote quote discovery from the ViewModel and UI layers.
 */
interface QuotesRepository {
    suspend fun fetchQuotesPage(
        limit: Int = QuotesApiService.DEFAULT_PAGE_SIZE,
        skip: Int = 0
    ): Result<RemoteQuotesPage>

    suspend fun fetchRandomQuotes(
        count: Int = QuotesApiService.DEFAULT_RANDOM_COUNT
    ): Result<List<RemoteQuote>>
}

/**
 * Production Retrofit-backed repository executing asynchronous network calls via Kotlin coroutines.
 */
class NetworkQuotesRepository(
    private val apiService: QuotesApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : QuotesRepository {

    override suspend fun fetchQuotesPage(limit: Int, skip: Int): Result<RemoteQuotesPage> =
        withContext(ioDispatcher) {
            try {
                val response = apiService.getQuotes(limit = limit, skip = skip)
                Result.success(response.toDomain())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(Exception(formatErrorMessage(e), e))
            }
        }

    override suspend fun fetchRandomQuotes(count: Int): Result<List<RemoteQuote>> =
        withContext(ioDispatcher) {
            try {
                val response = apiService.getRandomQuotes(count = count)
                Result.success(response.map { it.toDomain() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(Exception(formatErrorMessage(e), e))
            }
        }

    private fun formatErrorMessage(error: Throwable): String = when (error) {
        is UnknownHostException ->
            "No internet connection. Please check your network and try again."
        is SocketTimeoutException ->
            "The server took too long to respond. Please retry in a moment."
        is HttpException ->
            "Server returned HTTP ${error.code()}: ${error.message().ifBlank { "Unable to fetch quotes" }}."
        is IOException ->
            "Network error while reaching the Quotes API. Please check your connection."
        else ->
            error.localizedMessage ?: "Unexpected error while loading quotes."
    }
}

/**
 * Deterministic in-memory [QuotesRepository] for Jetpack Compose Previews and JVM unit tests.
 */
class FakeQuotesRepository(
    private val sampleQuotes: List<RemoteQuote> = DEFAULT_PREVIEW_QUOTES,
    var shouldFail: Boolean = false,
    var failureMessage: String = "Simulated network outage",
    var simulatedDelayMs: Long = 0L
) : QuotesRepository {

    override suspend fun fetchQuotesPage(limit: Int, skip: Int): Result<RemoteQuotesPage> {
        if (simulatedDelayMs > 0L) delay(simulatedDelayMs)
        if (shouldFail) return Result.failure(Exception(failureMessage))

        val safeSkip = skip.coerceAtLeast(0)
        val safeLimit = limit.coerceAtLeast(1)
        val slice = sampleQuotes.drop(safeSkip).take(safeLimit)
        return Result.success(
            RemoteQuotesPage(
                quotes = slice,
                total = sampleQuotes.size,
                skip = safeSkip,
                limit = safeLimit
            )
        )
    }

    override suspend fun fetchRandomQuotes(count: Int): Result<List<RemoteQuote>> {
        if (simulatedDelayMs > 0L) delay(simulatedDelayMs)
        if (shouldFail) return Result.failure(Exception(failureMessage))

        return Result.success(sampleQuotes.reversed().take(count.coerceAtLeast(1)))
    }

    companion object {
        val DEFAULT_PREVIEW_QUOTES = listOf(
            RemoteQuote(
                id = 101,
                quote = "Your heart is the size of an ocean. Go find yourself in its hidden depths.",
                author = "Rumi"
            ),
            RemoteQuote(
                id = 102,
                quote = "The mind is everything. What you think you become.",
                author = "Buddha"
            ),
            RemoteQuote(
                id = 103,
                quote = "A reader lives a thousand lives before he dies. The man who never reads lives only one.",
                author = "George R.R. Martin"
            ),
            RemoteQuote(
                id = 104,
                quote = "Not all those who wander are lost.",
                author = "J.R.R. Tolkien"
            ),
            RemoteQuote(
                id = 105,
                quote = "The sky is not the limit when there are footprints on the moon.",
                author = "Paul Brandt"
            )
        )
    }
}
