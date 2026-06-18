package com.example.camerappg.storage

import com.example.camerappg.model.PpgSample
import com.example.camerappg.model.RecordingPhase
import com.example.camerappg.model.SignalChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CsvPpgStorageTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun save_writesHeaderAndRows() {
        val storage = CsvPpgStorage(temporaryFolder.root)
        val fileName = storage.save(
            samples = listOf(
                PpgSample(timeMs = 0L, brightness = 123.4, red = 110.0, green = 90.0, blue = 80.0),
                PpgSample(timeMs = 33L, brightness = 124.1, red = 111.0, green = 91.0, blue = 81.0)
            ),
            sessionId = "session-1",
            recordingPhase = RecordingPhase.Baseline,
            signalChannel = SignalChannel.Red,
            startedAtEpochMs = 123456789L
        )

        val file = temporaryFolder.root.resolve(fileName)
        val lines = file.readLines()

        assertEquals("ppg_123456789.csv", fileName)
        assertTrue(file.exists())
        assertEquals(
            "session_id,phase,time_ms,brightness,red,green,blue,selected_channel,selected_value",
            lines[0]
        )
        assertEquals("session-1,baseline,0,123.400000,110.000000,90.000000,80.000000,red,110.000000", lines[1])
        assertEquals("session-1,baseline,33,124.100000,111.000000,91.000000,81.000000,red,111.000000", lines[2])
    }
}
