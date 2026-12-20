package app.wheretowatch

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Search screen. */
class MainActivity : AppCompatActivity() {
    private val app get() = App.instance
    private lateinit var box: EditText
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var results: RecyclerView
    private var titles: List<Title> = emptyList()
    private var searchJob: Job? = null
    private var askedForSetup = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        box = findViewById(R.id.searchBox)
        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)
        results = findViewById(R.id.results)
        results.layoutManager = GridLayoutManager(this, 6)
        results.adapter = Adapter()

        box.setOnEditorActionListener { _, actionId, event ->
            val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE || enter) {
                search(); true
            } else false
        }
        findViewById<Button>(R.id.searchButton).setOnClickListener { search() }
        findViewById<Button>(R.id.servicesButton).setOnClickListener {
            startActivity(Intent(this, ServicesActivity::class.java))
        }
        findViewById<Button>(R.id.setupButton).setOnClickListener {
            startActivity(Intent(this, SetupActivity::class.java))
        }
        findViewById<Button>(R.id.aboutButton).setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (!app.prefs.hasToken) {
            status.setText(R.string.need_token)
            findViewById<Button>(R.id.setupButton).requestFocus()
            if (!askedForSetup) {
                askedForSetup = true
                startActivity(Intent(this, SetupActivity::class.java))
            }
        } else if (titles.isEmpty() && searchJob?.isActive != true) {
            status.setText(R.string.start_hint)
            box.requestFocus()
        }
    }

    private fun search() {
        val q = box.text.toString().trim()
        if (q.isEmpty()) return
        if (!app.prefs.hasToken) { startActivity(Intent(this, SetupActivity::class.java)); return }
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(box.windowToken, 0)
        searchJob?.cancel()
        status.setText(R.string.searching)
        progress.visibility = View.VISIBLE
        searchJob = lifecycleScope.launch {
            try {
                val found = withContext(Dispatchers.IO) { app.tmdb.search(q) }
                titles = found
                results.adapter?.notifyDataSetChanged()
                status.text = if (found.isEmpty()) getString(R.string.no_results, q)
                    else getString(R.string.results, found.size, q)
                if (found.isNotEmpty()) results.post {
                    results.scrollToPosition(0)
                    results.findViewHolderForAdapterPosition(0)?.itemView?.requestFocus()
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                status.text = e.message
                handleError(e)
            } finally {
                progress.visibility = View.GONE
            }
        }
    }

    private class Holder(v: View) : RecyclerView.ViewHolder(v) {
        val poster: ImageView = v.findViewById(R.id.poster)
        val name: TextView = v.findViewById(R.id.name)
        val meta: TextView = v.findViewById(R.id.meta)
    }

    private inner class Adapter : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = titles.size
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_title, parent, false))

        override fun onBindViewHolder(h: Holder, position: Int) {
            val t = titles[position]
            h.name.text = t.name
            h.meta.text = describe(t)
            Glide.with(h.poster).load(Tmdb.poster(t.posterPath)).centerCrop().into(h.poster)
            h.itemView.setOnClickListener {
                startActivity(Intent(this@MainActivity, DetailActivity::class.java).apply {
                    putExtra(DetailActivity.EXTRA_ID, t.id)
                    putExtra(DetailActivity.EXTRA_TYPE, t.type)
                    putExtra(DetailActivity.EXTRA_NAME, t.name)
                    putExtra(DetailActivity.EXTRA_META, describe(t))
                    putExtra(DetailActivity.EXTRA_POSTER, t.posterPath)
                    putExtra(DetailActivity.EXTRA_OVERVIEW, t.overview)
                })
            }
            h.itemView.setOnFocusChangeListener { v, has ->
                v.animate().scaleX(if (has) 1.06f else 1f).scaleY(if (has) 1.06f else 1f).setDuration(120).start()
            }
        }
    }

    private fun describe(t: Title): String {
        val kind = getString(if (t.type == "movie") R.string.movie else R.string.tv)
        return if (t.year.isEmpty()) kind else "$kind · ${t.year}"
    }
}
