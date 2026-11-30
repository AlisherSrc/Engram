package com.example.engram

import com.example.engram.data.local.EngramConverters
import com.example.engram.data.repository.InMemoryEngramRepository
import com.example.engram.model.ConstantCategory
import com.example.engram.model.NodeType
import com.example.engram.model.PalaceIcon
import com.example.engram.model.PalaceStatus
import com.example.engram.viewmodel.PresqueVuViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for PresqueVuViewModel and EngramConverters verifying:
 * - Reactive StateFlow architecture backed by EngramRepository
 * - Full CRUD (Create, Read, Update, Delete + Undo restore)
 * - Progressive obfuscation recall grading & Wordsmith sentence practice
 * - Memory Palace Rooms relational assignments & multi-step Mastery Trial workflow
 * - Persistent Recall Session history & aggregate statistics
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PresqueVuViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repository: InMemoryEngramRepository
    private lateinit var viewModel: PresqueVuViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = InMemoryEngramRepository(seedImmediately = true)
        viewModel = PresqueVuViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialData_containsRequiredMinimumItemsAndPalaces() {
        val state = viewModel.uiState.value
        assertTrue("Constants must have at least 4 initial items", state.constants.size >= 4)
        assertTrue("Lexicon must have at least 4 initial items", state.lexicon.size >= 4)
        assertTrue("Total items should reflect combined sum", state.totalItems >= 8)
        assertTrue("Initial Palace Rooms should be seeded", state.palaceSummaries.isNotEmpty())
        assertNotNull("Spotlight phrase should not be null", state.spotlightPhrase)
    }

    @Test
    fun addAndUpdateConstant_persistsChangesReactively() {
        val initialSize = viewModel.uiState.value.constants.size
        viewModel.addConstant(
            title = "Office Alarm Code",
            secretValue = "7391#",
            category = ConstantCategory.ADDRESS,
            hint = "Back entrance keypad",
            initialMastery = 2
        )

        val added = viewModel.uiState.value.constants.first()
        assertEquals(initialSize + 1, viewModel.uiState.value.constants.size)
        assertEquals("Office Alarm Code", added.title)
        assertEquals("7391#", added.secretValue)

        viewModel.updateConstant(
            id = added.id,
            title = "Studio Alarm PIN",
            secretValue = "8402#",
            category = ConstantCategory.ID_NUMBER,
            hint = "Updated keypad pin",
            masteryLevel = 4
        )

        val updated = viewModel.uiState.value.getConstantById(added.id)
        assertNotNull(updated)
        assertEquals("Studio Alarm PIN", updated!!.title)
        assertEquals("8402#", updated.secretValue)
        assertEquals(ConstantCategory.ID_NUMBER, updated.category)
        assertEquals(4, updated.masteryLevel)
    }

    @Test
    fun addAndUpdateLexicon_normalizesTagAndUpdatesState() {
        val initialSize = viewModel.uiState.value.lexicon.size
        viewModel.addLexicon(
            title = "Solaris Ocean",
            phrase = "The living ocean was dreaming mathematical structures",
            meaningOrContext = "An incomprehensible alien intelligence manifesting through physical geometry",
            language = "en",
            tag = "Sci-Fi",
            sourceBook = "Solaris (Stanislaw Lem)",
            initialMastery = 1
        )

        val added = viewModel.uiState.value.lexicon.first()
        assertEquals(initialSize + 1, viewModel.uiState.value.lexicon.size)
        assertEquals("#Sci-Fi", added.tag)
        assertEquals("EN", added.language)

        viewModel.updateLexicon(
            id = added.id,
            title = "Solaris Symmetriad",
            phrase = added.phrase,
            meaningOrContext = "A colossal fleeting architecture rising from the sentient sea.",
            language = "EN",
            tag = "#Atmosphere",
            sourceBook = added.sourceBook,
            masteryLevel = 3
        )

        val updated = viewModel.uiState.value.getLexiconById(added.id)
        assertNotNull(updated)
        assertEquals("Solaris Symmetriad", updated!!.title)
        assertEquals("#Atmosphere", updated.tag)
        assertEquals(3, updated.masteryLevel)
    }

    @Test
    fun incrementMastery_cyclesThroughLevels() {
        val testItem = viewModel.uiState.value.constants.first()
        val originalMastery = testItem.masteryLevel

        viewModel.incrementConstantMastery(testItem.id)
        val updatedMastery = viewModel.uiState.value.constants.first { it.id == testItem.id }.masteryLevel

        val expectedNext = if (originalMastery >= 5) 0 else originalMastery + 1
        assertEquals(expectedNext, updatedMastery)
    }

    @Test
    fun recordConstantRecallResult_incrementsOnCorrectAndDecrementsOnFailure() {
        val testItem = viewModel.uiState.value.constants.first { it.masteryLevel in 1..4 }
        val startMastery = testItem.masteryLevel

        viewModel.recordConstantRecallResult(testItem.id, isCorrect = true)
        val afterSuccess = viewModel.uiState.value.constants.first { it.id == testItem.id }.masteryLevel
        assertEquals(startMastery + 1, afterSuccess)

        viewModel.recordConstantRecallResult(testItem.id, isCorrect = false)
        val afterFail = viewModel.uiState.value.constants.first { it.id == testItem.id }.masteryLevel
        assertEquals(startMastery, afterFail)
    }

    @Test
    fun recordLexiconPracticeSentence_savesIntoPracticeHistoryAndIncrementsMastery() {
        val testItem = viewModel.uiState.value.lexicon.first()
        val initialSentenceCount = testItem.practiceHistory.size
        val initialMastery = testItem.masteryLevel

        val testSentence = "We sailed toward the horizon where the neon signs cast reflections."
        viewModel.recordLexiconPracticeSentence(testItem.id, testSentence)

        val updatedItem = viewModel.uiState.value.lexicon.first { it.id == testItem.id }
        assertEquals(initialSentenceCount + 1, updatedItem.practiceHistory.size)
        assertEquals(testSentence, updatedItem.practiceHistory.first())
        assertEquals((initialMastery + 1).coerceAtMost(5), updatedItem.masteryLevel)
    }

    @Test
    fun deleteConstant_andUndo_restoresItemAndRoomLinks() {
        val constant = viewModel.uiState.value.getConstantById("c-1")!!
        val originalLinks = viewModel.uiState.value.palaceLinks.count {
            it.nodeId == constant.id && it.nodeType == NodeType.CONSTANT
        }
        assertTrue("c-1 should start linked to a room", originalLinks > 0)

        viewModel.deleteConstant(constant.id)
        assertFalse(viewModel.uiState.value.constants.any { it.id == constant.id })
        assertEquals(
            0,
            viewModel.uiState.value.palaceLinks.count {
                it.nodeId == constant.id && it.nodeType == NodeType.CONSTANT
            }
        )

        viewModel.undoLastDelete()
        assertTrue(viewModel.uiState.value.constants.any { it.id == constant.id })
        assertEquals(
            originalLinks,
            viewModel.uiState.value.palaceLinks.count {
                it.nodeId == constant.id && it.nodeType == NodeType.CONSTANT
            }
        )
    }

    @Test
    fun palaceRoomWorkflow_transitionsFromEmptyToTrialReadyToMastered() {
        viewModel.createPalaceRoom(
            name = "Vault Atrium",
            locusDescription = "Marble hallway with backlit alcoves",
            iconKey = PalaceIcon.SHIELD.key,
            targetMastery = 4
        )

        val createdRoom = viewModel.uiState.value.palaceSummaries.first { it.room.name == "Vault Atrium" }
        assertEquals(PalaceStatus.EMPTY, createdRoom.status)

        // Assign high-mastery nodes (c-1 has 4, c-2 has 5 -> avg 4.5, all >= 3 -> READY_FOR_TRIAL)
        viewModel.assignNodeToRoom(createdRoom.room.id, "c-1", NodeType.CONSTANT, "Left marble pillar")
        viewModel.assignNodeToRoom(createdRoom.room.id, "c-2", NodeType.CONSTANT, "Right brass door")

        val readySummary = viewModel.uiState.value.getPalaceSummaryById(createdRoom.room.id)!!
        assertEquals(2, readySummary.totalNodes)
        assertEquals(PalaceStatus.READY_FOR_TRIAL, readySummary.status)
        assertEquals("Left marble pillar", readySummary.cueFor("c-1", NodeType.CONSTANT))

        // Update locus cue note
        viewModel.updateNodeLocusCue(createdRoom.room.id, "c-1", NodeType.CONSTANT, "Top cornice engraving")
        assertEquals(
            "Top cornice engraving",
            viewModel.uiState.value.getPalaceSummaryById(createdRoom.room.id)!!.cueFor("c-1", NodeType.CONSTANT)
        )

        // Pass Timed Mastery Trial with 100% accuracy -> transitions to MASTERED and logs session
        val sessionsBefore = viewModel.uiState.value.totalSessionsCount
        viewModel.recordCompletedSession(
            isTimedMode = true,
            roomId = createdRoom.room.id,
            totalCards = 2,
            correctCount = 2,
            sentencesWritten = 0,
            durationSeconds = 19
        )

        val masteredSummary = viewModel.uiState.value.getPalaceSummaryById(createdRoom.room.id)!!
        assertEquals(PalaceStatus.MASTERED, masteredSummary.status)
        assertEquals(1, masteredSummary.room.passedTrialCount)
        assertEquals(sessionsBefore + 1, viewModel.uiState.value.totalSessionsCount)
    }

    @Test
    fun searchAndCategoryFiltering_matchesQueriesReactively() {
        viewModel.setConstantsSearchQuery("Kcell")
        val filtered = viewModel.uiState.value.filteredConstants
        assertFalse(filtered.isEmpty())
        assertTrue(filtered.any { it.hint.contains("Kcell") })

        viewModel.setConstantsSearchQuery("")
        viewModel.setConstantCategoryFilter(ConstantCategory.CONTACT)
        assertTrue(viewModel.uiState.value.filteredConstants.all { it.category == ConstantCategory.CONTACT })

        viewModel.setLexiconFilter("KZ")
        assertTrue(viewModel.uiState.value.filteredLexicon.all { it.language.equals("KZ", ignoreCase = true) })
    }

    @Test
    fun engramConverters_roundTripsUnicodeAndSpecialCharacters() {
        val converters = EngramConverters()
        val input = listOf(
            "C-beams glitter: \"quote\" & newline\nsecond line",
            "Көңіл көк дөнендей алып ұшып тұр",
            ""
        )
        val encoded = converters.fromStringList(input)
        val decoded = converters.toStringList(encoded)
        assertEquals(input, decoded)
        assertEquals(emptyList<String>(), converters.toStringList(converters.fromStringList(emptyList())))
    }
}
