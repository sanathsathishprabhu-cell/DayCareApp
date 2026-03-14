package com.example.daycarecenterapp.screens.addkid

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.example.daycarecenterapp.data.local.SessionManager
import com.example.daycarecenterapp.repository.FirebaseRepository
import com.example.daycarecenterapp.screens.kids.KidsViewModel
import com.example.daycarecenterapp.screens.kids.models.Kid
import com.example.daycarecenterapp.screens.kids.models.KidCategory
import com.yalantis.ucrop.UCrop
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddKidScreen(
    navController: NavHostController,
    viewModel: KidsViewModel
) {
    val context = LocalContext.current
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
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    // Temp file for camera capture — a new file is created each time camera is launched
    val cameraImageFile = remember { mutableStateOf<File?>(null) }
    val cameraImageUri = remember { mutableStateOf<Uri?>(null) }

    // UCrop launcher
    val uCropLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            val croppedUri = UCrop.getOutput(result.data!!)
            if (croppedUri != null) selectedImageUri = croppedUri
        }
    }

    fun launchUCrop(sourceUri: Uri) {
        val destinationFile = File(context.cacheDir, "cropped_kid_${System.currentTimeMillis()}.jpg")
        val cropIntent = UCrop.of(sourceUri, Uri.fromFile(destinationFile))
            .withAspectRatio(1f, 1f)
            .withMaxResultSize(512, 512)
            .getIntent(context)
        uCropLauncher.launch(cropIntent)
    }

    // Gallery picker launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { launchUCrop(it) }
    }

    // Camera launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraImageUri.value
        if (success && uri != null) launchUCrop(uri)
    }

    // Permission launchers
    var showImagePickerDialog by remember { mutableStateOf(false) }

    fun launchCamera() {
        val file = File(context.cacheDir, "kid_camera_${System.currentTimeMillis()}.jpg")
        cameraImageFile.value = file
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        cameraImageUri.value = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
        else Toast.makeText(context, "Camera permission denied", Toast.LENGTH_SHORT).show()
    }

    val storagePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) galleryLauncher.launch("image/*")
        else Toast.makeText(context, "Storage permission denied", Toast.LENGTH_SHORT).show()
    }

    // Image picker dialog
    if (showImagePickerDialog) {
        AlertDialog(
            onDismissRequest = { showImagePickerDialog = false },
            title = { Text("Add Photo") },
            text = { Text("Choose a photo source") },
            confirmButton = {
                TextButton(onClick = {
                    showImagePickerDialog = false
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                        == PackageManager.PERMISSION_GRANTED) {
                        launchCamera()
                    } else {
                        cameraPermLauncher.launch(Manifest.permission.CAMERA)
                    }
                }) { Text("Camera") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImagePickerDialog = false
                    val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                        Manifest.permission.READ_MEDIA_IMAGES
                    else
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    if (ContextCompat.checkSelfPermission(context, perm)
                        == PackageManager.PERMISSION_GRANTED) {
                        galleryLauncher.launch("image/*")
                    } else {
                        storagePermLauncher.launch(perm)
                    }
                }) { Text("Gallery") }
            }
        )
    }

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
                datePicker.maxDate = System.currentTimeMillis()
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
        Text("Register New Kid", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text("Institution: $instId", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))

        // Photo picker
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .clickable { showImagePickerDialog = true },
            contentAlignment = Alignment.Center
        ) {
            if (selectedImageUri != null) {
                AsyncImage(
                    model = selectedImageUri,
                    contentDescription = "Kid photo",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AddAPhoto,
                            contentDescription = "Add photo",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
        Text("Tap to add photo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(value = childName, onValueChange = { childName = it }, label = { Text("Child's Name *") }, modifier = Modifier.fillMaxWidth())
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
            label = { Text("Birthday *") },
            readOnly = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Button(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Pick Birthday") }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = parentName, onValueChange = { parentName = it }, label = { Text("Parent's Name *") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = parentContact,
            onValueChange = { if (it.length <= 10 && it.all(Char::isDigit)) parentContact = it },
            label = { Text("Parent's Contact (10 digits) *") },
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
                if (childName.isBlank() || parentName.isBlank() || parentContact.length != 10 || birthday.isBlank()) {
                    message = "Fill required fields (*). Parent phone must be 10 digits."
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
                    imageUri = selectedImageUri
                ) { res ->
                    res.onSuccess { kidId ->
                        Toast.makeText(context, "Kid added! Parent login: ${parentContact} / password = ${childName.uppercase()}", Toast.LENGTH_LONG).show()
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
