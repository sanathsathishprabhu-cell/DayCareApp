package com.example.daycarecenterapp.screens.addkid

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.repository.FirebaseRepository
import com.example.daycarecenterapp.screens.kids.KidsViewModel
import com.example.daycarecenterapp.screens.kids.models.Kid
import com.example.daycarecenterapp.screens.kids.models.KidCategory
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddKidScreen(
    navController: NavHostController,
    viewModel: KidsViewModel
) {
    val context = LocalContext.current
    // Default institution forced per your request
    val instIdDefault = "kidzeeyeyyadi"
    val instIdFromSession = SessionManager.getActiveInstitutionId(context)
    val instId = instIdFromSession ?: instIdDefault

    var childName by remember { mutableStateOf("") }
    var parentName by remember { mutableStateOf("") }
    var parentContact by remember { mutableStateOf("") }
    var parentEmail by remember { mutableStateOf("") }
    var birthday by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(KidCategory.DAYCARE) }
    var showDatePicker by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        LaunchedEffect(Unit) {
            val calendar = Calendar.getInstance()
            DatePickerDialog(
                context,
                { _, year, month, day ->
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    calendar.set(year, month, day)
                    birthday = sdf.format(calendar.time)
                    showDatePicker = false
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).apply {
                setOnCancelListener { showDatePicker = false }
                setOnDismissListener { showDatePicker = false }
            }.show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Register New Kid (Institution: $instId)", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(value = childName, onValueChange = { childName = it }, label = { Text("Child's Name") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))

        Text("Category", style = MaterialTheme.typography.bodyMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KidCategory.values().forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.displayName) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = birthday,
            onValueChange = {},
            label = { Text("Birthday") },
            readOnly = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Button(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Pick Birthday") }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = parentName, onValueChange = { parentName = it }, label = { Text("Parent's Name") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = parentContact,
            onValueChange = { if (it.length <= 10 && it.all(Char::isDigit)) parentContact = it },
            label = { Text("Parent's Contact (10 digits)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = parentEmail, onValueChange = { parentEmail = it }, label = { Text("Parent's Email (optional)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email))
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Special Notes") }, modifier = Modifier.fillMaxWidth().height(100.dp), maxLines = 4)

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                // validations
                if (childName.isBlank() || parentName.isBlank() || parentContact.length != 10 || birthday.isBlank()) {
                    message = "Fill required fields. Parent phone must be 10 digits."
                    return@Button
                }
                saving = true
                message = null

                val kid = Kid(
                    id = "",
                    name = childName.trim(),
                    category = selectedCategory.name,
                    parentName = parentName.trim(),
                    parentContact = parentContact.trim(),
                    parentEmail = parentEmail.trim(),
                    birthday = birthday,
                    notes = notes.trim(),
                    imageUrl = "",
                    isPresent = false,
                    institutionId = instId
                )

                FirebaseRepository.createParentAccountAndAddKid(
                    instIdInput = instId,
                    kid = kid,
                    parentPhone10 = parentContact,
                    parentName = parentName.trim(),
                    parentEmail = if (parentEmail.isBlank()) null else parentEmail.trim(),
                    imageUri = null
                ) { res ->
                    res.onSuccess { kidId ->
                        Toast.makeText(context, "Kid added (id=$kidId). Parent login: ${parentContact}@parents.daycare.local / password = ${childName.uppercase()}", Toast.LENGTH_LONG).show()
                        viewModel.refreshKids(instId)
                        saving = false
                        navController.popBackStack()
                    }.onFailure { e ->
                        message = "Failed to create parent/kid: ${e.message}"
                        saving = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !saving
        ) {
            Icon(Icons.Filled.Save, contentDescription = "Save")
            Spacer(Modifier.width(8.dp))
            Text(if (saving) "Saving..." else "Save Kid & Create Parent Login")
        }

        Spacer(Modifier.height(12.dp))
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
