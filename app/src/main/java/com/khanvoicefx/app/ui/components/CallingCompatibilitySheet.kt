package com.khanvoicefx.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.khanvoicefx.app.ui.theme.KhanBlack
import com.khanvoicefx.app.ui.theme.KhanBorder
import com.khanvoicefx.app.ui.theme.KhanCard
import com.khanvoicefx.app.ui.theme.KhanMuted
import com.khanvoicefx.app.ui.theme.KhanSurface
import com.khanvoicefx.app.ui.theme.KhanWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallingCompatibilitySheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = KhanSurface,
        contentColor = KhanWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "WHATSAPP & MESSENGER CALL ROUTING",
                style = MaterialTheme.typography.headlineSmall,
                color = KhanWhite
            )

            InfoBlock(
                title = "1. Direct Live Call Injection Is Restricted by Android",
                body = "On unrooted Android devices, third-party apps cannot replace or inject processed audio into the microphone stream of WhatsApp or Facebook Messenger calls. Both apps capture protected VOICE_COMMUNICATION streams via Android's isolated Audio HAL and end-to-end encrypted WebRTC pipelines. KHAN VOICE FX does not use accessibility hacks or unauthorized call interception."
            )

            InfoBlock(
                title = "2. Legitimate Alternative: Record & Share Voice Clips",
                body = "Use the Record Clip button on the main dashboard while speaking through any of the 8 real-time voice effects. KHAN VOICE FX saves a clean processed WAV file that you can share directly into WhatsApp or Facebook Messenger chats."
            )

            InfoBlock(
                title = "3. Hardware Audio Routing (External Interface)",
                body = "For live external routing, connect the phone's 3.5mm headphone output or USB-C DAC (with Headphone Monitoring ON) to an external TRRS audio interface or mixer feeding a second calling/streaming device."
            )

            InfoBlock(
                title = "4. Clean Call Interruption Handling",
                body = "If a WhatsApp, Messenger, or cellular call arrives while KHAN VOICE FX is running, Android AudioFocus automatically pauses KHAN VOICE FX so the call microphone works cleanly without crashes or conflicts."
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KhanWhite,
                    contentColor = KhanBlack
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "UNDERSTOOD",
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun InfoBlock(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(KhanCard)
            .border(1.dp, KhanBorder, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = KhanWhite
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = KhanMuted
        )
    }
}
