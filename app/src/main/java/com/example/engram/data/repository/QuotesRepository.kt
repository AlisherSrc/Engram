package com.example.engram.data.repository

import androidx.room.withTransaction
import com.example.engram.data.local.CachedQuoteDao
import com.example.engram.data.local.EngramDatabase
import com.example.engram.data.local.toCachedEntity
import com.example.engram.data.local.toDomain
import com.example.engram.data.remote.QuotesApiService
import com.example.engram.data.remote.toDomain
import com.example.engram.model.CachedQuotesBundle
import com.example.engram.model.RemoteQuote
import com.example.engram.model.RemoteQuotesPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Repository contract abstracting remote quote discovery and Room offline caching
 * from the ViewModel and UI layers.
 */
interface QuotesRepository {
    val cachedQuotes: Flow<CachedQuotesBundle>
        get() = flowOf(CachedQuotesBundle())

    suspend fun getCachedQuotesOnce(): CachedQuotesBundle = CachedQuotesBundle()

    suspend fun fetchQuotesPage(
        limit: Int = QuotesApiService.DEFAULT_PAGE_SIZE,
        skip: Int = 0
    ): Result<RemoteQuotesPage>

    suspend fun fetchRandomQuotes(
        count: Int = QuotesApiService.DEFAULT_RANDOM_COUNT
    ): Result<List<RemoteQuote>>
}

/**
 * Direct Retrofit-backed repository executing asynchronous network calls via Kotlin coroutines.
 */
open class NetworkQuotesRepository(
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

    protected fun formatErrorMessage(error: Throwable): String = when (error) {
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
 * Production offline-capable repository combining Retrofit REST API fetching
 * with persistent Room caching (`cached_quotes` table).
 * - Exposes reactive Room `Flow<CachedQuotesBundle>` for instant offline rendering.
 * - Updates Room cache atomically on every successful page refresh or pagination load.
 */
class CachedNetworkQuotesRepository(
    apiService: QuotesApiService,
    private val database: EngramDatabase,
    private val cachedQuoteDao: CachedQuoteDao = database.cachedQuoteDao(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : NetworkQuotesRepository(apiService, ioDispatcher) {

    override val cachedQuotes: Flow<CachedQuotesBundle> =
        cachedQuoteDao.observeCachedQuotes().map { entities ->
            if (entities.isEmpty()) {
                CachedQuotesBundle()
            } else {
                CachedQuotesBundle(
                    quotes = entities.map { it.toDomain() },
                    lastCachedAt = entities.maxOfOrNull { it.cachedAt },
                    isRandomBatch = entities.first().isRandomBatch,
                    totalAvailable = entities.first().totalAvailable.coerceAtLeast(entities.size)
                )
            }
        }

    override suspend fun getCachedQuotesOnce(): CachedQuotesBundle = withContext(ioDispatcher) {
        val entities = cachedQuoteDao.getCachedQuotesOnce()
        if (entities.isEmpty()) {
            CachedQuotesBundle()
        } else {
            CachedQuotesBundle(
                quotes = entities.map { it.toDomain() },
                lastCachedAt = entities.maxOfOrNull { it.cachedAt },
                isRandomBatch = entities.first().isRandomBatch,
                totalAvailable = entities.first().totalAvailable.coerceAtLeast(entities.size)
            )
        }
    }

    override suspend fun fetchQuotesPage(limit: Int, skip: Int): Result<RemoteQuotesPage> {
        val result = super.fetchQuotesPage(limit = limit, skip = skip)
        result.onSuccess { page ->
            withContext(ioDispatcher) {
                val now = System.currentTimeMillis()
                database.withTransaction {
                    if (skip == 0) {
                        cachedQuoteDao.clearAll()
                    }
                    val entities = page.quotes.mapIndexed { idx, quote ->
                        quote.toCachedEntity(
                            cachedAt = now,
                            orderIndex = skip + idx,
                            isRandomBatch = false,
                            totalAvailable = page.total
                        )
                    }
                    cachedQuoteDao.insertAll(entities)
                }
            }
        }
        return result
    }

    override suspend fun fetchRandomQuotes(count: Int): Result<List<RemoteQuote>> {
        val result = super.fetchRandomQuotes(count = count)
        result.onSuccess { quotes ->
            withContext(ioDispatcher) {
                val now = System.currentTimeMillis()
                database.withTransaction {
                    cachedQuoteDao.clearAll()
                    val entities = quotes.mapIndexed { idx, quote ->
                        quote.toCachedEntity(
                            cachedAt = now,
                            orderIndex = idx,
                            isRandomBatch = true,
                            totalAvailable = quotes.size
                        )
                    }
                    cachedQuoteDao.insertAll(entities)
                }
            }
        }
        return result
    }
}

/**
 * Deterministic in-memory [QuotesRepository] with optional simulated cache for
 * Jetpack Compose Previews and JVM unit tests.
 */
class FakeQuotesRepository(
    private val sampleQuotes: List<RemoteQuote> = DEFAULT_PREVIEW_QUOTES,
    var shouldFail: Boolean = false,
    var failureMessage: String = "Simulated network outage",
    var simulatedDelayMs: Long = 0L,
    initialCached: CachedQuotesBundle = CachedQuotesBundle()
) : QuotesRepository {

    private val _cachedQuotes = MutableStateFlow(initialCached)
    override val cachedQuotes: Flow<CachedQuotesBundle> = _cachedQuotes.asStateFlow()

    override suspend fun getCachedQuotesOnce(): CachedQuotesBundle = _cachedQuotes.value

    override suspend fun fetchQuotesPage(limit: Int, skip: Int): Result<RemoteQuotesPage> {
        if (simulatedDelayMs > 0L) delay(simulatedDelayMs)
        if (shouldFail) return Result.failure(Exception(failureMessage))

        val safeSkip = skip.coerceAtLeast(0)
        val safeLimit = limit.coerceAtLeast(1)
        val slice = sampleQuotes.drop(safeSkip).take(safeLimit)
        val existing = if (safeSkip == 0) emptyList() else _cachedQuotes.value.quotes
        val merged = (existing + slice).distinctBy { it.id }
        _cachedQuotes.value = CachedQuotesBundle(
            quotes = merged,
            lastCachedAt = System.currentTimeMillis(),
            isRandomBatch = false,
            totalAvailable = sampleQuotes.size
        )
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

        val batch = sampleQuotes.reversed().take(count.coerceAtLeast(1))
        _cachedQuotes.value = CachedQuotesBundle(
            quotes = batch,
            lastCachedAt = System.currentTimeMillis(),
            isRandomBatch = true,
            totalAvailable = batch.size
        )
        return Result.success(batch)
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
