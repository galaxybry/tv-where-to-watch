package app.wheretowatch

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Attribution required by TMDB and JustWatch. */
class AboutActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about)
        val version = packageManager.getPackageInfo(packageName, 0).versionName
        findViewById<TextView>(R.id.aboutText).text = getString(R.string.about_text, version)
        findViewById<Button>(R.id.backButton).apply { setOnClickListener { finish() }; requestFocus() }
    }
}
