package cat.ruteta.phone.wear

import cat.ruteta.phone.data.WearAcknowledgment
import cat.ruteta.phone.data.WearImportResult
import java.io.InputStream

/**
 * Coordina validació, persistència i confirmació. Les dependències injectades permeten
 * provar errors i reintents sense dependre de Play Services ni de la base real.
 */
internal class WearActivityReceiver(
    private val importCompleted: suspend (payload: String, expectedId: String) -> WearImportResult,
    private val publishAcknowledgment: suspend (WearAcknowledgment) -> Unit
) {
    /** Cal executar-lo fora del fil principal. El propietari del flux és qui l'ha de tancar. */
    suspend fun receive(activityId: String, input: InputStream): WearImportResult {
        val result = importCompleted(WearPayloadReader.read(input), activityId)
        // Accepted només arriba després del commit de Room, també en un reenviament idèntic.
        if (result is WearImportResult.Accepted) publishAcknowledgment(result.acknowledgment)
        return result
    }
}
