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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engram.model.ConstantCategory
import com.example.engram.model.ConstantItem
import com.example.engram.model.LexiconItem

/**
 * Validated modal form dialog supporting both Creating and Editing Memory Nodes
 * (Vital Constants and Wordsmith Lexicon items).
 *
 * Uses [rememberSaveable] for all form fields so draft edits survive device rotation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddMemoryDialog(
    initialTab: Int = 0,
    editingConstant: ConstantItem? = null,
    editingLexicon: LexiconItem? = null,
    onDismissRequest: () -> Unit,
    onAddConstant: (
        title: String,
        secretValue: String,
        category: ConstantCategory,
        hint: String,
        initialMastery: Int,
        needsDailyPractice: Boolean
    ) -> Unit,
    onUpdateConstant: (
        id: String,
        title: String,
        secretValue: String,
        category: ConstantCategory,
        hint: String,
        masteryLevel: Int,
        needsDailyPractice: Boolean
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onAddLexicon: (
        title: String,
        phrase: String,
        meaning: String,
        language: String,
        tag: String,
        sourceBook: String,
        initialMastery: Int,
        inWritingGoals: Boolean
    ) -> Unit,
    onUpdateLexicon: (
        id: String,
        title: String,
        phrase: String,
        meaning: String,
        language: String,
        tag: String,
        sourceBook: String,
        masteryLevel: Int,
        inWritingGoals: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> }
) {
    val isEditingConstant = editingConstant != null
    val isEditingLexicon = editingLexicon != null
    val isEditMode = isEditingConstant || isEditingLexicon

    val stateKey = editingConstant?.id ?: editingLexicon?.id ?: "new_$initialTab"

    var selectedTab by rememberSaveable(stateKey) {
        mutableIntStateOf(
            when {
                isEditingConstant -> 0
                isEditingLexicon -> 1
                else -> initialTab
            }
        )
    }

    // Constant form state (survives rotation)
    var constantTitle by rememberSaveable(stateKey) { mutableStateOf(editingConstant?.title ?: "") }
    var constantSecretValue by rememberSaveable(stateKey) { mutableStateOf(editingConstant?.secretValue ?: "") }
    var constantCategoryName by rememberSaveable(stateKey) {
        mutableStateOf(editingConstant?.category?.name ?: ConstantCategory.CONTACT.name)
    }
    var constantHint by rememberSaveable(stateKey) { mutableStateOf(editingConstant?.hint ?: "") }
    var constantMastery by rememberSaveable(stateKey) { mutableIntStateOf(editingConstant?.masteryLevel ?: 1) }
    var constantNeedsDailyPractice by rememberSaveable(stateKey) {
        mutableStateOf(editingConstant?.needsDailyPractice ?: true)
    }

    // Lexicon form state (survives rotation)
    var lexiconTitle by rememberSaveable(stateKey) { mutableStateOf(editingLexicon?.title ?: "") }
    var lexiconPhrase by rememberSaveable(stateKey) { mutableStateOf(editingLexicon?.phrase ?: "") }
    var lexiconMeaning by rememberSaveable(stateKey) { mutableStateOf(editingLexicon?.meaningOrContext ?: "") }
    var lexiconLanguage by rememberSaveable(stateKey) { mutableStateOf(editingLexicon?.language ?: "EN") }
    var lexiconTag by rememberSaveable(stateKey) { mutableStateOf(editingLexicon?.tag ?: "#Sci-Fi") }
    var lexiconSourceBook by rememberSaveable(stateKey) { mutableStateOf(editingLexicon?.sourceBook ?: "") }
    var lexiconMastery by rememberSaveable(stateKey) { mutableIntStateOf(editingLexicon?.masteryLevel ?: 1) }
    var lexiconAddToWritingGoals by rememberSaveable(stateKey) {
        mutableStateOf(editingLexicon?.inWritingGoals ?: true)
    }

    // Validation display flag (activated when the user attempts to save)
    var showValidationErrors by rememberSaveable(stateKey) { mutableStateOf(false) }

    // Validation rules
    val constantTitleError = when {
        constantTitle.trim().isEmpty() -> "Title is required."
        constantTitle.trim().length < 2 -> "Title must be at least 2 characters."
        constantTitle.trim().length > 60 -> "Title must be 60 characters or fewer."
        else -> null
    }
    val constantSecretError = when {
        constantSecretValue.trim().isEmpty() -> "Secret value is required."
        constantSecretValue.trim().length < 2 -> "Enter at least 2 characters to memorize."
        constantSecretValue.trim().length > 80 -> "Secret value must be 80 characters or fewer."
        else -> null
    }
    val constantHintError = if (constantHint.trim().length > 160) {
        "Hint must be 160 characters or fewer."
    } else null

    val lexiconTitleError = when {
        lexiconTitle.trim().isEmpty() -> "Phrase title is required."
        lexiconTitle.trim().length < 2 -> "Title must be at least 2 characters."
        lexiconTitle.trim().length > 60 -> "Title must be 60 characters or fewer."
        else -> null
    }
    val lexiconPhraseError = when {
        lexiconPhrase.trim().isEmpty() -> "Expressive phrase or quote is required."
        lexiconPhrase.trim().length < 4 -> "Phrase must be at least 4 characters."
        else -> null
    }
    val lexiconMeaningError = when {
        lexiconMeaning.trim().isEmpty() -> "Meaning or context is required."
        lexiconMeaning.trim().length < 5 -> "Provide at least 5 characters of context."
        else -> null
    }

    val isConstantValid = constantTitleError == null && constantSecretError == null && constantHintError == null
    val isLexiconValid = lexiconTitleError == null && lexiconPhraseError == null && lexiconMeaningError == null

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
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isEditMode) Icons.Default.Edit else Icons.Default.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = when {
                                    isEditingConstant -> "Edit Vital Constant"
                                    isEditingLexicon -> "Edit Lexicon Phrase"
                                    else -> "New Memory Node"
                                },
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isEditMode) {
                                    "Changes persist immediately to local Room storage"
                                } else {
                                    "Preserve knowledge in your mental palace"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(onClick = onDismissRequest) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Dialog",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tab selector shown only when creating a new node
                if (!isEditMode) {
                    PrimaryTabRow(
                        selectedTabIndex = selectedTab,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp))
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = {
                                selectedTab = 0
                                showValidationErrors = false
                            },
                            text = { Text("Constant (Vital)") },
                            icon = {
                                Icon(
                                    Icons.Default.DataObject,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = {
                                selectedTab = 1
                                showValidationErrors = false
                            },
                            text = { Text("Lexicon (Wordsmith)") },
                            icon = {
                                Icon(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (selectedTab == 0) {
                    // Constant Form Inputs
                    OutlinedTextField(
                        value = constantTitle,
                        onValueChange = { constantTitle = it },
                        label = { Text("Node Title *") },
                        placeholder = { Text("e.g. Grandma's Landline, Front Gate Code") },
                        isError = showValidationErrors && constantTitleError != null,
                        supportingText = if (showValidationErrors && constantTitleError != null) {
                            { Text(constantTitleError) }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = constantSecretValue,
                        onValueChange = { constantSecretValue = it },
                        label = { Text("Secret Value to Remember *") },
                        placeholder = { Text("e.g. +7 (701) 555-0142 or #9482") },
                        isError = showValidationErrors && constantSecretError != null,
                        supportingText = if (showValidationErrors && constantSecretError != null) {
                            { Text(constantSecretError) }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ConstantCategory.entries.forEach { category ->
                            FilterChip(
                                selected = constantCategoryName == category.name,
                                onClick = { constantCategoryName = category.name },
                                label = {
                                    Text(
                                        category.displayName,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = constantHint,
                        onValueChange = { constantHint = it },
                        label = { Text("Memory Cue / Hint") },
                        placeholder = { Text("e.g. Kcell prefix, rhyme with door number") },
                        isError = showValidationErrors && constantHintError != null,
                        supportingText = {
                            if (showValidationErrors && constantHintError != null) {
                                Text(constantHintError)
                            } else {
                                Text("${constantHint.trim().length}/160 characters")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Mastery Level ($constantMastery / 5):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    MasteryIndicator(
                        masteryLevel = constantMastery,
                        onIncrement = {
                            constantMastery = if (constantMastery >= 5) 0 else constantMastery + 1
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = constantNeedsDailyPractice,
                            onCheckedChange = { constantNeedsDailyPractice = it }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Mark for daily active recall practice",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    // Lexicon Form Inputs
                    OutlinedTextField(
                        value = lexiconTitle,
                        onValueChange = { lexiconTitle = it },
                        label = { Text("Phrase Concept / Title *") },
                        placeholder = { Text("e.g. Cosmic Melancholy, Cyber Horizon") },
                        isError = showValidationErrors && lexiconTitleError != null,
                        supportingText = if (showValidationErrors && lexiconTitleError != null) {
                            { Text(lexiconTitleError) }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = lexiconPhrase,
                        onValueChange = { lexiconPhrase = it },
                        label = { Text("Expressive Phrase / Quote *") },
                        placeholder = { Text("e.g. C-beams glitter in the dark...") },
                        isError = showValidationErrors && lexiconPhraseError != null,
                        supportingText = if (showValidationErrors && lexiconPhraseError != null) {
                            { Text(lexiconPhraseError) }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = lexiconMeaning,
                        onValueChange = { lexiconMeaning = it },
                        label = { Text("Meaning or Context *") },
                        placeholder = { Text("Literary nuance, feeling, or usage note") },
                        isError = showValidationErrors && lexiconMeaningError != null,
                        supportingText = if (showValidationErrors && lexiconMeaningError != null) {
                            { Text(lexiconMeaningError) }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Language & Tag",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("EN", "RU", "KZ").forEach { lang ->
                            FilterChip(
                                selected = lexiconLanguage == lang,
                                onClick = { lexiconLanguage = lang },
                                label = { Text(lang) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("#Sci-Fi", "#Atmosphere", "#Idiom", "#Poetic").forEach { tag ->
                            FilterChip(
                                selected = lexiconTag == tag,
                                onClick = { lexiconTag = tag },
                                label = { Text(tag) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = lexiconSourceBook,
                        onValueChange = { lexiconSourceBook = it },
                        label = { Text("Source Book / Author") },
                        placeholder = { Text("e.g. Neuromancer, Blade Runner, Abai") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Mastery Level ($lexiconMastery / 5):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    MasteryIndicator(
                        masteryLevel = lexiconMastery,
                        onIncrement = {
                            lexiconMastery = if (lexiconMastery >= 5) 0 else lexiconMastery + 1
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = lexiconAddToWritingGoals,
                            onCheckedChange = { lexiconAddToWritingGoals = it }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add to active writing vocabulary goals",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Dialog Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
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
                            showValidationErrors = true
                            if (selectedTab == 0) {
                                if (!isConstantValid) return@Button
                                val category = runCatching {
                                    ConstantCategory.valueOf(constantCategoryName)
                                }.getOrDefault(ConstantCategory.CONTACT)

                                if (editingConstant != null) {
                                    onUpdateConstant(
                                        editingConstant.id,
                                        constantTitle,
                                        constantSecretValue,
                                        category,
                                        constantHint,
                                        constantMastery,
                                        constantNeedsDailyPractice
                                    )
                                } else {
                                    onAddConstant(
                                        constantTitle,
                                        constantSecretValue,
                                        category,
                                        constantHint,
                                        constantMastery,
                                        constantNeedsDailyPractice
                                    )
                                }
                                onDismissRequest()
                            } else {
                                if (!isLexiconValid) return@Button
                                if (editingLexicon != null) {
                                    onUpdateLexicon(
                                        editingLexicon.id,
                                        lexiconTitle,
                                        lexiconPhrase,
                                        lexiconMeaning,
                                        lexiconLanguage,
                                        lexiconTag,
                                        lexiconSourceBook,
                                        lexiconMastery,
                                        lexiconAddToWritingGoals
                                    )
                                } else {
                                    onAddLexicon(
                                        lexiconTitle,
                                        lexiconPhrase,
                                        lexiconMeaning,
                                        lexiconLanguage,
                                        lexiconTag,
                                        lexiconSourceBook,
                                        lexiconMastery,
                                        lexiconAddToWritingGoals
                                    )
                                }
                                onDismissRequest()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = if (isEditMode) Icons.Default.Save else Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isEditMode) "Save Changes" else "Save Node")
                    }
                }
            }
        }
    }
}
