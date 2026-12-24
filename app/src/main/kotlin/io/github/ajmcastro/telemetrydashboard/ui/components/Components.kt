package io.github.ajmcastro.telemetrydashboard.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Google's sizes for parked screens in cars: targets of 64 dp, 24 dp apart, text of 24 sp.
private val target = 64.dp
val gap = 24.dp
val body = 24.sp

@Composable
fun Card(title: String, content: @Composable () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(), RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(gap), Arrangement.spacedBy(16.dp)) {
            Text(title, color = MaterialTheme.colorScheme.primary, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
fun Primary(label: String, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, Modifier.heightIn(min = target), enabled) { Text(label, fontSize = body) }

@Composable
fun Secondary(label: String, enabled: Boolean = true, onClick: () -> Unit) =
    OutlinedButton(onClick, Modifier.heightIn(min = target), enabled) { Text(label, fontSize = body) }
