package io.stellair.readonly

import io.stellair.readonly.auth.HmacSha256
import io.stellair.readonly.model.GhostMode
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.*

class ClientBehaviorTest {

    private val key = "test-api-key"
    private val hash = "24b84a5f70b67bb54b4da39bcead1e56"
    private val fixedClock = Clock.fixed(Instant.ofEpochSecond(1700000000), ZoneOffset.UTC)

    private fun config(
        apiKey: String? = key,
        maxAttempts: Int = 1,
    ) = StellairConfig(
        apiKey = apiKey,
        clock = fixedClock,
        maxAttempts = maxAttempts,
        initialBackoff = Duration.ofMillis(1),
    )

    @Test
    fun `login sends signed request with reference headers`() {
        val transport = FakeTransport { jsonResponse("""{"logged_in":true}""") }
        val client = StellairClient(config(), transport)

        assertTrue(client.login())

        val request = transport.requests.single()
        assertEquals("GET", request.method)
        assertEquals("https://ir.stellabms.xyz/api/ir/login", request.url.toString())
        assertEquals("", request.url.rawQuery ?: "")
        assertEquals(key, request.headers["x-api-key"])
        assertEquals("1700000000", request.headers["x-timestamp"])
        // Vector B: HMAC over "1700000000." with key "test-api-key".
        assertEquals(
            "08c56ce60a4955b1aabc302e5db43bd593fe4eb25fc0e16c526d362edd8b55b5",
            request.headers["x-signature"],
        )
        assertEquals("application/json", request.headers["Content-Type"])
        assertTrue(
            request.headers["User-Agent"]!!.endsWith("STELLAVERSE_IR_1.0.0"),
            request.headers["User-Agent"]!!,
        )
    }

    @Test
    fun `replay signs the exact query string that is sent`() {
        val transport = FakeTransport { jsonResponse("""{"ghost_data":"abc"}""") }
        val client = StellairClient(config(), transport)

        client.replay(hash, GhostMode.TOP, 23110)

        val request = transport.requests.single()
        val query = "hash=$hash&target_player_id=23110&mode=top"
        assertEquals(query, request.url.rawQuery)
        assertEquals("/api/chart/ghost", request.url.path)
        assertEquals(
            HmacSha256.sign(key, 1700000000L, query),
            request.headers["x-signature"],
        )
        assertEquals(
            "6626122b684a20d37e126cd43197000b0f9f7ec20e249a537a35e96543dea4f5",
            request.headers["x-signature"],
        )
    }

    @Test
    fun `board auto selects chart and course endpoints`() {
        val transport = FakeTransport { jsonResponse("""{"entries":[]}""") }
        val client = StellairClient(config(), transport)

        client.board("a".repeat(32))
        client.board("b".repeat(64))

        assertEquals("/api/chart/board", transport.requests[0].url.path)
        assertEquals("/api/course/board", transport.requests[1].url.path)
        assertEquals("hash=${"a".repeat(32)}&limit=999&offset=0", transport.requests[0].url.rawQuery)
    }

    @Test
    fun `explicit board kind wins over the hash heuristic`() {
        val transport = FakeTransport { jsonResponse("""{"entries":[]}""") }
        val client = StellairClient(config(), transport)

        client.courseBoard("a".repeat(32))
        client.chartBoard("b".repeat(64))

        assertEquals("/api/course/board", transport.requests[0].url.path)
        assertEquals("/api/chart/board", transport.requests[1].url.path)
    }

    @Test
    fun `missing key means no auth headers and a clear 401`() {
        val transport = FakeTransport {
            jsonResponse("""{"error":"unauthorized","message":"missing or invalid authentication headers"}""", 401)
        }
        val client = StellairClient(config(apiKey = null), transport)

        assertFalse(client.hasApiKey)
        val failure = assertFailsWith<StellairUnauthorizedException> { client.login() }

        assertNull(transport.requests.single().headers["x-api-key"])
        assertTrue(failure.message!!.contains("no API key configured"), failure.message)
        assertEquals(1, transport.requests.size, "401 must not be retried")
    }

    @Test
    fun `outdated client 403 is reported as such`() {
        val transport = FakeTransport {
            jsonResponse("""{"error":"forbidden","message":"outdated or unsupported IR client"}""", 403)
        }
        val client = StellairClient(config(), transport)

        val failure = assertFailsWith<StellairForbiddenException> { client.login() }

        assertTrue(failure.outdatedClient)
        assertTrue(failure.message!!.contains("clientVersion"), failure.message)
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun `not found is not retried`() {
        val transport = FakeTransport {
            jsonResponse("""{"error":"not_found","message":"no such chart"}""", 404)
        }
        val client = StellairClient(config(maxAttempts = 4), transport)

        assertFailsWith<StellairNotFoundException> { client.board(hash) }
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun `server errors are retried until success`() {
        val transport = flakyTransport(failures = 2, body = """{"logged_in":true}""")
        val client = StellairClient(config(maxAttempts = 4), transport)

        assertTrue(client.login())
        assertEquals(3, transport.requests.size)
    }

    @Test
    fun `retries stop after max attempts`() {
        val transport = FakeTransport {
            jsonResponse("""{"error":"boom","message":"down"}""", 503)
        }
        val client = StellairClient(config(maxAttempts = 3), transport)

        val failure = assertFailsWith<StellairHttpException> { client.login() }

        assertEquals(503, failure.statusCode)
        assertEquals(3, transport.requests.size)
    }

    @Test
    fun `transport failures are retried`() {
        var calls = 0
        val transport = FakeTransport {
            calls += 1
            if (calls == 1) throw StellairTransportException("connection reset")
            jsonResponse("""{"logged_in":true}""")
        }
        val client = StellairClient(config(maxAttempts = 2), transport)

        assertTrue(client.login())
        assertEquals(2, transport.requests.size)
    }

    @Test
    fun `rate limiting is retried`() {
        val transport = flakyTransport(failures = 1, body = """{"logged_in":true}""", status = 429)
        val client = StellairClient(config(maxAttempts = 2), transport)

        assertTrue(client.login())
        assertEquals(2, transport.requests.size)
    }

    @Test
    fun `login reports false for an unknown key`() {
        val transport = FakeTransport { jsonResponse("""{"logged_in":false}""") }
        val client = StellairClient(config(), transport)

        assertFalse(client.login())
    }

    @Test
    fun `arguments are validated before any request`() {
        val transport = FakeTransport { jsonResponse("{}") }
        val client = StellairClient(config(), transport)

        assertFailsWith<IllegalArgumentException> { client.board("") }
        assertFailsWith<IllegalArgumentException> { client.board(hash, limit = 0) }
        assertFailsWith<IllegalArgumentException> { client.board(hash, limit = 1000) }
        assertFailsWith<IllegalArgumentException> { client.board(hash, offset = -1) }
        assertFailsWith<IllegalArgumentException> { client.replay(hash, targetPlayerId = -1) }
        assertFailsWith<IllegalArgumentException> { client.rivalScores(0) }
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun `config rejects keys that can never work`() {
        assertFailsWith<IllegalArgumentException> { StellairConfig(apiKey = "a".repeat(33)) }
        assertFailsWith<IllegalArgumentException> { StellairConfig(apiKey = "test-api-key\n") }
        assertFailsWith<IllegalArgumentException> { StellairConfig(apiKey = "\uFEFFtest-api-key") }
        assertFailsWith<IllegalArgumentException> { StellairConfig(maxAttempts = 0) }
    }
}
