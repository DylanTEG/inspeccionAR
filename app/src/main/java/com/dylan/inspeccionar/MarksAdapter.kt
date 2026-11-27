package com.dylan.inspeccionar

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

class MarksAdapter(private val marks: MutableList<Mark>) :
    RecyclerView.Adapter<MarksAdapter.VH>() {

    class VH(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val vColor: android.view.View = view.findViewById(R.id.vColor)
        val tvTitulo: android.widget.TextView = view.findViewById(R.id.tvTitulo)
        val tvDesc: android.widget.TextView = view.findViewById(R.id.tvDesc)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_mark, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        // orden más reciente primero
        val m = marks[marks.size - 1 - position]
        holder.tvTitulo.text = m.titulo
        holder.tvDesc.text = if (m.descripcion.isBlank()) "Sin descripción" else m.descripcion
        holder.vColor.setBackgroundColor(
            try { Color.parseColor(m.colorHex) } catch (e: Exception) { Color.RED }
        )
    }

    override fun getItemCount(): Int = marks.size

    fun refrescar() = notifyDataSetChanged()
}
