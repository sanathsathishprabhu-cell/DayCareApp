package com.example.daycarecenterapp.ui.admin.reports

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.daycarecenterapp.data.local.SessionManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import androidx.compose.ui.platform.LocalContext

@Composable
fun ReportsScreen() {
    val context = LocalContext.current
    val instId = SessionManager.getActiveInstitutionId(context)

    var attendanceDocs by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) } // id -> date
    var messages by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) } // id -> title/content

    LaunchedEffect(instId) {
        if (!instId.isNullOrBlank()) {
            val db = FirebaseFirestore.getInstance()
            db.collection("institutions")
                .document(instId)
                .collection("attendance")
                .orderBy("date", Query.Direction.DESCENDING) // FIXED: use DESCENDING
                .limit(50)
                .get()
                .addOnSuccessListener { snap ->
                    attendanceDocs = snap.documents.mapNotNull { d -> d.id to (d.getString("date") ?: "") }
                }

            db.collection("institutions")
                .document(instId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING) // FIXED: use DESCENDING
                .limit(50)
                .get()
                .addOnSuccessListener { snap ->
                    messages = snap.documents.mapNotNull { d -> d.id to (d.getString("title") ?: d.getString("content") ?: "") }
                }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Reports", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        Text("Recent Attendance", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        LazyColumn {
            items(attendanceDocs) { (id, date) ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("Date: $date", style = MaterialTheme.typography.bodyLarge)
                    Text("Doc: $id", style = MaterialTheme.typography.bodySmall)
                }
                Divider()
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Recent Messages", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        LazyColumn {
            items(messages) { (id, title) ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge)
                    Text("Msg id: $id", style = MaterialTheme.typography.bodySmall)
                }
                Divider()
            }
        }
    }
}
