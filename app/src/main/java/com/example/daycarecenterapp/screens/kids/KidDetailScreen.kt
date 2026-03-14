package com.example.daycarecenterapp.screens.kids

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Message
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.example.daycarecenterapp.repository.FirebaseRepository
import com.example.daycarecenterapp.screens.kids.models.Kid
import com.example.daycarecenterapp.viewmodels.MessageComposerViewModel
import com.example.daycarecenterapp.viewmodels.SendState
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KidDetailScreen(
    navController: NavHostController,
    backStackEntry: NavBackStackEntry,
    viewModel: KidsViewModel = viewModel()
) {
    val kidId = backStackEntry.arguments?.getString("kidId") ?: return
    val kids by viewModel.kids.collectAsState()
    val kid: Kid? = kids.find { it.id == kidId }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Messaging VM (new pipeline → MSG91 via Functions)
    val msgVm: MessageComposerViewModel = viewModel()
    val sendState by msgVm.state.collectAsState()

    // Institution ID from SessionManager
    val instId = com.example.daycarecenterapp.data.local.SessionManager.getActiveInstitutionId(context)


    // Message UI state
    var templates by remember { mutableStateOf<List<String>>(emptyList()) }
    var templatesLoaded by remember { mutableStateOf(false) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var selectedTemplateIndex by remember { mutableStateOf(0) }
    var customMode by remember { mutableStateOf(false) }
    var messageText by remember { mutableStateOf("") }

    // Extra field for template variable (date)
    var dateIso by remember {
        mutableStateOf(
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        )
    }

    // Load templates once per screen show
    LaunchedEffect(kidId) {
        if (!templatesLoaded) {
            FirebaseRepository.getMessageTemplatesForInstitution(instId) { templateList ->
                templates = if (templateList.isNotEmpty()) {
                    templateList.map { it.text }
                } else {
                    listOf(
                        "Hi {ParentName}, this is DayCare — your child {KidName} is absent today.",
                        "Hello {ParentName}, please pick up {KidName} early — they are not feeling well.",
                        "Apologies — we accidentally marked {KidName} present while they were absent."
                    )
                }
                templatesLoaded = true
                selectedTemplateIndex = 0
                messageText = templates.getOrNull(0) ?: ""
            }
        }
    }

    // Normalize phone number for MSG91/WhatsApp
    fun normalizeToE164Digits(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("91") -> digits
            digits.length == 10 -> "91$digits"
            raw.startsWith("+") -> raw.drop(1)
            else -> digits
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = kid?.name ?: "Kid details") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (kid == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Kid not found", style = MaterialTheme.typography.bodyLarge)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- HERO IMAGE ---
            Card(
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SubcomposeAsyncImage(
                        model = if (kid.imageUrl.isNotBlank()) kid.imageUrl else null,
                        contentDescription = "${kid.name} photo",
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val state = painter.state
                        if (state is AsyncImagePainter.State.Loading || state is AsyncImagePainter.State.Error) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = kid.name.take(1).uppercase(Locale.getDefault()),
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            SubcomposeAsyncImageContent()
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to Color(0xAA000000)
                                )
                            )
                    )
                }
            }

            // --- NAME + EDIT ---
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = kid.name, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold))
                    Text(text = "ID: ${kid.id}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(
                    onClick = { navController.navigate("addkid?editId=${kid.id}") },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit")
                }
            }

            // --- DETAILS CARD ---
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailRow(label = "Parent", value = kid.parentName.ifBlank { "N/A" })
                    DetailRow(label = "Contact", value = kid.parentContact.ifBlank { "N/A" })
                    DetailRow(label = "Email", value = kid.parentEmail.ifBlank { "N/A" })
                    DetailRow(label = "Category", value = kid.category)
                }
            }

            // --- NOTES ---
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(kid.notes.ifBlank { "No notes available." }, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // --- ACTION ROW (Call + Message + Send) ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // CALL
                val phone = kid.parentContact
                OutlinedButton(
                    onClick = {
                        if (phone.isNotBlank()) {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                            context.startActivity(intent)
                        } else {
                            Toast.makeText(context, "No phone number available", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = phone.isNotBlank()
                ) {
                    Icon(Icons.Default.Call, contentDescription = "Call")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Call")
                }

                // MESSAGE DROPDOWN
                Box {
                    Button(onClick = { dropdownExpanded = !dropdownExpanded }) {
                        Icon(Icons.Default.Message, contentDescription = "Message")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Message")
                    }
                    DropdownMenu(expanded = dropdownExpanded, onDismissRequest = { dropdownExpanded = false }) {
                        templates.forEachIndexed { idx, tmpl ->
                            DropdownMenuItem(
                                text = { Text(tmpl.take(60) + if (tmpl.length > 60) "…" else "") },
                                onClick = {
                                    selectedTemplateIndex = idx
                                    messageText = tmpl
                                    customMode = false
                                    dropdownExpanded = false
                                }
                            )
                        }
                        Divider()
                        DropdownMenuItem(
                            text = { Text("Custom message (won’t send as template)") },
                            onClick = {
                                customMode = true
                                messageText = ""
                                dropdownExpanded = false
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // SEND TEMPLATE
                Button(
                    onClick = {
                        val user = FirebaseAuth.getInstance().currentUser
                        if (user == null) {
                            coroutineScope.launch { snackbarHostState.showSnackbar("Please sign in before sending messages") }
                            return@Button
                        }
                        if (kid.parentContact.isBlank()) {
                            coroutineScope.launch { snackbarHostState.showSnackbar("No parent phone number") }
                            return@Button
                        }
                        if (instId.isNullOrBlank()) {
                            coroutineScope.launch { snackbarHostState.showSnackbar("No active institution selected") }
                            return@Button
                        }

                        val toDigits = normalizeToE164Digits(kid.parentContact)
                        val preview = "Template attendance_alert for ${kid.name} on $dateIso"

                        FirebaseRepository.logMessageForKidWithId(
                            instId = instId,
                            kidId = kid.id,
                            to = toDigits,
                            text = preview,
                            senderUid = user.uid,
                            onComplete = { logged, clientLogId ->
                                coroutineScope.launch {
                                    if (!logged || clientLogId == null) {
                                        snackbarHostState.showSnackbar("Failed to create log")
                                        return@launch
                                    }
                                    msgVm.sendAttendanceTemplate(
                                        toPhoneRaw = toDigits,
                                        templateName = "attendance_alert",
                                        language = "en",
                                        childName = kid.name,
                                        dateIso = dateIso,
                                        kidId = kid.id,
                                        clientLogId = clientLogId,
                                        previewText = preview,
                                        instId = instId
                                    )
                                }
                            }
                        )
                    },
                    enabled = sendState !is SendState.Sending
                ) {
                    Text(if (sendState is SendState.Sending) "Sending..." else "Send Template")
                }
            }

            // --- MESSAGE FIELD ---
            OutlinedTextField(
                value = messageText,
                onValueChange = { messageText = it },
                label = { Text(if (customMode) "Custom message (not sent)" else "Message (editable)") },
                modifier = Modifier.fillMaxWidth()
            )

            // --- DATE FIELD ---
            OutlinedTextField(
                value = dateIso,
                onValueChange = { dateIso = it },
                label = { Text("Date for template (YYYY-MM-DD)") },
                modifier = Modifier.fillMaxWidth()
            )

            // --- QUICK CONFIRM ---
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        val toE164 = normalizeToE164Digits(kid.parentContact)
                        msgVm.sendQuickConfirm(toPhoneRaw = toE164, question = "Confirm pickup?")
                    },
                    enabled = sendState !is SendState.Sending
                ) { Text("Send Quick Confirm") }
            }

            // --- STATUS ---
            when (val s = sendState) {
                SendState.Sent -> {
                    LaunchedEffect(s) {
                        snackbarHostState.showSnackbar("Message sent")
                        msgVm.reset()
                    }
                }
                is SendState.Error -> {
                    LaunchedEffect(s) {
                        snackbarHostState.showSnackbar("Failed: ${s.message}")
                        msgVm.reset()
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(96.dp)
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
