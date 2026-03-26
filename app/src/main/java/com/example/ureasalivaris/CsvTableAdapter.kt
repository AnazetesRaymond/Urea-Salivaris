package com.example.ureasalivaris

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class CsvTableAdapter(
    private val rows: List<List<String>>,
    private val onCellClick: (row: Int, column: Int) -> Unit
) : RecyclerView.Adapter<CsvTableAdapter.RowViewHolder>() {

    private val columnCount = rows.maxOfOrNull { it.size } ?: 0

    private var selectedXColumn: Int? = null
    private var selectedYColumn: Int? = null
    private var selectedStartRow: Int? = null

    fun updateSelections(xColumn: Int?, yColumn: Int?, startRow: Int?) {
        selectedXColumn = xColumn
        selectedYColumn = yColumn
        selectedStartRow = startRow
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_csv_row, parent, false)
        return RowViewHolder(view)
    }

    override fun onBindViewHolder(holder: RowViewHolder, position: Int) {
        holder.bind(position, rows[position])
    }

    override fun getItemCount(): Int = rows.size

    inner class RowViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvRowNumber: TextView = itemView.findViewById(R.id.tvRowNumber)
        private val cellContainer: LinearLayout = itemView.findViewById(R.id.cellContainer)
        private val hsvRow: HorizontalScrollView = itemView.findViewById(R.id.hsvRow)

        fun bind(rowIndex: Int, row: List<String>) {
            tvRowNumber.text = (rowIndex + 1).toString()
            cellContainer.removeAllViews()

            for (colIndex in 0 until columnCount) {
                val cell = TextView(itemView.context).apply {
                    text = row.getOrNull(colIndex).orEmpty().ifBlank { " " }
                    setPadding(24, 20, 24, 20)
                    textSize = 13f
                    setTextColor(Color.parseColor("#1B1B1B"))
                    minWidth = 220
                    maxLines = 3

                    val bgColor = when {
                        selectedStartRow == rowIndex && selectedXColumn == colIndex -> Color.parseColor("#D1C4E9")
                        selectedStartRow == rowIndex && selectedYColumn == colIndex -> Color.parseColor("#C8E6C9")
                        selectedXColumn == colIndex -> Color.parseColor("#DCEBFF")
                        selectedYColumn == colIndex -> Color.parseColor("#E2F4E5")
                        selectedStartRow == rowIndex -> Color.parseColor("#FFF3D6")
                        else -> Color.parseColor("#FFFFFF")
                    }
                    setBackgroundColor(bgColor)

                    setOnClickListener {
                        onCellClick(rowIndex, colIndex)
                    }
                }

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = 8
                }

                cellContainer.addView(cell, params)
            }
        }
    }
}