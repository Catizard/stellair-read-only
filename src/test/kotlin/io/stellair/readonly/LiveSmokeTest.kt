package io.stellair.readonly

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/**
 * Optional smoke tests against the live service.
 *
 * They are skipped unless `STELLAIR_LIVE_TEST=1` is set, so the default build stays
 * hermetic. The authenticated case additionally needs `STELLAIR_API_KEY`.
 */
@EnabledIfEnvironmentVariable(
    named = "STELLAIR_LIVE_TEST",
    matches = "1",
    disabledReason = "set STELLAIR_LIVE_TEST=1 to run live calls",
)
class LiveSmokeTest {

    private val hash = "24b84a5f70b67bb54b4da39bcead1e56"

    @Test
    fun `unauthenticated login reports false without failing`() {
        assertFalse(StellairClient(apiKey = null).login())
    }

    @Test
    fun `unauthenticated board is rejected as unauthorized`() {
        val failure = assertFailsWith<StellairUnauthorizedException> {
            StellairClient(apiKey = null).chartBoard(hash)
        }
        assertEquals(401, failure.statusCode)
    }

    @Test
    fun `authenticated board returns entries`() {
        val key = System.getenv("STELLAIR_API_KEY")
        assumeTrue(!key.isNullOrBlank(), "STELLAIR_API_KEY is not set")

        val board = StellairClient(apiKey = key).chartBoard(hash, limit = 5)

        assertFalse(board.isEmpty)
    }
}
