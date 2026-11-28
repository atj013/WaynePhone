package app.waynephone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val PIN_LENGTH = 4

/**
 * The gate in front of Setup. With no PIN saved yet ([existing] null) it asks for a new one twice.
 * [onCancel] goes straight back home, so Wayne can't get stuck here if he finds it by accident.
 */
@Composable
fun PinScreen(existing: String?, onUnlocked: (newPin: String?) -> Unit, onCancel: () -> Unit) {
    var entered by remember { mutableStateOf("") }
    var firstChoice by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val title = when {
        existing != null -> "Family setup"
        firstChoice == null -> "Choose a 4-digit PIN for Setup"
        else -> "Enter the same PIN again"
    }

    fun digit(d: Char) {
        if (entered.length >= PIN_LENGTH) return
        entered += d
        message = null
        if (entered.length < PIN_LENGTH) return
        when {
            existing != null && entered == existing -> onUnlocked(null)
            existing != null -> { message = "Wrong PIN"; entered = "" }
            firstChoice == null -> { firstChoice = entered; entered = "" }
            entered == firstChoice -> onUnlocked(entered)
            else -> { message = "They didn't match. Start again."; firstChoice = null; entered = "" }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Text(title, color = Palette.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(PIN_LENGTH) { i ->
                Box(Modifier.size(22.dp).background(if (i < entered.length) Palette.Accent else Palette.CardBorder, CircleShape))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(message ?: " ", color = Palette.Danger, fontSize = 20.sp)
        Spacer(Modifier.weight(1f))
        val keys = listOf("123", "456", "789")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            keys.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { row.forEach { d -> Key(d.toString()) { digit(d) } } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Key("Home", small = true, onTap = onCancel)
                Key("0") { digit('0') }
                Box(
                    Modifier.size(88.dp).bigTap(RoundedCornerShape(20.dp), Palette.Card) { entered = entered.dropLast(1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = "Delete", tint = Palette.Text, modifier = Modifier.size(32.dp))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Key(label: String, small: Boolean = false, onTap: () -> Unit) {
    Box(
        Modifier.size(88.dp).bigTap(RoundedCornerShape(20.dp), Palette.Card) { onTap() },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Palette.Text, fontSize = if (small) 22.sp else 34.sp, fontWeight = FontWeight.Bold)
    }
}
