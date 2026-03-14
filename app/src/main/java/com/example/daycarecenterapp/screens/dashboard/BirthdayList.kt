package com.example.daycarecenterapp.screens.dashboard

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Divider
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.daycarecenterapp.screens.kids.models.Kid

@Composable
fun BirthdayList(kids: List<Kid>) {
    val birthdays = listOf(
        "Alice - Sep 5",
        "Bob - Sep 10",
        "Charlie - Sep 15"
    )

    LazyColumn {
        items(birthdays) { kid ->
            Text(
                text = kid,
                modifier = Modifier.padding(8.dp),
                style = MaterialTheme.typography.bodyMedium
            )
            HorizontalDivider(Modifier, DividerDefaults.Thickness, DividerDefaults.color)
        }
    }
}