package app.himalayandawn.tv

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.time.ZoneId

/** Launcher settings: every part of the home screen can be shown, hidden, resized or recoloured here. */
class SettingsActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        val pad = Tiles.dp(this, 48f)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, Tiles.dp(this@SettingsActivity, 32f), pad, pad)
        }
        setContentView(ScrollView(this).apply { setBackgroundResource(R.color.night); addView(list) })
    }

    override fun onResume() {
        super.onResume()
        build()
    }

    private fun build() {
        // Rebuilding after a change must leave focus on the same row, not jump to the top.
        val focusedIndex = (0 until list.childCount).firstOrNull { list.getChildAt(it).isFocused } ?: 2
        list.removeAllViews()
        heading("Customize Launcher")

        section("Names and text")
        note("Typing is easier on your phone: use \"Photos and settings from your phone\" below.")
        row("Names: ${prefs.welcomeNames}") { editText("Names (use & between two names)", prefs.welcomeNames) { if (it.isNotEmpty()) prefs.welcomeNames = it } }
        pick("Welcome word", prefs.welcomeWord, listOf("स्वागत छ" to "स्वागत छ", "Welcome" to "Welcome", "नमस्ते" to "नमस्ते", "" to "None")) { prefs.welcomeWord = it }
        row("Tagline under the names: ${prefs.tagline.ifEmpty { "None" }}") { editText("Tagline", prefs.tagline) { prefs.tagline = it } }
        row("Line at the bottom: ${prefs.footer.ifEmpty { "None" }}") { editText("Bottom line", prefs.footer) { prefs.footer = it } }
        pick("Names size", prefs.nameSize, listOf(0 to "Small", 1 to "Medium", 2 to "Large", 3 to "Extra large")) { prefs.nameSize = it }
        pick("Names colour", prefs.nameColor, listOf(0 to "Gold", 1 to "Rose", 2 to "White", 3 to "Saffron")) { prefs.nameColor = it }

        section("Names animation")
        toggle("Colour sweep across the names", { prefs.shimmerOn }) { prefs.shimmerOn = it }
        toggle("Many colours (off = soft white shine)", { prefs.shimmerRainbow }) { prefs.shimmerRainbow = it }
        pick("Sweep speed", prefs.shimmerSeconds, listOf(3 to "Fast (3 seconds)", 5 to "Medium (5 seconds)", 8 to "Slow (8 seconds)", 12 to "Very slow (12 seconds)")) { prefs.shimmerSeconds = it }
        pick("Repeat", prefs.shimmerEveryMin, listOf(0 to "Only when I come back Home", 1 to "Every minute", 2 to "Every 2 minutes", 5 to "Every 5 minutes", 10 to "Every 10 minutes")) { prefs.shimmerEveryMin = it }

        section("Show or hide")
        toggle("Clock and date (top left)", { prefs.showClock }) { prefs.showClock = it }
        toggle("Nepali date and time", { prefs.showNepal }) { prefs.showNepal = it }
        toggle("Upcoming festivals", { prefs.showFestivals }) { prefs.showFestivals = it }
        toggle("Movie posters", { prefs.showPosters }) { prefs.showPosters = it }
        toggle("Tagline under the names", { prefs.showTagline }) { prefs.showTagline = it }
        toggle("Line at the bottom", { prefs.showFooter }) { prefs.showFooter = it }
        toggle("Photo name (bottom left)", { prefs.showCaption }) { prefs.showCaption = it }

        section("Look")
        pick("Glass behind tiles and calendar", prefs.glassPct, percentOptions(0, 70, "Clear")) { prefs.glassPct = it }
        pick("Darken the photo", prefs.dimPct, percentOptions(0, 60, "None (photo as it is)")) { prefs.dimPct = it }
        toggle("Slow drift on photos (off keeps them sharpest)", { prefs.drift }) { prefs.drift = it }
        pick("Big app tiles", prefs.bigTiles, listOf(1 to "1", 2 to "2", 3 to "3")) { prefs.bigTiles = it }
        pick("Tile size", prefs.tileScale, listOf(80 to "Small", 100 to "Normal", 120 to "Large")) { prefs.tileScale = it }
        toggle("24-hour clock", { prefs.clock24 }) { prefs.clock24 = it }
        val zone = prefs.homeZone
        row("Home city for the clock: ${if (zone.isEmpty()) "Automatic (TV's time zone)" else DualCalendar.cityName(ZoneId.of(zone))}") {
            chooseHomeZone()
        }

        section("Background photos")
        row("Add or remove photos from your phone or laptop") { startActivity(Intent(this, ManageActivity::class.java)) }
        note("Your photos on the TV: ${Backgrounds.files(this).size}")
        toggle("Also show the built-in Nepal photos", { prefs.useBuiltin }) { prefs.useBuiltin = it }
        toggle("Shuffle", { prefs.shuffle }) { prefs.shuffle = it }
        pick("Change photo every", prefs.sceneIntervalSec, listOf(30 to "30 seconds", 60 to "1 minute", 180 to "3 minutes", 600 to "10 minutes")) { prefs.sceneIntervalSec = it }
        row("Use the calendar as the screensaver") { openScreensaverSettings() }

        section("Movie posters")
        val sources = PosterSources.all
        pick("Show", prefs.posterSource, sources) { prefs.posterSource = it }
        pick("How many", prefs.posterCount, listOf(4 to "4", 5 to "5", 6 to "6", 7 to "7", 8 to "8")) { prefs.posterCount = it }
        pick("Refresh every", prefs.posterRefreshHours, listOf(6 to "6 hours", 12 to "12 hours", 24 to "1 day", 72 to "3 days")) { prefs.posterRefreshHours = it }
        note("TMDB key: ${if (prefs.tmdbKey.isBlank()) "not set (add it from your phone, see above)" else "saved"}")
        note("Status: ${Posters.status(this)}")
        row("Refresh posters now") {
            Toast.makeText(this, "Fetching posters...", Toast.LENGTH_SHORT).show()
            val app = applicationContext
            Thread {
                val result = Posters.refresh(app)
                runOnUiThread { Toast.makeText(this, result, Toast.LENGTH_LONG).show(); build() }
            }.start()
        }

        section("Welcome screen")
        toggle("Show \"Who's watching?\" when the TV wakes", { prefs.welcomeOnWake }) { prefs.welcomeOnWake = it }
        if (prefs.hasPin) {
            row("Change PIN") { requirePin { startActivity(PinActivity.set(this)) } }
            row("Remove PIN") { requirePin { prefs.setPin(null); build() } }
        } else {
            row("Set a PIN (needed for Kids mode to lock)") { startActivity(PinActivity.set(this)) }
        }
        note("Kids mode shows only the apps you allow. In All apps, press and hold OK on an app and choose \"Allow in Kids mode\".")

        section("Tidy up")
        val s = Housekeeping.storage()
        note("Free storage: ${Housekeeping.format(this, s.free)} of ${Housekeeping.format(this, s.total)}")
        row("Close background apps now") {
            val n = Housekeeping.closeBackgroundApps(this)
            Housekeeping.clearOwnCache(this)
            Toast.makeText(this, "Asked $n apps to close if idle", Toast.LENGTH_SHORT).show()
        }

        section("More")
        row("Android TV settings") { Apps.openAndroidSettings(this) }
        row("Photo and poster credits and licences") { startActivity(Intent(this, CreditsActivity::class.java)) }
        (list.getChildAt(focusedIndex)?.takeIf { it.isFocusable } ?: list.getChildAt(2))?.requestFocus()
    }

    private fun percentOptions(from: Int, to: Int, zeroLabel: String): List<Pair<Int, String>> =
        (from..to step 10).map { it to (if (it == 0) zeroLabel else "$it%") }

    private fun requirePin(then: () -> Unit) {
        pendingAfterPin = then
        startActivityForResult(PinActivity.verify(this), REQ_PIN)
    }

    private var pendingAfterPin: (() -> Unit)? = null

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_PIN && resultCode == RESULT_OK) pendingAfterPin?.invoke()
        pendingAfterPin = null
    }

    private fun openScreensaverSettings() {
        try {
            startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Open Settings › Device Preferences › Screen saver and choose the calendar", Toast.LENGTH_LONG).show()
        }
    }

    private fun editText(title: String, current: String, save: (String) -> Unit) {
        val input = EditText(this).apply { setSingleLine(); setText(current) }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(title)
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ -> save(input.text.toString().trim()); build() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** Cities where many Nepali families live, plus Automatic. */
    private fun chooseHomeZone() {
        val zones = listOf(
            "" to "Automatic (TV's time zone)",
            "Europe/Helsinki" to "Helsinki", "Europe/Stockholm" to "Stockholm", "Europe/Oslo" to "Oslo", "Europe/Copenhagen" to "Copenhagen",
            "Europe/London" to "London", "Europe/Lisbon" to "Lisbon", "Europe/Berlin" to "Berlin",
            "Australia/Melbourne" to "Melbourne", "Australia/Sydney" to "Sydney", "Australia/Brisbane" to "Brisbane",
            "Australia/Adelaide" to "Adelaide", "Australia/Perth" to "Perth", "Australia/Darwin" to "Darwin",
            "Pacific/Auckland" to "Auckland", "Asia/Tokyo" to "Tokyo", "Asia/Seoul" to "Seoul",
            "Asia/Hong_Kong" to "Hong Kong", "Asia/Kuala_Lumpur" to "Kuala Lumpur", "Asia/Dubai" to "Dubai",
            "Asia/Qatar" to "Doha", "Asia/Riyadh" to "Riyadh", "Asia/Kolkata" to "India", "Asia/Kathmandu" to "Kathmandu",
            "America/New_York" to "New York", "America/Chicago" to "Chicago", "America/Denver" to "Denver",
            "America/Los_Angeles" to "Los Angeles", "America/Toronto" to "Toronto", "America/Vancouver" to "Vancouver",
        )
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Home city for the clock")
            .setItems(zones.map { it.second }.toTypedArray()) { _, i -> prefs.homeZone = zones[i].first; build() }
            .show()
    }

    private fun onOff(b: Boolean) = if (b) "On" else "Off"

    private fun toggle(label: String, get: () -> Boolean, set: (Boolean) -> Unit) {
        row("$label: ${onOff(get())}") { set(!get()); build() }
    }

    /** A row that shows the current choice and opens a list of options. */
    private fun <T> pick(label: String, current: T, options: List<Pair<T, String>>, set: (T) -> Unit) {
        val shown = options.firstOrNull { it.first == current }?.second ?: options.first().second
        row("$label: $shown") {
            AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(label)
                .setItems(options.map { it.second }.toTypedArray()) { _, i -> set(options[i].first); build() }
                .show()
        }
    }

    private fun heading(t: String) = list.addView(text(t, 28f, R.font.mukta_light, R.color.snow, bottom = 12f))
    private fun section(t: String) = list.addView(text(t, 13f, R.font.mukta_medium, R.color.saffron, top = 18f, bottom = 6f))
    private fun note(t: String) = list.addView(text(t, 13f, R.font.mukta_light, R.color.snow_dim, top = 4f, bottom = 4f))

    private fun text(t: String, size: Float, font: Int, color: Int, top: Float = 0f, bottom: Float = 0f) = TextView(this).apply {
        text = t
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        typeface = resources.getFont(font)
        setTextColor(getColor(color))
        setPadding(0, Tiles.dp(this@SettingsActivity, top), 0, Tiles.dp(this@SettingsActivity, bottom))
    }

    private fun row(label: String, action: () -> Unit) {
        val b = Button(this, null, 0, R.style.Dawn_Button).apply {
            text = label
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setOnClickListener { action() }
        }
        list.addView(b, LinearLayout.LayoutParams(Tiles.dp(this, 620f), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = Tiles.dp(this@SettingsActivity, 6f)
        })
    }

    companion object {
        private const val REQ_PIN = 7
    }
}
