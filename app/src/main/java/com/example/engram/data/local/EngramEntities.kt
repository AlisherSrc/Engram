package com.example.engram.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.engram.model.ConstantCategory
import com.example.engram.model.ConstantItem
import com.example.engram.model.LexiconItem
import com.example.engram.model.NodeType
import com.example.engram.model.PalaceNodeLink
import com.example.engram.model.PalaceRoom
import com.example.engram.model.RecallMode
import com.example.engram.model.RecallSessionRecord

@Entity(tableName = "constants")
data class ConstantEntity(
    @PrimaryKey val id: String,
    val title: String,
    val dateAdded: Long,
    val masteryLevel: Int,
    val secretValue: String,
    val categoryName: String,
    val hint: String,
    val needsDailyPractice: Boolean = true
)

@Entity(tableName = "lexicon_items")
data class LexiconEntity(
    @PrimaryKey val id: String,
    val title: String,
    val dateAdded: Long,
    val masteryLevel: Int,
    val phrase: String,
    val meaningOrContext: String,
    val language: String,
    val tag: String,
    val sourceBook: String,
    val practiceHistory: List<String> = emptyList(),
    val inWritingGoals: Boolean = true
)

@Entity(tableName = "palace_rooms")
data class PalaceRoomEntity(
    @PrimaryKey val id: String,
    val name: String,
    val locusDescription: String,
    val iconKey: String,
    val targetMastery: Int,
    val passedTrialCount: Int,
    val lastTrialPassedAt: Long?,
    val createdAt: Long
)

@Entity(
    tableName = "palace_node_links",
    primaryKeys = ["roomId", "nodeId", "nodeType"],
    foreignKeys = [
        ForeignKey(
            entity = PalaceRoomEntity::class,
            parentColumns = ["id"],
            childColumns = ["roomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["roomId"]), Index(value = ["nodeId", "nodeType"])]
)
data class PalaceNodeLinkEntity(
    val roomId: String,
    val nodeId: String,
    val nodeType: String,
    val locusCueNote: String,
    val addedAt: Long
)

@Entity(tableName = "recall_sessions")
data class RecallSessionEntity(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val modeName: String,
    val roomId: String?,
    val roomName: String?,
    val totalCards: Int,
    val correctCount: Int,
    val sentencesWritten: Int,
    val durationSeconds: Int
)

// --- Domain <-> Entity Mappers ---

fun ConstantEntity.toDomain(): ConstantItem = ConstantItem(
    id = id,
    title = title,
    dateAdded = dateAdded,
    masteryLevel = masteryLevel,
    secretValue = secretValue,
    category = runCatching { ConstantCategory.valueOf(categoryName) }.getOrDefault(ConstantCategory.CONTACT),
    hint = hint,
    needsDailyPractice = needsDailyPractice
)

fun ConstantItem.toEntity(): ConstantEntity = ConstantEntity(
    id = id,
    title = title,
    dateAdded = dateAdded,
    masteryLevel = masteryLevel,
    secretValue = secretValue,
    categoryName = category.name,
    hint = hint,
    needsDailyPractice = needsDailyPractice
)

fun LexiconEntity.toDomain(): LexiconItem = LexiconItem(
    id = id,
    title = title,
    dateAdded = dateAdded,
    masteryLevel = masteryLevel,
    phrase = phrase,
    meaningOrContext = meaningOrContext,
    language = language,
    tag = tag,
    sourceBook = sourceBook,
    practiceHistory = practiceHistory,
    inWritingGoals = inWritingGoals
)

fun LexiconItem.toEntity(): LexiconEntity = LexiconEntity(
    id = id,
    title = title,
    dateAdded = dateAdded,
    masteryLevel = masteryLevel,
    phrase = phrase,
    meaningOrContext = meaningOrContext,
    language = language,
    tag = tag,
    sourceBook = sourceBook,
    practiceHistory = practiceHistory,
    inWritingGoals = inWritingGoals
)

fun PalaceRoomEntity.toDomain(): PalaceRoom = PalaceRoom(
    id = id,
    name = name,
    locusDescription = locusDescription,
    iconKey = iconKey,
    targetMastery = targetMastery,
    passedTrialCount = passedTrialCount,
    lastTrialPassedAt = lastTrialPassedAt,
    createdAt = createdAt
)

fun PalaceRoom.toEntity(): PalaceRoomEntity = PalaceRoomEntity(
    id = id,
    name = name,
    locusDescription = locusDescription,
    iconKey = iconKey,
    targetMastery = targetMastery,
    passedTrialCount = passedTrialCount,
    lastTrialPassedAt = lastTrialPassedAt,
    createdAt = createdAt
)

fun PalaceNodeLinkEntity.toDomain(): PalaceNodeLink = PalaceNodeLink(
    roomId = roomId,
    nodeId = nodeId,
    nodeType = runCatching { NodeType.valueOf(nodeType) }.getOrDefault(NodeType.CONSTANT),
    locusCueNote = locusCueNote,
    addedAt = addedAt
)

fun PalaceNodeLink.toEntity(): PalaceNodeLinkEntity = PalaceNodeLinkEntity(
    roomId = roomId,
    nodeId = nodeId,
    nodeType = nodeType.name,
    locusCueNote = locusCueNote,
    addedAt = addedAt
)

fun RecallSessionEntity.toDomain(): RecallSessionRecord = RecallSessionRecord(
    id = id,
    timestamp = timestamp,
    mode = RecallMode.fromName(modeName),
    roomId = roomId,
    roomName = roomName,
    totalCards = totalCards,
    correctCount = correctCount,
    sentencesWritten = sentencesWritten,
    durationSeconds = durationSeconds
)

fun RecallSessionRecord.toEntity(): RecallSessionEntity = RecallSessionEntity(
    id = id,
    timestamp = timestamp,
    modeName = mode.name,
    roomId = roomId,
    roomName = roomName,
    totalCards = totalCards,
    correctCount = correctCount,
    sentencesWritten = sentencesWritten,
    durationSeconds = durationSeconds
)
