package io.stellair.readonly.internal

import io.stellair.readonly.model.GhostMode

/**
 * Builds the query strings that are both sent and signed.
 *
 * The parameter order is part of the signature, so it is fixed here and never
 * reconstructed elsewhere.
 */
internal object Query {

    private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.~"
    private val HEX = "0123456789ABCDEF".toCharArray()

    /** Percent-encodes everything except RFC 3986 unreserved characters, using uppercase hex. */
    internal fun encode(value: String): String = buildString(value.length * 3) {
        for (byte in value.toByteArray(Charsets.UTF_8)) {
            val code = byte.toInt() and 0xFF
            if (code < 0x80 && UNRESERVED.indexOf(code.toChar()) >= 0) {
                append(code.toChar())
            } else {
                append('%')
                append(HEX[code ushr 4])
                append(HEX[code and 0x0F])
            }
        }
    }

    internal fun board(hash: String, limit: Int, offset: Int): String =
        "hash=${encode(hash)}&limit=$limit&offset=$offset"

    internal fun ghost(hash: String, targetPlayerId: Int, mode: GhostMode): String =
        "hash=${encode(hash)}&target_player_id=$targetPlayerId&mode=${mode.wireValue}"

    internal fun rival(rivalId: Int): String = "rival_id=$rivalId"
}
