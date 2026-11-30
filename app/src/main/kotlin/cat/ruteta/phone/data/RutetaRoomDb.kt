package cat.ruteta.phone.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Base de datos LOCAL del móvil (Room), archivo ruteta_room.db.
 *
 * Solo hace de cola: guarda las actividades mientras se graban y hasta que el
 * servidor confirma que las tiene. NO es la base de datos del proyecto: esa vive
 * en el servidor (SQL Server, la lleva Amos) y el móvil solo habla con ella a
 * través de la API. Los campos de aquí se adaptan al contrato que se acuerde con él.
 */
@Database(
    entities = [ActivityEntity::class, TrackPointEntity::class, HeartRateSampleEntity::class],
    version = 2,
    exportSchema = false
)
abstract class RutetaRoomDb : RoomDatabase() {
    abstract fun activityDao(): ActivityDao

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE activities ADD COLUMN activeDurationMillis INTEGER")
                db.execSQL("ALTER TABLE activities ADD COLUMN activeDistanceMeters REAL")
                db.execSQL("ALTER TABLE track_points ADD COLUMN segmentIndex INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE heart_rate_samples (
                        activityId TEXT NOT NULL,
                        sampleIndex INTEGER NOT NULL,
                        time INTEGER NOT NULL,
                        bpm REAL NOT NULL,
                        PRIMARY KEY (activityId, sampleIndex),
                        FOREIGN KEY (activityId) REFERENCES activities(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile private var instance: RutetaRoomDb? = null

        fun get(context: Context): RutetaRoomDb =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RutetaRoomDb::class.java,
                    "ruteta_room.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
