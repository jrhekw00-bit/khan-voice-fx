package com.khanvoicefx.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.khanvoicefx.app.audio.AudioRouteInfo
import com.khanvoicefx.app.ui.theme.KhanBlack
import com.khanvoicefx.app.ui.theme.KhanBorder
import com.khanvoicefx.app.ui.theme.KhanCard
import com.khanvoicefx.app.ui.theme.KhanCardElevated
import com.khanvoicefx.app.ui.theme.KhanMuted
import com.khanvoicefx.app.ui.theme.KhanSubtle
import com.khanvoicefx.app.ui.theme.KhanWhite
import com.khanvoicefx.audio.AudioConfig
import com.khanvoicefx.audio.VoiceEffect
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AudioControlsPanel(
    config: AudioConfig,
    routeInfo: AudioRouteInfo,
    onIntensityChange: (Float) -> Unit,
    onMicGainChange: (Float) -> Unit,
    onEchoDelayChange: (Float) -> Unit,
    onEchoFeedbackChange: (Float) -> Unit,
    onEchoOverlayToggle: (Boolean) -> Unit,
    onMonitoringToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEchoPrimary = config.effect == VoiceEffect.ECHO

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(KhanCard)
            .border(1.dp, KhanBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "AUDIO CONTROLS",
            style = MaterialTheme.typography.labelSmall,
            color = KhanMuted
        )

        SliderRow(
            title = "Effect Intensity",
            valueLabel = "${(config.intensity * 100f).roundToInt()}%",
            value = config.intensity,
            valueRange = 0f..1f,
            onValueChange = onIntensityChange
        )

        SliderRow(
            title = "Mic Gain (Clip Guarded)",
            valueLabel = String.format(Locale.US, "%.2fx", config.micGain),
            value = config.micGain,
            valueRange = 0.2f..3.0f,
            onValueChange = onMicGainChange
        )

        HorizontalDivider(color = KhanBorder)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isEchoPrimary) "Echo Engine (Active)" else "Layer Echo Effect",
                    style = MaterialTheme.typography.titleMedium,
                    color = KhanWhite
                )
                Text(
                    text = if (isEchoPrimary) {
                        "Primary echo processor active"
                    } else {
                        "Blend delay tail onto ${config.effect.displayName}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhanMuted
                )
            }
            Switch(
                checked = isEchoPrimary || config.echoOverlay,
                onCheckedChange = { if (!isEchoPrimary) onEchoOverlayToggle(it) },
                enabled = !isEchoPrimary,
                colors = monochromeSwitchColors()
            )
        }

        SliderRow(
            title = "Echo Delay",
            valueLabel = "${config.echoDelayMs.roundToInt()} ms",
            value = config.echoDelayMs,
            valueRange = 50f..750f,
            onValueChange = onEchoDelayChange
        )

        SliderRow(
            title = "Echo Feedback",
            valueLabel = "${(config.echoFeedback * 100f).roundToInt()}%",
            value = config.echoFeedback,
            valueRange = 0f..0.85f,
            onValueChange = onEchoFeedbackChange
        )

        HorizontalDivider(color = KhanBorder)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Headphone Monitoring",
                    style = MaterialTheme.typography.titleMedium,
                    color = KhanWhite
                )
                Text(
                    text = if (routeInfo.hasHeadphones) {
                        "Output routed to ${routeInfo.deviceLabel}"
                    } else {
                        "No headphones detected — mute or use low gain to avoid feedback"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (routeInfo.hasHeadphones) KhanMuted else KhanWhite.copy(alpha = 0.78f)
                )
            }
            Switch(
                checked = config.monitoringEnabled,
                onCheckedChange = onMonitoringToggle,
                colors = monochromeSwitchColors()
            )
        }
    }
}

@Composable
private fun SliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = KhanWhite
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelSmall,
                color = KhanWhite
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = KhanWhite,
                activeTrackColor = KhanWhite,
                inactiveTrackColor = KhanCardElevated
            )
        )
    }
}

@Composable
private fun monochromeSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = KhanBlack,
    checkedTrackColor = KhanWhite,
    checkedBorderColor = KhanWhite,
    uncheckedThumbColor = KhanMuted,
    uncheckedTrackColor = KhanCardElevated,
    uncheckedBorderColor = KhanBorder,
    disabledCheckedThumbColor = KhanBlack,
    disabledCheckedTrackColor = KhanSubtle
)
