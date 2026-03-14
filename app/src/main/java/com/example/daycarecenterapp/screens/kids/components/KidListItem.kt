package com.example.daycarecenterapp.screens.kids.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.daycarecenterapp.screens.kids.models.Kid

@Composable
fun KidListItem(
    kid: Kid,
    onInChanged: (kidId: String, isIn: Boolean) -> Unit,
    onOutChanged: (kidId: String, isOut: Boolean) -> Unit,
    onClick: (kidId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Make the name clickable to open detail screen
            Text(
                text = kid.name,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .weight(1f)
                    // Use explicit interactionSource and LocalIndication.current to avoid ripple/Indication mismatch
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = LocalIndication.current
                    ) { onClick(kid.id) }
                    .padding(end = 12.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // IN pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Color(0x20FFFFFF), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Checkbox(
                        checked = kid.isIn,
                        onCheckedChange = { checked -> onInChanged(kid.id, checked) }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "IN", color = MaterialTheme.colorScheme.onSurface)
                }

                // OUT pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Color(0x20FFFFFF), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Checkbox(
                        checked = kid.isOut,
                        onCheckedChange = { checked -> onOutChanged(kid.id, checked) },
                        enabled = kid.isIn // OUT disabled until IN is checked
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "OUT", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
