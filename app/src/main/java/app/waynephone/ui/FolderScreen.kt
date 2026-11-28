package app.waynephone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.waynephone.AppLauncher
import app.waynephone.Tile
import app.waynephone.data.Unread
import app.waynephone.data.groupUnread
import java.time.ZoneId

/** A folder tile opened: its apps as big rows, each saying whether anything is new. */
@Composable
fun FolderScreen(tile: Tile, unread: List<Unread>, onApp: (String) -> Unit) {
    val context = LocalContext.current
    val colors = Palette.tile(tile.color)
    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(horizontal = 6.dp)) {
            Icon(tile.icon.vector(), contentDescription = null, tint = colors.ink, modifier = Modifier.size(40.dp))
            Text(tile.label, color = Palette.Text, fontSize = 40.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // One column of big rows while they fit; otherwise two across, so nothing needs scrolling.
        BoxWithConstraints(Modifier.weight(1f, fill = false)) {
            val n = tile.packages.size
            val listHeight = 104.dp * n + 14.dp * (n - 1).coerceAtLeast(0)
            if (listHeight <= maxHeight || n < 3) {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    tile.packages.forEach { pkg -> AppRow(pkg, unread.filter { it.pkg == pkg }, onApp) }
                }
            } else {
                val rows = (n + 1) / 2
                val cell = ((maxHeight - 12.dp * (rows - 1)) / rows).coerceIn(112.dp, 190.dp)
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    tile.packages.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().height(cell), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { pkg -> AppCell(pkg, unread.filter { it.pkg == pkg }, onApp, Modifier.weight(1f).fillMaxHeight()) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRow(pkg: String, mine: List<Unread>, onApp: (String) -> Unit) {
    val context = LocalContext.current
    val label = remember(pkg) { AppLauncher.label(context, pkg) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .bigTap(RoundedCornerShape(22.dp), Palette.Card, border = if (mine.isNotEmpty()) Palette.Accent else Palette.CardBorder) { onApp(pkg) }
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        AppIcon(pkg, 64.dp)
        Column(Modifier.weight(1f)) {
            Text(label, color = Palette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                newLine(mine), color = if (mine.isEmpty()) Palette.Muted else Palette.Accent,
                fontSize = 21.sp, fontWeight = if (mine.isEmpty()) FontWeight.Normal else FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One app in the two-across layout: icon, name, and "N new" when there is something. */
@Composable
private fun AppCell(pkg: String, mine: List<Unread>, onApp: (String) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val label = remember(pkg) { AppLauncher.label(context, pkg) }
    Column(
        modifier
            .bigTap(RoundedCornerShape(22.dp), Palette.Card, border = if (mine.isNotEmpty()) Palette.Accent else Palette.CardBorder) { onApp(pkg) }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        AppIcon(pkg, 56.dp)
        Text(label, color = Palette.Text, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (mine.isNotEmpty()) Text("${mine.size} new", color = Palette.Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun newLine(items: List<Unread>): String {
    if (items.isEmpty()) return "Nothing new"
    val people = groupUnread(items).map { it.from }.distinct()
    val who = if (people.size <= 2) people.joinToString(" and ") else "${people.size} people"
    return "${items.size} new from $who"
}

/** Every new message and missed call, one row per person. Opened from "See all N new". */
@Composable
fun AllNewScreen(now: Long, unread: List<Unread>, onOpen: (Unread) -> Unit) {
    val zone = ZoneId.systemDefault()
    val groups = remember(unread) { groupUnread(unread) }
    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Column(Modifier.padding(horizontal = 6.dp)) {
            Text(
                if (unread.isEmpty()) "Nothing new" else "${unread.size} new",
                color = Palette.Accent, fontSize = 40.sp, fontWeight = FontWeight.Bold,
            )
            if (unread.isNotEmpty()) Text("Tap one to open it.", color = Palette.Soft, fontSize = 20.sp)
        }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            groups.forEach { g -> UnreadRow(now, zone, g, onOpen) }
        }
    }
}
