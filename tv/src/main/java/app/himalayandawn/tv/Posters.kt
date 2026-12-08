package app.himalayandawn.tv

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class Poster(val title: String, val path: String)

/** What the poster strip can show. Keys look like "movie:trending" or "tv:genre:10765". */
object PosterSources {
    val all: List<Pair<String, String>> = listOf(
        "movie:trending" to "Trending movies",
        "tv:trending" to "Trending TV shows",
        "movie:popular" to "Popular movies",
        "movie:top_rated" to "Top rated movies",
        "tv:popular" to "Popular TV shows",
        "movie:genre:28" to "Action movies",
        "movie:genre:12" to "Adventure movies",
        "movie:genre:16" to "Animation",
        "movie:genre:35" to "Comedy movies",
        "movie:genre:80" to "Crime movies",
        "movie:genre:99" to "Documentaries",
        "movie:genre:18" to "Drama movies",
        "movie:genre:10751" to "Family movies",
        "movie:genre:14" to "Fantasy movies",
        "movie:genre:27" to "Horror movies",
        "movie:genre:9648" to "Mystery movies",
        "movie:genre:10749" to "Romance movies",
        "movie:genre:878" to "Sci-Fi movies",
        "movie:genre:53" to "Thrillers",
        "tv:genre:10759" to "Action and Adventure TV",
        "tv:genre:35" to "Comedy TV",
        "tv:genre:18" to "Drama TV",
        "tv:genre:10765" to "Sci-Fi and Fantasy TV",
    )

    fun label(key: String): String = all.firstOrNull { it.first == key }?.second ?: "Movies and TV"

    /** The TMDB API path (with its own query, if any) for a source key. */
    fun endpoint(key: String): String {
        val p = key.split(":")
        return when {
            key == "movie:trending" -> "/trending/movie/week"
            key == "tv:trending" -> "/trending/tv/week"
            p.size == 3 && p[1] == "genre" -> "/discover/${p[0]}?with_genres=${p[2]}&sort_by=popularity.desc&vote_count.gte=150"
            p.size == 2 -> "/${p[0]}/${p[1]}"
            else -> "/trending/movie/week"
        }
    }
}

/**
 * Poster pictures from The Movie Database (themoviedb.org). Lists and small pictures are kept in the
 * app's own folder, so the home screen draws instantly and still works offline; the network is only
 * touched when the saved list is older than the refresh time you choose.
 */
object Posters {
    private const val MAX = 12
    private const val RETRY_MS = 10 * 60_000L

    class Snapshot(val source: String, val fetchedAt: Long, val posters: List<Poster>)

    private fun dir(c: Context): File = File(c.filesDir, "posters").apply { mkdirs() }
    private fun meta(c: Context) = c.getSharedPreferences("dawn_posters", Context.MODE_PRIVATE)
    private fun fileFor(c: Context, p: Poster) = File(dir(c), p.path.removePrefix("/"))

    fun status(c: Context): String = meta(c).getString("status", null) ?: "Not fetched yet"

    fun load(c: Context): Snapshot? = try {
        val o = JSONObject(File(dir(c), "list.json").readText())
        val arr = o.getJSONArray("posters")
        Snapshot(
            o.getString("source"), o.getLong("fetchedAt"),
            (0 until arr.length()).map { arr.getJSONObject(it).let { j -> Poster(j.getString("title"), j.getString("path")) } },
        )
    } catch (e: Exception) {
        null
    }

    fun bitmap(c: Context, p: Poster): Bitmap? = try {
        BitmapFactory.decodeFile(fileFor(c, p).path)
    } catch (e: Throwable) {
        null
    }

    fun needsRefresh(c: Context, prefs: Prefs, force: Boolean): Boolean {
        if (prefs.tmdbKey.isBlank()) return false
        val now = System.currentTimeMillis()
        if (!force && now - meta(c).getLong("lastAttempt", 0) < RETRY_MS) return false
        if (force) return true
        val snap = load(c) ?: return true
        return snap.posters.isEmpty() || snap.source != prefs.posterSource ||
            now - snap.fetchedAt > prefs.posterRefreshHours * 3_600_000L
    }

    /** Downloads the list and pictures. Call from a background thread. Returns a one-line status. */
    fun refresh(c: Context): String {
        val prefs = Prefs(c)
        val key = prefs.tmdbKey.trim()
        meta(c).edit().putLong("lastAttempt", System.currentTimeMillis()).apply()
        val status = try {
            if (key.isEmpty()) throw IOException("no TMDB key set")
            val source = prefs.posterSource
            val endpoint = PosterSources.endpoint(source)
            val bearer = key.length > 40
            var url = "https://api.themoviedb.org/3" + endpoint + (if (endpoint.contains('?')) "&" else "?") + "language=en-US"
            if (!bearer) url += "&api_key=$key"
            val results = JSONObject(httpGet(url, if (bearer) key else null)).getJSONArray("results")

            val list = ArrayList<Poster>()
            for (i in 0 until results.length()) {
                val o = results.getJSONObject(i)
                val path = o.optString("poster_path", "")
                if (path.isEmpty() || path == "null") continue
                val poster = Poster(o.optString("title", o.optString("name", "")), path)
                val f = fileFor(c, poster)
                if (!f.exists()) {
                    try { download("https://image.tmdb.org/t/p/w185$path", f) } catch (e: IOException) { continue }
                }
                list.add(poster)
                if (list.size >= MAX) break
            }
            if (list.isEmpty()) throw IOException("no posters returned")

            val arr = JSONArray()
            list.forEach { arr.put(JSONObject().put("title", it.title).put("path", it.path)) }
            File(dir(c), "list.json").writeText(
                JSONObject().put("source", source).put("fetchedAt", System.currentTimeMillis()).put("posters", arr).toString(),
            )
            val keep = list.map { it.path.removePrefix("/") }.toSet() + "list.json"
            dir(c).listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
            "OK: ${list.size} posters from ${PosterSources.label(source)}"
        } catch (e: Exception) {
            "Failed: ${e.message}"
        }
        meta(c).edit().putString("status", status).apply()
        return status
    }

