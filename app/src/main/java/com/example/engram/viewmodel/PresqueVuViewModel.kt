package com.example.engram.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.engram.data.remote.QuotesApiService
import com.example.engram.data.repository.EngramRepository
import com.example.engram.data.repository.FakeQuotesRepository
import com.example.engram.data.repository.InMemoryEngramRepository
import com.example.engram.data.repository.QuotesRepository
import com.example.engram.data.repository.SyncRepository
import com.example.engram.model.ConstantCategory
import com.example.engram.model.ConstantItem
import com.example.engram.model.LexiconItem
import com.example.engram.model.NodeType
import com.example.engram.model.PalaceNodeLink
import com.example.engram.model.PalaceRoom
import com.example.engram.model.RecallMode
import com.example.engram.model.RecallSessionRecord
import com.example.engram.model.RemoteQuote
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Holds ephemeral UI-only filter, search, spotlight, and feedback state.
 */
private data class FilterAndFeedbackState(
    val selectedConstantCategory: ConstantCategory? = null,
    val selectedLexiconFilter: String? = null,
    val constantsSearchQuery: String = "",
    val lexiconSearchQuery: String = "",
    val discoverSearchQuery: String = "",
    val spotlightLexiconId: String? = "l-1",
    val feedbackMessage: UiFeedbackMessage? = null
)

/**
 * Snapshot used to support one-tap Undo after deleting a Constant, Lexicon item, or Palace Room.
 */
private sealed class DeletedSnapshot {
    data class ConstantDeleted(
        val item: ConstantItem,
        val links: List<PalaceNodeLink>
    ) : DeletedSnapshot()

    data class LexiconDeleted(
        val item: LexiconItem,
        val links: List<PalaceNodeLink>
    ) : DeletedSnapshot()

    data class PalaceRoomDeleted(
        val room: PalaceRoom,
        val links: List<PalaceNodeLink>
    ) : DeletedSnapshot()

    data class SessionDeleted(
        val session: RecallSessionRecord
    ) : DeletedSnapshot()
}

/**
 * MVVM ViewModel for Presque Vu.
 * Observes reactive Room Flows through [EngramRepository], fetches remote literary quotes
 * asynchronously through [QuotesRepository] (Retrofit + Kotlin Coroutines), and exposes
 * a single immutable [StateFlow] of [PresqueVuUiState].
 */
