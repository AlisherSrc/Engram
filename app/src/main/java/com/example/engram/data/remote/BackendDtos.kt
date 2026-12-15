package com.example.engram.data.remote

import com.example.engram.model.CloudBackupStats
import com.example.engram.model.ConstantCategory
import com.example.engram.model.ConstantItem
import com.example.engram.model.LexiconItem
import com.example.engram.model.NodeType
import com.example.engram.model.PalaceNodeLink
import com.example.engram.model.PalaceRoom
import com.example.engram.model.PalaceSnapshot
import com.example.engram.model.RecallMode
import com.example.engram.model.RecallSessionRecord
import com.example.engram.model.UserProfile
import com.example.engram.model.UserRole
import com.google.gson.annotations.SerializedName

// --- Auth & Profile Request / Response DTOs ---

data class RegisterRequestDto(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("displayName") val displayName: String,
    @SerializedName("bio") val bio: String = "",
    @SerializedName("preferredLanguage") val preferredLanguage: String = "EN"
)

data class LoginRequestDto(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class UpdateProfileRequestDto(
    @SerializedName("displayName") val displayName: String,
    @SerializedName("bio") val bio: String,
    @SerializedName("preferredLanguage") val preferredLanguage: String
)

data class AuthResponseDto(
    @SerializedName("accessToken") val accessToken: String = "",
    @SerializedName("user") val user: UserProfileDto? = null
)

data class ProfileResponseDto(
    @SerializedName("user") val user: UserProfileDto? = null
)

data class LogoutResponseDto(
    @SerializedName("message") val message: String = ""
)

data class HealthResponseDto(
    @SerializedName("status") val status: String = "",
    @SerializedName("service") val service: String = "",
    @SerializedName("timestamp") val timestamp: Long = 0L
)

data class CloudStatsDto(
    @SerializedName("constantsCount") val constantsCount: Int = 0,
    @SerializedName("lexiconCount") val lexiconCount: Int = 0,
    @SerializedName("palaceRoomsCount") val palaceRoomsCount: Int = 0,
    @SerializedName("recallSessionsCount") val recallSessionsCount: Int = 0
)

data class UserProfileDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("email") val email: String = "",
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("bio") val bio: String = "",
    @SerializedName("preferredLanguage") val preferredLanguage: String = "EN",
    @SerializedName("role") val role: String = "AUTHENTICATED",
    @SerializedName("createdAt") val createdAt: Long = 0L,
    @SerializedName("lastSyncAt") val lastSyncAt: Long? = null,
    @SerializedName("cloudStats") val cloudStats: CloudStatsDto? = null
)

data class ApiErrorDto(
    @SerializedName("error") val error: String? = null,
    @SerializedName("code") val code: String? = null
)

// --- Cloud Sync Snapshot DTOs ---

data class ConstantSyncDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("dateAdded") val dateAdded: Long = 0L,
    @SerializedName("masteryLevel") val masteryLevel: Int = 0,
    @SerializedName("secretValue") val secretValue: String = "",
    @SerializedName("category") val category: String = ConstantCategory.CONTACT.name,
    @SerializedName("hint") val hint: String = "",
    @SerializedName("needsDailyPractice") val needsDailyPractice: Boolean = true
)

data class LexiconSyncDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("dateAdded") val dateAdded: Long = 0L,
    @SerializedName("masteryLevel") val masteryLevel: Int = 0,
    @SerializedName("phrase") val phrase: String = "",
    @SerializedName("meaningOrContext") val meaningOrContext: String = "",
    @SerializedName("language") val language: String = "EN",
    @SerializedName("tag") val tag: String = "#Idiom",
    @SerializedName("sourceBook") val sourceBook: String = "",
    @SerializedName("practiceHistory") val practiceHistory: List<String> = emptyList(),
    @SerializedName("inWritingGoals") val inWritingGoals: Boolean = true
)

data class PalaceRoomSyncDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("locusDescription") val locusDescription: String = "",
    @SerializedName("iconKey") val iconKey: String = "palace",
    @SerializedName("targetMastery") val targetMastery: Int = 4,
    @SerializedName("passedTrialCount") val passedTrialCount: Int = 0,
    @SerializedName("lastTrialPassedAt") val lastTrialPassedAt: Long? = null,
    @SerializedName("createdAt") val createdAt: Long = 0L
)

