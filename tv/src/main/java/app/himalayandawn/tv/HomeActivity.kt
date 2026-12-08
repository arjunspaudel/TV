package app.himalayandawn.tv

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

class HomeActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var scene: SceneView
    private lateinit var calendar: DualCalendar
    private lateinit var bigRow: LinearLayout
    private lateinit var roundRow: LinearLayout
    private lateinit var welcome: WelcomeNamesView
    private lateinit var posters: PosterCollageView
    private val main = Handler(Looper.getMainLooper())
    private var apps: List<AppEntry> = emptyList()

    /** Tiles are rebuilt only when something that affects them changed, so coming back Home is instant. */
    private var tilesDirty = true

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            tilesDirty = true
            if (lifecycleStarted) refreshTiles()
        }
    }

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            welcome.shimmer()
            if (prefs.welcomeOnWake) startActivity(Intent(context, WelcomeActivity::class.java))
        }
    }

    private var lifecycleStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)
        prefs = Prefs(this)
        scene = findViewById(R.id.scene)
        bigRow = findViewById(R.id.bigRow)
        roundRow = findViewById(R.id.roundRow)
        welcome = findViewById(R.id.welcomeNames)
        posters = findViewById(R.id.posters)
        calendar = DualCalendar(findViewById(android.R.id.content))
        val caption = findViewById<TextView>(R.id.sceneCaption)
        scene.onSceneChanged = { caption.text = it.title }

        registerReceiver(packageReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        })
        registerReceiver(screenOnReceiver, IntentFilter(Intent.ACTION_SCREEN_ON))

        getSharedPreferences("dawn", MODE_PRIVATE).registerOnSharedPreferenceChangeListener(prefsListener)

        Thread { Housekeeping.onStartup(applicationContext) }.start()
        if (savedInstanceState == null && prefs.welcomeOnWake) startActivity(Intent(this, WelcomeActivity::class.java))
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
        // Home pressed while already home: back to the first tile.
        bigRow.getChildAt(0)?.requestFocus()
    }

    /** `am start -n app.ashaarjun.tv/app.himalayandawn.tv.HomeActivity --es scene fewa` jumps to a scene. */
    private fun handleIntent(intent: Intent?) {
        intent?.getStringExtra("scene")?.let { id -> main.postDelayed({ scene.show(id) }, 300) }
    }

    override fun onStart() {
        super.onStart()
        lifecycleStarted = true
        applyPrefs()
        scene.intervalMs = prefs.sceneIntervalSec * 1000L
        scene.start()
        calendar.start()
        welcome.configure(prefs, DualCalendar.localZone(this))
        posters.start()
    }

    override fun onResume() {
        super.onResume()
        if (tilesDirty || bigRow.childCount == 0) refreshTiles()
        checkStorage()
    }

    override fun onStop() {
        super.onStop()
        lifecycleStarted = false
        scene.stop()
        calendar.stop()
        welcome.stop()
        posters.stop()
        main.removeCallbacksAndMessages(null)
    }

    // Kids mode, pinned apps or a look setting changed (from adb, the welcome screen, the app menu or settings).
    private val prefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        tilesDirty = true
        if (lifecycleStarted) main.post { refreshTiles() }
    }

    override fun onDestroy() {
        getSharedPreferences("dawn", MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(prefsListener)
        unregisterReceiver(packageReceiver)
        unregisterReceiver(screenOnReceiver)
        super.onDestroy()
    }

    // Home has nowhere to go back to.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        if (keyCode == KeyEvent.KEYCODE_BACK) true else super.onKeyDown(keyCode, event)

    private fun vis(show: Boolean) = if (show) View.VISIBLE else View.GONE

    /** Applies the show/hide, glass and darkening settings to the fixed parts of the screen. */
    private fun applyPrefs() {
        findViewById<View>(R.id.clockBlock).visibility = vis(prefs.showClock)
        findViewById<View>(R.id.nepalPanel).visibility = vis(prefs.showNepal)
        findViewById<View>(R.id.festivalBlock).visibility = vis(prefs.showFestivals)
        val right = findViewById<View>(R.id.rightCol)
        right.visibility = vis(prefs.showNepal || prefs.showFestivals)
        right.background = GradientDrawable().apply {
            setColor(Color.argb(prefs.glassPct * 255 / 100, 14, 18, 40))
            cornerRadius = Tiles.dp(this@HomeActivity, 16f).toFloat()
        }
        posters.visibility = vis(prefs.showPosters)
        val footer = findViewById<TextView>(R.id.footerText)
        footer.text = prefs.footer
        footer.visibility = vis(prefs.showFooter && prefs.footer.isNotEmpty())
        findViewById<View>(R.id.sceneCaption).visibility = vis(prefs.showCaption)
        findViewById<View>(R.id.scrim).alpha = prefs.dimPct / 100f
    }

    private fun checkStorage() {
        val notice = findViewById<TextView>(R.id.storageNotice)
        val s = Housekeeping.storage()
        if (s.low) {
            notice.text = getString(R.string.storage_low, Housekeeping.format(this, s.free))
            notice.visibility = View.VISIBLE
        } else {
            notice.visibility = View.GONE
        }
        main.removeCallbacks(storageCheck)
        main.postDelayed(storageCheck, 60 * 60_000L)
    }

    private val storageCheck = Runnable { checkStorage() }

    private fun refreshTiles() {
        tilesDirty = false
        val focusedKey = currentFocus?.contentDescription?.toString()
        apps = Apps.all(this)
        val byPkg = apps.associateBy { it.pkg }
        bigRow.removeAllViews()
        roundRow.removeAllViews()
        val glass = prefs.glassPct
        val scale = prefs.tileScale

        val big: List<AppEntry>
        val extra: List<AppEntry>
        if (prefs.kidsMode) {
            big = prefs.kidsApps.mapNotNull { byPkg[it] }.sortedBy { it.label }
            extra = emptyList()
        } else {
            val pinned = prefs.pinned.mapNotNull { byPkg[it] }
            big = pinned.take(prefs.bigTiles)
            extra = pinned.drop(prefs.bigTiles)
        }

        for (app in big) bigRow.addView(appTile(app, scale, glass))
        if (big.isEmpty() && !prefs.kidsMode) {
            bigRow.addView(Tiles.makeBig(this, "Choose your apps", getDrawable(R.drawable.ic_grid), scale, glass, onClick = {
                startActivity(Intent(this, AllAppsActivity::class.java))
            }))
        }

        if (prefs.kidsMode) {
            roundRow.addView(Tiles.makeRound(this, getString(R.string.exit_kids), getDrawable(R.drawable.ic_exit)!!, glass, onClick = {
                startActivity(Intent(this, WelcomeActivity::class.java))
            }))
        } else {
            for (app in extra) {
                roundRow.addView(Tiles.makeRound(this, app.label, app.icon, glass, onClick = { Apps.launch(this, app) },
                    onLongClick = { AppOptions.show(this, app) { refreshTiles() } }))
            }
            roundRow.addView(Tiles.makeRound(this, getString(R.string.customize_launcher), getDrawable(R.drawable.ic_sliders)!!, glass, onClick = {
                startActivity(Intent(this, SettingsActivity::class.java))
            }))
            roundRow.addView(Tiles.makeRound(this, getString(R.string.all_apps), getDrawable(R.drawable.ic_grid)!!, glass, onClick = {
                startActivity(Intent(this, AllAppsActivity::class.java))
            }))
            roundRow.addView(Tiles.makeRound(this, getString(R.string.wifi), getDrawable(R.drawable.ic_wifi)!!, glass, onClick = {
                Apps.openWifiSettings(this)
            }))
            roundRow.addView(Tiles.makeRound(this, getString(R.string.settings), getDrawable(R.drawable.ic_gear)!!, glass, onClick = {
                Apps.openAndroidSettings(this)
            }))
        }
        findViewById<HorizontalScrollView>(R.id.roundScroll).scrollTo(0, 0)

        // Put focus back where it was, else on the first big tile.
        val all = (0 until bigRow.childCount).map { bigRow.getChildAt(it) } + (0 until roundRow.childCount).map { roundRow.getChildAt(it) }
        val targets = all.map { Tiles.focusTarget(it) }
        (targets.firstOrNull { it.contentDescription?.toString() == focusedKey } ?: targets.firstOrNull())?.requestFocus()
    }

    private fun appTile(app: AppEntry, scale: Int, glass: Int): View =
        Tiles.makeBig(this, app.label, app.icon, scale, glass, onClick = { Apps.launch(this, app) },
            onLongClick = if (prefs.kidsMode) null else ({ AppOptions.show(this, app) { refreshTiles() } }))
}
