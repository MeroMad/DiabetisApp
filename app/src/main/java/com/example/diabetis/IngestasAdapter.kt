package com.example.diabetis

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import org.json.JSONObject

class IngestasAdapter(
    private val onClick: (JSONObject) -> Unit = {}
) : RecyclerView.Adapter<IngestasAdapter.VH>() {

    private val data = mutableListOf<JSONObject>()

    fun setItems(items: List<JSONObject>) {
        data.clear()
        data.addAll(items)
        notifyDataSetChanged()
    }

    fun addItems(items: List<JSONObject>) {
        val start = data.size
        data.addAll(items)
        notifyItemRangeInserted(start, items.size)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_ingesta, parent, false)
        return VH(v)
    }

    override fun getItemCount(): Int = data.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(data[position])
        holder.itemView.setOnClickListener { onClick(data[position]) }
    }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        private val img: ImageView = v.findViewById(R.id.img)
        private val tvNombre: TextView = v.findViewById(R.id.tvNombre)
        private val tvMeta: TextView = v.findViewById(R.id.tvMeta)
        private val tvMacros: TextView = v.findViewById(R.id.tvMacros)
        private val tvKcal: TextView = v.findViewById(R.id.tvKcal)

        fun bind(o: JSONObject) {
            val nombre = o.optString("nombre", "-")
            val tipo = o.optString("tipo_comida", "-")
            val fuente = o.optString("fuente", "-")
            val fecha = o.optString("fecha_hora", o.optString("fecha", "-"))
            val gramos = o.optDouble("gramos", Double.NaN)
            val kcal = o.optDouble("kcal_consumidas", Double.NaN)
            val carbs = o.optDouble("carbs_g_consum", Double.NaN)
            val prote = o.optDouble("prote_g_consum", Double.NaN)
            val grasa = o.optDouble("grasa_g_consum", Double.NaN)
            val imagen = o.optString("imagen_url", "")

            tvNombre.text = nombre
            tvMeta.text = "$tipo • $fuente • $fecha"
            val gText = if (gramos.isNaN()) "" else " | ${"%.0f".format(gramos)} g"
            tvMacros.text = "C:${fmt(carbs)}g  P:${fmt(prote)}g  G:${fmt(grasa)}g$gText"
            tvKcal.text = if (kcal.isNaN()) "– kcal" else "${"%.0f".format(kcal)} kcal"

            if (imagen.isNotBlank()) {
                Glide.with(img.context).load(imagen).into(img)
            } else {
                img.setImageResource(android.R.color.darker_gray)
            }
        }

        private fun fmt(v: Double): String = if (v.isNaN()) "–" else "%.1f".format(v)
    }
}
