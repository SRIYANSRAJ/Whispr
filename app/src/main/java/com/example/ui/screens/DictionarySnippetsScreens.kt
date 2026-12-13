package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DictionaryTerm
import com.example.model.Snippet
import com.example.model.UiState
import com.example.ui.theme.WhisprAccent
import com.example.ui.theme.WhisprMuted
import com.example.ui.theme.WhisprBg
import com.example.ui.theme.WhisprLine
import com.example.ui.theme.WhisprError
import com.example.ui.theme.WhisprSurface
import com.example.ui.theme.WhisprInk

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesTabbedScreen(
    dictionaryState: UiState<List<DictionaryTerm>>,
    snippetsState: UiState<List<Snippet>>,
    onAddTerm: (String, String) -> Unit,
    onUpdateTerm: (String, String, String) -> Unit,
    onDeleteTerm: (String) -> Unit,
    onAddSnippet: (String, String) -> Unit,
    onUpdateSnippet: (String, String, String) -> Unit,
    onDeleteSnippet: (String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        SecondaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = WhisprBg,
            contentColor = WhisprInk,
            indicator = {
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(selectedTab),
                    color = WhisprAccent,
                )
            },
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Dictionary", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("rules_tab_dictionary"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Snippets", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("rules_tab_snippets"),
            )
        }

        if (selectedTab == 0) {
            DictionaryScreen(
                dictionaryState = dictionaryState,
                onAddTerm = onAddTerm,
                onUpdateTerm = onUpdateTerm,
                onDeleteTerm = onDeleteTerm,
            )
        } else {
            SnippetsScreen(
                snippetsState = snippetsState,
                onAddSnippet = onAddSnippet,
                onUpdateSnippet = onUpdateSnippet,
                onDeleteSnippet = onDeleteSnippet,
            )
        }
    }
}

