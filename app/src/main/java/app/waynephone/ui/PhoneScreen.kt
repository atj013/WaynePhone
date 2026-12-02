package app.waynephone.ui

import androidx.compose.foundation.background
import androidx.compose.material.icons.outlined.Person
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.waynephone.TileColor
import app.waynephone.data.Favorite
import app.waynephone.data.RecentCall
import app.waynephone.data.Calls
import java.time.ZoneId

/** Green for "call": the same green as the Phone tile. */
private val CallGreen = Color(0xFF3DDC84)
private val CallInk = Color(0xFF0E1116)

/** Avatar colours, picked by name so a person keeps theirs. */
private val avatarColors = listOf(TileColor.PINK, TileColor.BLUE, TileColor.ORANGE, TileColor.PURPLE, TileColor.TEAL, TileColor.GREEN)
private fun avatarColor(name: String) = Palette.tile(avatarColors[Math.floorMod(name.hashCode(), avatarColors.size)]).mark

/** The Phone tile opened: favorite people, the last few calls, and the keypad. Every call asks first. */
@Composable
fun PhoneScreen(
    now: Long,
    favorites: List<Favorite>,
    recent: List<RecentCall>,
    onCall: (name: String, number: String) -> Unit,
    onKeypad: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    // Centred like the other folders; scrolls only if six people and three calls don't fit.
    Box(Modifier.fillMaxSize().background(Palette.Ground).systemBarsPadding(), contentAlignment = Alignment.Center) {
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(horizontal = 6.dp)) {
            Icon(Icons.Outlined.Call, contentDescription = null, tint = CallGreen, modifier = Modifier.size(40.dp))
            Text("Phone", color = Palette.Text, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        }

        if (favorites.isNotEmpty()) {
            Heading("Tap a name to call")
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                favorites.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().height(if (favorites.size > 4) 110.dp else 124.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { f -> FavoriteCell(f, Modifier.weight(1f)) { onCall(f.name, f.number) } }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (recent.isNotEmpty()) {
            Heading("Recent calls")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                recent.forEach { r -> RecentRow(r, Calls.describe(r.type, r.time, now, zone)) { onCall(r.name, r.number) } }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .bigTap(RoundedCornerShape(22.dp), Palette.Card, border = CallGreen, onTap = onKeypad),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Dialpad, contentDescription = null, tint = CallGreen, modifier = Modifier.size(34.dp))
            Text("Dial a number", color = Palette.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
    }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, color = Palette.Muted, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, top = 4.dp))
}

@Composable
private fun Avatar(name: String, size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).background(avatarColor(name), CircleShape), contentAlignment = Alignment.Center) {
        val first = name.trim().firstOrNull()
        if (first?.isLetter() == true) {
            Text(first.uppercase(), color = CallInk, fontSize = (size.value * 0.46f).sp, fontWeight = FontWeight.Bold)
        } else {
            // Just a number: a person icon instead of "(" or a digit.
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Outlined.Person, contentDescription = null, tint = CallInk,
                modifier = Modifier.size(size * 0.55f),
            )
        }
    }
}

@Composable
private fun FavoriteCell(f: Favorite, modifier: Modifier, onTap: () -> Unit) {
    Column(
        modifier
            .fillMaxSize()
            .bigTap(RoundedCornerShape(22.dp), Palette.Card, border = Palette.CardBorder, onTap = onTap)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Avatar(f.name, 56.dp)
        Text(f.name, color = Palette.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun RecentRow(r: RecentCall, detail: String, onCall: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .background(Palette.Card, RoundedCornerShape(22.dp))
            .border(3.dp, if (r.missed) Palette.Accent else Palette.CardBorder, RoundedCornerShape(22.dp))
            .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(r.name, color = Palette.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = if (r.missed) Palette.Accent else Palette.Muted, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        CallButton("Call", Modifier.height(60.dp), fontSize = 22, onTap = onCall)
    }
}

@Composable
private fun CallButton(text: String, modifier: Modifier, fontSize: Int, onTap: () -> Unit) {
    Row(
        modifier
            .bigTap(RoundedCornerShape(18.dp), CallGreen, pressed = Color(0xFF2BA864), onTap = onTap)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Icon(Icons.Outlined.Call, contentDescription = null, tint = CallInk, modifier = Modifier.size((fontSize + 4).dp))
        Text(text, color = CallInk, fontSize = fontSize.sp, fontWeight = FontWeight.Bold)
    }
}

/** "Call Linda?" before any call (Phone page and missed-call buttons). Back (navbar) goes home; Cancel goes back where it came from. */
@Composable
fun ConfirmCallScreen(name: String, onCall: () -> Unit, onCancel: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Ground)
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
    ) {
        Avatar(name, 140.dp)
        Text("Call $name?", color = Palette.Text, fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CallButton("Call", Modifier.fillMaxWidth().height(96.dp), fontSize = 32, onTap = onCall)
            Box(
                Modifier.fillMaxWidth().height(84.dp).bigTap(RoundedCornerShape(22.dp), Palette.Card, border = Palette.CardBorder, onTap = onCancel),
                contentAlignment = Alignment.Center,
            ) { Text("Cancel", color = Palette.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
