package com.example.camerappg.storage

import android.content.Context
import com.example.camerappg.model.PpgSample
import java.io.File
import java.util.Locale

class CsvPpgStorage(
    private val filesDir: File
) {
    constructor(context: Context) : this(context.filesDir)

    fun save(samples: List<PpgSample>): String {
        val fileName = "ppg_${System.currentTimeMillis()}.csv"
        val file = File(filesDir, fileName)

        val builder = StringBuilder()
        builder.append("time_ms,brightness,red,green,blue\n")

        samples.forEach { sample ->
            builder
                .append(sample.timeMs)
                .append(',')
                .append(sample.brightness.toCsvNumber())
                .append(',')
                .append(sample.red.toCsvNumber())
                .append(',')
                .append(sample.green.toCsvNumber())
                .append(',')
                .append(sample.blue.toCsvNumber())
                .append('\n')
        }

        file.writeText(builder.toString())
        return fileName
    }

    private fun Double.toCsvNumber(): String {
        return String.format(Locale.US, "%.6f", this)
    }
}
