package com.example.ureasalivaris

data class CsvTableData(
    val fileName: String,
    val delimiter: Char,
    val rows: List<List<String>>
)