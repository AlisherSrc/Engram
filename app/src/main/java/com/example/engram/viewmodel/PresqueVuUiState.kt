package com.example.engram.viewmodel

import com.example.engram.model.ConstantCategory
import com.example.engram.model.ConstantItem
import com.example.engram.model.LexiconItem
import com.example.engram.model.NodeType
import com.example.engram.model.PalaceNodeLink
import com.example.engram.model.PalaceRoom
import com.example.engram.model.PalaceRoomSummary
import com.example.engram.model.PalaceStatus
import com.example.engram.model.RecallSessionRecord
import com.example.engram.model.RemoteQuote

/**
 * Represents the lifecycle of asynchronous REST API requests in the Discover screen.
 */
sealed interface DiscoverQuotesUiState {
    data object Loading : DiscoverQuotesUiState

    data class Success(
        val quotes: List<RemoteQuote>,
        val totalAvailable: Int,
        val nextSkip: Int,
        val canLoadMore: Boolean,
        val isLoadingMore: Boolean = false,
        val isRandomMode: Boolean = false,
        val loadMoreError: String? = null,
        val isFromCache: Boolean = false,
        val lastUpdatedAt: Long? = null,
        val isRefreshing: Boolean = false,
        val refreshError: String? = null
    ) : DiscoverQuotesUiState

    data class Error(
        val message: String
    ) : DiscoverQuotesUiState
}

/**
 * Transient user feedback message surfaced in the root SnackbarHost, optionally supporting Undo.
 */
data class UiFeedbackMessage(
    val id: Long,
    val message: String,
    val actionLabel: String? = null
)

/**
 * Immutable UI state for the Presque Vu application.
 * Combines reactive Room database Flows with UI filter, search, and spotlight state.
 */
