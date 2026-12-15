package com.example.engram.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.engram.data.local.EngramDatabase
import com.example.engram.data.local.InitialSeedData
import com.example.engram.data.local.toDomain
import com.example.engram.data.local.toEntity
import com.example.engram.model.ConstantItem
import com.example.engram.model.LexiconItem
import com.example.engram.model.NodeType
import com.example.engram.model.PalaceNodeLink
import com.example.engram.model.PalaceRoom
import com.example.engram.model.PalaceSnapshot
import com.example.engram.model.RecallSessionRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Repository contract separating UI/ViewModel logic from local storage implementation.
 */
interface EngramRepository {
    val constants: Flow<List<ConstantItem>>
    val lexicon: Flow<List<LexiconItem>>
    val palaceRooms: Flow<List<PalaceRoom>>
    val palaceLinks: Flow<List<PalaceNodeLink>>
    val recallSessions: Flow<List<RecallSessionRecord>>

    suspend fun ensureSeeded()

    // Vital Constants CRUD
    suspend fun insertConstant(item: ConstantItem)
    suspend fun updateConstant(item: ConstantItem)
    suspend fun deleteConstant(id: String)

    // Wordsmith Lexicon CRUD
    suspend fun insertLexicon(item: LexiconItem)
    suspend fun updateLexicon(item: LexiconItem)
    suspend fun deleteLexicon(id: String)

    // Memory Palace Rooms CRUD + Relationships
    suspend fun insertPalaceRoom(room: PalaceRoom)
    suspend fun updatePalaceRoom(room: PalaceRoom)
    suspend fun deletePalaceRoom(roomId: String)
    suspend fun linkNodeToRoom(link: PalaceNodeLink)
    suspend fun updateNodeLocusCue(roomId: String, nodeId: String, nodeType: NodeType, cueNote: String)
    suspend fun unlinkNodeFromRoom(roomId: String, nodeId: String, nodeType: NodeType)
    suspend fun recordRoomTrialPassed(roomId: String, passedAt: Long)

    // Recall Sessions History CRUD
    suspend fun insertRecallSession(session: RecallSessionRecord)
    suspend fun deleteRecallSession(sessionId: String)
    suspend fun clearRecallSessions()

    // Cloud Sync & Background Worker helpers
    suspend fun exportSnapshot(): PalaceSnapshot
    suspend fun replaceAllFromSnapshot(snapshot: PalaceSnapshot)
    suspend fun getReviewNeededCount(): Int
}

/**
 * Room-backed repository implementation using reactive DAOs and transactions.
 */
