package app.ninehundreds.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/*
 * The app's "backend": a SQLite database on the phone.
 * RULE: never use fallbackToDestructiveMigration. To change the schema, bump `version`
 * and add an explicit Migration, or the owner's history is wiped on update.
 */

const val PROJECT_COLOR_COUNT = 8

@Entity(tableName = "projects", indices = [Index(value = ["name"], unique = true)])
data class ProjectEntity(
    @PrimaryKey val id: String,
    /** Case-insensitive, so "Coding" and "coding" are the same project. */
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    /** Index into the pastel project palette (ui/theme/Theme.kt). */
    val colorIndex: Int,
    val createdAt: Long,
)

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("projectId"), Index("startedAt")],
)
data class EntryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val projectId: String?,
    val startedAt: Long,
    val endedAt: Long,
    /** Seconds, not minutes: no rounding, and the app is called 900s. */
    val durationSeconds: Long,
    val blocks: Int,
    /** Time zone when logged, so dates in the CSV stay right after travel. */
    val zoneId: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/** An entry joined with its project, for lists, totals and CSV. */
data class EntryRow(
    val id: String,
    val name: String,
    val projectId: String?,
    val projectName: String?,
    val projectColor: Int?,
    val startedAt: Long,
    val endedAt: Long,
    val durationSeconds: Long,
    val blocks: Int,
    val zoneId: String,
)

private const val ENTRY_ROW_QUERY = """
    SELECT e.id AS id, e.name AS name, e.projectId AS projectId, p.name AS projectName,
           p.colorIndex AS projectColor, e.startedAt AS startedAt, e.endedAt AS endedAt,
           e.durationSeconds AS durationSeconds, e.blocks AS blocks, e.zoneId AS zoneId
    FROM entries e LEFT JOIN projects p ON p.id = e.projectId
    ORDER BY e.startedAt DESC
"""

@Dao
interface EntryDao {
    @Query(ENTRY_ROW_QUERY)
    fun observeAll(): Flow<List<EntryRow>>

    @Query(ENTRY_ROW_QUERY)
    suspend fun getAll(): List<EntryRow>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun get(id: String): EntryEntity?

    @Upsert
    suspend fun upsert(entry: EntryEntity)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY name")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): ProjectEntity?

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(project: ProjectEntity)
}

@Database(entities = [EntryEntity::class, ProjectEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun projectDao(): ProjectDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "900s.db").build()
    }
}
