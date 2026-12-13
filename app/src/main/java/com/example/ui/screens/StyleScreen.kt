package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DictationMode
import com.example.model.UserConfig
import com.example.ui.theme.HotPink
import com.example.ui.theme.MutedMauve
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.PlumLine
import com.example.ui.theme.StudioCard
import com.example.ui.theme.WarmWhiteInk

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyleScreen(
    config: UserConfig,
    onSelectMode: (DictationMode) -> Unit,
    onSaveCustomInstructions: (String) -> Unit,
    onSaveWakeName: (String) -> Unit,
) {
    var customDraft by remember(config.customInstructions) { mutableStateOf(config.customInstructions) }
    var wakeDraft by remember(config.wakeName) { mutableStateOf(config.wakeName) }

    LaunchedEffect(config.customInstructions) {
        customDraft = config.customInstructions
    }
    LaunchedEffect(config.wakeName) {
        wakeDraft = config.wakeName
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text(
                text = "Style",
                style = MaterialTheme.typography.headlineLarge,
                color = WarmWhiteInk,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "How Voxa rewrites what you say before it pastes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedMauve,
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = 3,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val activeMode = config.resolvedMode()
            DictationMode.entries.forEach { mode ->
                val isSelected = mode == activeMode
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) ObsidianCanvas else StudioCard,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) HotPink else PlumLine,
                    ),
                    modifier = Modifier
                        .widthIn(min = 160.dp, max = 280.dp)
                        .weight(1f, fill = false)
                        .clickable { onSelectMode(mode) }
                        .testTag("style_card_${mode.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = mode.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) HotPink else WarmWhiteInk,
                        )
                        Text(
                            text = mode.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedMauve,
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Custom style instructions",
                style = MaterialTheme.typography.titleMedium,
                color = WarmWhiteInk,
            )
            Text(
                text = "Used when the Custom style is picked.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedMauve,
            )
            OutlinedTextField(
                value = customDraft,
                onValueChange = { customDraft = it.take(2000) },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = HotPink,
                    unfocusedBorderColor = PlumLine,
                    focusedTextColor = WarmWhiteInk,
                    unfocusedTextColor = WarmWhiteInk,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_style_input"),
            )
            if (customDraft != config.customInstructions) {
                Button(
                    onClick = { onSaveCustomInstructions(customDraft) },
                    colors = ButtonDefaults.buttonColors(containerColor = HotPink, contentColor = WarmWhiteInk),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("save_custom_style_button"),
                ) {
                    Text("Save custom style")
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Wake phrase name",
                style = MaterialTheme.typography.titleMedium,
                color = WarmWhiteInk,
            )
            Text(
                text = "Start with \"Hey ${wakeDraft.ifBlank { "Voxa" }}, …\" to give a command instead of dictating. Select text first and Voxa rewrites it in place.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedMauve,
            )
            OutlinedTextField(
                value = wakeDraft,
                onValueChange = { wakeDraft = it.take(40) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = HotPink,
                    unfocusedBorderColor = PlumLine,
                    focusedTextColor = WarmWhiteInk,
                    unfocusedTextColor = WarmWhiteInk,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wake_name_input"),
            )
            if (wakeDraft.trim() != config.wakeName && wakeDraft.isNotBlank()) {
                Button(
                    onClick = { onSaveWakeName(wakeDraft.trim()) },
                    colors = ButtonDefaults.buttonColors(containerColor = HotPink, contentColor = WarmWhiteInk),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("save_wake_name_button"),
                ) {
                    Text("Save wake name")
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
