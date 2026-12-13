package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DictationEntry
import com.example.model.DictationMode
import com.example.model.DictationPhase
import com.example.model.LocalPrefs
import com.example.model.SpeechEngine
import com.example.model.UiState
import com.example.model.UserConfig
import com.example.ui.GroqUsageMetrics
import com.example.ui.WhisprStats
import com.example.ui.components.AlertBannerCard
import com.example.ui.components.DictationEntryRow
import com.example.ui.components.QuotaProgressSection
import com.example.ui.components.StudioStatsRow
import com.example.ui.components.TalkbackConsoleCard
import com.example.ui.theme.WhisprAccent
import com.example.ui.theme.WhisprMuted
import com.example.ui.theme.WhisprLine
import com.example.ui.theme.WhisprSurface
import com.example.ui.theme.WhisprInk

@Composable
fun HomeScreen(
    config: UserConfig,
    localPrefs: LocalPrefs,
    phase: DictationPhase,
    liveReadout: String,
    bannerMessage: String?,
    waveformBars: List<Float>,
    stats: WhisprStats,
    groqUsage: GroqUsageMetrics,
    dictationsState: UiState<List<DictationEntry>>,
    hasMicPermission: Boolean,
    hasOverlayPermission: Boolean,
    accessibilityConnected: Boolean,
    isWideLayout: Boolean,
    onRequestMicPermission: () -> Unit,
    onToggleFloatingPill: (Boolean) -> Unit,
    onStartRecording: (handsFreeLocked: Boolean) -> Unit,
    onStopRecording: () -> Unit,
    onLockHandsFree: () -> Unit,
    onCancelRecording: () -> Unit,
    onSelectMode: (DictationMode) -> Unit,
    onCopyText: (String) -> Unit,
    onDeleteDictation: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissBanner: () -> Unit,
) {
    val entries = (dictationsState as? UiState.Success)?.data ?: emptyList()
    val recent = entries.take(4)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            when {
                !hasMicPermission -> {
                    AlertBannerCard(
                        message = "Allow Microphone access so Whispr can listen and transcribe your voice.",
                        actionLabel = "Grant Mic",
                        onAction = onRequestMicPermission,
                    )
                }
                config.resolvedEngine() == SpeechEngine.GROQ && localPrefs.groqApiKey.trim().length < 20 -> {
                    AlertBannerCard(
                        message = "Add your free Groq API key in Settings, or switch to Built-in Gemini AI.",
                        actionLabel = "Settings",
                        onAction = onOpenSettings,
                    )
                }
                bannerMessage != null -> {
                    AlertBannerCard(
                        message = bannerMessage,
                        actionLabel = "Settings",
                        onAction = onOpenSettings,
                        onDismiss = onDismissBanner,
                    )
                }
            }
        }

        item {
            TalkbackConsoleCard(
                phase = phase,
                liveReadout = liveReadout,
                waveformBars = waveformBars,
                activeMode = config.resolvedMode(),
                handsFreeEnabled = config.handsFree,
                isWideLayout = isWideLayout,
                onStartRecording = onStartRecording,
                onStopRecording = onStopRecording,
                onLockHandsFree = onLockHandsFree,
                onCancelRecording = onCancelRecording,
                onSelectMode = onSelectMode,
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WhisprSurface,
                border = BorderStroke(1.dp, WhisprLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = WhisprAccent,
                        )
                        Column {
                            Text(
                                text = "Floating Pill Overlay",
                                style = MaterialTheme.typography.titleMedium,
                                color = WhisprInk,
                            )
                            val subtitle = when {
                                !hasOverlayPermission -> "Tap to grant Display over other apps"
                                !accessibilityConnected -> "Overlay ready · enable Accessibility for auto-paste"
                                localPrefs.floatingPillEnabled -> "Active across all apps"
                                else -> "Dictate into any app with auto-paste"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = WhisprMuted,
                            )
                        }
                    }
                    Switch(
                        checked = localPrefs.floatingPillEnabled && hasOverlayPermission,
                        onCheckedChange = onToggleFloatingPill,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = WhisprInk,
                            checkedTrackColor = WhisprAccent,
                        ),
                        modifier = Modifier.testTag("home_floating_pill_switch")
                    )
                }
            }
        }

        if (config.resolvedEngine() == SpeechEngine.GROQ || groqUsage.dayUsedSecs > 0.0) {
            item {
                QuotaProgressSection(usage = groqUsage)
            }
        }

        item {
            StudioStatsRow(stats = stats)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Latest",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = WhisprInk,
                )
                if (entries.size > 4) {
                    TextButton(onClick = onOpenSettings) {
                        Text("${entries.size} total", color = WhisprMuted)
                    }
                }
            }
        }

        if (dictationsState is UiState.Error) {
            item {
                AlertBannerCard(
                    message = dictationsState.message,
                    actionLabel = "Settings",
                    onAction = onOpenSettings,
                )
            }
        } else if (recent.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WhisprSurface,
                    border = BorderStroke(1.dp, WhisprLine),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Nothing yet. Hold the mic button above and speak. Your first dictation shows up here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WhisprMuted,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        } else {
            items(recent, key = { it.id }) { entry ->
                DictationEntryRow(
                    entry = entry,
                    onCopy = onCopyText,
                    onDelete = onDeleteDictation,
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