class RoomEngramRepository(
    private val database: EngramDatabase,
    private val context: Context
) : EngramRepository {

    private val memoryNodeDao = database.memoryNodeDao()
    private val palaceDao = database.palaceDao()
    private val recallSessionDao = database.recallSessionDao()

    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override val constants: Flow<List<ConstantItem>> =
        memoryNodeDao.observeAllConstants().map { list -> list.map { it.toDomain() } }

    override val lexicon: Flow<List<LexiconItem>> =
        memoryNodeDao.observeAllLexicon().map { list -> list.map { it.toDomain() } }

    override val palaceRooms: Flow<List<PalaceRoom>> =
        palaceDao.observeAllRooms().map { list -> list.map { it.toDomain() } }

    override val palaceLinks: Flow<List<PalaceNodeLink>> =
        palaceDao.observeAllLinks().map { list -> list.map { it.toDomain() } }

    override val recallSessions: Flow<List<RecallSessionRecord>> =
        recallSessionDao.observeAllSessions().map { list -> list.map { it.toDomain() } }

    override suspend fun ensureSeeded() {
        if (prefs.getBoolean(KEY_DB_SEEDED, false)) return

        database.withTransaction {
            val isEmpty = memoryNodeDao.getConstantsCount() == 0 &&
                memoryNodeDao.getLexiconCount() == 0 &&
                palaceDao.getRoomCount() == 0
            if (isEmpty) {
                val now = System.currentTimeMillis()
                memoryNodeDao.insertConstants(InitialSeedData.constants(now).map { it.toEntity() })
                memoryNodeDao.insertLexiconItems(InitialSeedData.lexicon(now).map { it.toEntity() })
                palaceDao.insertRooms(InitialSeedData.palaceRooms(now).map { it.toEntity() })
                palaceDao.insertLinks(InitialSeedData.palaceLinks(now).map { it.toEntity() })
                recallSessionDao.insertSessions(InitialSeedData.recallSessions(now).map { it.toEntity() })
            }
        }
        prefs.edit().putBoolean(KEY_DB_SEEDED, true).apply()
    }

    override suspend fun insertConstant(item: ConstantItem) {
        memoryNodeDao.insertConstant(item.toEntity())
    }

    override suspend fun updateConstant(item: ConstantItem) {
        memoryNodeDao.updateConstant(item.toEntity())
    }

    override suspend fun deleteConstant(id: String) {
        database.withTransaction {
            palaceDao.deleteLinksForNode(id, NodeType.CONSTANT.name)
            memoryNodeDao.deleteConstantById(id)
        }
    }

    override suspend fun insertLexicon(item: LexiconItem) {
        memoryNodeDao.insertLexicon(item.toEntity())
    }

    override suspend fun updateLexicon(item: LexiconItem) {
        memoryNodeDao.updateLexicon(item.toEntity())
    }

    override suspend fun deleteLexicon(id: String) {
        database.withTransaction {
            palaceDao.deleteLinksForNode(id, NodeType.LEXICON.name)
            memoryNodeDao.deleteLexiconById(id)
        }
    }

    override suspend fun insertPalaceRoom(room: PalaceRoom) {
        palaceDao.insertRoom(room.toEntity())
    }

    override suspend fun updatePalaceRoom(room: PalaceRoom) {
        palaceDao.updateRoom(room.toEntity())
    }

    override suspend fun deletePalaceRoom(roomId: String) {
        palaceDao.deleteRoomById(roomId)
    }

    override suspend fun linkNodeToRoom(link: PalaceNodeLink) {
        palaceDao.insertLink(link.toEntity())
    }

    override suspend fun updateNodeLocusCue(
        roomId: String,
        nodeId: String,
        nodeType: NodeType,
        cueNote: String
    ) {
        palaceDao.updateLinkCue(roomId, nodeId, nodeType.name, cueNote)
    }

    override suspend fun unlinkNodeFromRoom(roomId: String, nodeId: String, nodeType: NodeType) {
        palaceDao.deleteLink(roomId, nodeId, nodeType.name)
    }

    override suspend fun recordRoomTrialPassed(roomId: String, passedAt: Long) {
        val current = palaceDao.getRoomById(roomId) ?: return
        palaceDao.updateRoom(
            current.copy(
                passedTrialCount = current.passedTrialCount + 1,
                lastTrialPassedAt = passedAt
            )
        )
    }

    override suspend fun insertRecallSession(session: RecallSessionRecord) {
        recallSessionDao.insertSession(session.toEntity())
    }

    override suspend fun deleteRecallSession(sessionId: String) {
        recallSessionDao.deleteSessionById(sessionId)
    }

    override suspend fun clearRecallSessions() {
        recallSessionDao.clearAllSessions()
    }

    override suspend fun exportSnapshot(): PalaceSnapshot = database.withTransaction {
        PalaceSnapshot(
            constants = memoryNodeDao.getAllConstantsOnce().map { it.toDomain() },
            lexicon = memoryNodeDao.getAllLexiconOnce().map { it.toDomain() },
            palaceRooms = palaceDao.getAllRoomsOnce().map { it.toDomain() },
            palaceLinks = palaceDao.getAllLinksOnce().map { it.toDomain() },
            recallSessions = recallSessionDao.getAllSessionsOnce().map { it.toDomain() },
            syncedAt = System.currentTimeMillis(),
            hasSnapshot = true
        )
    }

    override suspend fun replaceAllFromSnapshot(snapshot: PalaceSnapshot) {
        database.withTransaction {
            palaceDao.clearAllLinks()
            palaceDao.clearAllRooms()
            memoryNodeDao.clearAllConstants()
            memoryNodeDao.clearAllLexicon()
            recallSessionDao.clearAllSessions()

            memoryNodeDao.insertConstants(snapshot.constants.map { it.toEntity() })
            memoryNodeDao.insertLexiconItems(snapshot.lexicon.map { it.toEntity() })
            palaceDao.insertRooms(snapshot.palaceRooms.map { it.toEntity() })
            val validRoomIds = snapshot.palaceRooms.map { it.id }.toSet()
            palaceDao.insertLinks(
                snapshot.palaceLinks
                    .filter { it.roomId in validRoomIds }
                    .map { it.toEntity() }
            )
            recallSessionDao.insertSessions(snapshot.recallSessions.map { it.toEntity() })
        }
        prefs.edit().putBoolean(KEY_DB_SEEDED, true).apply()
    }

    override suspend fun getReviewNeededCount(): Int {
        return memoryNodeDao.getReviewNeededConstantsCount() +
            memoryNodeDao.getReviewNeededLexiconCount()
    }

    companion object {
        private const val PREFS_NAME = "engram_persistence_prefs"
        private const val KEY_DB_SEEDED = "initial_db_seeded_v1"
    }
}
