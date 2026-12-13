package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WhisprWarning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DictationEntry
import com.example.model.DictationMode
import com.example.model.DictationPhase
import com.example.model.SpeechEngine
import com.example.ui.GroqUsageMetrics
import com.example.ui.WhisprStats
import com.example.ui.theme.WhisprAqua
import com.example.ui.theme.WhisprChipBorder
import com.example.ui.theme.WhisprBorder
import com.example.ui.theme.WhisprGlowMid
import com.example.ui.theme.WhisprGlowTop
import com.example.ui.theme.WhisprInkSoft
import com.example.ui.theme.WhisprSurfaceHigh
import com.example.ui.theme.WhisprAccent
import com.example.ui.theme.WhisprAccentDeep
import com.example.ui.theme.WhisprWaveIdle
import com.example.ui.theme.WhisprMuted
import com.example.ui.theme.WhisprBg
import com.example.ui.theme.WhisprLine
import com.example.ui.theme.WhisprError
import com.example.ui.theme.WhisprInk
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TalkbackConsoleCard(
    phase: DictationPhase,
    liveReadout: String,
    waveformBars: List<Float>,
    activeMode: DictationMode,
    handsFreeEnabled: Boolean,
    isWideLayout: Boolean,
    onStartRecording: (handsFreeLocked: Boolean) -> Unit,
    onStopRecording: () -> Unit,
    onLockHandsFree: () -> Unit,
    onCancelRecording: () -> Unit,
    onSelectMode: (DictationMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    var downTimestampMs by remember { mutableLongStateOf(0L) }
    var lastTapUpMs by remember { mutableLongStateOf(0L) }
    var pendingStopJob by remember { mutableStateOf<Job?>(null) }

    val infiniteTransition = rememberInfiniteTransition(label = "consolePulse")
    val pulseFraction by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val buttonScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = spring(),
        label = "talkScale"
    )
    val busyTick by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Restart
        ),
        label = "busyWave"
    )

    val isRecording = phase is DictationPhase.Recording
    val isLocked = (phase as? DictationPhase.Recording)?.isHandsFreeLocked == true

    val stateLabel = when (phase) {
        is DictationPhase.Idle -> "Ready to listen"
        is DictationPhase.Recording -> {
            val secs = String.format(Locale.US, "%.1fs", phase.elapsedSecs)
            if (phase.isHandsFreeLocked) "Hands-free · $secs" else "Listening · $secs"
        }
        is DictationPhase.Transcribing -> "Transcribing…"
        is DictationPhase.Thinking -> "Thinking…"
        is DictationPhase.Polishing -> "Polishing…"
        is DictationPhase.Pasting -> "Pasting…"
        is DictationPhase.Error -> "Check setup"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, WhisprBorder),
        color = WhisprBg,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(WhisprGlowTop.copy(alpha = 0.7f), WhisprGlowMid, WhisprBg),
                        center = Offset(0f, 0f),
                        radius = 1000f
                    )
                )
                .padding(22.dp)
        ) {
            val talkButtonBlock: @Composable () -> Unit = {
                Box(contentAlignment = Alignment.Center) {
                    if (isRecording) {
                        Box(
                            modifier = Modifier
                                .size(144.dp)
                                .scale(pulseFraction)
                                .clip(CircleShape)
                                .background(WhisprAccent.copy(alpha = 0.20f))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(144.dp)
                                .clip(CircleShape)
                                .background(WhisprAccent.copy(alpha = 0.12f))
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(124.dp)
                            .scale(buttonScale)
                            .clip(CircleShape)
                            .background(
                                if (isRecording) Brush.linearGradient(listOf(WhisprInk, WhisprInk))
                                else Brush.linearGradient(listOf(WhisprAccent, WhisprAccentDeep))
                            )
                            .pointerInput(phase, handsFreeEnabled) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        when (event.type) {
                                            PointerEventType.Press -> {
                                                isPressed = true
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val now = System.currentTimeMillis()
                                                downTimestampMs = now
                                                pendingStopJob?.cancel()
                                                pendingStopJob = null

                                                if (phase is DictationPhase.Idle || phase is DictationPhase.Error) {
                                                    if (handsFreeEnabled && (now - lastTapUpMs) < 700L) {
                                                        onStartRecording(true)
                                                    } else {
                                                        onStartRecording(false)
                                                    }
                                                } else if (phase is DictationPhase.Recording) {
                                                    onStopRecording()
                                                }
                                            }
                                            PointerEventType.Release -> {
                                                isPressed = false
                                                val heldMs = System.currentTimeMillis() - downTimestampMs
                                                if (phase is DictationPhase.Recording && !phase.isHandsFreeLocked) {
                                                    if (heldMs >= 300L) {
                                                        onStopRecording()
                                                    } else if (handsFreeEnabled) {
                                                        lastTapUpMs = System.currentTimeMillis()
                                                        pendingStopJob?.cancel()
                                                        pendingStopJob = scope.launch {
                                                            delay(320L)
                                                            onStopRecording()
                                                        }
                                                    } else {
                                                        onStopRecording()
                                                    }
                                                }
                                            }
                                            else -> Unit
                                        }
                                    }
                                }
                            }
                            .testTag("talk_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = when {
                                    isLocked -> Icons.Rounded.Lock
                                    isRecording -> Icons.Rounded.Stop
                                    else -> Icons.Rounded.Mic
                                },
                                contentDescription = if (isRecording) "Stop dictation" else "Start dictation",
                                tint = if (isRecording) WhisprAccent else WhisprInk,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = when {
                                    isLocked -> "Tap to stop"
                                    isRecording -> "Release"
                                    phase.isBusy -> "Wait"
                                    else -> "Hold to talk"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isRecording) WhisprAccent else WhisprInk.copy(alpha = 0.9f),
                            )
                        }
                    }
                }
            }

            val consoleDetailsBlock: @Composable () -> Unit = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = if (isWideLayout) Alignment.Start else Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stateLabel,
                            style = MaterialTheme.typography.headlineMedium,
                            color = WhisprInk,
                            modifier = Modifier.testTag("console_state_text")
                        )
                        if (isRecording) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (handsFreeEnabled && !isLocked) {
                                    TextButton(
                                        onClick = onLockHandsFree,
                                        modifier = Modifier.testTag("lock_hands_free_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Lock hands-free",
                                            tint = WhisprAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Lock", color = WhisprAccent)
                                    }
                                }
                                IconButton(
                                    onClick = onCancelRecording,
                                    modifier = Modifier.testTag("cancel_recording_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Cancel recording",
                                        tint = WhisprMuted,
                                    )
                                }
                            }
                        }
                    }

                    // Live Canvas Waveform Strip
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        val barCount = waveformBars.size.coerceAtLeast(16)
                        val slotW = size.width / barCount
                        val barW = (slotW * 0.52f).coerceIn(3.dp.toPx(), 6.dp.toPx())

                        for (i in 0 until barCount) {
                            val level = when {
                                isRecording -> waveformBars.getOrElse(i) { 0.08f }
                                phase.isBusy -> 0.14f + 0.18f * abs(sin(busyTick - i * 0.35f))
                                else -> 0.06f
                            }.coerceIn(0.05f, 1.0f)

                            val barH = size.height * level
                            val left = i * slotW + (slotW - barW) / 2f
                            val top = (size.height - barH) / 2f
                            val color = when {
                                isRecording -> WhisprAccent
                                phase.isBusy -> WhisprAqua
                                else -> WhisprWaveIdle
                            }
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(left, top),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        }
                    }

                    Text(
                        text = liveReadout,
                        style = MaterialTheme.typography.bodyLarge,
                        color = WhisprInkSoft,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("console_live_readout")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DictationMode.entries.forEach { mode ->
                            val selected = mode == activeMode
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectMode(mode) },
                                label = {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WhisprAccent,
                                    selectedLabelColor = WhisprInk,
                                    containerColor = Color.Transparent,
                                    labelColor = WhisprInk,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = WhisprChipBorder,
                                    selectedBorderColor = WhisprAccent,
                                ),
                                modifier = Modifier.testTag("style_chip_${mode.id}")
                            )
                        }
                    }
                }
            }

            if (isWideLayout) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    talkButtonBlock()
                    Box(modifier = Modifier.weight(1f)) {
                        consoleDetailsBlock()
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    talkButtonBlock()
                    consoleDetailsBlock()
                }
            }
        }
    }
}

