package cat.ruteta.phone.wear

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.CharacterCodingException

internal enum class WearPayloadFailure { MISSING_ASSET, TOO_LARGE, INVALID_UTF8 }

internal class WearPayloadException(val reason: WearPayloadFailure) : IllegalArgumentException(reason.name)

/** Lectura limitada en bytes: no carrega un Asset sencer abans de comprovar-ne la mida. */
internal object WearPayloadReader {
    fun read(input: InputStream, maxBytes: Int = WearTransferProtocol.MAX_PAYLOAD_BYTES): String {
        require(maxBytes > 0 && maxBytes < Int.MAX_VALUE)
        val output = ByteArrayOutputStream(minOf(maxBytes, DEFAULT_BUFFER_SIZE))
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            // Com a màxim es llegeix un byte addicional per detectar que s'ha superat el límit.
            val count = input.read(buffer, 0, minOf(buffer.size, maxBytes - output.size() + 1))
            if (count == -1) break
            if (count > maxBytes - output.size()) throw WearPayloadException(WearPayloadFailure.TOO_LARGE)
            output.write(buffer, 0, count)
        }
        return try {
            output.toByteArray().decodeToString(throwOnInvalidSequence = true)
        } catch (_: CharacterCodingException) {
            throw WearPayloadException(WearPayloadFailure.INVALID_UTF8)
        }
    }
}
