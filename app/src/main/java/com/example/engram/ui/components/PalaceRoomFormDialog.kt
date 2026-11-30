package com.example.engram.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engram.model.PalaceIcon
import com.example.engram.model.PalaceRoom

fun palaceIconVector(iconKey: String): ImageVector = when (PalaceIcon.fromKey(iconKey)) {
    PalaceIcon.SHIELD -> Icons.Default.Shield
    PalaceIcon.LIBRARY -> Icons.AutoMirrored.Filled.MenuBook
    PalaceIcon.HOME -> Icons.Default.Home
    PalaceIcon.COMPASS -> Icons.Default.Explore
    PalaceIcon.SPARK -> Icons.Default.AutoAwesome
}

/**
 * Validated Create / Edit dialog for user-defined Memory Palace Rooms.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PalaceRoomFormDialog(
    editingRoom: PalaceRoom? = null,
    onDismissRequest: () -> Unit,
    onSave: (name: String, locusDescription: String, iconKey: String, targetMastery: Int) -> Unit
) {
    val stateKey = editingRoom?.id ?: "new_palace_room"
    val isEdit = editingRoom != null

    var name by rememberSaveable(stateKey) { mutableStateOf(editingRoom?.name ?: "") }
    var locusDescription by rememberSaveable(stateKey) { mutableStateOf(editingRoom?.locusDescription ?: "") }
    var selectedIconKey by rememberSaveable(stateKey) { mutableStateOf(editingRoom?.iconKey ?: PalaceIcon.SHIELD.key) }
    var targetMastery by rememberSaveable(stateKey) { mutableIntStateOf(editingRoom?.targetMastery ?: 4) }
    var showErrors by rememberSaveable(stateKey) { mutableStateOf(false) }

    val nameError = when {
        name.trim().isEmpty() -> "Room name is required."
        name.trim().length < 2 -> "Room name must be at least 2 characters."
        name.trim().length > 48 -> "Room name must be 48 characters or fewer."
        else -> null
    }
    val descriptionError = when {
        locusDescription.trim().isEmpty() -> "Describe the mental space / locus anchor."
        locusDescription.trim().length < 5 -> "Description must be at least 5 characters."
        locusDescription.trim().length > 180 -> "Description must be 180 characters or fewer."
        else -> null
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isEdit) "Edit Palace Room" else "New Memory Palace Room",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Design a spatial room to group & master memory nodes",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(onClick = onDismissRequest) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Room Name *") },
                    placeholder = { Text("e.g. Emergency Desk, Poetic Conservatory") },
                    isError = showErrors && nameError != null,
                    supportingText = if (showErrors && nameError != null) {
                        { Text(nameError) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = locusDescription,
                    onValueChange = { locusDescription = it },
                    label = { Text("Spatial Locus Description *") },
                    placeholder = { Text("Visualize the physical place where these memories live...") },
                    isError = showErrors && descriptionError != null,
                    supportingText = {
                        if (showErrors && descriptionError != null) {
                            Text(descriptionError)
                        } else {
                            Text("${locusDescription.trim().length}/180 characters")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Room Emblem",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PalaceIcon.entries.forEach { iconOption ->
                        FilterChip(
                            selected = selectedIconKey == iconOption.key,
                            onClick = { selectedIconKey = iconOption.key },
                            label = { Text(iconOption.displayName, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    imageVector = palaceIconVector(iconOption.key),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Mastery Goal to Seal Room ($targetMastery / 5 average)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 4, 5).forEach { goal ->
                        FilterChip(
                            selected = targetMastery == goal,
                            onClick = { targetMastery = goal },
                            label = { Text("Level $goal/5") },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onDismissRequest,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            showErrors = true
                            if (nameError != null || descriptionError != null) return@Button
                            onSave(name, locusDescription, selectedIconKey, targetMastery)
                            onDismissRequest()
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isEdit) Icons.Default.Save else Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isEdit) "Save Room" else "Create Room")
                    }
                }
            }
        }
    }
}
