package com.example.daycarecenterapp.ui.theme.messaging

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.daycarecenterapp.screens.kids.models.Kid
import com.example.daycarecenterapp.viewmodels.MessageComposerViewModel
import com.example.daycarecenterapp.viewmodels.SendState

@Composable
fun KidMessagingPanel(
    kid: Kid,
    modifier: Modifier = Modifier
) {
    val vm: MessageComposerViewModel = viewModel()
    val sendState by vm.state.collectAsState()

    var parentPhone by remember { mutableStateOf(kid.parentContact) }
    var parentName by remember { mutableStateOf(kid.parentName) }
    var date by remember { mutableStateOf("") } // YYYY-MM-DD if required by your template

    Column(modifier = modifier.fillMaxWidth()) {
        Text("Message Parent (WhatsApp via MSG91)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = parentPhone,
            onValueChange = { parentPhone = it },
            label = { Text("Parent phone (India)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = parentName,
            onValueChange = { parentName = it },
            label = { Text("Parent name") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("Date (YYYY-MM-DD)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    // CHANGE templateName/language to match your approved MSG91 template
                    vm.sendAttendanceTemplate(
                        toPhoneRaw = parentPhone,
                        templateName = "attendance_alert", // <-- put your real template name
                        language = "en",                    // <-- template language code
                        childName = kid.name,
                        dateIso = date.ifBlank { "2025-09-28" }
                    )
                },
                enabled = sendState !is SendState.Sending
            ) {
                Text(if (sendState is SendState.Sending) "Sending..." else "Send Template")
            }

            Button(
                onClick = {
                    vm.sendQuickConfirm(
                        toPhoneRaw = parentPhone,
                        question = "Confirm pickup?"
                    )
                },
                enabled = sendState !is SendState.Sending
            ) { Text("Send Buttons") }
        }

        Spacer(Modifier.height(12.dp))
        when (val s = sendState) {
            SendState.Sent -> Text("✅ Sent", color = MaterialTheme.colorScheme.primary)
            is SendState.Error -> Text("❌ ${s.message}", color = MaterialTheme.colorScheme.error)
            else -> {}
        }
    }
}