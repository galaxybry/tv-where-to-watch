package app.wheretowatch

import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** Shows a QR code so the TMDB token can be pasted on a phone. */
class SetupActivity : AppCompatActivity() {
    private var server: LocalServer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)
        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        val qr = findViewById<ImageView>(R.id.qr)
        val text = findViewById<TextView>(R.id.text)
        val ip = LocalServer.localIp()
        if (ip == null) {
            qr.setImageDrawable(null)
            text.setText(R.string.no_network)
            return
        }
        val s = server ?: LocalServer(App.instance.prefs, App.instance.tmdb, onSaved = {
            Toast.makeText(this, R.string.token_saved, Toast.LENGTH_LONG).show()
            finish()
        }).also { server = it }
        val port = s.start()
        val url = "http://$ip:$port/"
        // The QR code includes the PIN, so scanning it unlocks the page directly.
        qr.setImageBitmap(Qr.bitmap(url + "?pin=" + s.pin))
        text.text = getString(R.string.setup_instructions, url, s.pin)
    }

    override fun onPause() {
        super.onPause()
        server?.stop()
        server = null
    }
}