data class PalaceLinkSyncDto(
    @SerializedName("roomId") val roomId: String = "",
    @SerializedName("nodeId") val nodeId: String = "",
    @SerializedName("nodeType") val nodeType: String = NodeType.CONSTANT.name,
    @SerializedName("locusCueNote") val locusCueNote: String = "",
    @SerializedName("addedAt") val addedAt: Long = 0L
)

data class RecallSessionSyncDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("timestamp") val timestamp: Long = 0L,
    @SerializedName("mode") val mode: String = RecallMode.UNTIMED.name,
    @SerializedName("roomId") val roomId: String? = null,
    @SerializedName("roomName") val roomName: String? = null,
    @SerializedName("totalCards") val totalCards: Int = 0,
    @SerializedName("correctCount") val correctCount: Int = 0,
    @SerializedName("sentencesWritten") val sentencesWritten: Int = 0,
    @SerializedName("durationSeconds") val durationSeconds: Int = 1
)

data class SyncSnapshotRequestDto(
    @SerializedName("clientTimestamp") val clientTimestamp: Long,
    @SerializedName("constants") val constants: List<ConstantSyncDto>,
    @SerializedName("lexicon") val lexicon: List<LexiconSyncDto>,
    @SerializedName("palaceRooms") val palaceRooms: List<PalaceRoomSyncDto>,
    @SerializedName("palaceLinks") val palaceLinks: List<PalaceLinkSyncDto>,
    @SerializedName("recallSessions") val recallSessions: List<RecallSessionSyncDto>
)

data class SyncReceiptDto(
    @SerializedName("syncedAt") val syncedAt: Long = 0L,
    @SerializedName("message") val message: String = "",
    @SerializedName("cloudStats") val cloudStats: CloudStatsDto? = null
)

data class SyncSnapshotResponseDto(
    @SerializedName("hasSnapshot") val hasSnapshot: Boolean = false,
    @SerializedName("syncedAt") val syncedAt: Long? = null,
    @SerializedName("constants") val constants: List<ConstantSyncDto> = emptyList(),
    @SerializedName("lexicon") val lexicon: List<LexiconSyncDto> = emptyList(),
    @SerializedName("palaceRooms") val palaceRooms: List<PalaceRoomSyncDto> = emptyList(),
    @SerializedName("palaceLinks") val palaceLinks: List<PalaceLinkSyncDto> = emptyList(),
    @SerializedName("recallSessions") val recallSessions: List<RecallSessionSyncDto> = emptyList()
)

// --- DTO <-> Domain Mappers ---

fun CloudStatsDto.toDomain(): CloudBackupStats = CloudBackupStats(
    constantsCount = constantsCount,
    lexiconCount = lexiconCount,
    palaceRoomsCount = palaceRoomsCount,
    recallSessionsCount = recallSessionsCount
)

fun UserProfileDto.toDomain(): UserProfile = UserProfile(
    id = id,
    email = email,
    displayName = displayName.ifBlank { email.substringBefore("@") },
    bio = bio,
    preferredLanguage = preferredLanguage.ifBlank { "EN" }.uppercase(),
    role = if (role.equals("GUEST", ignoreCase = true)) UserRole.GUEST else UserRole.AUTHENTICATED,
    createdAt = createdAt,
    lastSyncAt = lastSyncAt,
    cloudStats = cloudStats?.toDomain() ?: CloudBackupStats()
)

fun ConstantItem.toSyncDto(): ConstantSyncDto = ConstantSyncDto(
    id = id,
    title = title,
    dateAdded = dateAdded,
    masteryLevel = masteryLevel,
    secretValue = secretValue,
    category = category.name,
    hint = hint,
    needsDailyPractice = needsDailyPractice
)

fun ConstantSyncDto.toDomain(): ConstantItem = ConstantItem(
    id = id,
    title = title,
    dateAdded = dateAdded,
    masteryLevel = masteryLevel.coerceIn(0, 5),
    secretValue = secretValue,
    category = runCatching { ConstantCategory.valueOf(category) }.getOrDefault(ConstantCategory.CONTACT),
    hint = hint,
    needsDailyPractice = needsDailyPractice
)

