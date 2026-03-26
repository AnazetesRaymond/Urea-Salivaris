package com.example.ureasalivaris

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet
import com.google.android.material.button.MaterialButton
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import kotlin.math.abs

class HomeActivity : AppCompatActivity() {

    private lateinit var btnSelectCsv: MaterialButton
    private lateinit var btnDetectPeak: MaterialButton
    private lateinit var tvResultValue: TextView
    private lateinit var chart: LineChart
    private lateinit var labelXHome: TextView
    private lateinit var labelYHome: TextView

    private var currentTable: CsvTableData? = null
    private var currentFileName: String = ""
    private var currentXColumn: Int = -1
    private var currentYColumn: Int = -1
    private var currentStartRow: Int = -1
    private var currentXLabel: String = "X"
    private var currentYLabel: String = "Y"
    private var plottedEntries: List<Entry> = emptyList()

    private val csvPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) {
                tvResultValue.text = "No file selected"
                return@registerForActivityResult
            }

            try {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }

                val fileName = getFileName(uri)
                val tableData = parseCsvToTable(uri, fileName)
                CsvSessionStore.current = tableData
                currentTable = tableData
                currentFileName = fileName

                tvResultValue.text =
                    "Selected file:\n$fileName\n\nNow choose Y column, X column, and start row."

                val intent = Intent(this, CsvPreviewActivity::class.java)
                previewLauncher.launch(intent)

            } catch (e: Exception) {
                tvResultValue.text = "Could not read CSV"
                clearChart()
                Toast.makeText(
                    this,
                    "Failed to open CSV: ${e.message ?: "unknown error"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    private val previewLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) return@registerForActivityResult

            val data = result.data ?: return@registerForActivityResult
            val xColumn = data.getIntExtra(CsvPreviewActivity.EXTRA_X_COLUMN, -1)
            val yColumn = data.getIntExtra(CsvPreviewActivity.EXTRA_Y_COLUMN, -1)
            val startRow = data.getIntExtra(CsvPreviewActivity.EXTRA_START_ROW, -1)

            if (xColumn < 0 || yColumn < 0 || startRow < 0) {
                Toast.makeText(this, "Incomplete selection", Toast.LENGTH_SHORT).show()
                return@registerForActivityResult
            }

            val table = CsvSessionStore.current ?: currentTable
            if (table == null) {
                Toast.makeText(this, "CSV data not available", Toast.LENGTH_SHORT).show()
                return@registerForActivityResult
            }

            try {
                plotSelectedData(table, xColumn, yColumn, startRow)
            } catch (e: Exception) {
                clearChart()
                Toast.makeText(
                    this,
                    "Failed to plot data: ${e.message ?: "unknown error"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        setContentView(R.layout.activity_home)

        bindViews()
        setupChart()
        setupActions()
    }

    private fun bindViews() {
        btnSelectCsv = findViewById(R.id.btnSelectCsv)
        btnDetectPeak = findViewById(R.id.btnDetectPeak)
        tvResultValue = findViewById(R.id.tvResultValue)
        chart = findViewById(R.id.lineChartHome)
        labelXHome = findViewById(R.id.labelXHome)
        labelYHome = findViewById(R.id.labelYHome)
    }

    private fun setupActions() {
        btnSelectCsv.setOnClickListener {
            openCsvPicker()
        }

        btnDetectPeak.setOnClickListener {
            detectAndShowPeak()
        }
    }

    private fun openCsvPicker() {
        csvPicker.launch(
            arrayOf(
                "text/csv",
                "text/comma-separated-values",
                "application/csv",
                "*/*"
            )
        )
    }

    private fun setupChart() {
        chart.description.isEnabled = false
        chart.setTouchEnabled(true)
        chart.setPinchZoom(true)
        chart.setScaleEnabled(true)
        chart.setDrawGridBackground(false)
        chart.setBackgroundColor(Color.parseColor("#E9E0F2"))
        chart.setNoDataText("Select a CSV file to display data")

        chart.axisRight.isEnabled = false

        chart.axisLeft.apply {
            textColor = Color.parseColor("#2B2B2B")
            axisLineColor = Color.parseColor("#90A4AE")
            gridColor = Color.parseColor("#CFC4DB")
            textSize = 12f
        }

        chart.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            textColor = Color.parseColor("#2B2B2B")
            axisLineColor = Color.parseColor("#90A4AE")
            gridColor = Color.parseColor("#CFC4DB")
            textSize = 12f
        }

        chart.legend.apply {
            textColor = Color.parseColor("#2B2B2B")
            textSize = 12f
            isEnabled = true
        }
    }

    private fun clearChart() {
        chart.clear()
        chart.invalidate()
        labelXHome.text = "X"
        labelYHome.text = "Y"
        plottedEntries = emptyList()
        currentXColumn = -1
        currentYColumn = -1
        currentStartRow = -1
        currentXLabel = "X"
        currentYLabel = "Y"
    }

    private fun parseCsvToTable(uri: Uri, fileName: String): CsvTableData {
        val lines = contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input)).readLines()
        } ?: throw IllegalStateException("Unable to open file")

        val nonEmptyLines = lines.filter { it.trim().isNotEmpty() }
        if (nonEmptyLines.isEmpty()) {
            throw IllegalArgumentException("CSV is empty")
        }

        val delimiter = detectDelimiter(nonEmptyLines.take(10))
        val rows = nonEmptyLines.map { parseCsvLine(it, delimiter) }

        return CsvTableData(
            fileName = fileName,
            delimiter = delimiter,
            rows = rows
        )
    }

    private fun plotSelectedData(
        table: CsvTableData,
        xColumn: Int,
        yColumn: Int,
        startRow: Int
    ) {
        if (xColumn == yColumn) {
            throw IllegalArgumentException("X and Y columns must be different")
        }

        if (startRow >= table.rows.size) {
            throw IllegalArgumentException("Invalid start row")
        }

        val entries = mutableListOf<Entry>()

        for (rowIndex in startRow until table.rows.size) {
            val row = table.rows[rowIndex]
            val x = parseNumeric(row.getOrNull(xColumn))
            val y = parseNumeric(row.getOrNull(yColumn))

            if (x != null && y != null) {
                entries.add(Entry(x.toFloat(), y.toFloat()))
            }
        }

        if (entries.isEmpty()) {
            throw IllegalArgumentException("No numeric X/Y pairs found from selected start row")
        }

        val xLabel = inferAxisLabel(table.rows, startRow, xColumn, "X")
        val yLabel = inferAxisLabel(table.rows, startRow, yColumn, "Y")

        currentTable = table
        currentFileName = table.fileName
        currentXColumn = xColumn
        currentYColumn = yColumn
        currentStartRow = startRow
        currentXLabel = xLabel
        currentYLabel = yLabel
        plottedEntries = entries

        showChart(entries = entries, xLabel = xLabel, yLabel = yLabel, peakEntry = null)

        tvResultValue.text = buildString {
            append("Selected file:\n")
            append(table.fileName)
            append("\n\n")
            append("Y column = ${yColumn + 1}\n")
            append("X column = ${xColumn + 1}\n")
            append("Start row = ${startRow + 1}\n")
            append("Points plotted = ${entries.size}\n\n")
            append("Press Detect Peak to mark the peak on the graph.")
        }
    }

    private fun detectAndShowPeak() {
        if (plottedEntries.isEmpty()) {
            Toast.makeText(this, "Plot the graph first", Toast.LENGTH_SHORT).show()
            return
        }

        val peak = detectMainPeakDerivative(plottedEntries)
        if (peak == null) {
            Toast.makeText(this, "No clear peak detected", Toast.LENGTH_SHORT).show()
            return
        }

        showChart(
            entries = plottedEntries,
            xLabel = currentXLabel,
            yLabel = currentYLabel,
            peakEntry = Entry(peak.x, peak.y)
        )

        tvResultValue.text = buildString {
            append("Selected file:\n")
            append(currentFileName)
            append("\n\n")
            append("Derivative peak detected\n")
            append(
                String.format(
                    Locale.getDefault(),
                    "X = %.4f\nY = %.4f",
                    peak.x,
                    peak.y
                )
            )
            append("\n\n")
            append("Y column = ${currentYColumn + 1}\n")
            append("X column = ${currentXColumn + 1}\n")
            append("Start row = ${currentStartRow + 1}")
        }
    }

    private fun showChart(
        entries: List<Entry>,
        xLabel: String,
        yLabel: String,
        peakEntry: Entry?
    ) {
        val mainDataSet = LineDataSet(entries, "$yLabel vs $xLabel").apply {
            color = Color.parseColor("#1565C0")
            lineWidth = 2f
            setDrawCircles(false)
            setDrawValues(false)
            setDrawFilled(false)
            highLightColor = Color.parseColor("#D32F2F")
        }

        val dataSets = mutableListOf<ILineDataSet>()
        dataSets.add(mainDataSet)

        if (peakEntry != null) {
            val peakDataSet = LineDataSet(listOf(peakEntry), "Detected Peak").apply {
                color = Color.parseColor("#D32F2F")
                setCircleColor(Color.parseColor("#D32F2F"))
                circleRadius = 6f
                lineWidth = 0f
                setDrawValues(false)
                setDrawCircles(true)
            }
            dataSets.add(peakDataSet)
        }

        chart.data = LineData(dataSets)
        labelXHome.text = xLabel
        labelYHome.text = yLabel
        chart.invalidate()
    }

    private fun inferAxisLabel(
        rows: List<List<String>>,
        startRow: Int,
        columnIndex: Int,
        fallback: String
    ): String {
        val searchStart = startRow - 1
        val searchEnd = maxOf(0, startRow - 3)

        for (rowIndex in searchStart downTo searchEnd) {
            val text = rows.getOrNull(rowIndex)?.getOrNull(columnIndex)?.trim().orEmpty()
            if (text.isNotEmpty() && parseNumeric(text) == null) {
                return text
            }
        }

        return "$fallback (Col ${columnIndex + 1})"
    }

    private fun detectMainPeakDerivative(entries: List<Entry>): PeakPoint? {
        if (entries.size < 3) return null

        val smoothWindow = 5
        val minDistance = 8

        val smoothedY = smoothEntries(entries, smoothWindow)
        val derivative = firstDerivative(entries, smoothedY)
        if (derivative.size < 2) return null

        val maxAbsDerivative = derivative.maxOfOrNull { abs(it) } ?: return null
        if (maxAbsDerivative == 0f) return null

        val derivativeThreshold = maxAbsDerivative * 0.4f

        val candidates = mutableListOf<PeakPoint>()
        var lastAcceptedIndex = -minDistance

        for (i in 1 until derivative.size) {
            val prev = derivative[i - 1]
            val curr = derivative[i]

            val positiveToNegativeCrossing =
                prev > derivativeThreshold && curr < -derivativeThreshold
            val farEnough = i - lastAcceptedIndex >= minDistance

            if (positiveToNegativeCrossing && farEnough) {
                val refinedIndex = refinePeakIndex(entries, smoothedY, i)
                candidates.add(
                    PeakPoint(
                        index = refinedIndex,
                        x = entries[refinedIndex].x,
                        y = entries[refinedIndex].y
                    )
                )
                lastAcceptedIndex = refinedIndex
            }
        }

        if (candidates.isEmpty()) return null

        return candidates.maxByOrNull { it.y }
    }

    private fun smoothEntries(entries: List<Entry>, window: Int): List<Float> {
        if (entries.isEmpty() || window <= 1) return entries.map { it.y }

        val half = window / 2
        val out = MutableList(entries.size) { 0f }

        for (i in entries.indices) {
            val start = maxOf(0, i - half)
            val end = minOf(entries.lastIndex, i + half)

            var sum = 0f
            var count = 0
            for (j in start..end) {
                sum += entries[j].y
                count++
            }
            out[i] = sum / count
        }

        return out
    }

    private fun firstDerivative(entries: List<Entry>, smoothedY: List<Float>): List<Float> {
        if (entries.size < 2) return emptyList()

        val derivative = MutableList(entries.size - 1) { 0f }

        for (i in 0 until entries.lastIndex) {
            val dx = entries[i + 1].x - entries[i].x
            derivative[i] = if (dx != 0f) {
                (smoothedY[i + 1] - smoothedY[i]) / dx
            } else {
                0f
            }
        }

        return derivative
    }

    private fun refinePeakIndex(
        entries: List<Entry>,
        smoothedY: List<Float>,
        approxIndex: Int
    ): Int {
        val start = maxOf(0, approxIndex - 2)
        val end = minOf(entries.lastIndex, approxIndex + 2)

        var bestIndex = approxIndex
        var bestValue = smoothedY[approxIndex]

        for (i in start..end) {
            if (smoothedY[i] > bestValue) {
                bestValue = smoothedY[i]
                bestIndex = i
            }
        }

        return bestIndex
    }

    private fun detectDelimiter(sampleLines: List<String>): Char {
        val candidates = listOf(',', ';', '\t', '|')
        var bestDelimiter = ','
        var bestScore = -1

        for (candidate in candidates) {
            val counts = sampleLines.map { countOccurrencesOutsideQuotes(it, candidate) + 1 }
            val distinctCounts = counts.distinct().size
            val averageColumns = counts.average()

            val score = when {
                averageColumns < 2 -> -1000
                else -> (averageColumns * 10 - distinctCounts).toInt()
            }

            if (score > bestScore) {
                bestScore = score
                bestDelimiter = candidate
            }
        }

        return bestDelimiter
    }

    private fun countOccurrencesOutsideQuotes(line: String, delimiter: Char): Int {
        var count = 0
        var inQuotes = false

        for (ch in line) {
            when (ch) {
                '"' -> inQuotes = !inQuotes
                delimiter -> if (!inQuotes) count++
            }
        }
        return count
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < line.length) {
            val ch = line[i]

            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }

                ch == delimiter && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }

                else -> current.append(ch)
            }
            i++
        }

        result.add(current.toString().trim())
        return result
    }

    private fun parseNumeric(value: String?): Double? {
        if (value.isNullOrBlank()) return null

        val cleaned = value
            .trim()
            .replace("\"", "")
            .replace(",", "")

        return cleaned.toDoubleOrNull()
    }

    private fun getFileName(uri: Uri): String {
        var name = "CSV file"

        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) {
                name = cursor.getString(index)
            }
        }

        return name
    }

    private data class PeakPoint(
        val index: Int,
        val x: Float,
        val y: Float
    )
}