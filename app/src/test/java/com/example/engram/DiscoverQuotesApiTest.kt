package com.example.engram

import com.example.engram.data.remote.QuoteDto
import com.example.engram.data.remote.QuotesApiService
import com.example.engram.data.remote.QuotesPageDto
import com.example.engram.data.remote.toDomain
import com.example.engram.data.repository.FakeQuotesRepository
import com.example.engram.data.repository.InMemoryEngramRepository
import com.example.engram.data.repository.NetworkQuotesRepository
import com.example.engram.model.RemoteQuote
import com.example.engram.viewmodel.DiscoverQuotesUiState
import com.example.engram.viewmodel.PresqueVuViewModel
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.UnknownHostException

/**
 * Unit tests verifying Task 4 REST API integration:
 * - Gson DTO deserialization and domain mapping
 * - Coroutine-based [NetworkQuotesRepository] success and network error mapping
 * - [PresqueVuViewModel] Loading -> Success, Error -> Retry, Pagination, Random Shuffle,
 *   and saving remote quotes into the local Room-backed Wordsmith Lexicon.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverQuotesApiTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun quotesPageDto_gsonDeserializationAndDomainMapping_handlesFieldsAndBlankAuthor() {
        val rawJson = """
            {
              "quotes": [
                {"id": 11, "quote": "  The mind is everything. What you think you become. ", "author": "Buddha"},
                {"id": 12, "quote": "Words build worlds.", "author": "   "}
              ],
              "total": 1454,
              "skip": 10,
              "limit": 2
            }
        """.trimIndent()

        val dto = Gson().fromJson(rawJson, QuotesPageDto::class.java)
        val page = dto.toDomain()

        assertEquals(2, page.quotes.size)
        assertEquals(1454, page.total)
        assertEquals(10, page.skip)
        assertTrue(page.hasMore)
        assertEquals("The mind is everything. What you think you become.", page.quotes[0].quote)
        assertEquals("Buddha", page.quotes[0].author)
        assertEquals("#Philosophy", page.quotes[0].suggestedTag)
        assertEquals("Unknown Author", page.quotes[1].author)
    }

    @Test
    fun networkQuotesRepository_returnsSuccessAndMapsUnknownHostError() = runTest(testDispatcher) {
        val successService = object : QuotesApiService {
            override suspend fun getQuotes(limit: Int, skip: Int): QuotesPageDto =
                QuotesPageDto(
                    quotes = listOf(QuoteDto(id = 1, quote = "Stars shine in silence.", author = "Rumi")),
                    total = 50,
                    skip = skip,
                    limit = limit
                )

            override suspend fun getRandomQuotes(count: Int): List<QuoteDto> =
                listOf(QuoteDto(id = 7, quote = "Dream deeper.", author = "Le Guin"))
        }

        val repo = NetworkQuotesRepository(successService, ioDispatcher = testDispatcher)
        val pageResult = repo.fetchQuotesPage(limit = 10, skip = 0)
        assertTrue(pageResult.isSuccess)
        assertEquals("Rumi", pageResult.getOrThrow().quotes.first().author)

        val failingService = object : QuotesApiService {
            override suspend fun getQuotes(limit: Int, skip: Int): QuotesPageDto {
                throw UnknownHostException("dummyjson.com")
            }

            override suspend fun getRandomQuotes(count: Int): List<QuoteDto> {
                throw UnknownHostException("dummyjson.com")
            }
        }
        val failingRepo = NetworkQuotesRepository(failingService, ioDispatcher = testDispatcher)
        val errorResult = failingRepo.fetchQuotesPage()
        assertTrue(errorResult.isFailure)
        assertTrue(errorResult.exceptionOrNull()!!.message!!.contains("No internet connection"))
    }

    @Test
    fun viewModel_loadDiscoverQuotes_transitionsLoadingToSuccessAndSupportsPagination() = runTest(testDispatcher) {
        val sampleQuotes = (1..6).map { index ->
            RemoteQuote(id = index, quote = "Literary quote number $index", author = "Author $index")
        }
        val fakeQuotesRepo = FakeQuotesRepository(
            sampleQuotes = sampleQuotes,
            simulatedDelayMs = 100L
        )
        val viewModel = PresqueVuViewModel(
            repository = InMemoryEngramRepository(seedImmediately = true),
            quotesRepository = fakeQuotesRepo
        )

        // Trigger initial load with page size 4 and assert Loading state while in-flight
        viewModel.loadDiscoverQuotes(pageSize = 4)
        runCurrent()
        assertTrue(viewModel.uiState.value.discoverQuotesState is DiscoverQuotesUiState.Loading)

        advanceUntilIdle()
        val firstPageState = viewModel.uiState.value.discoverQuotesState as DiscoverQuotesUiState.Success
        assertEquals(4, firstPageState.quotes.size)
        assertEquals(6, firstPageState.totalAvailable)
        assertTrue(firstPageState.canLoadMore)
        assertFalse(firstPageState.isRandomMode)

        // Load second page
        viewModel.loadMoreDiscoverQuotes(pageSize = 4)
        advanceUntilIdle()
        val secondPageState = viewModel.uiState.value.discoverQuotesState as DiscoverQuotesUiState.Success
        assertEquals(6, secondPageState.quotes.size)
        assertFalse(secondPageState.canLoadMore)
    }

    @Test
    fun viewModel_loadDiscoverQuotes_handlesErrorAndRecoversOnRetry() = runTest(testDispatcher) {
        val fakeQuotesRepo = FakeQuotesRepository(
            shouldFail = true,
            failureMessage = "No internet connection",
            simulatedDelayMs = 100L
        )
        val viewModel = PresqueVuViewModel(
            repository = InMemoryEngramRepository(seedImmediately = true),
            quotesRepository = fakeQuotesRepo
        )

        viewModel.loadDiscoverQuotes()
        runCurrent()
        assertTrue(viewModel.uiState.value.discoverQuotesState is DiscoverQuotesUiState.Loading)

        advanceUntilIdle()
        val errorState = viewModel.uiState.value.discoverQuotesState
        assertTrue(errorState is DiscoverQuotesUiState.Error)
        assertEquals("No internet connection", (errorState as DiscoverQuotesUiState.Error).message)

        // Recover network and retry -> transitions back through Loading to Success
        fakeQuotesRepo.shouldFail = false
        viewModel.loadDiscoverQuotes()
        runCurrent()
        assertTrue(viewModel.uiState.value.discoverQuotesState is DiscoverQuotesUiState.Loading)

        advanceUntilIdle()
        val recoveredState = viewModel.uiState.value.discoverQuotesState
        assertTrue(recoveredState is DiscoverQuotesUiState.Success)
        assertTrue((recoveredState as DiscoverQuotesUiState.Success).quotes.isNotEmpty())
    }

    @Test
    fun viewModel_shuffleAndSaveRemoteQuoteToLexicon_persistsWithoutDuplicates() = runTest(testDispatcher) {
        val fakeQuotesRepo = FakeQuotesRepository()
        val viewModel = PresqueVuViewModel(
            repository = InMemoryEngramRepository(seedImmediately = true),
            quotesRepository = fakeQuotesRepo
        )

        viewModel.shuffleDiscoverQuotes(count = 3)
        advanceUntilIdle()

        val successState = viewModel.uiState.value.discoverQuotesState as DiscoverQuotesUiState.Success
        assertTrue(successState.isRandomMode)
        assertEquals(3, successState.quotes.size)

        val quoteToSave = successState.quotes.first()
        val lexiconCountBefore = viewModel.uiState.value.lexicon.size

        viewModel.saveRemoteQuoteToLexicon(quoteToSave)
        advanceUntilIdle()

        assertEquals(lexiconCountBefore + 1, viewModel.uiState.value.lexicon.size)
        assertTrue(quoteToSave.quote.trim().lowercase() in viewModel.uiState.value.savedLexiconPhrasesNormalized)

        // Attempting to save the same quote again must not create a duplicate
        viewModel.saveRemoteQuoteToLexicon(quoteToSave)
        advanceUntilIdle()
        assertEquals(lexiconCountBefore + 1, viewModel.uiState.value.lexicon.size)
    }
}
