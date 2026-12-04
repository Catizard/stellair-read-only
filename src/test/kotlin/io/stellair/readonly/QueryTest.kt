package io.stellair.readonly

import io.stellair.readonly.internal.Query
import io.stellair.readonly.model.GhostMode
import kotlin.test.Test
import kotlin.test.assertEquals

class QueryTest {

    @Test
    fun `unreserved characters stay untouched`() {
        assertEquals("abc-Z_0.9~", Query.encode("abc-Z_0.9~"))
    }

    @Test
    fun `special characters are percent encoded with uppercase hex`() {
        assertEquals("a%20b%2Fc%25d%26e%3Df", Query.encode("a b/c%d&e=f"))
        assertEquals("%E3%81%82", Query.encode("あ"))
    }

    @Test
    fun `board query uses the reference parameter order`() {
        assertEquals(
            "hash=abc&limit=999&offset=0",
            Query.board("abc", 999, 0),
        )
        assertEquals(
            "hash=a%20b&limit=100&offset=200",
            Query.board("a b", 100, 200),
        )
    }

    @Test
    fun `ghost query always carries target player id and mode`() {
        assertEquals(
            "hash=abc&target_player_id=0&mode=target",
            Query.ghost("abc", 0, GhostMode.TARGET),
        )
        assertEquals(
            "hash=abc&target_player_id=23110&mode=top",
            Query.ghost("abc", 23110, GhostMode.TOP),
        )
        assertEquals(
            "hash=abc&target_player_id=1&mode=average",
            Query.ghost("abc", 1, GhostMode.AVERAGE),
        )
    }

    @Test
    fun `rival query is a single parameter`() {
        assertEquals("rival_id=42", Query.rival(42))
    }
}
