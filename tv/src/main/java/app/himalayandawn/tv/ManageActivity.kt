package app.himalayandawn.tv

import android.app.Activity
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom
import java.util.Collections

/**
 * "Photos and settings from your phone". Starts the little web server while this screen is open and
 * shows the address and the key to type on the phone or laptop. Press Back to stop it.
 */
class ManageActivity : Activity() {
    private var server: PhotoServer? = null
    private lateinit var address: TextView
    private lateinit var keyText: TextView
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val pad = Tiles.dp(this, 56f)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.color.night)
            setPadding(pad, Tiles.dp(this@ManageActivity, 40f), pad, pad)
        }
        column.addView(text("Photos and settings from your phone", 28f, R.font.mukta_light, R.color.snow))
        column.addView(text("1.  Connect your phone or laptop to the same Wi-Fi as this TV.", 16f, R.font.mukta_regular, R.color.snow_dim, top = 24f))
        column.addView(text("2.  Open this address in its browser:", 16f, R.font.mukta_regular, R.color.snow_dim, top = 12f))
        address = text("", 34f, R.font.mukta_medium, R.color.saffron, top = 6f)
        column.addView(address)
        column.addView(text("3.  When asked, type this key:", 16f, R.font.mukta_regular, R.color.snow_dim, top = 12f))
        keyText = text("", 44f, R.font.mukta_medium, R.color.saffron, top = 6f)
        keyText.letterSpacing = 0.2f
        column.addView(keyText)
        status = text("", 14f, R.font.mukta_light, R.color.snow_dim, top = 28f)
        column.addView(status)
        column.addView(text("Press Back on the remote when you are finished. The page only works while this screen is open.", 13f, R.font.mukta_light, R.color.snow_dim, top = 12f))
        setContentView(column)
    }

    override fun onStart() {
        super.onStart()
        val key = (100000 + SecureRandom().nextInt(900000)).toString()
        val s = PhotoServer(applicationContext, key) { runOnUiThread { showStatus() } }
        if (s.start()) {
            server = s
            val ip = localIp()
            address.text = if (ip == null) "No Wi-Fi address found" else "http://$ip:${s.port}"
            keyText.text = key
        } else {
            address.text = "Could not start (ports 8080 to 8089 are busy)"
            keyText.text = ""
        }
        showStatus()
    }

    override fun onStop() {
        server?.stop()
        server = null
        super.onStop()
    }

    private fun showStatus() {
        val prefs = Prefs(this)
        status.text = "Your photos on the TV: ${Backgrounds.files(this).size}   ·   Built-in Nepal photos: ${if (prefs.useBuiltin) "on" else "off"}"
    }

    private fun localIp(): String? = try {
        Collections.list(NetworkInterface.getNetworkInterfaces())
            .filter { it.isUp && !it.isLoopback }
            .flatMap { Collections.list(it.inetAddresses) }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
            ?.hostAddress
    } catch (e: Exception) {
        null
    }

    private fun text(t: String, size: Float, font: Int, color: Int, top: Float = 0f) = TextView(this).apply {
        text = t
        gravity = Gravity.START
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        typeface = resources.getFont(font)
        setTextColor(getColor(color))
        setPadding(0, Tiles.dp(this@ManageActivity, top), 0, 0)
    }
}
