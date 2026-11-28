package app.waynephone

import android.content.Context

/** Everything set on the phone in Setup. Stored on the phone only. */
object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("wayne", Context.MODE_PRIVATE)

    fun tiles(c: Context): List<Tile> =
        TileCodec.decode(p(c).getString("tiles", null)) ?: Defaults.tiles(c).also { saveTiles(c, it) }

    fun saveTiles(c: Context, tiles: List<Tile>) {
        p(c).edit().putString("tiles", TileCodec.encode(tiles)).apply()
    }

    /** Apps whose notifications show as "new" on the home screen. */
    fun unreadApps(c: Context): Set<String> =
        p(c).getStringSet("unreadApps", null)?.toSet() ?: Defaults.unreadApps(c).also { saveUnreadApps(c, it) }

    fun saveUnreadApps(c: Context, apps: Set<String>) {
        p(c).edit().putStringSet("unreadApps", apps).apply()
    }

    fun showCalendar(c: Context): Boolean = p(c).getBoolean("showCalendar", true)
    fun setShowCalendar(c: Context, on: Boolean) {
        p(c).edit().putBoolean("showCalendar", on).apply()
    }

    /** The town for the weather, or null to hide it. */
    fun place(c: Context): app.waynephone.data.Place? {
        val name = p(c).getString("placeName", null) ?: return null
        return app.waynephone.data.Place(
            name,
            p(c).getFloat("placeLat", 0f).toDouble(),
            p(c).getFloat("placeLon", 0f).toDouble(),
        )
    }

    fun setPlace(c: Context, place: app.waynephone.data.Place?) {
        val e = p(c).edit()
        if (place == null) e.remove("placeName").remove("placeLat").remove("placeLon")
        else e.putString("placeName", place.name).putFloat("placeLat", place.lat.toFloat()).putFloat("placeLon", place.lon.toFloat())
        e.apply()
    }

    /** Who the "Call ... for help" button on Phone help rings. Null name or number hides it. */
    fun helperName(c: Context): String? = p(c).getString("helperName", null)?.takeIf { it.isNotBlank() }
    fun helperNumber(c: Context): String? = p(c).getString("helperNumber", null)?.takeIf { it.isNotBlank() }
    fun setHelper(c: Context, name: String, number: String) {
        p(c).edit().putString("helperName", name.trim()).putString("helperNumber", number.trim()).apply()
    }

    /** The Setup PIN, or null before one has been chosen. */
    fun pin(c: Context): String? = p(c).getString("pin", null)
    fun setPin(c: Context, pin: String) {
        p(c).edit().putString("pin", pin).apply()
    }
}
