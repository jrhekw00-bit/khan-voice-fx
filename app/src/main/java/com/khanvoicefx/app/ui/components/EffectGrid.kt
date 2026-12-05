package com.khanvoicefx.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.SurroundSound
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khanvoicefx.app.ui.theme.KhanBlack
import com.khanvoicefx.app.ui.theme.KhanBorder
import com.khanvoicefx.app.ui.theme.KhanCard
import com.khanvoicefx.app.ui.theme.KhanMuted
import com.khanvoicefx.app.ui.theme.KhanWhite
import com.khanvoicefx.audio.VoiceEffect

@Composable
fun VoiceEffectsGrid(
    selectedEffect: VoiceEffect,
    onSelectEffect: (VoiceEffect) -> Unit,
    modifier: Modifier = Modifier
) {
    val effects = VoiceEffect.entries
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "VOICE EFFECTS",
                style = MaterialTheme.typography.labelSmall,
                color = KhanMuted
            )
            Text(
                text = selectedEffect.displayName.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = KhanWhite
            )
        }

        effects.chunked(2).forEach { rowEffects ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowEffects.forEach { effect ->
                    EffectButtonCard(
                        effect = effect,
                        selected = effect == selectedEffect,
                        onClick = { onSelectEffect(effect) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EffectButtonCard(
    effect: VoiceEffect,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) KhanWhite else KhanCard,
        label = "effectBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) KhanBlack else KhanWhite,
        label = "effectFg"
    )
    val subtitleColor = if (selected) KhanBlack.copy(alpha = 0.72f) else KhanMuted
    val borderColor = if (selected) KhanWhite else KhanBorder

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = effectIcon(effect),
                contentDescription = effect.displayName,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (selected) KhanBlack else KhanBorder)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = effect.displayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = effect.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = subtitleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun effectIcon(effect: VoiceEffect): ImageVector = when (effect) {
    VoiceEffect.NORMAL -> Icons.Outlined.Mic
    VoiceEffect.LOUD -> Icons.Outlined.Campaign
    VoiceEffect.ECHO -> Icons.Outlined.SurroundSound
    VoiceEffect.ROBOT -> Icons.Outlined.SmartToy
    VoiceEffect.DEEP -> Icons.Outlined.RecordVoiceOver
    VoiceEffect.MONSTER -> Icons.Outlined.GraphicEq
    VoiceEffect.BABY -> Icons.Outlined.ChildCare
    VoiceEffect.BASS_BOOST -> Icons.Outlined.Speaker
}
