package com.joaomarcos.sistemamec.ui.common

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.joaomarcos.sistemamec.R

data class SimpleActionItem(
    val id: Int,
    val title: String,
    val subtitle: String,
    val statusLabel: String? = null,
    val statusColorRes: Int? = null,
)

class SimpleActionAdapter(
    private var items: List<SimpleActionItem> = emptyList(),
    private val onEdit: (SimpleActionItem) -> Unit,
    private val onDelete: (SimpleActionItem) -> Unit,
    private val onClick: ((SimpleActionItem) -> Unit)? = null
) : RecyclerView.Adapter<SimpleActionAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtTitle: TextView = view.findViewById(R.id.txtTitle)
        val txtSubtitle: TextView = view.findViewById(R.id.txtSubtitle)
        val chipStatus: Chip = view.findViewById(R.id.chipStatus)
        val btnEditar: Button = view.findViewById(R.id.btnEditar)
        val btnExcluir: Button = view.findViewById(R.id.btnExcluir)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_simple_actions, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.txtTitle.text = item.title
        holder.txtSubtitle.text = item.subtitle
        if (item.statusLabel != null && item.statusColorRes != null) {
            holder.chipStatus.visibility = View.VISIBLE
            holder.chipStatus.text = item.statusLabel
            holder.chipStatus.setChipBackgroundColorResource(item.statusColorRes)
        } else {
            holder.chipStatus.visibility = View.GONE
        }
        holder.btnEditar.setOnClickListener { onEdit(item) }
        holder.btnExcluir.setOnClickListener { onDelete(item) }
        holder.itemView.setOnClickListener { onClick?.invoke(item) }
    }

    fun update(newItems: List<SimpleActionItem>) {
        items = newItems
        notifyDataSetChanged()
    }
}
