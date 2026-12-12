package cat.ruteta.phone.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
// Cola local de waypoints pendientes de subir (tabla nueva de esta versión).
import cat.ruteta.phone.data.waypoints.PendingWaypointDao
import cat.ruteta.phone.data.waypoints.PendingWaypointEntity

/**
 * Base de datos LOCAL del móvil (Room), archivo ruteta_room.db.
 *
 * Solo hace de cola: guarda las actividades mientras se graban y hasta que el
 * servidor confirma que las tiene. NO es la base de datos del proyecto: esa vive
 * en el servidor (SQL Server, la lleva Amos) y el móvil solo habla con ella a
 * través de la API. Los campos de aquí se adaptan al contrato que se acuerde con él.
 */
@Database(
    entities = [
        ActivityEntity::class,
        TrackPointEntity::class,
        HeartRateSampleEntity::class,
        SavedRouteEntity::class,
        PendingWaypointEntity::class,
        cat.ruteta.phone.data.routing.PendingRouteEntity::class,
    ],
    version = 6,
    exportSchema = false
)
abstract class RutetaRoomDb : RoomDatabase() {
    abstract fun activityDao(): ActivityDao
    abstract fun savedRouteDao(): SavedRouteDao

    /** Cola de waypoints marcados durante la grabación y pendientes de subir. */
    abstract fun pendingWaypointDao(): PendingWaypointDao
    abstract fun pendingRouteDao(): cat.ruteta.phone.data.routing.PendingRouteDao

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

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_routes` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT,
                        `distanceMeters` REAL NOT NULL,
                        `ascentMeters` REAL NOT NULL,
                        `estimatedDurationSeconds` INTEGER NOT NULL,
                        `difficulty` TEXT NOT NULL,
                        `profile` TEXT NOT NULL,
                        `geoJsonGeometry` TEXT NOT NULL,
                        `elevationProfileJson` TEXT,
                        `waypointsJson` TEXT,
                        `isDownloadedOffline` INTEGER NOT NULL DEFAULT 1,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        /** Versión 4: cola de waypoints marcados durante la grabación (pending_waypoints). */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_waypoints` (
                        `clientId` TEXT NOT NULL,
                        `activityId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `photoPath` TEXT,
                        `photoClientId` TEXT,
                        `remotePoiId` INTEGER,
                        `attempts` INTEGER NOT NULL,
                        `lastError` TEXT,
                        PRIMARY KEY(`clientId`),
                        FOREIGN KEY(`activityId`) REFERENCES `activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_waypoints_activityId` ON `pending_waypoints` (`activityId`)")
            }
        }

        /** Versión 5: en saved_routes, si la ruta es pública (isPublic) y si es del usuario (isMine). */
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `saved_routes` ADD COLUMN `isPublic` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `saved_routes` ADD COLUMN `isMine` INTEGER NOT NULL DEFAULT 1")
            }
        }

        /** Versión 6: cola de rutas convertidas desde una actividad (pending_routes). */
        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_routes` (
                        `clientId` TEXT NOT NULL,
                        `localRouteId` TEXT NOT NULL,
                        `requestJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `lastError` TEXT,
                        `failed` INTEGER NOT NULL,
                        PRIMARY KEY(`clientId`)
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
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration()
                    // Si se instala encima una versión más antigua de la app (por ejemplo, al
                    // cambiar a una rama sin la tabla de waypoints), Room no sabe bajar de versión
                    // y la app se cerraría. Así borra la base local y la vuelve a crear: solo se
                    // pierde lo que aún no se había subido al servidor.
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build().also { instance = it }
            }
    }
}
