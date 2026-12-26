package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.game.audio.AudioSettings
import com.example.game.update.UpdateCheckState
import com.example.ui.theme.EnergyCyan
import com.example.ui.theme.FoodOrange
import com.example.ui.theme.GeigerAmber
import com.example.ui.theme.GeigerGreen
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalText
import com.example.ui.theme.TacticalTextMuted
import com.example.ui.theme.WaterBlue
import kotlin.math.roundToInt

/**
 * Compact landscape-oriented Audio Settings modal matching Zona Cero's tactical UI.
 */
@Composable
fun AudioSettingsOverlay(
    settings: AudioSettings,
    updateState: UpdateCheckState,
    onUpdateSettings: (AudioSettings) -> Unit,
    onResetDefaults: () -> Unit,
    onPreviewSfx: () -> Unit,
    onPreviewGeiger: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenDownloadUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(Unit) {
        if (updateState is UpdateCheckState.Idle) {
            onCheckUpdate()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB80E1215))
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color(0xFF1F2A30),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .border(1.5.dp, Color(0xFF566B75), RoundedCornerShape(14.dp))
                .testTag("audio_settings_dialog"),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Configuración de sonido",
                            tint = GeigerGreen,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                "CONFIGURACIÓN",
                                style = MaterialTheme.typography.titleMedium,
                                color = TacticalText,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Audio procedural · Vibración · Actualizaciones (v${BuildConfig.VERSION_NAME})",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalTextMuted,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_close_icon_button"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar configuración", tint = TacticalText)
                    }
                }

                // Scrollable body so audio sliders + update panel always fit cleanly in landscape
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    // Left column: Toggles & Actions
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .background(TacticalSurface.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                            .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ToggleSettingRow(
                            icon = if (settings.masterEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            tint = if (settings.masterEnabled) GeigerGreen else GeigerAmber,
                            title = "Sonido general",
                            subtitle = if (settings.masterEnabled) "Activado" else "Silenciado",
                            checked = settings.masterEnabled,
                            testTag = "settings_master_switch",
                            onCheckedChange = { onUpdateSettings(settings.copy(masterEnabled = it)) },
                        )

                        ToggleSettingRow(
                            icon = Icons.Default.Vibration,
                            tint = EnergyCyan,
                            title = "Vibración Geiger",
                            subtitle = if (settings.vibrationEnabled) "Pulso táctil activo" else "Solo audio",
                            checked = settings.vibrationEnabled,
                            testTag = "settings_vibration_switch",
                            onCheckedChange = { onUpdateSettings(settings.copy(vibrationEnabled = it)) },
                        )

                        Spacer(Modifier.height(2.dp))

                        OutlinedButton(
                            onClick = onResetDefaults,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_reset_button"),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = TacticalText, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restablecer", color = TacticalText, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = GeigerGreen, contentColor = TacticalBg),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_done_button"),
                        ) {
                            Text("Listo", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Right column: Independent Volume Sliders
                    Column(
                        modifier = Modifier
                            .weight(0.58f)
                            .background(TacticalSurface.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                            .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        VolumeSliderRow(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            tint = GeigerGreen,
                            label = "General",
                            value = settings.masterVolume,
                            enabled = settings.masterEnabled,
                            testTag = "slider_master",
                            onValueChange = { onUpdateSettings(settings.copy(masterVolume = it)) },
                        )
                        VolumeSliderRow(
                            icon = Icons.Default.GraphicEq,
                            tint = WaterBlue,
                            label = "Efectos (pasos, agua, loot)",
                            value = settings.sfxVolume,
                            enabled = settings.masterEnabled,
                            testTag = "slider_sfx",
                            onPreview = onPreviewSfx,
                            onValueChange = { onUpdateSettings(settings.copy(sfxVolume = it)) },
                        )
                        VolumeSliderRow(
                            icon = Icons.Default.Air,
                            tint = EnergyCyan,
                            label = "Ambiente (viento y lluvia)",
                            value = settings.ambientVolume,
                            enabled = settings.masterEnabled,
                            testTag = "slider_ambient",
                            onValueChange = { onUpdateSettings(settings.copy(ambientVolume = it)) },
                        )
                        VolumeSliderRow(
                            icon = Icons.Default.MusicNote,
                            tint = FoodOrange,
                            label = "Música de batalla",
                            value = settings.musicVolume,
                            enabled = settings.masterEnabled,
                            testTag = "slider_music",
                            onValueChange = { onUpdateSettings(settings.copy(musicVolume = it)) },
                        )
                        VolumeSliderRow(
                            icon = Icons.Default.Radar,
                            tint = GeigerAmber,
                            label = "Contador Geiger",
                            value = settings.geigerVolume,
                            enabled = settings.masterEnabled,
                            testTag = "slider_geiger",
                            onPreview = onPreviewGeiger,
                            onValueChange = { onUpdateSettings(settings.copy(geigerVolume = it)) },
                        )
                    }
                }

                // Version & GitHub Releases Update Checker Card
                UpdateCheckerSection(
                    updateState = updateState,
                    onCheckUpdate = onCheckUpdate,
                    onOpenDownloadUrl = onOpenDownloadUrl,
                )
                }
            }
        }
    }
}