    private fun open(url: String, bearer: String?): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 12000
            if (bearer != null) setRequestProperty("Authorization", "Bearer $bearer")
            setRequestProperty("Accept", "application/json")
        }

    private fun httpGet(url: String, bearer: String?): String {
        val conn = open(url, bearer)
        try {
            if (conn.responseCode != 200) {
                throw IOException("HTTP ${conn.responseCode}" + if (conn.responseCode == 401) " (check the TMDB key)" else "")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun download(url: String, to: File) {
        val conn = open(url, null)
        try {
            if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
            val tmp = File(to.parentFile, to.name + ".tmp")
            conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            if (!tmp.renameTo(to)) throw IOException("cannot save poster")
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * A small scattered collage of posters. It draws from the saved pictures, so it appears at once,
 * and every few seconds one poster fades into another. Nothing here takes focus.
 */
class PosterCollageView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val d = resources.displayMetrics.density
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var running = false
    private var all: List<Bitmap> = emptyList()
    private var shown: Array<Bitmap?> = arrayOfNulls(0)
    private var incoming: Array<Bitmap?> = arrayOfNulls(0)
    private var fadeAt = LongArray(0)
    private var cursor = 0
    private var swapSlot = 0
    private var count = 6
    private var label = ""

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = d
        color = 0x55FFFFFF
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.snow)
        textSize = 10f * d
        typeface = resources.getFont(R.font.mukta_medium)
        letterSpacing = 0.2f
        setShadowLayer(5f * d, 0f, d, 0xCC000000.toInt())
    }
    private val path = Path()
    private val rect = RectF()

    private val swap = object : Runnable {
        override fun run() {
            if (!running) return
            if (shown.isNotEmpty() && all.size > shown.size) {
                val slot = swapSlot++ % shown.size
                var bmp = all[cursor % all.size]
                var tries = 0
                while (shown.contains(bmp) && tries < all.size) {
                    cursor++
                    bmp = all[cursor % all.size]
                    tries++
                }
                cursor++
                incoming[slot] = bmp
                fadeAt[slot] = SystemClock.uptimeMillis()
                invalidate()
            }
            main.postDelayed(this, SWAP_MS)
        }
    }

    fun start() {
        val prefs = Prefs(context)
        running = true
        count = prefs.posterCount
        label = PosterSources.label(prefs.posterSource).uppercase()
        loadSaved()
        if (Posters.needsRefresh(context, prefs, false)) {
            val app = context.applicationContext
            io.execute {
                Posters.refresh(app)
                main.post { if (running) loadSaved() }
            }
        }
        main.removeCallbacks(swap)
        main.postDelayed(swap, SWAP_MS)
    }

    fun stop() {
        running = false
        main.removeCallbacksAndMessages(null)
    }

    private fun loadSaved() {
        val app = context.applicationContext
        io.execute {
            val snap = Posters.load(app)
            val list = snap?.posters?.mapNotNull { Posters.bitmap(app, it) } ?: emptyList()
            main.post { if (running) setPosters(list) }
        }
    }

    private fun setPosters(list: List<Bitmap>) {
        all = list
        val n = minOf(count, list.size)
        shown = arrayOfNulls(n)
        incoming = arrayOfNulls(n)
        fadeAt = LongArray(n)
        for (i in 0 until n) shown[i] = list[i]
        cursor = n
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val n = shown.size
        if (n == 0) return
        val gap = 6f * d
        val top = 20f * d
        val pw = minOf((width - gap * (n - 1) - 10f * d) / n, (height - top - 10f * d) / 1.5f)
        val ph = pw * 1.5f
        val x0 = width - (pw * n + gap * (n - 1)) - 5f * d
        val r = 6f * d
        canvas.drawText(label, x0, 12f * d, labelPaint)

        val now = SystemClock.uptimeMillis()
        var animating = false
        for (i in 0 until n) {
            val bmp = shown[i] ?: continue
            val x = x0 + i * (pw + gap)
            val y = top + if (i % 2 == 0) 0f else 6f * d
            rect.set(x, y, x + pw, y + ph)
            canvas.save()
            canvas.rotate(ROT[i % ROT.size], x + pw / 2f, y + ph / 2f)
            path.reset()
            path.addRoundRect(rect, r, r, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(path)
            paint.alpha = 255
            canvas.drawBitmap(bmp, null, rect, paint)
            val inc = incoming[i]
            if (inc != null) {
                val t = ((now - fadeAt[i]) / FADE_MS.toFloat()).coerceIn(0f, 1f)
                paint.alpha = (t * 255).toInt()
                canvas.drawBitmap(inc, null, rect, paint)
                paint.alpha = 255
                if (t >= 1f) {
                    shown[i] = inc
                    incoming[i] = null
                } else {
                    animating = true
                }
            }
            canvas.restore()
            canvas.drawRoundRect(rect, r, r, outline)
            canvas.restore()
        }
        if (animating) postInvalidateOnAnimation()
    }

    private companion object {
        const val SWAP_MS = 7000L
        const val FADE_MS = 700L
        val ROT = floatArrayOf(-3f, 2f, -2f, 3f, -1.5f, 2.5f, -2.5f, 1.5f)
    }
}
