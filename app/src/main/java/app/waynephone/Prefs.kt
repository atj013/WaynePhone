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

    /** The app that tapping the weather opens, or null to leave the weather as plain text. */
    fun weatherApp(c: Context): String? = p(c).getString("weatherApp", null)
    fun setWeatherApp(c: Context, pkg: String?) {
        p(c).edit().apply { if (pkg == null) remove("weatherApp") else putString("weatherApp", pkg) }.apply()
    }

    /** When the last quick timer started here should go off (ms), so the clock page can say so. */
    fun timerEnd(c: Context): Long = p(c).getLong("timerEnd", 0L)
    fun setTimerEnd(c: Context, at: Long) {
        p(c).edit().putLong("timerEnd", at).apply()
    }

    /** The Setup PIN, or null before one has been chosen. */
    fun pin(c: Context): String? = p(c).getString("pin", null)
    fun setPin(c: Context, pin: String) {
        p(c).edit().putString("pin", pin).apply()
    }
}
