package com.khanvoicefx.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.khanvoicefx.app.ui.theme.KhanBlack
import com.khanvoicefx.app.ui.theme.KhanBorder
import com.khanvoicefx.app.ui.theme.KhanCard
import com.khanvoicefx.app.ui.theme.KhanCardElevated
import com.khanvoicefx.app.ui.theme.KhanMuted
import com.khanvoicefx.app.ui.theme.KhanSubtle
import com.khanvoicefx.app.ui.theme.KhanWhite
import com.khanvoicefx.audio.AudioTelemetry
import java.util.Locale
import kotlin.math.sqrt

@Composable
fun StudioTelemetryStrip(
    telemetry: AudioTelemetry,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val smoothedIn by animateFloatAsState(
        targetValue = if (isActive) sqrt(telemetry.inputPeak.coerceIn(0f, 1f)) else 0f,
        animationSpec = tween(durationMillis = 60),
        label = "inPeak"
    )
    val smoothedOut by animateFloatAsState(
        targetValue = if (isActive) sqrt(telemetry.outputPeak.coerceIn(0f, 1f)) else 0f,
        animationSpec = tween(durationMillis = 60),
        label = "outPeak"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(KhanCard)
            .border(1.dp, KhanBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SIGNAL MONITOR",
                style = MaterialTheme.typography.labelSmall,
                color = KhanMuted
            )

            val clipEngaged = isActive && (telemetry.clippingProtected || telemetry.gainReductionDb > 0.4f)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (clipEngaged) KhanWhite else KhanCardElevated)
                    .border(1.dp, if (clipEngaged) KhanWhite else KhanBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (clipEngaged) {
                        String.format(Locale.US, "CLIP GUARD -%.1fdB", telemetry.gainReductionDb)
                    } else {
                        "LIMITER READY"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (clipEngaged) KhanBlack else KhanMuted
                )
            }
        }

        MeterBar(label = "MIC IN", level = smoothedIn)
        MeterBar(label = "FX OUT", level = smoothedOut)

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val apiLabel = if (!isActive) {
                "OBOE STANDBY"
            } else {
                val api = if (telemetry.usingAAudio) "AAudio" else "OpenSL"
                val sharing = if (telemetry.isExclusive) "Exclusive" else "Shared"
                "$api • $sharing"
            }
            Text(
                text = apiLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) KhanWhite else KhanMuted
            )
            Text(
                text = if (isActive) {
                    String.format(
                        Locale.US,
                        "%d Hz • %.1f ms • XRuns %d",
                        telemetry.sampleRate,
                        telemetry.estimatedLatencyMs,
                        telemetry.xrunCount
                    )
                } else {
                    "LOW-LATENCY FULL DUPLEX"
                },
                style = MaterialTheme.typography.labelSmall,
                color = KhanMuted
            )
        }
    }
}

@Composable
private fun MeterBar(
    label: String,
    level: Float
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = KhanMuted,
            modifier = Modifier.padding(end = 2.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
        ) {
            val segments = 24
            val gap = 3.dp.toPx()
            val segWidth = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(2f)
            val activeCount = (level * segments).toInt().coerceIn(0, segments)

            for (i in 0 until segments) {
                val x = i * (segWidth + gap)
                val isLit = i < activeCount
                val color = when {
                    isLit && i >= segments - 3 -> KhanWhite
                    isLit -> KhanWhite.copy(alpha = 0.85f)
                    else -> KhanSubtle.copy(alpha = 0.35f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, 0f),
                    size = Size(segWidth, size.height),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }
    }
}