class PresqueVuViewModel(
    private val repository: EngramRepository = InMemoryEngramRepository(),
    private val quotesRepository: QuotesRepository = FakeQuotesRepository(),
    private val syncRepository: SyncRepository? = null,
    private val onMasteryMilestone: ((roomName: String?, accuracyPercent: Int) -> Unit)? = null
) : ViewModel() {

    private val localUiState = MutableStateFlow(FilterAndFeedbackState())
    private val discoverStateFlow = MutableStateFlow<DiscoverQuotesUiState>(DiscoverQuotesUiState.Loading)
    private var lastDeletedSnapshot: DeletedSnapshot? = null
    private var hasInitiatedDiscoverLoad: Boolean = false
    private var lastDiscoverFetchAt: Long = 0L
    private var activeDiscoverJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    private val dataFlow = combine(
        repository.constants,
        repository.lexicon,
        repository.palaceRooms,
        repository.palaceLinks,
        repository.recallSessions
    ) { constants, lexicon, rooms, links, sessions ->
        DatabaseSnapshot(
            constants = constants,
            lexicon = lexicon,
            rooms = rooms,
            links = links,
            sessions = sessions
        )
    }

    val uiState: StateFlow<PresqueVuUiState> = combine(
        dataFlow,
        localUiState,
        discoverStateFlow
    ) { db, local, discoverState ->
        PresqueVuUiState(
            constants = db.constants,
            lexicon = db.lexicon,
            palaceRooms = db.rooms,
            palaceLinks = db.links,
            recallSessions = db.sessions,
            selectedConstantCategory = local.selectedConstantCategory,
            selectedLexiconFilter = local.selectedLexiconFilter,
            constantsSearchQuery = local.constantsSearchQuery,
            lexiconSearchQuery = local.lexiconSearchQuery,
            discoverSearchQuery = local.discoverSearchQuery,
            spotlightLexiconId = local.spotlightLexiconId,
            feedbackMessage = local.feedbackMessage,
            discoverQuotesState = discoverState,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PresqueVuUiState()
    )

    // --- Search & Filter Mutators ---

    fun setConstantsSearchQuery(query: String) {
        localUiState.update { it.copy(constantsSearchQuery = query) }
    }

    fun setLexiconSearchQuery(query: String) {
        localUiState.update { it.copy(lexiconSearchQuery = query) }
    }

    fun setConstantCategoryFilter(category: ConstantCategory?) {
        localUiState.update { it.copy(selectedConstantCategory = category) }
    }

    fun setLexiconFilter(filter: String?) {
        localUiState.update { it.copy(selectedLexiconFilter = filter) }
    }

    fun refreshSpotlightPhrase() {
        val currentLexicon = uiState.value.lexicon
        if (currentLexicon.isNotEmpty()) {
            val remaining = currentLexicon.filter { it.id != localUiState.value.spotlightLexiconId }
            val next = if (remaining.isNotEmpty()) remaining.random() else currentLexicon.random()
            localUiState.update { it.copy(spotlightLexiconId = next.id) }
        }
    }

    // --- Feedback & Undo ---

    private suspend fun markPendingSync() {
        syncRepository?.markLocalChangePending()
    }

    private fun emitFeedback(message: String, actionLabel: String? = null) {
        localUiState.update {
            it.copy(
                feedbackMessage = UiFeedbackMessage(
                    id = System.nanoTime(),
                    message = message,
                    actionLabel = actionLabel
                )
            )
        }
    }

    fun clearFeedbackMessage() {
        localUiState.update { it.copy(feedbackMessage = null) }
    }

    fun undoLastDelete() {
        val snapshot = lastDeletedSnapshot ?: return
        lastDeletedSnapshot = null
        viewModelScope.launch {
            when (snapshot) {
                is DeletedSnapshot.ConstantDeleted -> {
                    repository.insertConstant(snapshot.item)
                    snapshot.links.forEach { repository.linkNodeToRoom(it) }
                    emitFeedback("Restored \"${snapshot.item.title}\"")
                }

                is DeletedSnapshot.LexiconDeleted -> {
                    repository.insertLexicon(snapshot.item)
                    snapshot.links.forEach { repository.linkNodeToRoom(it) }
                    emitFeedback("Restored \"${snapshot.item.title}\"")
                }

                is DeletedSnapshot.PalaceRoomDeleted -> {
                    repository.insertPalaceRoom(snapshot.room)
                    snapshot.links.forEach { repository.linkNodeToRoom(it) }
                    emitFeedback("Restored room \"${snapshot.room.name}\"")
                }

                is DeletedSnapshot.SessionDeleted -> {
                    repository.insertRecallSession(snapshot.session)
                    emitFeedback("Restored recall session record")
                }
            }
        }
    }

    // --- Vital Constants CRUD ---

    fun addConstant(
        title: String,
        secretValue: String,
        category: ConstantCategory,
        hint: String,
        initialMastery: Int = 0,
        needsDailyPractice: Boolean = true
    ) {
        val trimmedTitle = title.trim()
        val trimmedSecret = secretValue.trim()
        if (trimmedTitle.isEmpty() || trimmedSecret.isEmpty()) return

        val newItem = ConstantItem(
            id = UUID.randomUUID().toString(),
            title = trimmedTitle,
            dateAdded = System.currentTimeMillis(),
            masteryLevel = initialMastery.coerceIn(0, 5),
            secretValue = trimmedSecret,
            category = category,
            hint = hint.trim(),
            needsDailyPractice = needsDailyPractice
        )
        viewModelScope.launch {
            repository.insertConstant(newItem)
            markPendingSync()
            emitFeedback("Saved \"${newItem.title}\" to Vault")
        }
    }

    fun updateConstant(
        id: String,
        title: String,
        secretValue: String,
        category: ConstantCategory,
        hint: String,
        masteryLevel: Int,
        needsDailyPractice: Boolean = true
    ) {
        val existing = uiState.value.getConstantById(id) ?: return
        val trimmedTitle = title.trim()
        val trimmedSecret = secretValue.trim()
        if (trimmedTitle.isEmpty() || trimmedSecret.isEmpty()) return

        val updated = existing.copy(
            title = trimmedTitle,
            secretValue = trimmedSecret,
            category = category,
            hint = hint.trim(),
            masteryLevel = masteryLevel.coerceIn(0, 5),
            needsDailyPractice = needsDailyPractice
        )
        viewModelScope.launch {
            repository.updateConstant(updated)
            markPendingSync()
            emitFeedback("Updated \"${updated.title}\"")
        }
    }

    fun incrementConstantMastery(id: String) {
        val existing = uiState.value.getConstantById(id) ?: return
        val next = if (existing.masteryLevel >= 5) 0 else existing.masteryLevel + 1
        viewModelScope.launch {
            repository.updateConstant(existing.copy(masteryLevel = next))
            markPendingSync()
        }
    }

    fun recordConstantRecallResult(id: String, isCorrect: Boolean) {
        val existing = uiState.value.getConstantById(id) ?: return
        val updated = if (isCorrect) {
            (existing.masteryLevel + 1).coerceAtMost(5)
        } else {
            (existing.masteryLevel - 1).coerceAtLeast(0)
        }
        viewModelScope.launch {
            repository.updateConstant(existing.copy(masteryLevel = updated))
            markPendingSync()
        }
    }

    fun deleteConstant(id: String) {
        val existing = uiState.value.getConstantById(id) ?: return
        val relatedLinks = uiState.value.palaceLinks.filter {
            it.nodeId == id && it.nodeType == NodeType.CONSTANT
        }
        lastDeletedSnapshot = DeletedSnapshot.ConstantDeleted(existing, relatedLinks)
        viewModelScope.launch {
            repository.deleteConstant(id)
            markPendingSync()
            emitFeedback("Deleted \"${existing.title}\"", actionLabel = "Undo")
        }
    }

    // --- Wordsmith Lexicon CRUD ---

    fun addLexicon(
        title: String,
        phrase: String,
        meaningOrContext: String,
        language: String,
        tag: String,
        sourceBook: String,
        initialMastery: Int = 0,
        inWritingGoals: Boolean = true
    ) {
        val trimmedTitle = title.trim()
        val trimmedPhrase = phrase.trim()
        val trimmedMeaning = meaningOrContext.trim()
        if (trimmedTitle.isEmpty() || trimmedPhrase.isEmpty() || trimmedMeaning.isEmpty()) return

        val normalizedTag = tag.trim().let { if (it.startsWith("#")) it else "#$it" }
        val newItem = LexiconItem(
            id = UUID.randomUUID().toString(),
            title = trimmedTitle,
            dateAdded = System.currentTimeMillis(),
            masteryLevel = initialMastery.coerceIn(0, 5),
            phrase = trimmedPhrase,
            meaningOrContext = trimmedMeaning,
            language = language.trim().uppercase(),
            tag = normalizedTag,
            sourceBook = sourceBook.trim(),
            practiceHistory = emptyList(),
            inWritingGoals = inWritingGoals
        )
        viewModelScope.launch {
            repository.insertLexicon(newItem)
            markPendingSync()
            emitFeedback("Saved \"${newItem.title}\" to Lexicon")
        }
    }

    fun updateLexicon(
        id: String,
        title: String,
        phrase: String,
        meaningOrContext: String,
        language: String,
        tag: String,
        sourceBook: String,
        masteryLevel: Int,
        inWritingGoals: Boolean = true
    ) {
        val existing = uiState.value.getLexiconById(id) ?: return
        val trimmedTitle = title.trim()
        val trimmedPhrase = phrase.trim()
        val trimmedMeaning = meaningOrContext.trim()
        if (trimmedTitle.isEmpty() || trimmedPhrase.isEmpty() || trimmedMeaning.isEmpty()) return

        val normalizedTag = tag.trim().let { if (it.startsWith("#")) it else "#$it" }
        val updated = existing.copy(
            title = trimmedTitle,
            phrase = trimmedPhrase,
            meaningOrContext = trimmedMeaning,
            language = language.trim().uppercase(),
            tag = normalizedTag,
            sourceBook = sourceBook.trim(),
            masteryLevel = masteryLevel.coerceIn(0, 5),
            inWritingGoals = inWritingGoals
        )
        viewModelScope.launch {
            repository.updateLexicon(updated)
            markPendingSync()
            emitFeedback("Updated \"${updated.title}\"")
        }
    }

    fun incrementLexiconMastery(id: String) {
        val existing = uiState.value.getLexiconById(id) ?: return
        val next = if (existing.masteryLevel >= 5) 0 else existing.masteryLevel + 1
        viewModelScope.launch {
            repository.updateLexicon(existing.copy(masteryLevel = next))
            markPendingSync()
        }
    }

    fun recordLexiconPracticeSentence(id: String, practiceSentence: String) {
        val trimmed = practiceSentence.trim()
        if (trimmed.isEmpty()) return
        val existing = uiState.value.getLexiconById(id) ?: return

        val updated = existing.copy(
            practiceHistory = listOf(trimmed) + existing.practiceHistory,
            masteryLevel = (existing.masteryLevel + 1).coerceAtMost(5)
        )
        viewModelScope.launch {
            repository.updateLexicon(updated)
            markPendingSync()
        }
    }

    fun deleteLexicon(id: String) {
        val existing = uiState.value.getLexiconById(id) ?: return
        val relatedLinks = uiState.value.palaceLinks.filter {
            it.nodeId == id && it.nodeType == NodeType.LEXICON
        }
        lastDeletedSnapshot = DeletedSnapshot.LexiconDeleted(existing, relatedLinks)
        viewModelScope.launch {
            repository.deleteLexicon(id)
            markPendingSync()
            emitFeedback("Deleted \"${existing.title}\"", actionLabel = "Undo")
        }
    }

    // --- Additional Feature: Memory Palace Rooms & Relationships ---

    fun createPalaceRoom(
        name: String,
        locusDescription: String,
        iconKey: String,
        targetMastery: Int
    ) {
        val trimmedName = name.trim()
        val trimmedDesc = locusDescription.trim()
        if (trimmedName.isEmpty() || trimmedDesc.isEmpty()) return

        val newRoom = PalaceRoom(
            id = UUID.randomUUID().toString(),
            name = trimmedName,
            locusDescription = trimmedDesc,
            iconKey = iconKey,
            targetMastery = targetMastery.coerceIn(3, 5),
            passedTrialCount = 0,
            lastTrialPassedAt = null,
            createdAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.insertPalaceRoom(newRoom)
            markPendingSync()
            emitFeedback("Created Palace Room \"${newRoom.name}\"")
        }
    }

    fun updatePalaceRoom(
        roomId: String,
        name: String,
        locusDescription: String,
        iconKey: String,
        targetMastery: Int
    ) {
        val existing = uiState.value.palaceRooms.find { it.id == roomId } ?: return
        val trimmedName = name.trim()
        val trimmedDesc = locusDescription.trim()
        if (trimmedName.isEmpty() || trimmedDesc.isEmpty()) return

        val updated = existing.copy(
            name = trimmedName,
            locusDescription = trimmedDesc,
            iconKey = iconKey,
            targetMastery = targetMastery.coerceIn(3, 5)
        )
        viewModelScope.launch {
            repository.updatePalaceRoom(updated)
            markPendingSync()
            emitFeedback("Updated room \"${updated.name}\"")
        }
    }

    fun deletePalaceRoom(roomId: String) {
        val existing = uiState.value.palaceRooms.find { it.id == roomId } ?: return
        val roomLinks = uiState.value.palaceLinks.filter { it.roomId == roomId }
        lastDeletedSnapshot = DeletedSnapshot.PalaceRoomDeleted(existing, roomLinks)
        viewModelScope.launch {
            repository.deletePalaceRoom(roomId)
            markPendingSync()
            emitFeedback("Deleted room \"${existing.name}\"", actionLabel = "Undo")
        }
    }

    fun assignNodeToRoom(
        roomId: String,
        nodeId: String,
        nodeType: NodeType,
        locusCueNote: String = ""
    ) {
        val link = PalaceNodeLink(
            roomId = roomId,
            nodeId = nodeId,
            nodeType = nodeType,
            locusCueNote = locusCueNote.trim(),
            addedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.linkNodeToRoom(link)
            emitFeedback("Placed memory node into Palace Room")
        }
    }

    fun updateNodeLocusCue(
        roomId: String,
        nodeId: String,
        nodeType: NodeType,
        cueNote: String
    ) {
        viewModelScope.launch {
            repository.updateNodeLocusCue(roomId, nodeId, nodeType, cueNote.trim())
            emitFeedback("Updated spatial locus cue")
        }
    }

    fun removeNodeFromRoom(
        roomId: String,
        nodeId: String,
        nodeType: NodeType
    ) {
        viewModelScope.launch {
            repository.unlinkNodeFromRoom(roomId, nodeId, nodeType)
            emitFeedback("Removed node from Palace Room")
        }
    }

    // --- Additional Feature: Persistent Recall History & Palace Mastery Trial Transitions ---

    fun recordCompletedSession(
        isTimedMode: Boolean,
        roomId: String?,
        totalCards: Int,
        correctCount: Int,
        sentencesWritten: Int,
        durationSeconds: Int
    ) {
        if (totalCards <= 0) return

        val room = roomId?.let { id -> uiState.value.palaceRooms.find { it.id == id } }
        val mode = when {
            room != null && isTimedMode -> RecallMode.ROOM_TRIAL
            room != null -> RecallMode.ROOM_DRILL
            isTimedMode -> RecallMode.TIMED
            else -> RecallMode.UNTIMED
        }
        val now = System.currentTimeMillis()
        val session = RecallSessionRecord(
            id = UUID.randomUUID().toString(),
            timestamp = now,
            mode = mode,
            roomId = room?.id,
            roomName = room?.name,
            totalCards = totalCards,
            correctCount = correctCount.coerceIn(0, totalCards),
            sentencesWritten = sentencesWritten.coerceAtLeast(0),
            durationSeconds = durationSeconds.coerceAtLeast(1)
        )

        viewModelScope.launch {
            repository.insertRecallSession(session)
            markPendingSync()
            if (room != null && session.passedMasteryTrial) {
                repository.recordRoomTrialPassed(room.id, now)
                onMasteryMilestone?.invoke(room.name, session.accuracyPercent)
                emitFeedback("Mastery Trial passed (${session.accuracyPercent}%)! \"${room.name}\" sealed.")
            } else {
                if (isTimedMode && session.accuracyPercent >= 80) {
                    onMasteryMilestone?.invoke(null, session.accuracyPercent)
                }
                emitFeedback("Recall session logged (${session.accuracyPercent}% accuracy)")
            }
        }
    }

    fun deleteRecallSession(sessionId: String) {
        val existing = uiState.value.recallSessions.find { it.id == sessionId } ?: return
        lastDeletedSnapshot = DeletedSnapshot.SessionDeleted(existing)
        viewModelScope.launch {
            repository.deleteRecallSession(sessionId)
            emitFeedback("Deleted recall session record", actionLabel = "Undo")
        }
    }

    fun clearRecallHistory() {
        viewModelScope.launch {
            repository.clearRecallSessions()
            emitFeedback("Cleared recall session history")
        }
    }

    // --- Task 4 & End-Term: Offline-Cached Remote REST API Discovery (Retrofit + Room) ---

    /**
     * Hydrates the Discover screen from Room cache immediately for offline support,
     * and automatically refreshes from the REST API when cache is empty or stale.
     */
    fun ensureDiscoverQuotesLoaded() {
        val now = System.currentTimeMillis()
        if (hasInitiatedDiscoverLoad && (now - lastDiscoverFetchAt) < DISCOVER_CACHE_TTL_MS) {
            return
        }
        hasInitiatedDiscoverLoad = true
        activeDiscoverJob?.cancel()

        activeDiscoverJob = viewModelScope.launch {
            val cached = quotesRepository.getCachedQuotesOnce()
            val cacheFresh = cached.lastCachedAt != null &&
                (now - cached.lastCachedAt) < DISCOVER_CACHE_TTL_MS

            if (!cached.isEmpty) {
                discoverStateFlow.value = DiscoverQuotesUiState.Success(
                    quotes = cached.quotes,
                    totalAvailable = cached.totalAvailable,
                    nextSkip = cached.quotes.size,
                    canLoadMore = !cached.isRandomBatch && cached.quotes.size < cached.totalAvailable,
                    isLoadingMore = false,
                    isRandomMode = cached.isRandomBatch,
                    loadMoreError = null,
                    isFromCache = true,
                    lastUpdatedAt = cached.lastCachedAt,
                    isRefreshing = !cacheFresh,
                    refreshError = null
                )
                if (cacheFresh) {
                    lastDiscoverFetchAt = cached.lastCachedAt ?: now
                    return@launch
                }
            } else {
                discoverStateFlow.value = DiscoverQuotesUiState.Loading
            }

            val result = quotesRepository.fetchQuotesPage(
                limit = QuotesApiService.DEFAULT_PAGE_SIZE,
                skip = 0
            )
            result.fold(
                onSuccess = { page ->
                    val fetchedAt = System.currentTimeMillis()
                    lastDiscoverFetchAt = fetchedAt
                    discoverStateFlow.value = DiscoverQuotesUiState.Success(
                        quotes = page.quotes,
                        totalAvailable = page.total,
                        nextSkip = page.skip + page.quotes.size,
                        canLoadMore = page.hasMore,
                        isLoadingMore = false,
                        isRandomMode = false,
                        loadMoreError = null,
                        isFromCache = false,
                        lastUpdatedAt = fetchedAt,
                        isRefreshing = false,
                        refreshError = null
                    )
                },
                onFailure = { error ->
                    if (!cached.isEmpty) {
                        discoverStateFlow.value = DiscoverQuotesUiState.Success(
                            quotes = cached.quotes,
                            totalAvailable = cached.totalAvailable,
                            nextSkip = cached.quotes.size,
                            canLoadMore = false,
                            isLoadingMore = false,
                            isRandomMode = cached.isRandomBatch,
                            loadMoreError = null,
                            isFromCache = true,
                            lastUpdatedAt = cached.lastCachedAt,
                            isRefreshing = false,
                            refreshError = error.message ?: "Offline — showing cached quotes."
                        )
                    } else {
                        discoverStateFlow.value = DiscoverQuotesUiState.Error(
                            message = error.message ?: "Unable to fetch quotes from the server."
                        )
                    }
                }
            )
        }
    }

    /**
     * Updates the local search filter applied to fetched Discover quotes.
     */
    fun setDiscoverSearchQuery(query: String) {
        localUiState.update { it.copy(discoverSearchQuery = query) }
    }

    /**
     * Fetches the first page of quotes asynchronously via [QuotesRepository].
     * Transitions through Loading -> Success or Error when no cache exists,
     * or falls back to Room-cached quotes with an offline notice when offline.
     */
    fun loadDiscoverQuotes(
        pageSize: Int = QuotesApiService.DEFAULT_PAGE_SIZE,
        preserveCacheOnError: Boolean = false
    ) {
        hasInitiatedDiscoverLoad = true
        activeDiscoverJob?.cancel()
        val previousSuccess = discoverStateFlow.value as? DiscoverQuotesUiState.Success

        if (preserveCacheOnError && previousSuccess != null) {
            discoverStateFlow.value = previousSuccess.copy(isRefreshing = true, refreshError = null)
        } else {
            discoverStateFlow.value = DiscoverQuotesUiState.Loading
        }

        activeDiscoverJob = viewModelScope.launch {
            val result = quotesRepository.fetchQuotesPage(limit = pageSize, skip = 0)
            result.fold(
                onSuccess = { page ->
                    val fetchedAt = System.currentTimeMillis()
                    lastDiscoverFetchAt = fetchedAt
                    discoverStateFlow.value = DiscoverQuotesUiState.Success(
                        quotes = page.quotes,
                        totalAvailable = page.total,
                        nextSkip = page.skip + page.quotes.size,
                        canLoadMore = page.hasMore,
                        isLoadingMore = false,
                        isRandomMode = false,
                        loadMoreError = null,
                        isFromCache = false,
                        lastUpdatedAt = fetchedAt,
                        isRefreshing = false,
                        refreshError = null
                    )
                },
                onFailure = { error ->
                    val cached = if (preserveCacheOnError) quotesRepository.getCachedQuotesOnce() else null
                    if (preserveCacheOnError && cached != null && !cached.isEmpty) {
                        discoverStateFlow.value = DiscoverQuotesUiState.Success(
                            quotes = cached.quotes,
                            totalAvailable = cached.totalAvailable,
                            nextSkip = cached.quotes.size,
                            canLoadMore = false,
                            isLoadingMore = false,
                            isRandomMode = cached.isRandomBatch,
                            loadMoreError = null,
                            isFromCache = true,
                            lastUpdatedAt = cached.lastCachedAt,
                            isRefreshing = false,
                            refreshError = error.message ?: "Offline — displaying cached quotes."
                        )
                    } else {
                        discoverStateFlow.value = DiscoverQuotesUiState.Error(
                            message = error.message ?: "Unable to fetch quotes from the server."
                        )
                    }
                }
            )
        }
    }

    /**
     * Loads the next paginated slice of quotes and appends it to the current Success state.
     */
    fun loadMoreDiscoverQuotes(pageSize: Int = QuotesApiService.DEFAULT_PAGE_SIZE) {
        val current = discoverStateFlow.value as? DiscoverQuotesUiState.Success ?: return
        if (!current.canLoadMore || current.isLoadingMore || current.isRandomMode) return

        discoverStateFlow.value = current.copy(isLoadingMore = true, loadMoreError = null)

        activeDiscoverJob = viewModelScope.launch {
            val result = quotesRepository.fetchQuotesPage(limit = pageSize, skip = current.nextSkip)
            result.fold(
                onSuccess = { page ->
                    val existingIds = current.quotes.map { it.id }.toHashSet()
                    val merged = current.quotes + page.quotes.filterNot { it.id in existingIds }
                    discoverStateFlow.value = DiscoverQuotesUiState.Success(
                        quotes = merged,
                        totalAvailable = page.total,
                        nextSkip = page.skip + page.quotes.size,
                        canLoadMore = page.hasMore && page.quotes.isNotEmpty(),
                        isLoadingMore = false,
                        isRandomMode = false,
                        loadMoreError = null
                    )
                },
                onFailure = { error ->
                    discoverStateFlow.value = current.copy(
                        isLoadingMore = false,
                        loadMoreError = error.message ?: "Failed to load more quotes."
                    )
                }
            )
        }
    }

    /**
     * Fetches a fresh randomized batch of quotes from GET /quotes/random/{count}.
     */
    fun shuffleDiscoverQuotes(count: Int = QuotesApiService.DEFAULT_RANDOM_COUNT) {
        hasInitiatedDiscoverLoad = true
        activeDiscoverJob?.cancel()
        discoverStateFlow.value = DiscoverQuotesUiState.Loading

        activeDiscoverJob = viewModelScope.launch {
            val result = quotesRepository.fetchRandomQuotes(count = count)
            result.fold(
                onSuccess = { randomQuotes ->
                    discoverStateFlow.value = DiscoverQuotesUiState.Success(
                        quotes = randomQuotes,
                        totalAvailable = randomQuotes.size,
                        nextSkip = randomQuotes.size,
                        canLoadMore = false,
                        isLoadingMore = false,
                        isRandomMode = true,
                        loadMoreError = null
                    )
                },
                onFailure = { error ->
                    discoverStateFlow.value = DiscoverQuotesUiState.Error(
                        message = error.message ?: "Unable to fetch random quotes."
                    )
                }
            )
        }
    }

    /**
     * Imports a remote quote into the user's persistent Room-backed Wordsmith Lexicon.
     */
    fun saveRemoteQuoteToLexicon(remoteQuote: RemoteQuote) {
        val normalizedPhrase = remoteQuote.quote.trim().lowercase()
        if (normalizedPhrase in uiState.value.savedLexiconPhrasesNormalized) {
            emitFeedback("Already saved in Wordsmith Lexicon")
            return
        }

        val newItem = LexiconItem(
            id = UUID.randomUUID().toString(),
            title = remoteQuote.suggestedTitle,
            dateAdded = System.currentTimeMillis(),
            masteryLevel = 1,
            phrase = remoteQuote.quote.trim(),
            meaningOrContext = "Curated literary insight by ${remoteQuote.author}, imported from Discover REST API for active recall and writing practice.",
            language = "EN",
            tag = remoteQuote.suggestedTag,
            sourceBook = remoteQuote.author,
            practiceHistory = emptyList(),
            inWritingGoals = true
        )
        viewModelScope.launch {
            repository.insertLexicon(newItem)
            markPendingSync()
            emitFeedback("Saved quote by ${remoteQuote.author} to Lexicon")
        }
    }

    private data class DatabaseSnapshot(
        val constants: List<ConstantItem>,
        val lexicon: List<LexiconItem>,
        val rooms: List<PalaceRoom>,
        val links: List<PalaceNodeLink>,
        val sessions: List<RecallSessionRecord>
    )

    companion object {
        private const val DISCOVER_CACHE_TTL_MS = 5 * 60 * 1000L

        fun provideFactory(
            repository: EngramRepository,
            quotesRepository: QuotesRepository = FakeQuotesRepository(),
            syncRepository: SyncRepository? = null,
            onMasteryMilestone: ((roomName: String?, accuracyPercent: Int) -> Unit)? = null
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(PresqueVuViewModel::class.java)) {
                        return PresqueVuViewModel(
                            repository = repository,
                            quotesRepository = quotesRepository,
                            syncRepository = syncRepository,
                            onMasteryMilestone = onMasteryMilestone
                        ) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
