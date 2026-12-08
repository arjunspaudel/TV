package app.himalayandawn.tv

import android.content.Context
import java.security.MessageDigest

/** Launcher settings, stored on the TV only. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("dawn", Context.MODE_PRIVATE)

    private fun bool(key: String, def: Boolean) = sp.getBoolean(key, def)
    private fun putBool(key: String, v: Boolean) = sp.edit().putBoolean(key, v).apply()
    private fun int(key: String, def: Int) = sp.getInt(key, def)
    private fun putInt(key: String, v: Int) = sp.edit().putInt(key, v).apply()
    private fun str(key: String, def: String) = sp.getString(key, null) ?: def
    private fun putStr(key: String, v: String) = sp.edit().putString(key, v).apply()

    // ---- Apps -------------------------------------------------------------------------------

    var pinned: List<String>
        get() = sp.getString("pinned", null)?.split(',')?.filter { it.isNotBlank() } ?: DEFAULT_PINNED
        set(value) = putStr("pinned", value.joinToString(","))

    var kidsApps: Set<String>
        get() = sp.getStringSet("kidsApps", null) ?: DEFAULT_KIDS
        set(value) = sp.edit().putStringSet("kidsApps", value).apply()

    var kidsMode: Boolean
        get() = bool("kidsMode", false)
        set(value) = putBool("kidsMode", value)

    var welcomeOnWake: Boolean
        get() = bool("welcomeOnWake", false)
        set(value) = putBool("welcomeOnWake", value)

    /** How many of the pinned apps get a big tile; the rest become round buttons. */
    var bigTiles: Int
        get() = int("bigTiles", 2).coerceIn(1, 3)
        set(value) = putInt("bigTiles", value)

    /** Tile size in percent: 80, 100 or 120. */
    var tileScale: Int
        get() = int("tileScale", 100)
        set(value) = putInt("tileScale", value)

    // ---- Names and text ---------------------------------------------------------------------

    /** The two names shown in gold on the home screen. A " & " between them is drawn small. */
    var welcomeNames: String
        get() = str("welcomeNames", "आशा & अर्जुन")
        set(value) = putStr("welcomeNames", value)

    var welcomeWord: String
        get() = str("welcomeWord", "स्वागत छ")
        set(value) = putStr("welcomeWord", value)

    var tagline: String
        get() = str("tagline", "OUR HIMALAYAN HOME")
        set(value) = putStr("tagline", value)

    var footer: String
        get() = str("footer", "DREAM BIG  ·  STAY TOGETHER  ·  ALWAYS")
        set(value) = putStr("footer", value)

    /** 0 small, 1 medium, 2 large, 3 extra large. */
    var nameSize: Int
        get() = int("nameSize", 1)
        set(value) = putInt("nameSize", value)

    /** 0 gold, 1 rose, 2 white, 3 saffron. */
    var nameColor: Int
        get() = int("nameColor", 0)
        set(value) = putInt("nameColor", value)

    // ---- Name animation ---------------------------------------------------------------------

    var shimmerOn: Boolean
        get() = bool("shimmerOn", true)
        set(value) = putBool("shimmerOn", value)

    /** True: a splash of many colours. False: a soft white-gold shine. */
    var shimmerRainbow: Boolean
        get() = bool("shimmerRainbow", true)
        set(value) = putBool("shimmerRainbow", value)

    var shimmerSeconds: Int
        get() = int("shimmerSeconds", 5)
        set(value) = putInt("shimmerSeconds", value)

    /** Minutes between repeats; 0 = only when you come back to Home. */
    var shimmerEveryMin: Int
        get() = int("shimmerEveryMin", 2)
        set(value) = putInt("shimmerEveryMin", value)

    // ---- What is shown ----------------------------------------------------------------------

    var showClock: Boolean
        get() = bool("showClock", true)
        set(value) = putBool("showClock", value)

    var showNepal: Boolean
        get() = bool("showNepal", true)
        set(value) = putBool("showNepal", value)

    var showFestivals: Boolean
        get() = bool("showFestivals", true)
        set(value) = putBool("showFestivals", value)

    var showPosters: Boolean
        get() = bool("showPosters", true)
        set(value) = putBool("showPosters", value)

    var showTagline: Boolean
        get() = bool("showTagline", true)
        set(value) = putBool("showTagline", value)

    var showFooter: Boolean
        get() = bool("showFooter", true)
        set(value) = putBool("showFooter", value)

    var showCaption: Boolean
        get() = bool("showCaption", false)
        set(value) = putBool("showCaption", value)

    var clock24: Boolean
        get() = bool("clock24", false)
        set(value) = putBool("clock24", value)

    // ---- Look -------------------------------------------------------------------------------

    /** Opacity of the dark glass behind tiles and the calendar panel, 0-70. */
    var glassPct: Int
        get() = int("glassPct", 30)
        set(value) = putInt("glassPct", value)

    /** Darkening over the whole photo, 0-60. 0 shows the photo exactly as it is. */
    var dimPct: Int
        get() = int("dimPct", 0)
        set(value) = putInt("dimPct", value)

    /** Slow push-in on the photo. Off keeps every pixel sharp. */
    var drift: Boolean
        get() = bool("drift", false)
        set(value) = putBool("drift", value)

    // ---- Background photos ------------------------------------------------------------------

    var useBuiltin: Boolean
        get() = bool("useBuiltin", true)
        set(value) = putBool("useBuiltin", value)

    var shuffle: Boolean
        get() = bool("shuffle", true)
        set(value) = putBool("shuffle", value)

    var sceneIntervalSec: Int
        get() = int("sceneIntervalSec", 60)
        set(value) = putInt("sceneIntervalSec", value)

    // ---- Movie posters (TMDB) ---------------------------------------------------------------

    var posterSource: String
        get() = str("posterSource", "movie:trending")
        set(value) = putStr("posterSource", value)

    var posterCount: Int
        get() = int("posterCount", 6).coerceIn(3, 8)
        set(value) = putInt("posterCount", value)

    var posterRefreshHours: Int
        get() = int("posterRefreshHours", 12)
        set(value) = putInt("posterRefreshHours", value)

    /** Free API key or read token from themoviedb.org. Stays on the TV. */
    var tmdbKey: String
        get() = str("tmdbKey", "")
        set(value) = putStr("tmdbKey", value)

    // ---- Clock, housekeeping, PIN -----------------------------------------------------------

    /** IANA zone for the main clock, e.g. "Europe/London"; empty = the TV's own time zone. */
    var homeZone: String
        get() = str("homeZone", "")
        set(value) = putStr("homeZone", value)

    var lastCleanup: Long
        get() = sp.getLong("lastCleanup", 0)
        set(value) = sp.edit().putLong("lastCleanup", value).apply()

    val hasPin: Boolean get() = sp.getString("pinHash", null) != null

    fun setPin(pin: String?) {
        sp.edit().putString("pinHash", pin?.let(::hash)).apply()
    }

    fun checkPin(pin: String): Boolean = sp.getString("pinHash", null) == hash(pin)

    private fun hash(pin: String): String =
        MessageDigest.getInstance("SHA-256").digest("himalayan-dawn:$pin".toByteArray())
            .joinToString("") { "%02x".format(it) }

    companion object {
        const val BROWSER = "@browser"
        const val TV_BRO = "com.phlox.tvwebbrowser"

        val DEFAULT_PINNED = listOf(
            "com.lagradost.cloudstream3.prerelease",
            "com.lagradost.cloudstream3",
            "org.smarttube.beta",
            "org.smarttube.stable",
        )
        val DEFAULT_KIDS = setOf("org.smarttube.beta")
    }
}
