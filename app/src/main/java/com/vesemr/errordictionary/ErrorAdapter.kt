package com.vesemr.errordictionary

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors

class ErrorAdapter(
    private val onItemClick: (ErrorItem) -> Unit,
    private val onFavoriteClick: (ErrorItem) -> Unit
) : ListAdapter<ErrorItem, ErrorAdapter.ErrorViewHolder>(ErrorDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ErrorViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_error, parent, false)
        return ErrorViewHolder(view)
    }

    override fun onBindViewHolder(holder: ErrorViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ErrorViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvCode: TextView = itemView.findViewById(R.id.tvErrorCode)
        private val tvCategory: TextView = itemView.findViewById(R.id.tvErrorCategory)
        private val btnFavorite: ImageButton = itemView.findViewById(R.id.btnItemFavorite)
        private val tvEnSummary: TextView = itemView.findViewById(R.id.tvErrorEnSummary)

        fun bind(item: ErrorItem) {
            tvCode.text = item.code
            tvCategory.text = item.category
            tvEnSummary.text = item.enDefinition

            if (item.isFavorite) {
                btnFavorite.setImageResource(R.drawable.ic_star_filled)
                btnFavorite.setColorFilter(
                    ContextCompat.getColor(itemView.context, R.color.favorite_gold)
                )
            } else {
                btnFavorite.setImageResource(R.drawable.ic_star_outline)
                val defaultTint = MaterialColors.getColor(
                    itemView,
                    com.google.android.material.R.attr.colorOnSurfaceVariant
                )
                btnFavorite.setColorFilter(defaultTint)
            }

            itemView.setOnClickListener { onItemClick(item) }
            btnFavorite.setOnClickListener { onFavoriteClick(item) }
        }
    }

    private class ErrorDiffCallback : DiffUtil.ItemCallback<ErrorItem>() {
        override fun areItemsTheSame(oldItem: ErrorItem, newItem: ErrorItem): Boolean {
            return oldItem.code == newItem.code
        }

        override fun areContentsTheSame(oldItem: ErrorItem, newItem: ErrorItem): Boolean {
            return oldItem == newItem
        }
    }
}
