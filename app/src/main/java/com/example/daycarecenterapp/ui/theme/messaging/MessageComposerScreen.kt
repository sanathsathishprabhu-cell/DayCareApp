package com.example.daycarecenterapp.ui.theme.messaging

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.daycarecenterapp.viewmodels.MessageComposerViewModel
import com.example.daycarecenterapp.viewmodels.SendState

@Composable
fun MessageComposerScreen(vm: MessageComposerViewModel = viewModel()) {
    var phone by remember { mutableStateOf("") }
    var child by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }

    val state by vm.state.collectAsState()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(phone, { phone = it }, label = { Text("Parent phone (India)") })
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(child, { child = it }, label = { Text("Child name") })
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") })
        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                vm.sendAttendanceTemplate(
                    toPhoneRaw = phone,
                    templateName = "attendance_alert",
                    language = "en",
                    childName = child,
                    dateIso = date
                )
            },
            enabled = state !is SendState.Sending
        ) {
            Text(if (state is SendState.Sending) "Sending..." else "Send Template")
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { vm.sendQuickConfirm(phone) },
            enabled = state !is SendState.Sending
        ) { Text("Send Buttons") }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                vm.sendPhoto(
                    toPhoneRaw = phone,
                    imageUrl = "https://picsum.photos/800/500",
                    caption = "Today’s class photo"
                )
            },
            enabled = state !is SendState.Sending
        ) { Text("Send Photo") }

        Spacer(Modifier.height(12.dp))
        when (val s = state) {
            SendState.Sent -> Text("✅ Sent!", color = MaterialTheme.colorScheme.primary)
            is SendState.Error -> Text("❌ ${s.message}", color = MaterialTheme.colorScheme.error)
            else -> {}
        }
    }
}