package cat.ruteta.phone.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
abstract class SavedRouteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertRoute(route: SavedRouteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertRoutes(routes: List<SavedRouteEntity>)

    @Query("SELECT * FROM saved_routes WHERE id = :id")
    abstract suspend fun getRoute(id: String): SavedRouteEntity?

    @Query("SELECT * FROM saved_routes ORDER BY updatedAt DESC")
    abstract fun observeAllRoutes(): Flow<List<SavedRouteEntity>>

    @Query("SELECT * FROM saved_routes ORDER BY updatedAt DESC")
    abstract suspend fun getAllRoutes(): List<SavedRouteEntity>

    @Query("DELETE FROM saved_routes WHERE id = :id")
    abstract suspend fun deleteRoute(id: String)

    @Query("UPDATE saved_routes SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    abstract suspend fun updateRouteTitle(id: String, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE saved_routes SET isPublic = :isPublic, updatedAt = :updatedAt WHERE id = :id")
    abstract suspend fun updateRoutePublicStatus(id: String, isPublic: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM saved_routes")
    abstract suspend fun deleteAllRoutes()
}
