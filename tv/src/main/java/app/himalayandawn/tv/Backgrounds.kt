package app.himalayandawn.tv

import android.content.Context
import java.io.File

/**
 * Photos you add yourself. They live in the app's own folder, so no storage permission is needed:
 * add and remove them from the phone page (Launcher > Photos and settings from your phone), or push
 * them with adb to /sdcard/Android/data/app.ashaarjun.tv/files/backgrounds/
 */
object Backgrounds {
    const val MAX_PHOTOS = 80
    private val EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".webp")

    fun dir(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "backgrounds").apply { mkdirs() }
    }

    fun files(context: Context): List<File> =
        dir(context).listFiles { f -> f.isFile && EXTENSIONS.any { f.name.lowercase().endsWith(it) } }
            ?.sortedBy { it.name.lowercase() } ?: emptyList()

    /** Your photos, plus the built-in Nepal photos unless switched off (they return if you have none). */
    fun scenes(context: Context): List<Scene> {
        val custom = files(context).map {
            Scene("file:" + it.name, it.nameWithoutExtension.replace('_', ' '), "", "", "", it.absolutePath)
        }
        return if (Prefs(context).useBuiltin || custom.isEmpty()) custom + SceneView.loadScenes(context) else custom
    }

    /** A file name made only of letters, digits, underscore and dash, without extension. */
    fun safeName(raw: String): String =
        raw.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_-]"), "_").take(40).ifEmpty { "photo" }
}
