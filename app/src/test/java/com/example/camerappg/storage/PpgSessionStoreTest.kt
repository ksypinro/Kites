package com.example.camerappg.storage

import com.example.camerappg.model.PpgSession
import com.example.camerappg.model.RecordingMode
import com.example.camerappg.model.RecordingPhase
import com.example.camerappg.model.SignalChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PpgSessionStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun upsert_writesAndLoadsNewestFirst() {
        val store = PpgSessionStore(temporaryFolder.root)
        val older = session(
            id = "older",
            startedAtEpochMs = 100L,
            csvFileName = "ppg_100.csv"
        )
        val newer = session(
            id = "newer",
            startedAtEpochMs = 200L,
            csvFileName = "ppg_200.csv"
        )

        store.upsert(older)
        store.upsert(newer)

        val sessions = store.loadSessions()
        assertEquals(listOf("newer", "older"), sessions.map { it.id })
        assertTrue(temporaryFolder.root.resolve("sessions_index.json").exists())
    }

    @Test
    fun delete_removesSessionAndCsvFile() {
        val csvStorage = CsvPpgStorage(temporaryFolder.root)
        val store = PpgSessionStore(temporaryFolder.root)
        val csvFile = temporaryFolder.root.resolve("ppg_100.csv")
        csvFile.writeText("time_ms\n")
        store.upsert(
            session(
                id = "session-1",
                startedAtEpochMs = 100L,
                csvFileName = csvFile.name
            )
        )

        val sessions = store.delete(
            sessionId = "session-1",
            csvStorage = csvStorage
        )

        assertTrue(sessions.isEmpty())
        assertFalse(csvFile.exists())
    }

    private fun session(
        id: String,
        startedAtEpochMs: Long,
        csvFileName: String
    ): PpgSession {
        return PpgSession(
            id = id,
            startedAtEpochMs = startedAtEpochMs,
            durationMs = 30_000L,
            sampleCount = 900,
            heartRateBpm = 72.0,
            qualityScore = 0.82,
            qualityLabel = "Good",
            peakCount = 36,
            csvFileName = csvFileName,
            recordingMode = RecordingMode.TimedThirtySeconds,
            recordingPhase = RecordingPhase.Baseline,
            signalChannel = SignalChannel.Brightness
        )
    }
}