fun LexiconItem.toSyncDto(): LexiconSyncDto = LexiconSyncDto(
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

fun LexiconSyncDto.toDomain(): LexiconItem = LexiconItem(
    id = id,
    title = title,
    dateAdded = dateAdded,
    masteryLevel = masteryLevel.coerceIn(0, 5),
    phrase = phrase,
    meaningOrContext = meaningOrContext,
    language = language.ifBlank { "EN" }.uppercase(),
    tag = tag.ifBlank { "#Idiom" },
    sourceBook = sourceBook,
    practiceHistory = practiceHistory,
    inWritingGoals = inWritingGoals
)

fun PalaceRoom.toSyncDto(): PalaceRoomSyncDto = PalaceRoomSyncDto(
    id = id,
    name = name,
    locusDescription = locusDescription,
    iconKey = iconKey,
    targetMastery = targetMastery,
    passedTrialCount = passedTrialCount,
    lastTrialPassedAt = lastTrialPassedAt,
    createdAt = createdAt
)

fun PalaceRoomSyncDto.toDomain(): PalaceRoom = PalaceRoom(
    id = id,
    name = name,
    locusDescription = locusDescription,
    iconKey = iconKey,
    targetMastery = targetMastery.coerceIn(3, 5),
    passedTrialCount = passedTrialCount.coerceAtLeast(0),
    lastTrialPassedAt = lastTrialPassedAt,
    createdAt = createdAt
)

fun PalaceNodeLink.toSyncDto(): PalaceLinkSyncDto = PalaceLinkSyncDto(
    roomId = roomId,
    nodeId = nodeId,
    nodeType = nodeType.name,
    locusCueNote = locusCueNote,
    addedAt = addedAt
)

fun PalaceLinkSyncDto.toDomain(): PalaceNodeLink = PalaceNodeLink(
    roomId = roomId,
    nodeId = nodeId,
    nodeType = runCatching { NodeType.valueOf(nodeType) }.getOrDefault(NodeType.CONSTANT),
    locusCueNote = locusCueNote,
    addedAt = addedAt
)

fun RecallSessionRecord.toSyncDto(): RecallSessionSyncDto = RecallSessionSyncDto(
    id = id,
    timestamp = timestamp,
    mode = mode.name,
    roomId = roomId,
    roomName = roomName,
    totalCards = totalCards,
    correctCount = correctCount,
    sentencesWritten = sentencesWritten,
    durationSeconds = durationSeconds
)

fun RecallSessionSyncDto.toDomain(): RecallSessionRecord = RecallSessionRecord(
    id = id,
    timestamp = timestamp,
    mode = RecallMode.fromName(mode),
    roomId = roomId,
    roomName = roomName,
    totalCards = totalCards.coerceAtLeast(1),
    correctCount = correctCount.coerceIn(0, totalCards.coerceAtLeast(1)),
    sentencesWritten = sentencesWritten.coerceAtLeast(0),
    durationSeconds = durationSeconds.coerceAtLeast(1)
)

fun PalaceSnapshot.toRequestDto(): SyncSnapshotRequestDto = SyncSnapshotRequestDto(
    clientTimestamp = System.currentTimeMillis(),
    constants = constants.map { it.toSyncDto() },
    lexicon = lexicon.map { it.toSyncDto() },
    palaceRooms = palaceRooms.map { it.toSyncDto() },
    palaceLinks = palaceLinks.map { it.toSyncDto() },
    recallSessions = recallSessions.map { it.toSyncDto() }
)

fun SyncSnapshotResponseDto.toDomain(): PalaceSnapshot = PalaceSnapshot(
    constants = constants.map { it.toDomain() },
    lexicon = lexicon.map { it.toDomain() },
    palaceRooms = palaceRooms.map { it.toDomain() },
    palaceLinks = palaceLinks.map { it.toDomain() },
    recallSessions = recallSessions.map { it.toDomain() },
    syncedAt = syncedAt,
    hasSnapshot = hasSnapshot
)
