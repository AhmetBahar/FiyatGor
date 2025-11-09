package com.metis.fg

import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import android.graphics.Color

class FieldAdapter(
    private val fields: List<FieldItem>,
    private val onFieldSelected: (FieldItem, Boolean) -> Unit
) : RecyclerView.Adapter<FieldAdapter.FieldViewHolder>() {

    // Sabit ID'ler tanımla
    companion object {
        private const val CHECKBOX_ID = 1001
        private const val TEXTVIEW_ID = 1002
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FieldViewHolder {
        val itemView = createFieldItemView(parent)
        return FieldViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: FieldViewHolder, position: Int) {
        val field = fields[position]
        holder.bind(field)
    }

    override fun getItemCount(): Int = fields.size

    private fun createFieldItemView(parent: ViewGroup): LinearLayout {
        val context = parent.context

        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 12, 16, 12)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setBackgroundColor(Color.WHITE)

            // CheckBox ekle ve ID ata
            addView(CheckBox(context).apply {
                id = CHECKBOX_ID
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, 16, 0)
                }
            })

            // TextView ekle ve ID ata
            addView(TextView(context).apply {
                id = TEXTVIEW_ID
                textSize = 16f
                setTextColor(Color.BLACK)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
            })
        }
    }

    inner class FieldViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val checkBox: CheckBox = itemView.findViewById(CHECKBOX_ID)
        private val textView: TextView = itemView.findViewById(TEXTVIEW_ID)

        fun bind(field: FieldItem) {
            textView.text = field.displayName
            checkBox.isChecked = field.isSelected

            // CheckBox listener - önce temizle
            checkBox.setOnCheckedChangeListener(null)
            checkBox.setOnCheckedChangeListener { _, isChecked ->
                field.isSelected = isChecked
                onFieldSelected(field, isChecked)
            }

            // Item click listener
            itemView.setOnClickListener {
                checkBox.isChecked = !checkBox.isChecked
                // onCheckedChangeListener otomatik tetiklenecek
            }

            // Hover effect
            itemView.setOnTouchListener { v, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        v.setBackgroundColor(Color.parseColor("#F0F0F0"))
                    }
                    android.view.MotionEvent.ACTION_UP,
                    android.view.MotionEvent.ACTION_CANCEL -> {
                        v.setBackgroundColor(Color.WHITE)
                    }
                }
                false
            }
        }
    }
}