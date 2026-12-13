package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AudioDevicePreference
import com.example.model.LocalPrefs
import com.example.model.SpeechEngine
import com.example.model.UserConfig
import com.example.model.WHISPR_LANGUAGES
import com.example.ui.GroqUsageMetrics
import com.example.ui.WhisprStats
import com.example.ui.components.QuotaProgressSection
import com.example.ui.theme.WhisprChipBorder
import com.example.ui.theme.WhisprSurfaceHigh
import com.example.ui.theme.WhisprSuccess
import com.example.ui.theme.WhisprAccent
import com.example.ui.theme.WhisprMuted
import com.example.ui.theme.WhisprBg
import com.example.ui.theme.WhisprLine
import com.example.ui.theme.WhisprError
import com.example.ui.theme.WhisprSurface
import com.example.ui.theme.WhisprInk
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userEmail: String?,
    userDisplayName: String?,
    config: UserConfig,
    localPrefs: LocalPrefs,
    availableMics: List<Pair<AudioDevicePreference, String>>,
    stats: WhisprStats,
    groqUsage: GroqUsageMetrics,
    diagnostics: List<String>,
    hasMicPermission: Boolean,
    hasOverlayPermission: Boolean,
    hasNotificationPermission: Boolean,
    accessibilityConnected: Boolean,
    onSelectEngine: (SpeechEngine) -> Unit,
    onSaveGroqKey: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectMic: (AudioDevicePreference) -> Unit,
    onRefreshMics: () -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onToggleAutoPaste: (Boolean) -> Unit,
    onToggleAiClean: (Boolean) -> Unit,
    onToggleNotifyOnPaste: (Boolean) -> Unit,
    onToggleFloatingPill: (Boolean) -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestAccessibilitySettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onTestPaste: () -> Unit,
    onSignOut: () -> Unit,
) {
    var groqKeyDraft by remember(localPrefs.groqApiKey) { mutableStateOf(localPrefs.groqApiKey) }
    var showGroqKey by remember { mutableStateOf(false) }

    LaunchedEffect(localPrefs.groqApiKey) {
        groqKeyDraft = localPrefs.groqApiKey
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineLarge,
            color = WhisprInk,
        )

        // 1. Speech & AI Engine
        SettingsSectionCard(title = "Speech & AI Engine") {
            val activeEngine = config.resolvedEngine()
            SpeechEngine.entries.forEach { engine ->
                val selected = engine == activeEngine
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) WhisprBg else WhisprSurfaceHigh.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) WhisprAccent else WhisprLine,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectEngine(engine) }
                        .testTag("engine_option_${engine.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectEngine(engine) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = WhisprAccent,
                                unselectedColor = WhisprMuted,
                            ),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = engine.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) WhisprAccent else WhisprInk,
                            )
                            Text(
                                text = engine.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WhisprMuted,
                            )
                        }
                    }
                }
            }

            if (activeEngine == SpeechEngine.GROQ || localPrefs.groqApiKey.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Groq API key (stored locally on this device only)",
                    style = MaterialTheme.typography.labelLarge,
                    color = WhisprInk,
                )
                OutlinedTextField(
                    value = groqKeyDraft,
                    onValueChange = { groqKeyDraft = it.trim() },
                    placeholder = { Text("gsk_...", color = WhisprMuted) },
                    singleLine = true,
                    visualTransformation = if (showGroqKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGroqKey = !showGroqKey }) {
                            Icon(
                                imageVector = if (showGroqKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showGroqKey) "Hide key" else "Show key",
                                tint = WhisprMuted,
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = whisprFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("groq_api_key_input"),
                )
                if (groqKeyDraft != localPrefs.groqApiKey) {
                    Button(
                        onClick = { onSaveGroqKey(groqKeyDraft) },
                        colors = ButtonDefaults.buttonColors(containerColor = WhisprAccent, contentColor = WhisprInk),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_groq_key_button"),
                    ) {
                        Text("Save Groq key", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 2. System Permissions & Floating Pill
        SettingsSectionCard(title = "Floating Pill & System Permissions") {
            SwitchSettingRow(
                title = "Floating pill overlay",
                subtitle = "Keep Whispr ready in a draggable pill over every app",
                checked = localPrefs.floatingPillEnabled && hasOverlayPermission,
                onCheckedChange = onToggleFloatingPill,
                tag = "settings_floating_pill_switch",
            )
            HorizontalDivider(color = WhisprLine)
            PermissionStatusRow(
                label = "Microphone",
                granted = hasMicPermission,
                actionText = "Allow",
                onAction = onRequestMicPermission,
                tag = "perm_mic_button",
            )
            PermissionStatusRow(
                label = "Display over other apps",
                granted = hasOverlayPermission,
                actionText = "Open Settings",
                onAction = onRequestOverlayPermission,
                tag = "perm_overlay_button",
            )
            PermissionStatusRow(
                label = "Accessibility auto-paste",
                granted = accessibilityConnected,
                actionText = "Enable Service",
                onAction = onRequestAccessibilitySettings,
                tag = "perm_accessibility_button",
            )
            PermissionStatusRow(
                label = "Notifications",
                granted = hasNotificationPermission,
                actionText = "Allow",
                onAction = onRequestNotificationPermission,
                tag = "perm_notifications_button",
            )
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onTestPaste,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, WhisprAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("test_paste_button"),
            ) {
                Text("Test paste in 3 seconds", color = WhisprAccent, fontWeight = FontWeight.SemiBold)
            }
        }

        // 3. Language
        SettingsSectionCard(title = "Language") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                WHISPR_LANGUAGES.forEach { option ->
                    val selected = config.lang == option.code
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectLanguage(option.code) },
                        label = { Text(option.label) },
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
                        modifier = Modifier.testTag("lang_chip_${option.code}"),
                    )
                }
            }
        }

        // 4. Microphone Routing
        SettingsSectionCard(
            title = "Microphone",
            trailingAction = {
                IconButton(
                    onClick = onRefreshMics,
                    modifier = Modifier.testTag("refresh_mics_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh microphones", tint = WhisprAccent)
                }
            }
        ) {
            availableMics.forEach { (pref, label) ->
                val selected = localPrefs.preferredMicType == pref
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMic(pref) }
                        .padding(vertical = 6.dp)
                        .testTag("mic_option_${pref.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = { onSelectMic(pref) },
                        colors = RadioButtonDefaults.colors(selectedColor = WhisprAccent, unselectedColor = WhisprMuted),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = WhisprInk,
                    )
                }
            }
        }

        // 5. Behaviour
        SettingsSectionCard(title = "Behaviour") {
            SwitchSettingRow(
                title = "Hands-free double-tap lock",
                subtitle = "Double-tap the pill or talk button to stay recording until you tap again",
                checked = config.handsFree,
                onCheckedChange = onToggleHandsFree,
                tag = "switch_hands_free",
            )
            HorizontalDivider(color = WhisprLine)
            SwitchSettingRow(
                title = "Auto-paste into focused app",
                subtitle = "Paste via Accessibility when available (always copies to clipboard too)",
                checked = config.autoPaste,
                onCheckedChange = onToggleAutoPaste,
                tag = "switch_auto_paste",
            )
            HorizontalDivider(color = WhisprLine)
            SwitchSettingRow(
                title = "AI clean-up",
                subtitle = "Remove ums, repeats, and apply your selected style",
                checked = config.aiClean,
                onCheckedChange = onToggleAiClean,
                tag = "switch_ai_clean",
            )
            HorizontalDivider(color = WhisprLine)
            SwitchSettingRow(
                title = "Show confirmation banner on paste",
                subtitle = "Display live status banner after pasting",
                checked = config.notifyOnPaste,
                onCheckedChange = onToggleNotifyOnPaste,
                tag = "switch_notify_paste",
            )
        }

        // 6. Usage & Groq Quota
        SettingsSectionCard(title = "Usage") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SummaryTile("Today count", stats.todayCount.toString(), Modifier.weight(1f))
                SummaryTile("Today words", String.format(Locale.US, "%,d", stats.todayWords), Modifier.weight(1f))
                SummaryTile("Today talked", stats.todayTalkedDisplay, Modifier.weight(1f))
                SummaryTile("All-time words", String.format(Locale.US, "%,d", stats.allTimeWords), Modifier.weight(1f))
                SummaryTile("Avg WPM", stats.avgWpm.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            QuotaProgressSection(usage = groqUsage)
        }

        // 7. Account & Sync
        SettingsSectionCard(title = "Account & Cloud Sync") {
            Text(
                text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Signed-in Google Account",
                style = MaterialTheme.typography.titleMedium,
                color = WhisprInk,
            )
            if (!userEmail.isNullOrBlank()) {
                Text(
                    text = userEmail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WhisprMuted,
                )
            }
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, WhisprError.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = WhisprError, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign out", color = WhisprError, fontWeight = FontWeight.SemiBold)
            }
        }

        // 8. Live Diagnostics
        SettingsSectionCard(title = "Diagnostics") {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = WhisprBg,
                border = BorderStroke(1.dp, WhisprLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (diagnostics.isEmpty()) "No activity logged yet." else diagnostics.joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = WhisprMuted,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = WhisprInk,
                )
                trailingAction?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = WhisprInk)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = WhisprMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = WhisprInk,
                checkedTrackColor = WhisprAccent,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    actionText: String,
    onAction: () -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (granted) WhisprSuccess else WhisprError,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = WhisprInk,
            )
        }
        if (granted) {
            Text(
                text = "Enabled",
                style = MaterialTheme.typography.labelLarge,
                color = WhisprSuccess,
            )
        } else {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, WhisprAccent),
                modifier = Modifier
                    .height(48.dp)
                    .testTag(tag),
            ) {
                Text(actionText, color = WhisprAccent)
            }
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WhisprBg,
        border = BorderStroke(1.dp, WhisprLine),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = WhisprInk,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = WhisprMuted,
            )
        }
    }
}
