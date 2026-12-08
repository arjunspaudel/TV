package app.himalayandawn.tv

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * A tiny web server for your home Wi-Fi, so you can add and remove background photos and edit the
 * welcome text from a phone or laptop browser. It only runs while the "Photos and settings from your
 * phone" screen is open, and every request needs the key shown on the TV.
 */
class PhotoServer(
    private val context: Context,
    private val key: String,
    private val onChange: () -> Unit,
) {
    private var socket: ServerSocket? = null
    private var pool: ExecutorService? = null

    @Volatile
    private var running = false

    var port = 0
        private set

    fun start(): Boolean {
        for (p in 8080..8089) {
            try {
                socket = ServerSocket(p)
                port = p
                break
            } catch (e: IOException) {
                // try the next port
            }
        }
        val server = socket ?: return false
        running = true
        val workers = Executors.newFixedThreadPool(4)
        pool = workers
        Thread {
            while (running) {
                try {
                    val client = server.accept()
                    workers.execute { handle(client) }
                } catch (e: Exception) {
                    if (!running) break
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
        return true
    }

    fun stop() {
        running = false
        try { socket?.close() } catch (e: Exception) { /* already closed */ }
        pool?.shutdownNow()
    }

    private fun handle(client: Socket) {
        client.use { s ->
            try {
                s.soTimeout = 20_000
                val input = BufferedInputStream(s.getInputStream())
                val head = readHead(input) ?: return
                val lines = head.split("\r\n")
                val first = lines[0].split(" ")
                if (first.size < 2) return
                val method = first[0]
                val target = first[1]
                val headers = HashMap<String, String>()
                for (i in 1 until lines.size) {
                    val c = lines[i].indexOf(':')
                    if (c > 0) headers[lines[i].substring(0, c).trim().lowercase()] = lines[i].substring(c + 1).trim()
                }
                val len = headers["content-length"]?.toLongOrNull() ?: 0L
                if (len > MAX_BODY) {
                    respond(s, 413, "text/plain", "Too large".toByteArray())
                    return
                }
                val body = readBody(input, len.toInt())
                route(s, method, target.substringBefore('?'), parseQuery(target.substringAfter('?', "")), body)
            } catch (e: Exception) {
                // a dropped connection or a bad request; nothing to do
            }
        }
    }

    private fun readHead(input: InputStream): String? {
        val sb = ByteArrayOutputStream()
        var last4 = 0
        while (sb.size() < 16384) {
            val b = input.read()
            if (b < 0) return null
            sb.write(b)
            last4 = (last4 shl 8) or b
            if (last4 == 0x0D0A0D0A) return sb.toString("ISO-8859-1").trimEnd()
        }
        return null
    }

    private fun readBody(input: InputStream, len: Int): ByteArray {
        val buf = ByteArray(len)
        var off = 0
        while (off < len) {
            val n = input.read(buf, off, len - off)
            if (n < 0) throw IOException("short body")
            off += n
        }
        return buf
    }

    private fun parseQuery(q: String): Map<String, String> {
        val out = HashMap<String, String>()
        for (pair in q.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val k = if (eq < 0) pair else pair.substring(0, eq)
            val v = if (eq < 0) "" else pair.substring(eq + 1)
            out[URLDecoder.decode(k, "UTF-8")] = URLDecoder.decode(v, "UTF-8")
        }
        return out
    }

    private fun route(s: Socket, method: String, path: String, q: Map<String, String>, body: ByteArray) {
        if (path == "/" || path == "/index.html") {
            respond(s, 200, "text/html; charset=utf-8", context.assets.open("manage.html").use { it.readBytes() })
            return
        }
        if (!path.startsWith("/api/") && path != "/thumb") {
            respond(s, 404, "text/plain", "Not found".toByteArray())
            return
        }
        if (q["k"] != key) {
            Thread.sleep(400)
            respond(s, 403, "text/plain", "Wrong key".toByteArray())
            return
        }
        when {
            path == "/api/state" -> respond(s, 200, "application/json", state().toString().toByteArray())
            path == "/thumb" -> thumb(s, q["n"] ?: "")
            path == "/api/upload" && method == "POST" -> upload(s, q["n"] ?: "photo.jpg", body)
            path == "/api/delete" && method == "POST" -> delete(s, q["n"] ?: "")
            path == "/api/settings" && method == "POST" -> settings(s, body)
            else -> respond(s, 404, "text/plain", "Not found".toByteArray())
        }
    }

    private fun state(): JSONObject {
        val prefs = Prefs(context)
        val photos = JSONArray()
        Backgrounds.files(context).forEach { photos.put(JSONObject().put("n", it.name).put("s", it.length())) }
        return JSONObject()
            .put("photos", photos)
            .put("builtin", prefs.useBuiltin)
            .put("names", prefs.welcomeNames)
            .put("welcome", prefs.welcomeWord)
            .put("tagline", prefs.tagline)
            .put("footer", prefs.footer)
            .put("tmdbSet", prefs.tmdbKey.isNotBlank())
            .put("posters", Posters.status(context))
    }

    private fun photoFile(name: String): File? {
        val dir = Backgrounds.dir(context)
        val f = File(dir, File(name).name)
        return if (f.isFile && f.parentFile == dir) f else null
    }

    private fun thumb(s: Socket, name: String) {
        val f = photoFile(name)
        if (f == null) {
            respond(s, 404, "text/plain", "Not found".toByteArray())
            return
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 360) sample *= 2
        val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
        if (bmp == null) {
            respond(s, 404, "text/plain", "Not a picture".toByteArray())
            return
        }
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 70, out)
        bmp.recycle()
        respond(s, 200, "image/jpeg", out.toByteArray())
    }

    private fun upload(s: Socket, rawName: String, body: ByteArray) {
        if (Backgrounds.files(context).size >= Backgrounds.MAX_PHOTOS) {
            respond(s, 409, "text/plain", "Too many photos".toByteArray())
            return
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(body, 0, body.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            respond(s, 400, "text/plain", "Not a picture".toByteArray())
            return
        }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        var bmp = BitmapFactory.decodeByteArray(body, 0, body.size, BitmapFactory.Options().apply { inSampleSize = sample })
        if (bmp == null) {
            respond(s, 400, "text/plain", "Could not read the picture".toByteArray())
            return
        }
        val longSide = maxOf(bmp.width, bmp.height)
        if (longSide > MAX_SIDE) {
            val k = MAX_SIDE.toFloat() / longSide
            val scaled = Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true)
            bmp.recycle()
            bmp = scaled
        }
        val dir = Backgrounds.dir(context)
        val base = Backgrounds.safeName(rawName)
        var target = File(dir, "$base.jpg")
        if (target.exists()) target = File(dir, "$base-${System.currentTimeMillis() % 100000}.jpg")
        val tmp = File(dir, ".upload-${Thread.currentThread().id}.tmp")
        FileOutputStream(tmp).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()
        if (!tmp.renameTo(target)) {
            tmp.delete()
            respond(s, 500, "text/plain", "Could not save".toByteArray())
            return
        }
        onChange()
        respond(s, 200, "application/json", "{\"ok\":true}".toByteArray())
    }

    private fun delete(s: Socket, name: String) {
        val f = photoFile(name)
        if (f == null || !f.delete()) {
            respond(s, 404, "text/plain", "Not found".toByteArray())
            return
        }
        onChange()
        respond(s, 200, "application/json", "{\"ok\":true}".toByteArray())
    }

    private fun settings(s: Socket, body: ByteArray) {
        val o = JSONObject(String(body, Charsets.UTF_8))
        val p = Prefs(context)
        if (o.has("names")) o.getString("names").trim().takeIf { it.isNotEmpty() }?.let { p.welcomeNames = it }
        if (o.has("welcome")) p.welcomeWord = o.getString("welcome").trim()
        if (o.has("tagline")) p.tagline = o.getString("tagline").trim()
        if (o.has("footer")) p.footer = o.getString("footer").trim()
        if (o.has("builtin")) p.useBuiltin = o.getBoolean("builtin")
        if (o.has("tmdbKey")) o.getString("tmdbKey").trim().takeIf { it.isNotEmpty() }?.let { p.tmdbKey = it }
        onChange()
        respond(s, 200, "application/json", "{\"ok\":true}".toByteArray())
    }

    private fun respond(s: Socket, code: Int, type: String, body: ByteArray) {
        val status = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            403 -> "Forbidden"
            404 -> "Not Found"
            409 -> "Conflict"
            413 -> "Payload Too Large"
            else -> "Error"
        }
        val head = "HTTP/1.1 $code $status\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\n" +
            "Connection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\n\r\n"
        val out = s.getOutputStream()
        out.write(head.toByteArray(Charsets.ISO_8859_1))
        out.write(body)
        out.flush()
    }

    private companion object {
        const val MAX_BODY = 14L * 1024 * 1024
        const val MAX_SIDE = 2560
    }
}
