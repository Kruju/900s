package app.ninehundreds.data

import app.ninehundreds.session.Session
import app.ninehundreds.session.SessionLogic
import kotlinx.coroutines.flow.Flow
import java.time.ZoneId
import java.util.UUID

class EntryRepository(db: AppDatabase) {
    private val entryDao = db.entryDao()
    private val projectDao = db.projectDao()

    fun observeEntries(): Flow<List<EntryRow>> = entryDao.observeAll()
    fun observeProjects(): Flow<List<ProjectEntity>> = projectDao.observeAll()
    suspend fun allEntries(): List<EntryRow> = entryDao.getAll()

    /** Finds a project by name (case-insensitive) or creates it. Blank = no project. */
    suspend fun projectIdFor(name: String?): String? {
        val clean = name?.trim().orEmpty()
        if (clean.isEmpty()) return null
        projectDao.findByName(clean)?.let { return it.id }
        projectDao.insert(
            ProjectEntity(
                id = UUID.randomUUID().toString(),
                name = clean,
                colorIndex = projectDao.count() % PROJECT_COLOR_COUNT,
                createdAt = System.currentTimeMillis(),
            ),
        )
        return projectDao.findByName(clean)?.id
    }

    /** Logs a finished (or paused) session as one entry. */
    suspend fun logSession(s: Session, now: Long, name: String, projectName: String?): EntryEntity {
        val entry = EntryEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            projectId = projectIdFor(projectName),
            startedAt = s.startedAt,
            endedAt = SessionLogic.loggedEndAt(s, now),
            durationSeconds = SessionLogic.loggedSeconds(s, now),
            blocks = s.blocks,
            zoneId = ZoneId.systemDefault().id,
            createdAt = now,
            updatedAt = now,
        )
        entryDao.upsert(entry)
        return entry
    }

    /** Time added by hand ("I forgot to start the timer"): ends now. */
    suspend fun addManual(name: String, projectName: String?, minutes: Int, now: Long): EntryEntity {
        val seconds = minutes.coerceAtLeast(1) * 60L
        val entry = EntryEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            projectId = projectIdFor(projectName),
            startedAt = now - seconds * 1000L,
            endedAt = now,
            durationSeconds = seconds,
            blocks = 1,
            zoneId = ZoneId.systemDefault().id,
            createdAt = now,
            updatedAt = now,
        )
        entryDao.upsert(entry)
        return entry
    }

    suspend fun update(id: String, name: String, projectName: String?, minutes: Int) {
        val old = entryDao.get(id) ?: return
        val unchangedMinutes = (old.durationSeconds + 30) / 60 == minutes.toLong()
        entryDao.upsert(
            old.copy(
                name = name.trim(),
                projectId = projectIdFor(projectName),
                durationSeconds = if (unchangedMinutes) old.durationSeconds else minutes.coerceAtLeast(1) * 60L,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    /** Returns the deleted entry so it can be restored (Undo). */
    suspend fun delete(id: String): EntryEntity? {
        val old = entryDao.get(id)
        entryDao.delete(id)
        return old
    }

    suspend fun restore(entry: EntryEntity) = entryDao.upsert(entry)
}
