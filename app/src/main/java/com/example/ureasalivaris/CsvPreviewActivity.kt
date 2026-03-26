package com.example.ureasalivaris

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton

class CsvPreviewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_X_COLUMN = "extra_x_column"
        const val EXTRA_Y_COLUMN = "extra_y_column"
        const val EXTRA_START_ROW = "extra_start_row"
    }

    private enum class SelectionMode {
        Y_COLUMN,
        X_COLUMN,
        START_ROW
    }

    private lateinit var tvPreviewTitle: TextView
    private lateinit var tvSelectionStatus: TextView
    private lateinit var btnSelectY: MaterialButton
    private lateinit var btnSelectX: MaterialButton
    private lateinit var btnSelectStartRow: MaterialButton
    private lateinit var btnPlot: MaterialButton
    private lateinit var recyclerCsv: RecyclerView

    private lateinit var adapter: CsvTableAdapter
    private var currentMode = SelectionMode.Y_COLUMN

    private var selectedYColumn: Int? = null
    private var selectedXColumn: Int? = null
    private var selectedStartRow: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        setContentView(R.layout.activity_csv_preview)

        val table = CsvSessionStore.current
        if (table == null) {
            Toast.makeText(this, "No CSV loaded", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        bindViews()

        tvPreviewTitle.text = "CSV Preview: ${table.fileName}"

        adapter = CsvTableAdapter(table.rows) { row, column ->
            handleCellSelection(row, column)
        }

        recyclerCsv.layoutManager = LinearLayoutManager(this)
        recyclerCsv.adapter = adapter

        btnSelectY.setOnClickListener {
            currentMode = SelectionMode.Y_COLUMN
            updateStatus()
        }

        btnSelectX.setOnClickListener {
            currentMode = SelectionMode.X_COLUMN
            updateStatus()
        }

        btnSelectStartRow.setOnClickListener {
            currentMode = SelectionMode.START_ROW
            updateStatus()
        }

        btnPlot.setOnClickListener {
            val y = selectedYColumn
            val x = selectedXColumn
            val start = selectedStartRow

            if (y == null || x == null || start == null) {
                Toast.makeText(this, "Please select Y column, X column, and start row", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (x == y) {
                Toast.makeText(this, "X and Y columns must be different", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val resultIntent = Intent().apply {
                putExtra(EXTRA_Y_COLUMN, y)
                putExtra(EXTRA_X_COLUMN, x)
                putExtra(EXTRA_START_ROW, start)
            }
            setResult(RESULT_OK, resultIntent)
            finish()
        }

        updateStatus()
    }

    private fun bindViews() {
        tvPreviewTitle = findViewById(R.id.tvPreviewTitle)
        tvSelectionStatus = findViewById(R.id.tvSelectionStatus)
        btnSelectY = findViewById(R.id.btnSelectY)
        btnSelectX = findViewById(R.id.btnSelectX)
        btnSelectStartRow = findViewById(R.id.btnSelectStartRow)
        btnPlot = findViewById(R.id.btnPlotData)
        recyclerCsv = findViewById(R.id.recyclerCsv)
    }

    private fun handleCellSelection(row: Int, column: Int) {
        when (currentMode) {
            SelectionMode.Y_COLUMN -> selectedYColumn = column
            SelectionMode.X_COLUMN -> selectedXColumn = column
            SelectionMode.START_ROW -> selectedStartRow = row
        }

        adapter.updateSelections(
            xColumn = selectedXColumn,
            yColumn = selectedYColumn,
            startRow = selectedStartRow
        )

        updateStatus()
    }

    private fun updateStatus() {
        val modeText = when (currentMode) {
            SelectionMode.Y_COLUMN -> "Tap any cell in the Y column"
            SelectionMode.X_COLUMN -> "Tap any cell in the X column"
            SelectionMode.START_ROW -> "Tap the first numeric data row"
        }

        val yText = selectedYColumn?.let { "Y column: ${it + 1}" } ?: "Y column: not selected"
        val xText = selectedXColumn?.let { "X column: ${it + 1}" } ?: "X column: not selected"
        val rowText = selectedStartRow?.let { "Start row: ${it + 1}" } ?: "Start row: not selected"

        tvSelectionStatus.text = "$modeText\n\n$yText\n$xText\n$rowText"
    }
}