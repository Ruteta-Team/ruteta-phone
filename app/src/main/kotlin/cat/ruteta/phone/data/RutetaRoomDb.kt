package cat.ruteta.phone.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Base de datos LOCAL del móvil (Room), archivo ruteta_room.db.
 *
 * Solo hace de cola: guarda las actividades mientras se graban y hasta que el
 * servidor confirma que las tiene. NO es la base de datos del proyecto: esa vive
 * en el servidor (SQL Server, la lleva Amos) y el móvil solo habla con ella a
 * través de la API. Los campos de aquí se adaptan al contrato que se acuerde con él.
 */
@Database(
    entities = [ActivityEntity::class, TrackPointEntity::class],
    version = 1,
    exportSchema = false
)
abstract class RutetaRoomDb : RoomDatabase() {
    abstract fun activityDao(): ActivityDao

    companion object {
        @Volatile private var instance: RutetaRoomDb? = null

        fun get(context: Context): RutetaRoomDb =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RutetaRoomDb::class.java,
                    "ruteta_room.db"
                ).build().also { instance = it }
            }
    }
}