data class PresqueVuUiState(
    val constants: List<ConstantItem> = emptyList(),
    val lexicon: List<LexiconItem> = emptyList(),
    val palaceRooms: List<PalaceRoom> = emptyList(),
    val palaceLinks: List<PalaceNodeLink> = emptyList(),
    val recallSessions: List<RecallSessionRecord> = emptyList(),
    val selectedConstantCategory: ConstantCategory? = null,
    val selectedLexiconFilter: String? = null,
    val constantsSearchQuery: String = "",
    val lexiconSearchQuery: String = "",
    val spotlightLexiconId: String? = null,
    val feedbackMessage: UiFeedbackMessage? = null,
    val discoverQuotesState: DiscoverQuotesUiState = DiscoverQuotesUiState.Loading,
    val discoverSearchQuery: String = "",
    val isLoaded: Boolean = false
) {
    /**
     * Total memory nodes stored across the entire palace.
     */
    val totalItems: Int
        get() = constants.size + lexicon.size

    /**
     * Total items with mastery level 5.
     */
    val masteredCount: Int
        get() = constants.count { it.masteryLevel >= 5 } + lexicon.count { it.masteryLevel >= 5 }

    /**
     * Items that need active review (mastery level below 3).
     */
    val reviewNeededCount: Int
        get() = constants.count { it.masteryLevel < 3 } + lexicon.count { it.masteryLevel < 3 }

    /**
     * Average overall mastery percentage [0f, 1f].
     */
    val masteryPercentage: Float
        get() = if (totalItems > 0) {
            val totalScore = constants.sumOf { it.masteryLevel } + lexicon.sumOf { it.masteryLevel }
            (totalScore.toFloat() / (totalItems * 5f)).coerceIn(0f, 1f)
        } else 0f

    /**
     * Active spotlight "Phrase of the Day" for the Dashboard.
     */
    val spotlightPhrase: LexiconItem?
        get() = lexicon.find { it.id == spotlightLexiconId } ?: lexicon.firstOrNull()

    /**
     * Filtered constants matching active category chip and live search query.
     */
    val filteredConstants: List<ConstantItem>
        get() {
            val trimmed = constantsSearchQuery.trim().lowercase()
            return constants.filter { item ->
                val matchesCategory = selectedConstantCategory == null || item.category == selectedConstantCategory
                val matchesQuery = trimmed.isEmpty() ||
                    item.title.lowercase().contains(trimmed) ||
                    item.hint.lowercase().contains(trimmed) ||
                    item.category.displayName.lowercase().contains(trimmed) ||
                    item.secretValue.lowercase().contains(trimmed)
                matchesCategory && matchesQuery
            }
        }

    /**
     * Filtered lexicon items matching active tag/language chip and live search query.
     */
    val filteredLexicon: List<LexiconItem>
        get() {
            val trimmed = lexiconSearchQuery.trim().lowercase()
            return lexicon.filter { item ->
                val matchesFilter = when {
                    selectedLexiconFilter == null -> true
                    selectedLexiconFilter.startsWith("#") -> item.tag.equals(selectedLexiconFilter, ignoreCase = true)
                    else -> item.language.equals(selectedLexiconFilter, ignoreCase = true)
                }
                val matchesQuery = trimmed.isEmpty() ||
                    item.phrase.lowercase().contains(trimmed) ||
                    item.meaningOrContext.lowercase().contains(trimmed) ||
                    item.title.lowercase().contains(trimmed) ||
                    item.tag.lowercase().contains(trimmed) ||
                    item.sourceBook.lowercase().contains(trimmed) ||
                    item.language.lowercase().contains(trimmed)
                matchesFilter && matchesQuery
            }
        }

    /**
     * Computed Memory Palace room summaries with linked Constants, Lexicon items, and workflow status.
     */
    val palaceSummaries: List<PalaceRoomSummary>
        get() {
            val constantById = constants.associateBy { it.id }
            val lexiconById = lexicon.associateBy { it.id }
            val linksByRoom = palaceLinks.groupBy { it.roomId }
            return palaceRooms.map { room ->
                val roomLinks = linksByRoom[room.id].orEmpty()
                val linkedConstants = roomLinks
                    .filter { it.nodeType == NodeType.CONSTANT }
                    .mapNotNull { constantById[it.nodeId] }
                val linkedLexicon = roomLinks
                    .filter { it.nodeType == NodeType.LEXICON }
                    .mapNotNull { lexiconById[it.nodeId] }
                PalaceRoomSummary(
                    room = room,
                    linkedConstants = linkedConstants,
                    linkedLexicon = linkedLexicon,
                    links = roomLinks
                )
            }
        }

    val masteredPalacesCount: Int
        get() = palaceSummaries.count { it.status == PalaceStatus.MASTERED }

    val totalSessionsCount: Int
        get() = recallSessions.size

    val averageRecallAccuracy: Int
        get() = if (recallSessions.isEmpty()) 0 else {
            recallSessions.map { it.accuracyPercent }.average().toInt()
        }

    val totalPracticeSentencesWritten: Int
        get() = lexicon.sumOf { it.practiceHistory.size }

    val bestSessionAccuracy: Int
        get() = recallSessions.maxOfOrNull { it.accuracyPercent } ?: 0

    /**
     * Distribution of all memory nodes across mastery levels 0..5.
     */
    val masteryDistribution: Map<Int, Int>
        get() = (0..5).associateWith { level ->
            constants.count { it.masteryLevel == level } + lexicon.count { it.masteryLevel == level }
        }

    fun getConstantById(id: String): ConstantItem? = constants.find { it.id == id }

    fun getLexiconById(id: String): LexiconItem? = lexicon.find { it.id == id }

    fun getPalaceSummaryById(roomId: String): PalaceRoomSummary? =
        palaceSummaries.find { it.room.id == roomId }

    fun getRoomsForNode(nodeId: String, nodeType: NodeType): List<PalaceRoom> {
        val linkedRoomIds = palaceLinks
            .filter { it.nodeId == nodeId && it.nodeType == nodeType }
            .map { it.roomId }
            .toSet()
        return palaceRooms.filter { it.id in linkedRoomIds }
    }

    /**
     * Normalized set of saved Lexicon phrases for quick O(1) duplicate detection on Discover cards.
     */
    val savedLexiconPhrasesNormalized: Set<String>
        get() = lexicon.map { it.phrase.trim().lowercase() }.toSet()
}
