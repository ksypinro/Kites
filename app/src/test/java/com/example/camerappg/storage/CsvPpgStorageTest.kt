package com.example.camerappg.storage

import com.example.camerappg.model.PpgSample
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
            listOf(
                PpgSample(timeMs = 0L, brightness = 123.4),
                PpgSample(timeMs = 33L, brightness = 124.1)
            )
        )

        val file = temporaryFolder.root.resolve(fileName)
        val lines = file.readLines()

        assertTrue(fileName.startsWith("ppg_"))
        assertTrue(fileName.endsWith(".csv"))
        assertTrue(file.exists())
        assertEquals("time_ms,brightness,red,green,blue", lines[0])
        assertEquals("0,123.400000,0.000000,0.000000,0.000000", lines[1])
        assertEquals("33,124.100000,0.000000,0.000000,0.000000", lines[2])
    }
}

