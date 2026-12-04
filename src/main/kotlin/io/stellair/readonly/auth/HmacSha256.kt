package io.stellair.readonly.auth

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * HMAC-SHA256 request signing used by the STELLAVERSE IR API.
 *
 * The signed message is `timestamp + "." + payload`, where `payload` is:
 *
 *  - for `GET` requests: the raw query string exactly as sent, without the leading
 *    `?` (an empty string for endpoints without query parameters), and
 *  - for `POST` requests: the raw request body.
 *
 * Because the message covers the exact bytes that are sent, callers must not
 * re-encode or reorder the query string between signing and sending.
 */
object HmacSha256 {

    private const val ALGORITHM = "HmacSHA256"
    private val HEX = "0123456789abcdef".toCharArray()

    /** Builds the message that is actually signed. */
    @JvmStatic
    fun signatureMessage(timestampSeconds: Long, payload: String): String =
        "$timestampSeconds.$payload"

    /**
     * Returns the lowercase hex HMAC-SHA256 of [payload] (already the full signed
     * message, i.e. the output of [signatureMessage]) keyed with [apiKey].
     */
    @JvmStatic
    fun signHex(apiKey: String, payload: String): String {
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(apiKey.toByteArray(Charsets.UTF_8), ALGORITHM))
        val digest = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
        val out = CharArray(digest.size * 2)
        for (i in digest.indices) {
            val value = digest[i].toInt() and 0xFF
            out[i * 2] = HEX[value ushr 4]
            out[i * 2 + 1] = HEX[value and 0x0F]
        }
        return String(out)
    }

    /** Convenience overload: signs `timestamp + "." + payload`. */
    @JvmStatic
    fun sign(apiKey: String, timestampSeconds: Long, payload: String): String =
        signHex(apiKey, signatureMessage(timestampSeconds, payload))
}
