package com.example.engram.data.repository

import com.example.engram.data.local.InitialSeedData
import com.example.engram.model.ConstantItem
import com.example.engram.model.LexiconItem
import com.example.engram.model.NodeType
import com.example.engram.model.PalaceNodeLink
import com.example.engram.model.PalaceRoom
import com.example.engram.model.PalaceSnapshot
import com.example.engram.model.RecallSessionRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory implementation of [EngramRepository] used for Jetpack Compose Previews
 * and fast deterministic JVM unit tests.
 */
class InMemoryEngramRepository(
    seedImmediately: Boolean = true
) : EngramRepository {

    private val now = System.currentTimeMillis()
    private val _constants = MutableStateFlow(if (seedImmediately) InitialSeedData.constants(now) else emptyList())
    private val _lexicon = MutableStateFlow(if (seedImmediately) InitialSeedData.lexicon(now) else emptyList())
    private val _rooms = MutableStateFlow(if (seedImmediately) InitialSeedData.palaceRooms(now) else emptyList())
    private val _links = MutableStateFlow(if (seedImmediately) InitialSeedData.palaceLinks(now) else emptyList())
    private val _sessions = MutableStateFlow(if (seedImmediately) InitialSeedData.recallSessions(now) else emptyList())

    override val constants: Flow<List<ConstantItem>> = _constants.asStateFlow()
    override val lexicon: Flow<List<LexiconItem>> = _lexicon.asStateFlow()
    override val palaceRooms: Flow<List<PalaceRoom>> = _rooms.asStateFlow()
    override val palaceLinks: Flow<List<PalaceNodeLink>> = _links.asStateFlow()
    override val recallSessions: Flow<List<RecallSessionRecord>> = _sessions.asStateFlow()

    override suspend fun ensureSeeded() {
        // Already seeded if requested
    }

    override suspend fun insertConstant(item: ConstantItem) {
        _constants.update { list -> listOf(item) + list.filterNot { it.id == item.id } }
    }

    override suspend fun updateConstant(item: ConstantItem) {
        _constants.update { list -> list.map { if (it.id == item.id) item else it } }
    }

    override suspend fun deleteConstant(id: String) {
        _constants.update { list -> list.filterNot { it.id == id } }
        _links.update { list -> list.filterNot { it.nodeId == id && it.nodeType == NodeType.CONSTANT } }
    }

    override suspend fun insertLexicon(item: LexiconItem) {
        _lexicon.update { list -> listOf(item) + list.filterNot { it.id == item.id } }
    }

    override suspend fun updateLexicon(item: LexiconItem) {
        _lexicon.update { list -> list.map { if (it.id == item.id) item else it } }
    }

    override suspend fun deleteLexicon(id: String) {
        _lexicon.update { list -> list.filterNot { it.id == id } }
        _links.update { list -> list.filterNot { it.nodeId == id && it.nodeType == NodeType.LEXICON } }
    }

    override suspend fun insertPalaceRoom(room: PalaceRoom) {
        _rooms.update { list -> listOf(room) + list.filterNot { it.id == room.id } }
    }

    override suspend fun updatePalaceRoom(room: PalaceRoom) {
        _rooms.update { list -> list.map { if (it.id == room.id) room else it } }
    }

    override suspend fun deletePalaceRoom(roomId: String) {
        _rooms.update { list -> list.filterNot { it.id == roomId } }
        _links.update { list -> list.filterNot { it.roomId == roomId } }
    }

    override suspend fun linkNodeToRoom(link: PalaceNodeLink) {
        _links.update { list ->
            val filtered = list.filterNot {
                it.roomId == link.roomId && it.nodeId == link.nodeId && it.nodeType == link.nodeType
            }
            listOf(link) + filtered
        }
    }

    override suspend fun updateNodeLocusCue(
        roomId: String,
        nodeId: String,
        nodeType: NodeType,
        cueNote: String
    ) {
        _links.update { list ->
            list.map {
                if (it.roomId == roomId && it.nodeId == nodeId && it.nodeType == nodeType) {
                    it.copy(locusCueNote = cueNote)
                } else it
            }
        }
    }

    override suspend fun unlinkNodeFromRoom(roomId: String, nodeId: String, nodeType: NodeType) {
        _links.update { list ->
            list.filterNot { it.roomId == roomId && it.nodeId == nodeId && it.nodeType == nodeType }
        }
    }

    override suspend fun recordRoomTrialPassed(roomId: String, passedAt: Long) {
        _rooms.update { list ->
            list.map {
                if (it.id == roomId) {
                    it.copy(passedTrialCount = it.passedTrialCount + 1, lastTrialPassedAt = passedAt)
                } else it
            }
        }
    }

    override suspend fun insertRecallSession(session: RecallSessionRecord) {
        _sessions.update { list -> listOf(session) + list.filterNot { it.id == session.id } }
    }

    override suspend fun deleteRecallSession(sessionId: String) {
        _sessions.update { list -> list.filterNot { it.id == sessionId } }
    }

    override suspend fun clearRecallSessions() {
        _sessions.value = emptyList()
    }

    override suspend fun exportSnapshot(): PalaceSnapshot = PalaceSnapshot(
        constants = _constants.value,
        lexicon = _lexicon.value,
        palaceRooms = _rooms.value,
        palaceLinks = _links.value,
        recallSessions = _sessions.value,
        syncedAt = System.currentTimeMillis(),
        hasSnapshot = true
    )

    override suspend fun replaceAllFromSnapshot(snapshot: PalaceSnapshot) {
        _constants.value = snapshot.constants
        _lexicon.value = snapshot.lexicon
        _rooms.value = snapshot.palaceRooms
        _links.value = snapshot.palaceLinks
        _sessions.value = snapshot.recallSessions
    }

    override suspend fun getReviewNeededCount(): Int {
        return _constants.value.count { it.masteryLevel < 3 } +
            _lexicon.value.count { it.masteryLevel < 3 }
    }
}