@Composable
fun DictionaryScreen(
    dictionaryState: UiState<List<DictionaryTerm>>,
    onAddTerm: (String, String) -> Unit,
    onUpdateTerm: (String, String, String) -> Unit,
    onDeleteTerm: (String) -> Unit,
) {
    var heardAsDraft by remember { mutableStateOf("") }
    var writeAsDraft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Dictionary",
                style = MaterialTheme.typography.headlineLarge,
                color = WhisprInk,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Teach Whispr names, brands, and technical terms so they are always spelled your way.",
                style = MaterialTheme.typography.bodyMedium,
                color = WhisprMuted,
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WhisprSurface,
                border = BorderStroke(1.dp, WhisprLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Add rule",
                        style = MaterialTheme.typography.titleMedium,
                        color = WhisprInk,
                    )
                    OutlinedTextField(
                        value = heardAsDraft,
                        onValueChange = { heardAsDraft = it.take(120) },
                        label = { Text("Heard as (e.g. n eight n)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = whisprFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dictionary_heard_as_input"),
                    )
                    OutlinedTextField(
                        value = writeAsDraft,
                        onValueChange = { writeAsDraft = it.take(120) },
                        label = { Text("Write as (e.g. n8n)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = whisprFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dictionary_write_as_input"),
                    )
                    Button(
                        onClick = {
                            if (heardAsDraft.isNotBlank() && writeAsDraft.isNotBlank()) {
                                onAddTerm(heardAsDraft.trim(), writeAsDraft.trim())
                                heardAsDraft = ""
                                writeAsDraft = ""
                            }
                        },
                        enabled = heardAsDraft.isNotBlank() && writeAsDraft.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhisprAccent,
                            contentColor = WhisprInk,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dictionary_add_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add spelling rule", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        when (dictionaryState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = WhisprAccent)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = dictionaryState.message,
                        color = WhisprError,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            is UiState.Success -> {
                if (dictionaryState.data.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WhisprSurface,
                            border = BorderStroke(1.dp, WhisprLine),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "No dictionary terms yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WhisprMuted,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(dictionaryState.data, key = { it.id }) { term ->
                        DictionaryTermRow(
                            term = term,
                            onSave = { heard, write -> onUpdateTerm(term.id, heard, write) },
                            onDelete = { onDeleteTerm(term.id) },
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun DictionaryTermRow(
    term: DictionaryTerm,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
) {
    var heard by remember(term.id, term.heardAs) { mutableStateOf(term.heardAs) }
    var write by remember(term.id, term.writeAs) { mutableStateOf(term.writeAs) }
    val hasChanges = heard.trim() != term.heardAs || write.trim() != term.writeAs

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WhisprSurface,
        border = BorderStroke(1.dp, WhisprLine),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = heard,
                    onValueChange = { heard = it.take(120) },
                    label = { Text("Heard as") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = whisprFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dict_row_heard_${term.id}"),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = WhisprAccent,
                    modifier = Modifier.size(18.dp),
                )
                OutlinedTextField(
                    value = write,
                    onValueChange = { write = it.take(120) },
                    label = { Text("Write as") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = whisprFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dict_row_write_${term.id}"),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasChanges && heard.isNotBlank() && write.isNotBlank()) {
                    Button(
                        onClick = { onSave(heard.trim(), write.trim()) },
                        colors = ButtonDefaults.buttonColors(containerColor = WhisprAccent, contentColor = WhisprInk),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("dict_save_${term.id}"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                    Spacer(Modifier.width(8.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("dict_delete_${term.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete rule",
                        tint = WhisprMuted,
                    )
                }
            }
        }
    }
}

@Composable
fun SnippetsScreen(
    snippetsState: UiState<List<Snippet>>,
    onAddSnippet: (String, String) -> Unit,
    onUpdateSnippet: (String, String, String) -> Unit,
    onDeleteSnippet: (String) -> Unit,
) {
    var triggerDraft by remember { mutableStateOf("") }
    var expansionDraft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Snippets",
                style = MaterialTheme.typography.headlineLarge,
                color = WhisprInk,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Say a short trigger phrase and Whispr expands it into your full link, sign-off, or template.",
                style = MaterialTheme.typography.bodyMedium,
                color = WhisprMuted,
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WhisprSurface,
                border = BorderStroke(1.dp, WhisprLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Add snippet",
                        style = MaterialTheme.typography.titleMedium,
                        color = WhisprInk,
                    )
                    OutlinedTextField(
                        value = triggerDraft,
                        onValueChange = { triggerDraft = it.take(120) },
                        label = { Text("Trigger phrase (e.g. my booking link)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = whisprFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("snippet_trigger_input"),
                    )
                    OutlinedTextField(
                        value = expansionDraft,
                        onValueChange = { expansionDraft = it.take(2000) },
                        label = { Text("Expands to") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        colors = whisprFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("snippet_expansion_input"),
                    )
                    Button(
                        onClick = {
                            if (triggerDraft.isNotBlank() && expansionDraft.isNotBlank()) {
                                onAddSnippet(triggerDraft.trim(), expansionDraft.trim())
                                triggerDraft = ""
                                expansionDraft = ""
                            }
                        },
                        enabled = triggerDraft.isNotBlank() && expansionDraft.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhisprAccent,
                            contentColor = WhisprInk,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("snippet_add_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add snippet", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        when (snippetsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = WhisprAccent)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = snippetsState.message,
                        color = WhisprError,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            is UiState.Success -> {
                if (snippetsState.data.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WhisprSurface,
                            border = BorderStroke(1.dp, WhisprLine),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "No snippets yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WhisprMuted,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(snippetsState.data, key = { it.id }) { snippet ->
                        SnippetRow(
                            snippet = snippet,
                            onSave = { trigger, expansion -> onUpdateSnippet(snippet.id, trigger, expansion) },
                            onDelete = { onDeleteSnippet(snippet.id) },
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SnippetRow(
    snippet: Snippet,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
) {
    var trigger by remember(snippet.id, snippet.trigger) { mutableStateOf(snippet.trigger) }
    var expansion by remember(snippet.id, snippet.expansionText) { mutableStateOf(snippet.expansionText) }
    val hasChanges = trigger.trim() != snippet.trigger || expansion.trim() != snippet.expansionText

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WhisprSurface,
        border = BorderStroke(1.dp, WhisprLine),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = trigger,
                onValueChange = { trigger = it.take(120) },
                label = { Text("Trigger") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = whisprFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("snippet_row_trigger_${snippet.id}"),
            )
            OutlinedTextField(
                value = expansion,
                onValueChange = { expansion = it.take(2000) },
                label = { Text("Expands to") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(10.dp),
                colors = whisprFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("snippet_row_expansion_${snippet.id}"),
            )
            HorizontalDivider(color = WhisprLine.copy(alpha = 0.5f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasChanges && trigger.isNotBlank() && expansion.isNotBlank()) {
                    Button(
                        onClick = { onSave(trigger.trim(), expansion.trim()) },
                        colors = ButtonDefaults.buttonColors(containerColor = WhisprAccent, contentColor = WhisprInk),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("snippet_save_${snippet.id}"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                    Spacer(Modifier.width(8.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("snippet_delete_${snippet.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete snippet",
                        tint = WhisprMuted,
                    )
                }
            }
        }
    }
}

@Composable
internal fun whisprFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = WhisprAccent,
    unfocusedBorderColor = WhisprLine,
    focusedTextColor = WhisprInk,
    unfocusedTextColor = WhisprInk,
    focusedLabelColor = WhisprAccent,
    unfocusedLabelColor = WhisprMuted,
)
