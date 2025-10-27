package com.example.diabetis

import android.os.Bundle
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import kotlinx.coroutines.launch
import org.json.JSONObject

class HistorialProductosActivity : AppCompatActivity() {

    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var rv: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var pb: ProgressBar
    private val adapter = IngestasAdapter()

    private var offset = 0
    private val pageSize = 50
    private var loading = false
    private var allLoaded = false

    private fun getUsuarioId(): Long = 1L // TODO: id real de sesión

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_historial_base)

        swipe = findViewById(R.id.swipe)
        rv = findViewById(R.id.rv)
        tvEmpty = findViewById(R.id.tvEmpty)
        pb = findViewById(R.id.pb)

        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        swipe.setOnRefreshListener { refresh() }
        rv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 0 && !loading && !allLoaded) {
                    val lm = recyclerView.layoutManager as LinearLayoutManager
                    val visible = lm.childCount
                    val total = lm.itemCount
                    val first = lm.findFirstVisibleItemPosition()
                    if (first + visible >= total - 6) loadNext()
                }
            }
        })

        refresh()
    }

    private fun refresh() {
        offset = 0
        allLoaded = false
        adapter.setItems(emptyList())
        tvEmpty.visibility = TextView.GONE
        loadNext(isFirst = true)
    }

    private fun loadNext(isFirst: Boolean = false) {
        loading = true
        if (isFirst) {
            pb.visibility = ProgressBar.VISIBLE
            swipe.isRefreshing = false
        }

        lifecycleScope.launch {
            try {
                val res = ApiClient.getHistorialIngestas(
                    usuarioId = getUsuarioId(),
                    fuente = "producto",
                    limit = pageSize,
                    offset = offset
                )
                val items = res.optJSONArray("items") ?: org.json.JSONArray()
                val list = mutableListOf<JSONObject>()
                for (i in 0 until items.length()) list += items.getJSONObject(i)

                if (list.isEmpty()) {
                    if (offset == 0) tvEmpty.visibility = TextView.VISIBLE
                    allLoaded = true
                } else {
                    if (offset == 0) adapter.setItems(list) else adapter.addItems(list)
                    offset += list.size
                }
            } catch (e: Exception) {
                Toast.makeText(this@HistorialProductosActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                if (offset == 0) tvEmpty.visibility = TextView.VISIBLE
            } finally {
                loading = false
                pb.visibility = ProgressBar.GONE
                swipe.isRefreshing = false
            }
        }
    }
}