@Composable
fun QuotaProgressSection(
    usage: GroqUsageMetrics,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuotaBarRow(
            label = "Last hour",
            usedSecs = usage.hourUsedSecs,
            limitSecs = usage.hourLimitSecs,
            resetText = usage.hourResetText,
        )
        QuotaBarRow(
            label = "Last 24 hours",
            usedSecs = usage.dayUsedSecs,
            limitSecs = usage.dayLimitSecs,
            resetText = usage.dayResetText,
        )
        Text(
            text = "Groq free-tier rolling audio limit (7,200 s/hour, 28,800 s/day). Your plan may differ.",
            style = MaterialTheme.typography.labelMedium,
            color = WhisprMuted,
        )
    }
}

@Composable
private fun QuotaBarRow(
    label: String,
    usedSecs: Double,
    limitSecs: Double,
    resetText: String,
) {
    val pct = (usedSecs / limitSecs).toFloat().coerceIn(0f, 1f)
    val barColor = if (pct >= 0.8f) WhisprError else WhisprAccent
    val formatSecs: (Double) -> String = { s ->
        if (s >= 60.0) String.format(Locale.US, "%.1f min", s / 60.0) else "${s.roundToInt()} s"
    }
    val rightText = buildString {
        append("${formatSecs(usedSecs)} / ${formatSecs(limitSecs)}")
        if (resetText.isNotEmpty()) {
            append(" · $resetText")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = WhisprMuted)
            Text(text = rightText, style = MaterialTheme.typography.labelMedium, color = WhisprInk)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(WhisprSurfaceHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(pct)
                    .height(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
fun StudioStatsRow(
    stats: WhisprStats,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = WhisprAccent, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            StatCell(
                value = String.format(Locale.US, "%,d", stats.wordsThisWeek),
                label = "words this week",
                modifier = Modifier.weight(1f),
            )
            StatCell(
                value = stats.avgWpm.toString(),
                label = "avg words / min",
                modifier = Modifier.weight(1f),
            )
            StatCell(
                value = stats.savedDisplay,
                label = "saved vs typing",
                modifier = Modifier.weight(1f),
            )
            StatCell(
                value = stats.totalDictations.toString(),
                label = "dictations",
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(color = WhisprLine, thickness = 1.dp)
    }
}

@Composable
private fun StatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(end = 6.dp)) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = WhisprInk,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = WhisprMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun DictationEntryRow(
    entry: DictationEntry,
    onCopy: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var justCopied by remember(entry.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val modeTitle = DictationMode.fromId(entry.mode).title
    val engineTitle = SpeechEngine.fromId(entry.engine).shortLabel
    val dateText = remember(entry.createdAt) {
        val date = entry.createdAt?.toDate() ?: Date()
        SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()).format(date)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = entry.outputText,
                style = MaterialTheme.typography.bodyLarge,
                color = WhisprInk,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        onCopy(entry.outputText)
                        justCopied = true
                        scope.launch {
                            delay(1400L)
                            justCopied = false
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, WhisprLine),
                    modifier = Modifier.testTag("copy_entry_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy dictation",
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (justCopied) "Copied" else "Copy")
                }
                IconButton(
                    onClick = { onDelete(entry.id) },
                    modifier = Modifier.testTag("delete_entry_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete dictation",
                        tint = WhisprMuted,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "$dateText · $modeTitle · $engineTitle · ${entry.wordCount} words · ${String.format(Locale.US, "%.1fs", entry.durationSecs)}",
            style = MaterialTheme.typography.labelMedium,
            color = WhisprMuted,
        )
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = WhisprLine, thickness = 1.dp)
    }
}

@Composable
fun AlertBannerCard(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = WhisprSurfaceHigh,
        border = BorderStroke(1.dp, WhisprInk.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WhisprWarning,
                contentDescription = null,
                tint = WhisprAccent,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = WhisprInk,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = WhisprAccent,
                    contentColor = WhisprInk,
                ),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(actionLabel)
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss alert",
                        tint = WhisprMuted,
                    )
                }
            }
        }
    }
}
