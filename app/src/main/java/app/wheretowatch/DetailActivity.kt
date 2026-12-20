package app.wheretowatch

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where one title can be watched. Always fetched fresh, since availability changes often. */
class DetailActivity : AppCompatActivity() {

    private val titleName get() = intent.getStringExtra(EXTRA_NAME).orEmpty()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)
        val id = intent.getIntExtra(EXTRA_ID, 0)
        val type = intent.getStringExtra(EXTRA_TYPE) ?: "movie"
        findViewById<TextView>(R.id.name).text = intent.getStringExtra(EXTRA_NAME)
        findViewById<TextView>(R.id.meta).text = intent.getStringExtra(EXTRA_META)
        findViewById<TextView>(R.id.overview).text = intent.getStringExtra(EXTRA_OVERVIEW)
        val poster = findViewById<ImageView>(R.id.poster)
        Glide.with(poster).load(Tmdb.poster(intent.getStringExtra(EXTRA_POSTER))).centerCrop().into(poster)
        val mine = findViewById<TextView>(R.id.mine)
        mine.setText(R.string.checking)

        lifecycleScope.launch {
            try {
                val a = withContext(Dispatchers.IO) { App.instance.tmdb.availability(type, id) }
                show(a)
            } catch (e: Exception) {
                mine.text = e.message
                handleError(e)
            } finally {
                findViewById<ProgressBar>(R.id.progress).visibility = View.GONE
            }
        }
    }

    private fun show(a: Availability) {
        val my = App.instance.prefs.myServices
        val mine = findViewById<TextView>(R.id.mine)
        val found = a.mine(my.keys)
        mine.text = when {
            a.isEmpty -> getString(R.string.nowhere)
            my.isEmpty() -> getString(R.string.no_services_set)
            found.isEmpty() -> getString(R.string.not_on_mine)
            else -> getString(R.string.on_mine, found.joinToString(", ") { (p, cats) -> "${p.name} (${cats.joinToString(", ")})" })
        }
        if (my.isNotEmpty() && found.isEmpty() && !a.isEmpty) mine.setTextColor(ContextCompat.getColor(this, R.color.muted))

        val sections = findViewById<LinearLayout>(R.id.sections)
        val inflater = LayoutInflater.from(this)
        var first: View? = null
        for (c in a.categories) {
            sections.addView(TextView(this).apply {
                text = c.label
                setTextColor(ContextCompat.getColor(context, R.color.text))
                textSize = 22f
                setPadding(0, 24, 0, 4)
            })
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            // The user's services first, then TMDB's order.
            for (p in c.providers.sortedBy { if (it.id in my) 0 else 1 }) {
                val chip = inflater.inflate(R.layout.item_provider, row, false)
                chip.findViewById<TextView>(R.id.name).text = p.name
                Glide.with(this).load(Tmdb.logo(p.logoPath)).into(chip.findViewById(R.id.logo))
                if (p.id in my) chip.setBackgroundResource(R.drawable.chip_mine_bg)
                chip.setOnClickListener { Launcher.open(this, p, titleName) }
                chip.setOnLongClickListener { Launcher.choose(this, p, titleName); true }
                row.addView(chip)
                if (first == null) first = chip
            }
            sections.addView(HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                addView(row)
            })
        }
        first?.requestFocus()
    }

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_TYPE = "type"
        const val EXTRA_NAME = "name"
        const val EXTRA_META = "meta"
        const val EXTRA_POSTER = "poster"
        const val EXTRA_OVERVIEW = "overview"
    }
}
