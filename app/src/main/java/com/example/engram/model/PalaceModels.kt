package com.example.engram.model

/**
 * Discriminator for nodes linked inside a Memory Palace Room.
 */
enum class NodeType {
    CONSTANT,
    LEXICON
}

/**
 * Multi-step workflow status for a Memory Palace Room.
 * Transitions depend on node assignments, mastery thresholds, and passing timed Mastery Trials.
 */
enum class PalaceStatus(val label: String, val guidance: String) {
    EMPTY(
        label = "Unfurnished",
        guidance = "Assign at least 1 Constant or Lexicon node to populate this room."
    ),
    LEARNING(
        label = "In Training",
        guidance = "Practice this room until every assigned node reaches Mastery 3/5."
    ),
    READY_FOR_TRIAL(
        label = "Trial Ready",
        guidance = "All nodes are ready! Pass a Timed Mastery Trial (>= 80% accuracy) to seal this room."
    ),
    MASTERED(
        label = "Mastered",
        guidance = "Palace room sealed! Keep running periodic reviews to preserve retention."
    )
}

/**
 * Icon choices for user-defined Memory Palace Rooms.
 */
enum class PalaceIcon(val key: String, val displayName: String) {
    SHIELD("shield", "Vault"),
    LIBRARY("library", "Library"),
    HOME("home", "Hearth"),
    COMPASS("compass", "Observatory"),
    SPARK("spark", "Atelier");

    companion object {
        fun fromKey(key: String): PalaceIcon = entries.find { it.key == key } ?: SHIELD
    }
}

/**
 * User-defined spatial collection ("Memory Palace Room") grouping Constants and Lexicon phrases.
 */
data class PalaceRoom(
    val id: String,
    val name: String,
    val locusDescription: String,
    val iconKey: String = PalaceIcon.SHIELD.key,
    val targetMastery: Int = 4,
    val passedTrialCount: Int = 0,
    val lastTrialPassedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Persistent relational assignment between a PalaceRoom and a ConstantItem or LexiconItem,
 * including an optional Method-of-Loci spatial placement note (e.g. "Pinned on the brass desk lamp").
 */
data class PalaceNodeLink(
    val roomId: String,
    val nodeId: String,
    val nodeType: NodeType,
    val locusCueNote: String = "",
    val addedAt: Long = System.currentTimeMillis()
)

/**
 * Computed relational aggregate for displaying a Palace Room along with its linked memory nodes,
 * mastery progress, and workflow stage.
 */
data class PalaceRoomSummary(
    val room: PalaceRoom,
    val linkedConstants: List<ConstantItem>,
    val linkedLexicon: List<LexiconItem>,
    val links: List<PalaceNodeLink>
) {
    val totalNodes: Int
        get() = linkedConstants.size + linkedLexicon.size

    val averageMastery: Float
        get() {
            if (totalNodes == 0) return 0f
            val total = linkedConstants.sumOf { it.masteryLevel } + linkedLexicon.sumOf { it.masteryLevel }
            return total.toFloat() / totalNodes.toFloat()
        }

    val progressFraction: Float
        get() {
            val target = room.targetMastery.coerceIn(1, 5).toFloat()
            return (averageMastery / target).coerceIn(0f, 1f)
        }

    val nodesReadyCount: Int
        get() = linkedConstants.count { it.masteryLevel >= 3 } + linkedLexicon.count { it.masteryLevel >= 3 }

    val allNodesReadyForTrial: Boolean
        get() = totalNodes > 0 && nodesReadyCount == totalNodes

    val status: PalaceStatus
        get() = when {
            totalNodes == 0 -> PalaceStatus.EMPTY
            room.passedTrialCount > 0 && averageMastery >= (room.targetMastery.coerceIn(1, 5) - 0.5f) -> PalaceStatus.MASTERED
            allNodesReadyForTrial -> PalaceStatus.READY_FOR_TRIAL
            else -> PalaceStatus.LEARNING
        }

    fun cueFor(nodeId: String, type: NodeType): String =
        links.firstOrNull { it.nodeId == nodeId && it.nodeType == type }?.locusCueNote.orEmpty()
}

/**
 * Modes recorded in persistent recall session history.
 */
enum class RecallMode(val displayName: String) {
    UNTIMED("Active Recall"),
    TIMED("15s Timed Challenge"),
    ROOM_DRILL("Palace Room Drill"),
    ROOM_TRIAL("Palace Mastery Trial");

    companion object {
        fun fromName(name: String): RecallMode = entries.find { it.name == name } ?: UNTIMED
    }
}

/**
 * Persistent record of a completed recall drill or timed trial session.
 */
data class RecallSessionRecord(
    val id: String,
    val timestamp: Long,
    val mode: RecallMode,
    val roomId: String? = null,
    val roomName: String? = null,
    val totalCards: Int,
    val correctCount: Int,
    val sentencesWritten: Int,
    val durationSeconds: Int
) {
    val accuracyPercent: Int
        get() = if (totalCards > 0) ((correctCount * 100f) / totalCards).toInt().coerceIn(0, 100) else 0

    val passedMasteryTrial: Boolean
        get() = mode == RecallMode.ROOM_TRIAL && totalCards > 0 && accuracyPercent >= 80
}
