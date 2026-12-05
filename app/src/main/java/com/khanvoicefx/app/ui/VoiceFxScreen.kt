package com.khanvoicefx.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khanvoicefx.app.audio.AudioRouteType
import com.khanvoicefx.app.ui.components.AudioControlsPanel
import com.khanvoicefx.app.ui.components.CallingCompatibilitySheet
import com.khanvoicefx.app.ui.components.StudioTelemetryStrip
import com.khanvoicefx.app.ui.components.VoiceEffectsGrid
import com.khanvoicefx.app.ui.theme.KhanBlack
import com.khanvoicefx.app.ui.theme.KhanBorder
import com.khanvoicefx.app.ui.theme.KhanBorderStrong
import com.khanvoicefx.app.ui.theme.KhanCard
import com.khanvoicefx.app.ui.theme.KhanCardElevated
import com.khanvoicefx.app.ui.theme.KhanMuted
import com.khanvoicefx.app.ui.theme.KhanWhite
import java.io.File

@Composable
fun VoiceFxScreen(
    state: VoiceFxUiState,
    onRequestMicPermission: () -> Unit,
    onToggleMic: () -> Unit,
    onSelectEffect: (com.khanvoicefx.audio.VoiceEffect) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onMicGainChange: (Float) -> Unit,
    onEchoDelayChange: (Float) -> Unit,
    onEchoFeedbackChange: (Float) -> Unit,
    onEchoOverlayToggle: (Boolean) -> Unit,
    onMonitoringToggle: (Boolean) -> Unit,
    onToggleRecordClip: () -> Unit,
    onTogglePlayClip: () -> Unit,
    onShareClip: (File) -> Unit,
    onOpenCompatibility: () -> Unit,
    onCloseCompatibility: () -> Unit,
    onDismissBanner: () -> Unit
) {
    Scaffold(
        containerColor = KhanBlack,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeaderBar(
                state = state,
                onOpenCompatibility = onOpenCompatibility
            )

            AnimatedVisibility(visible = state.statusBanner != null) {
                state.statusBanner?.let { msg ->
                    StatusBannerCard(message = msg, onDismiss = onDismissBanner)
                }
            }

            if (!state.hasMicPermission) {
                PermissionPromptCard(onGrantClick = onRequestMicPermission)
            }

            MicrophoneDashboardCard(
                state = state,
                onToggleMic = onToggleMic,
                onToggleRecordClip = onToggleRecordClip,
                onTogglePlayClip = onTogglePlayClip,
                onShareClip = onShareClip
            )

            StudioTelemetryStrip(
                telemetry = state.telemetry,
                isActive = state.isEngineActive
            )

            VoiceEffectsGrid(
                selectedEffect = state.config.effect,
                onSelectEffect = onSelectEffect
            )

            AudioControlsPanel(
                config = state.config,
                routeInfo = state.routeInfo,
                onIntensityChange = onIntensityChange,
                onMicGainChange = onMicGainChange,
                onEchoDelayChange = onEchoDelayChange,
                onEchoFeedbackChange = onEchoFeedbackChange,
                onEchoOverlayToggle = onEchoOverlayToggle,
                onMonitoringToggle = onMonitoringToggle
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (state.showCompatibilitySheet) {
        CallingCompatibilitySheet(onDismiss = onCloseCompatibility)
    }
}

@Composable
private fun HeaderBar(
    state: VoiceFxUiState,
    onOpenCompatibility: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "KHAN VOICE FX",
                style = MaterialTheme.typography.headlineSmall,
                color = KhanWhite
            )
            Text(
                text = if (state.isEngineActive) "LIVE DSP ENGINE ACTIVE" else "REAL-TIME VOICE STUDIO",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.isEngineActive) KhanWhite else KhanMuted
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(KhanCard)
                    .border(1.dp, KhanBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = when (state.routeInfo.routeType) {
                        AudioRouteType.SPEAKER -> Icons.Outlined.VolumeUp
                        else -> Icons.Outlined.Headphones
                    },
                    contentDescription = "Audio Route",
                    tint = if (state.routeInfo.hasHeadphones) KhanWhite else KhanMuted,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = when (state.routeInfo.routeType) {
                        AudioRouteType.WIRED_HEADPHONES -> "HEADSET"
                        AudioRouteType.USB_AUDIO -> "USB"
                        AudioRouteType.BLUETOOTH -> "BT"
                        AudioRouteType.SPEAKER -> "SPEAKER"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.routeInfo.hasHeadphones) KhanWhite else KhanMuted
                )
            }

            IconButton(
                onClick = onOpenCompatibility,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(KhanCard)
                    .border(1.dp, KhanBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "WhatsApp & Messenger Compatibility",
                    tint = KhanWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusBannerCard(
    message: String,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(KhanCardElevated)
            .border(1.dp, KhanBorderStrong, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = KhanWhite,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Dismiss",
                tint = KhanMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun PermissionPromptCard(onGrantClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(KhanCard)
            .border(1.dp, KhanWhite, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Microphone Permission Required",
            style = MaterialTheme.typography.titleMedium,
            color = KhanWhite
        )
        Text(
            text = "KHAN VOICE FX captures live microphone audio locally for real-time voice effects. Audio never leaves your device.",
            style = MaterialTheme.typography.bodyMedium,
            color = KhanMuted
        )
        Button(
            onClick = onGrantClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = KhanWhite,
                contentColor = KhanBlack
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = "ALLOW MICROPHONE", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MicrophoneDashboardCard(
    state: VoiceFxUiState,
    onToggleMic: () -> Unit,
    onToggleRecordClip: () -> Unit,
    onTogglePlayClip: () -> Unit,
    onShareClip: (File) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(KhanCard)
            .border(1.dp, KhanBorder, RoundedCornerShape(20.dp))
            .padding(vertical = 22.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Large circular Microphone ON/OFF button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(164.dp)
        ) {
            if (state.isEngineActive) {
                Box(
                    modifier = Modifier
                        .size(152.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .border(1.5.dp, KhanWhite.copy(alpha = 0.35f), CircleShape)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(134.dp)
                    .clip(CircleShape)
                    .background(if (state.isEngineActive) KhanWhite else KhanBlack)
                    .border(
                        width = 2.dp,
                        color = if (state.isEngineActive) KhanWhite else KhanBorderStrong,
                        shape = CircleShape
                    )
                    .clickable(onClick = onToggleMic)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (state.isEngineActive) Icons.Outlined.Mic else Icons.Outlined.MicOff,
                        contentDescription = if (state.isEngineActive) "Turn Microphone Off" else "Turn Microphone On",
                        tint = if (state.isEngineActive) KhanBlack else KhanWhite,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = if (state.isEngineActive) "MIC ON" else "MIC OFF",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        letterSpacing = 1.4.sp,
                        color = if (state.isEngineActive) KhanBlack else KhanWhite
                    )
                }
            }
        }

        Text(
            text = if (state.isEngineActive) {
                "Effect: ${state.config.effect.displayName} • Tap button to stop"
            } else {
                "Tap button to start live low-latency voice processing"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = KhanMuted,
            textAlign = TextAlign.Center
        )

        // Processed WAV Clip Record + Play + Share Row (WhatsApp / Messenger voice note workflow)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onToggleRecordClip,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (state.isRecordingClip) KhanWhite else KhanBlack,
                    contentColor = if (state.isRecordingClip) KhanBlack else KhanWhite
                )
            ) {
                Icon(
                    imageVector = if (state.isRecordingClip) Icons.Outlined.Stop else Icons.Outlined.FiberManualRecord,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.isRecordingClip) "STOP REC" else "RECORD CLIP",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (state.lastRecordedClip != null) {
                OutlinedButton(
                    onClick = onTogglePlayClip,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = KhanBlack,
                        contentColor = KhanWhite
                    )
                ) {
                    Icon(
                        imageVector = if (state.isPlayingClip) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                        contentDescription = "Play Clip",
                        modifier = Modifier.size(18.dp)
                    )
                }

                Button(
                    onClick = { onShareClip(state.lastRecordedClip) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KhanWhite,
                        contentColor = KhanBlack
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Share Clip",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SHARE",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
