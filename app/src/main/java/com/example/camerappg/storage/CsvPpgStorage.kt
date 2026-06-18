package com.example.camerappg.storage

import android.content.Context
import com.example.camerappg.model.PpgSample
import com.example.camerappg.model.RecordingPhase
import com.example.camerappg.model.SignalChannel
import java.io.File
import java.util.Locale

class CsvPpgStorage(
    private val filesDir: File
) {
    constructor(context: Context) : this(context.filesDir)

    fun save(
        samples: List<PpgSample>,
        sessionId: String = "legacy",
        recordingPhase: RecordingPhase = RecordingPhase.Unlabeled,
        signalChannel: SignalChannel = SignalChannel.Brightness,
        startedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val fileName = "ppg_$startedAtEpochMs.csv"
        val file = File(filesDir, fileName)

        val builder = StringBuilder()
        builder.append("session_id,phase,time_ms,brightness,red,green,blue,selected_channel,selected_value\n")

        samples.forEach { sample ->
            builder
                .append(sessionId.csvEscape())
                .append(',')
                .append(recordingPhase.csvValue.csvEscape())
                .append(',')
                .append(sample.timeMs)
                .append(',')
                .append(sample.brightness.toCsvNumber())
                .append(',')
                .append(sample.red.toCsvNumber())
                .append(',')
                .append(sample.green.toCsvNumber())
                .append(',')
                .append(sample.blue.toCsvNumber())
                .append(',')
                .append(signalChannel.csvValue.csvEscape())
                .append(',')
                .append(signalChannel.valueFrom(sample).toCsvNumber())
                .append('\n')
        }

        file.writeText(builder.toString())
        return fileName
    }

    fun fileFor(fileName: String): File {
        return File(filesDir, fileName)
    }

    fun delete(fileName: String): Boolean {
        val file = fileFor(fileName)
        return !file.exists() || file.delete()
    }

    private fun Double.toCsvNumber(): String {
        return String.format(Locale.US, "%.6f", this)
    }

    private fun String.csvEscape(): String {
        if (none { character -> character == ',' || character == '"' || character == '\n' || character == '\r' }) {
            return this
        }

        return buildString {
            append('"')
            this@csvEscape.forEach { character ->
                if (character == '"') append("\"\"") else append(character)
            }
            append('"')
        }
    }
}
