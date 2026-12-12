package cat.ruteta.phone.data.activities

/** Lists activities belonging to the authenticated session, newest first. */
interface ProfileActivityRepository {
    suspend fun getActivities(): List<RemoteActivitySummary>
}
