package app.wheretowatch

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Choose the services you pay for. Saved on this TV only. */
class ServicesActivity : AppCompatActivity() {
    private val prefs get() = App.instance.prefs
    private var all: List<Provider> = emptyList()
    private var shown: List<Provider> = emptyList()
    private lateinit var list: RecyclerView
    private lateinit var selected: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_services)
        list = findViewById(R.id.list)
        selected = findViewById(R.id.selected)
        list.layoutManager = GridLayoutManager(this, 4)
        list.adapter = Adapter()
        findViewById<Button>(R.id.doneButton).setOnClickListener { finish() }
        findViewById<EditText>(R.id.filter).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { applyFilter(s?.toString().orEmpty()) }
        })
        updateSelected()

        lifecycleScope.launch {
            try {
                all = withContext(Dispatchers.IO) { App.instance.tmdb.providers() }
                applyFilter(findViewById<EditText>(R.id.filter).text.toString())
                list.post { list.findViewHolderForAdapterPosition(0)?.itemView?.requestFocus() }
            } catch (e: Exception) {
                selected.text = e.message
                handleError(e)
            } finally {
                findViewById<ProgressBar>(R.id.progress).visibility = View.GONE
            }
        }
    }

    private fun applyFilter(text: String) {
        val q = text.trim().lowercase()
        shown = if (q.isEmpty()) all else all.filter { it.name.lowercase().contains(q) }
        list.adapter?.notifyDataSetChanged()
    }

    private fun updateSelected() {
        val my = prefs.myServices
        selected.text = getString(R.string.services_selected, my.size, my.values.sorted().joinToString(", "))
    }

    private class Holder(v: View) : RecyclerView.ViewHolder(v) {
        val logo: ImageView = v.findViewById(R.id.logo)
        val name: TextView = v.findViewById(R.id.name)
    }

    private inner class Adapter : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = shown.size
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_provider, parent, false)
            v.layoutParams = v.layoutParams.apply { width = ViewGroup.LayoutParams.MATCH_PARENT }
            return Holder(v)
        }

        override fun onBindViewHolder(h: Holder, position: Int) {
            val p = shown[position]
            val on = p.id in prefs.myServices
            h.name.text = if (on) "\u2713 ${p.name}" else p.name
            h.itemView.setBackgroundResource(if (on) R.drawable.chip_mine_bg else R.drawable.chip_bg)
            Glide.with(h.logo).load(Tmdb.logo(p.logoPath)).into(h.logo)
            h.itemView.setOnClickListener {
                val my = prefs.myServices.toMutableMap()
                if (my.remove(p.id) == null) my[p.id] = p.name
                prefs.myServices = my
                updateSelected()
                notifyItemChanged(h.bindingAdapterPosition)
            }
        }
    }
}
