package app.waynephone.ui

import androidx.compose.ui.graphics.Color
import app.waynephone.TileColor

/** High contrast on a near-black ground. Yellow means "new, look here". */
object Palette {
    val Bg = Color(0xFF0E1116)
    val Card = Color(0xFF1C222B)
    val CardBorder = Color(0xFF2E3744)
    val Pressed = Color(0xFF2E3744)
    val Text = Color(0xFFFFFFFF)
    val Soft = Color(0xFFDDE3EA)
    val Muted = Color(0xFFB8C2CE)
    val Accent = Color(0xFFFFC94D)
    val OnAccent = Color(0xFF1A1406)
    val AccentBg = Color(0xFF231E10)
    val AccentLine = Color(0xFF3A3320)
    /** The "See all recent messages" strip at the bottom of the home card. */
    val SeeAll = Color(0xFF252D38)
    val Blue = Color(0xFF6FB1FF)
    val Danger = Color(0xFFFF7B72)
    /** Clock page: neutral panels like home's cards; colour only on titles and accents. */
    val AlarmPanel = Color(0xFF161B22)
    val AlarmPanelLine = Color(0xFF2E3744)
    val AlarmList = Color(0xFF1C222B)
    val TimerPanel = Color(0xFF161B22)
    val TimerPanelLine = Color(0xFF2E3744)

    data class TileColors(val fill: Color, val border: Color, val ink: Color)

    fun tile(c: TileColor) = when (c) {
        TileColor.GREEN -> TileColors(Color(0xFF1F3B2A), Color(0xFF3E7A55), Color(0xFF8FE3AE))
        TileColor.BLUE -> TileColors(Color(0xFF1C2B40), Color(0xFF3D6699), Color(0xFF9CC8FF))
        TileColor.PURPLE -> TileColors(Color(0xFF33263F), Color(0xFF6B4F85), Color(0xFFD7B8F5))
        TileColor.ORANGE -> TileColors(Color(0xFF3A2A1C), Color(0xFF80603F), Color(0xFFFFC99A))
        TileColor.TEAL -> TileColors(Color(0xFF173638), Color(0xFF357A7E), Color(0xFF8FE0E4))
        TileColor.PINK -> TileColors(Color(0xFF3D2230), Color(0xFF85496A), Color(0xFFF5B3D3))
    }

    /** Avatar colour for a message, by app. */
    val WhatsApp = Color(0xFF25D366)
    val Sms = Color(0xFF6FB1FF)
    val Call = Color(0xFFFF8A65)
    val OtherApp = Color(0xFFA98BFF)
}
