package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.DictationEntry
import com.example.model.UiState
import com.example.ui.components.DictationEntryRow
import com.example.ui.theme.WhisprAccent
import com.example.ui.theme.WhisprMuted
import com.example.ui.theme.WhisprLine
import com.example.ui.theme.WhisprError
import com.example.ui.theme.WhisprSurface
import com.example.ui.theme.WhisprInk

@Composable
fun HistoryScreen(
    dictationsState: UiState<List<DictationEntry>>,
    onCopyText: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "History",
            style = MaterialTheme.typography.headlineLarge,
            color = WhisprInk,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search what you said", color = WhisprMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = WhisprMuted) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search", tint = WhisprMuted)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = WhisprAccent,
                unfocusedBorderColor = WhisprLine,
                focusedTextColor = WhisprInk,
                unfocusedTextColor = WhisprInk,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input"),
        )
        Spacer(Modifier.height(12.dp))

        when (dictationsState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = WhisprAccent)
                }
            }
            is UiState.Error -> {
                Text(
                    text = dictationsState.message,
                    color = WhisprError,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            is UiState.Success -> {
                val q = query.trim().lowercase()
                val filtered = dictationsState.data.filter { entry ->
                    q.isEmpty() ||
                        entry.outputText.lowercase().contains(q) ||
                        entry.rawText.lowercase().contains(q)
                }
                if (filtered.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WhisprSurface,
                        border = BorderStroke(1.dp, WhisprLine),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (q.isNotEmpty()) "No matches for \"$query\"." else "No dictation history yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WhisprMuted,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filtered, key = { it.id }) { entry ->
                            DictationEntryRow(
                                entry = entry,
                                onCopy = onCopyText,
                                onDelete = onDeleteEntry,
                            )
                        }
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }
}
