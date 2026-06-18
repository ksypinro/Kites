package com.example.camerappg.storage

import android.content.Context
import com.example.camerappg.model.PpgSession
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class PpgSessionStore(
    private val filesDir: File,
    private val json: Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }
) {
    constructor(context: Context) : this(context.filesDir)

    private val indexFile = File(filesDir, INDEX_FILE_NAME)

    fun loadSessions(): List<PpgSession> {
        if (!indexFile.exists()) return emptyList()

        return runCatching {
            json.decodeFromString(PpgSessionIndex.serializer(), indexFile.readText()).sessions
                .sortedByDescending { session -> session.startedAtEpochMs }
        }.getOrDefault(emptyList())
    }

    fun findSession(sessionId: String): PpgSession? {
        return loadSessions().firstOrNull { session -> session.id == sessionId }
    }

    fun upsert(session: PpgSession): List<PpgSession> {
        val sessions = loadSessions()
            .filterNot { existing -> existing.id == session.id }
            .plus(session)
            .sortedByDescending { existing -> existing.startedAtEpochMs }

        writeSessions(sessions)
        return sessions
    }

    fun delete(sessionId: String, csvStorage: CsvPpgStorage): List<PpgSession> {
        val sessions = loadSessions()
        val removed = sessions.firstOrNull { session -> session.id == sessionId }
        val remaining = sessions.filterNot { session -> session.id == sessionId }

        if (removed != null) {
            csvStorage.delete(removed.csvFileName)
        }

        writeSessions(remaining)
        return remaining
    }

    private fun writeSessions(sessions: List<PpgSession>) {
        if (!filesDir.exists()) {
            filesDir.mkdirs()
        }

        indexFile.writeText(
            json.encodeToString(
                PpgSessionIndex.serializer(),
                PpgSessionIndex(sessions = sessions)
            )
        )
    }

    @Serializable
    private data class PpgSessionIndex(
        val sessions: List<PpgSession> = emptyList()
    )

    private companion object {
        const val INDEX_FILE_NAME = "sessions_index.json"
    }
}