@Composable
private fun UpdateCheckerSection(
    updateState: UpdateCheckState,
    onCheckUpdate: () -> Unit,
    onOpenDownloadUrl: (String) -> Unit,
) {
    val isUpdateAvailable = updateState is UpdateCheckState.UpdateAvailable
    val borderCol = if (isUpdateAvailable) GeigerAmber else TacticalBorder
    val bgCol = if (isUpdateAvailable) Color(0xFF2D2516) else TacticalSurface.copy(alpha = 0.85f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgCol, RoundedCornerShape(10.dp))
            .border(if (isUpdateAvailable) 1.5.dp else 1.dp, borderCol, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    Icons.Default.SystemUpdate,
                    contentDescription = "Versión y actualizaciones",
                    tint = if (isUpdateAvailable) GeigerAmber else GeigerGreen,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        "VERSIÓN Y ACTUALIZACIONES",
                        style = MaterialTheme.typography.labelMedium,
                        color = TacticalText,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Instalada: v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextMuted,
                    )
                }
            }
            OutlinedButton(
                onClick = onCheckUpdate,
                enabled = updateState !is UpdateCheckState.Checking,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("check_update_button"),
            ) {
                if (updateState is UpdateCheckState.Checking) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = GeigerGreen,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Buscando…", color = TacticalText)
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = GeigerGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Buscar actualizaciones", color = TacticalText, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        when (updateState) {
            UpdateCheckState.Idle -> Unit
            UpdateCheckState.Checking -> Text(
                "Consultando GitHub Releases…",
                style = MaterialTheme.typography.labelSmall,
                color = TacticalTextMuted,
            )
            is UpdateCheckState.UpToDate -> Text(
                "Tienes la última versión disponible (v${updateState.currentVersion}).",
                style = MaterialTheme.typography.labelSmall,
                color = GeigerGreen,
                fontWeight = FontWeight.SemiBold,
            )
            is UpdateCheckState.Error -> Text(
                updateState.message,
                style = MaterialTheme.typography.labelSmall,
                color = GeigerAmber,
            )
            is UpdateCheckState.UpdateAvailable -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "¡Nueva actualización disponible! ${updateState.latestVersion}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GeigerAmber,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("update_available_banner"),
                        )
                        Text(
                            updateState.notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = { onOpenDownloadUrl(updateState.downloadUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = GeigerAmber, contentColor = TacticalBg),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("download_update_button"),
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Descargar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = TacticalText, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TacticalTextMuted)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TacticalBg,
                checkedTrackColor = GeigerGreen,
                uncheckedThumbColor = TacticalTextMuted,
                uncheckedTrackColor = Color(0xFF1A2226),
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun VolumeSliderRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    value: Float,
    enabled: Boolean,
    testTag: String,
    onPreview: (() -> Unit)? = null,
    onValueChange: (Float) -> Unit,
) {
    val pct = (value * 100f).roundToInt()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(icon, contentDescription = null, tint = if (enabled) tint else TacticalTextMuted, modifier = Modifier.size(16.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (enabled) TacticalText else TacticalTextMuted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "$pct%",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (enabled) tint else TacticalTextMuted,
                    fontWeight = FontWeight.Bold,
                )
                if (onPreview != null) {
                    IconButton(
                        onClick = onPreview,
                        enabled = enabled,
                        modifier = Modifier.testTag("${testTag}_preview"),
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Probar $label",
                            tint = if (enabled) tint else TacticalTextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint,
                inactiveTrackColor = Color(0xFF151C20),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
    }
}
