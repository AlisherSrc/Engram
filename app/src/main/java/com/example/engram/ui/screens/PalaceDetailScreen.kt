package com.example.engram.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.engram.model.ConstantItem
import com.example.engram.model.LexiconItem
import com.example.engram.model.NodeType
import com.example.engram.model.PalaceRoomSummary
import com.example.engram.model.PalaceStatus
import com.example.engram.ui.components.DeleteConfirmationDialog
import com.example.engram.ui.components.MasteryIndicator
import com.example.engram.ui.components.palaceIconVector
import java.util.Locale

private data class LinkedNodeRow(
    val nodeId: String,
    val nodeType: NodeType,
    val title: String,
    val subtitle: String,
    val masteryLevel: Int,
    val locusCueNote: String
)

/**
 * Detail screen for a Memory Palace Room.
 * Features:
 * - 4-stage Mastery Workflow Stepper with live condition tracking.
 * - Room-scoped Untimed Drill and Timed Mastery Trial launches.
 * - Interactive node assignment dialog linking Constants & Lexicon items with spatial locus cues.
 * - Inline spatial cue note editing and unlinking.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PalaceDetailScreen(
    summary: PalaceRoomSummary?,
    allConstants: List<ConstantItem>,
    allLexicon: List<LexiconItem>,
    onNavigateBack: () -> Unit,
    onEditRoom: () -> Unit,
    onDeleteRoomConfirmed: () -> Unit,
    onStartRoomDrill: (isTimedTrial: Boolean) -> Unit,
    onAssignNode: (nodeId: String, nodeType: NodeType, cueNote: String) -> Unit,
    onUpdateCue: (nodeId: String, nodeType: NodeType, cueNote: String) -> Unit,
    onRemoveNode: (nodeId: String, nodeType: NodeType) -> Unit,
    onOpenConstantDetail: (constantId: String) -> Unit,
    onOpenLexiconDetail: (lexiconId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showAssignNodesDialog by rememberSaveable { mutableStateOf(false) }
    var editingCueNodeId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingCueNodeTypeName by rememberSaveable { mutableStateOf<String?>(null) }
    var editingCueDraft by rememberSaveable { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = summary?.room?.name ?: "Palace Room",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (summary != null) {
                        IconButton(onClick = onEditRoom) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Palace Room",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete Palace Room",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        if (summary == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Memory Palace Room not found",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onNavigateBack) {
                        Text("Back to Palaces")
                    }
                }
            }
            return@Scaffold
        }

        val statusColor = statusBadgeColor(summary.status)
        val linkedRows = buildList {
            summary.linkedConstants.forEach { c ->
                add(
                    LinkedNodeRow(
                        nodeId = c.id,
                        nodeType = NodeType.CONSTANT,
                        title = c.title,
                        subtitle = c.category.displayName,
                        masteryLevel = c.masteryLevel,
                        locusCueNote = summary.cueFor(c.id, NodeType.CONSTANT)
                    )
                )
            }
            summary.linkedLexicon.forEach { l ->
                add(
                    LinkedNodeRow(
                        nodeId = l.id,
                        nodeType = NodeType.LEXICON,
                        title = l.title,
                        subtitle = "${l.language} • ${l.tag}",
                        masteryLevel = l.masteryLevel,
                        locusCueNote = summary.cueFor(l.id, NodeType.LEXICON)
                    )
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Header Card
            item(key = "room_hero") {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(statusColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = palaceIconVector(summary.room.iconKey),
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = summary.status.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = statusColor
                                    )
                                    Text(
                                        text = "Goal: ${summary.room.targetMastery}.0/5 • ${summary.room.passedTrialCount} Trial(s) Passed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = String.format(Locale.US, "%.1f/5", summary.averageMastery),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = statusColor
                            )
                        }

                        Text(
                            text = summary.room.locusDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        LinearProgressIndicator(
                            progress = { summary.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = statusColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }

            // 4-Stage Mastery Workflow Card
            item(key = "workflow_stepper") {
                WorkflowStepperCard(summary = summary)
            }

            // Room Drill & Assignment Action Buttons
            item(key = "room_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onStartRoomDrill(true) },
                            enabled = summary.totalNodes > 0,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mastery Trial", maxLines = 1)
                        }

                        FilledTonalButton(
                            onClick = { onStartRoomDrill(false) },
                            enabled = summary.totalNodes > 0,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Drill Room", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = { showAssignNodesDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Assign / Manage Memory Nodes (${summary.totalNodes})")
                    }
                }
            }

            // Linked Nodes Section Header
            item(key = "linked_nodes_header") {
                Text(
                    text = "Placed Memory Nodes (${linkedRows.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (linkedRows.isEmpty()) {
                item(key = "empty_room_nodes") {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "This Room is Empty",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Place Constants or Lexicon phrases into this spatial room to unlock Room Drills and Mastery Trials.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(
                    items = linkedRows,
                    key = { "${it.nodeType.name}_${it.nodeId}" }
                ) { row ->
                    LinkedPalaceNodeCard(
                        row = row,
                        onOpenDetail = {
                            if (row.nodeType == NodeType.CONSTANT) {
                                onOpenConstantDetail(row.nodeId)
                            } else {
                                onOpenLexiconDetail(row.nodeId)
                            }
                        },
                        onEditCue = {
                            editingCueNodeId = row.nodeId
                            editingCueNodeTypeName = row.nodeType.name
                            editingCueDraft = row.locusCueNote
                        },
                        onRemove = { onRemoveNode(row.nodeId, row.nodeType) }
                    )
                }
            }
        }
    }

    if (showDeleteDialog && summary != null) {
        DeleteConfirmationDialog(
            title = "Delete Palace Room?",
            message = "Delete \"${summary.room.name}\" permanently? Assigned Constants and Lexicon phrases remain safe in your Vault and Lexicon.",
            onConfirm = {
                showDeleteDialog = false
                onDeleteRoomConfirmed()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showAssignNodesDialog && summary != null) {
        AssignNodesToPalaceDialog(
            summary = summary,
            allConstants = allConstants,
            allLexicon = allLexicon,
            onToggleNode = { nodeId, nodeType, assign ->
                if (assign) {
                    onAssignNode(nodeId, nodeType, "")
                } else {
                    onRemoveNode(nodeId, nodeType)
                }
            },
            onDismiss = { showAssignNodesDialog = false }
        )
    }

    if (editingCueNodeId != null && editingCueNodeTypeName != null) {
        AlertDialog(
            onDismissRequest = {
                editingCueNodeId = null
                editingCueNodeTypeName = null
            },
            title = { Text("Spatial Locus Cue", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Anchor this memory to a specific object or corner inside this Palace Room:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editingCueDraft,
                        onValueChange = { editingCueDraft = it },
                        label = { Text("Locus Anchor Note") },
                        placeholder = { Text("e.g. Carved into the oak bookshelf left frame") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val nodeId = editingCueNodeId ?: return@TextButton
                        val type = runCatching { NodeType.valueOf(editingCueNodeTypeName ?: "") }
                            .getOrDefault(NodeType.CONSTANT)
                        onUpdateCue(nodeId, type, editingCueDraft)
                        editingCueNodeId = null
                        editingCueNodeTypeName = null
                    }
                ) {
                    Text("Save Cue", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingCueNodeId = null
                        editingCueNodeTypeName = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun WorkflowStepperCard(summary: PalaceRoomSummary) {
    val stage1Done = summary.totalNodes > 0
    val stage2Done = summary.allNodesReadyForTrial
    val stage3Done = summary.room.passedTrialCount > 0
    val stage4Done = summary.status == PalaceStatus.MASTERED

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Mastery Sealing Workflow",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            WorkflowStepRow(
                title = "1. Furnish Room",
                subtitle = if (stage1Done) "${summary.totalNodes} node(s) assigned" else "Assign at least 1 Constant or Lexicon node",
                completed = stage1Done
            )
            WorkflowStepRow(
                title = "2. Build Baseline Mastery",
                subtitle = "${summary.nodesReadyCount}/${summary.totalNodes} nodes at Mastery >= 3/5",
                completed = stage2Done
            )
            WorkflowStepRow(
                title = "3. Pass Timed Mastery Trial",
                subtitle = if (stage3Done) "Passed ${summary.room.passedTrialCount} timed trial(s) (>= 80%)" else "Complete a 15s Timed Mastery Trial with >= 80% accuracy",
                completed = stage3Done
            )
            WorkflowStepRow(
                title = "4. Seal Memory Palace Room",
                subtitle = if (stage4Done) "Sealed! Target mastery goal achieved" else "Reach target avg ${summary.room.targetMastery}.0/5 and pass a trial",
                completed = stage4Done,
                isSeal = true
            )
        }
    }
}

@Composable
private fun WorkflowStepRow(
    title: String,
    subtitle: String,
    completed: Boolean,
    isSeal: Boolean = false
) {
    val tint = when {
        completed && isSeal -> MaterialTheme.colorScheme.tertiary
        completed -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = when {
                completed && isSeal -> Icons.Default.Verified
                completed -> Icons.Default.CheckCircle
                else -> Icons.Default.RadioButtonUnchecked
            },
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (completed) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (completed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LinkedPalaceNodeCard(
    row: LinkedNodeRow,
    onOpenDetail: () -> Unit,
    onEditCue: () -> Unit,
    onRemove: () -> Unit
) {
    val isConstant = row.nodeType == NodeType.CONSTANT
    val accent = if (isConstant) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenDetail),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isConstant) Icons.Default.DataObject else Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = row.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = row.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                }

                MasteryIndicator(
                    masteryLevel = row.masteryLevel,
                    onIncrement = onOpenDetail,
                    activeColor = accent
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (row.locusCueNote.isNotBlank()) {
                            "Locus: ${row.locusCueNote}"
                        } else {
                            "Tap pin to add a spatial anchor note"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Row {
                        IconButton(onClick = onEditCue, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Default.EditLocationAlt,
                                contentDescription = "Edit Locus Anchor",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(onClick = onRemove, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Unlink from Room",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssignNodesToPalaceDialog(
    summary: PalaceRoomSummary,
    allConstants: List<ConstantItem>,
    allLexicon: List<LexiconItem>,
    onToggleNode: (nodeId: String, nodeType: NodeType, assign: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val linkedConstantIds = summary.linkedConstants.map { it.id }.toSet()
    val linkedLexiconIds = summary.linkedLexicon.map { it.id }.toSet()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Assign Nodes to ${summary.room.name}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (allConstants.isNotEmpty()) {
                    Text(
                        text = "Vital Constants",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    allConstants.forEach { item ->
                        val checked = item.id in linkedConstantIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggleNode(item.id, NodeType.CONSTANT, !checked) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleNode(item.id, NodeType.CONSTANT, it) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(item.title, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${item.category.displayName} • Mastery ${item.masteryLevel}/5",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (allLexicon.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Wordsmith Lexicon",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    allLexicon.forEach { item ->
                        val checked = item.id in linkedLexiconIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggleNode(item.id, NodeType.LEXICON, !checked) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleNode(item.id, NodeType.LEXICON, it) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(item.title, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${item.language} ${item.tag} • Mastery ${item.masteryLevel}/5",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}
