package io.stellair.readonly

import io.stellair.readonly.auth.HmacSha256
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Signing vectors cross-checked against `openssl dgst -sha256 -hmac` and the
 * reference C++ implementation.
 */
class HmacSha256Test {

    private val key = "test-api-key"
    private val timestamp = 1700000000L
    private val boardQuery = "hash=24b84a5f70b67bb54b4da39bcead1e56&limit=999&offset=0"
    private val ghostQuery = "hash=24b84a5f70b67bb54b4da39bcead1e56&target_player_id=23110&mode=top"

    @Test
    fun `board query signature matches reference vector`() {
        assertEquals(
            "e63e30ceb76e06f9020efa17241fc7f9eb5a0fdfae7b8a7ad48389d86644570d",
            HmacSha256.sign(key, timestamp, boardQuery),
        )
    }

    @Test
    fun `empty payload signature keeps the trailing dot`() {
        assertEquals(
            "08c56ce60a4955b1aabc302e5db43bd593fe4eb25fc0e16c526d362edd8b55b5",
            HmacSha256.sign(key, timestamp, ""),
        )
    }

    @Test
    fun `ghost query signature matches reference vector`() {
        assertEquals(
            "6626122b684a20d37e126cd43197000b0f9f7ec20e249a537a35e96543dea4f5",
            HmacSha256.sign(key, timestamp, ghostQuery),
        )
    }

    @Test
    fun `score body signature matches reference vector`() {
        assertEquals(
            "ec9d51843619ef21d996e7c4075dbcb474c4a38354198475be86712a286d9901",
            HmacSha256.sign(key, timestamp, """{"isPB":true,"exscore":2345}"""),
        )
    }

    @Test
    fun `signature is lowercase hex of fixed length`() {
        val signature = HmacSha256.sign(key, timestamp, boardQuery)
        assertEquals(64, signature.length)
        assertTrue(signature.all { it in '0'..'9' || it in 'a'..'f' }, "not lowercase hex: $signature")
    }

    @Test
    fun `signature message is timestamp dot payload`() {
        assertEquals("1700000000.hash=abc", HmacSha256.signatureMessage(timestamp, "hash=abc"))
        assertEquals("1700000000.", HmacSha256.signatureMessage(timestamp, ""))
    }
}
