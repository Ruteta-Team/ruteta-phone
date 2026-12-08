package cat.ruteta.phone.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.room.Room
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.SyncStatus
import cat.ruteta.phone.data.WearActivityImporter
import cat.ruteta.phone.data.WearImportResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

class WearImportProbeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "cat.ruteta.debug.IMPORT_WEAR") return

        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val name = "wear-import-probe-${UUID.randomUUID()}.db"
            try {
                createVersionOneDatabase(appContext, name)
                val buildDatabase = {
                    Room.databaseBuilder(appContext, RutetaRoomDb::class.java, name)
                        .addMigrations(RutetaRoomDb.MIGRATION_1_2)
                        .build()
                }
                val payload = appContext.assets.open("wear-activity-v1.json").bufferedReader().use { it.readText() }
                val ack = withDatabase(buildDatabase()) { db ->
                    val legacy = checkNotNull(db.activityDao().getActivity("legacy"))
                    check(legacy.activeDurationMillis == null && legacy.activeDistanceMeters == null)
                    check(db.activityDao().getPoints("legacy").single().segmentIndex == 0)
                    (WearActivityImporter(db).importCompleted(payload) as WearImportResult.Accepted).acknowledgment
                }
                check(ack.schemaVersion == 1 && ack.activityId == "a83d3703-8cb0-4d27-89ba-3f3ad694ac50")

                withDatabase(buildDatabase()) { db ->
                    val dao = db.activityDao()
                    val importer = WearActivityImporter(db)
                    val activity = checkNotNull(dao.getActivity(ack.activityId))
                    check(activity.activeDurationMillis == 480_000L && activity.activeDistanceMeters == 1200.0)
                    dao.updateSync(ack.activityId, SyncStatus.SYNCED, 1, null, 1234L)
                    val synced = dao.getActivity(ack.activityId)
                    check(importer.importCompleted(payload) == WearImportResult.Accepted(ack))
                    check(importer.importCompleted(payload.replace("138.5", "139.5")) ==
                        WearImportResult.ConflictingActivity)
                    check(importer.importCompleted(payload.replace("41.001", "91.001")) ==
                        WearImportResult.InvalidPayload)
                    check(importer.importCompleted(payload.replace("\"schemaVersion\": 1", "\"schemaVersion\": 2")) ==
                        WearImportResult.UnsupportedVersion)
                    check(dao.getActivity(ack.activityId) == synced)
                    check(dao.getPoints(ack.activityId).map { it.segmentIndex } == listOf(0, 0, 1, 1))
                    check(dao.getHeartRateSamples(ack.activityId).map { it.bpm } == listOf(142.0, 138.5))
                }
                Log.i("RutetaWearImport", "PASS: Room migration, durable v1 receipt, 4 GPS points, 2 segments, 2 pulse samples, safe retry and rejection")
                WearReceiveChecks.verify(appContext)
            } catch (e: Exception) {
                Log.e("RutetaWearImport", "FAIL", e)
            } finally {
                appContext.deleteDatabase(name)
                pending.finish()
            }
        }
    }

    private suspend fun <T> withDatabase(db: RutetaRoomDb, block: suspend (RutetaRoomDb) -> T): T =
        try {
            block(db)
        } finally {
            db.close()
        }

    private fun createVersionOneDatabase(context: Context, name: String) {
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL(
                """CREATE TABLE activities (
                    id TEXT NOT NULL PRIMARY KEY, source TEXT NOT NULL, activityType TEXT,
                    startedAt INTEGER NOT NULL, endedAt INTEGER, syncStatus TEXT NOT NULL,
                    attempts INTEGER NOT NULL, lastError TEXT, updatedAt INTEGER NOT NULL
                )"""
            )
            db.execSQL("CREATE INDEX index_activities_syncStatus ON activities(syncStatus)")
            db.execSQL(
                """CREATE TABLE track_points (
                    activityId TEXT NOT NULL, seq INTEGER NOT NULL,
                    latitude REAL NOT NULL, longitude REAL NOT NULL, altitude REAL,
                    accuracy REAL, time INTEGER NOT NULL, PRIMARY KEY (activityId, seq),
                    FOREIGN KEY (activityId) REFERENCES activities(id) ON DELETE CASCADE
                )"""
            )
            db.execSQL("INSERT INTO activities VALUES ('legacy', 'PHONE', 'CAMINAR', 1, 3, 'SYNCED', 1, NULL, 4)")
            db.execSQL("INSERT INTO track_points VALUES ('legacy', 0, 41.0, 2.0, NULL, 8.0, 2)")
            db.version = 1
        }
    }
}
