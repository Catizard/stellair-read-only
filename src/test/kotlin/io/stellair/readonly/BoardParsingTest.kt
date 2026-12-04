package io.stellair.readonly

import io.stellair.readonly.internal.Parsers
import io.stellair.readonly.model.Lamp
import kotlin.test.*

class BoardParsingTest {

    private val hash = "24b84a5f70b67bb54b4da39bcead1e56"

    @Test
    fun `parses snake case payload`() {
        val board = Parsers.parseBoard(
            """
            {
              "rank": 7,
              "player_count": 275,
              "total_playcount": 1177,
              "clear_distribution": [0, 13, 40, 15, 182, 25],
              "entries": [
                {
                  "rank": 1, "player_id": 70821, "display_name": "RAY",
                  "exscore": 2540, "notes": 1277, "clear_type": 5,
                  "pgreat": 1263, "great": 14, "good": 0, "bad": 0, "poor": 1,
                  "maxcombo": 1277, "minbp": 1, "playcount": 100,
                  "option_packed": 5432, "keymode": 14
                }
              ],
              "fetched_at": 1700000000
            }
            """.trimIndent(),
            hash,
        )

        assertEquals(hash, board.hash)
        assertEquals(7, board.myRank)
        assertEquals(275, board.playerCount)
        assertEquals(1177, board.totalPlaycount)
        assertEquals(25, board.clearDistribution.fullCombo)
        assertEquals(182, board.clearDistribution.hard)
        assertEquals(13, board.clearDistribution.fail)
        assertEquals(275, board.clearDistribution.total)
        assertEquals(1700000000L, board.fetchedAt?.epochSecond)
        assertNull(board.myPlayerId)

        val entry = board.entries.single()
        assertEquals(1, entry.rank)
        assertEquals(70821, entry.playerId)
        assertEquals("RAY", entry.displayName)
        assertEquals(2540, entry.exscore)
        assertEquals(1277, entry.notes)
        assertEquals(Lamp.FULL_COMBO, entry.lamp)
        assertEquals(1263, entry.pg)
        assertEquals(14, entry.gr)
        assertEquals(1, entry.pr)
        assertEquals(1277, entry.maxCombo)
        assertEquals(1, entry.minBp)
        assertEquals(100, entry.playCount)
        assertEquals(5432, entry.option.raw)
        assertEquals(14, entry.keyMode)
    }

    @Test
    fun `parses camel case aliases`() {
        val board = Parsers.parseBoard(
            """
            {
              "myRank": 3,
              "myPlayerId": 42,
              "playerCount": 10,
              "totalPlaycount": 99,
              "clear_distribution": [1, 2, 3, 4, 5, 6],
              "entries": [
                { "rank": 1, "playerId": 1, "displayName": "A", "clearType": 4 }
              ]
            }
            """.trimIndent(),
            hash,
        )

        assertEquals(3, board.myRank)
        assertEquals(42, board.myPlayerId)
        assertEquals(10, board.playerCount)
        assertEquals(99, board.totalPlaycount)
        assertEquals(Lamp.HARD, board.entries.single().lamp)
        assertEquals("A", board.entries.single().displayName)
    }

    @Test
    fun `my rank falls back to rank`() {
        val board = Parsers.parseBoard("""{"rank": 12, "entries": []}""", hash)
        assertEquals(12, board.myRank)
        assertTrue(board.isEmpty)
    }

    @Test
    fun `zero rank is reported as null`() {
        val board = Parsers.parseBoard("""{"my_rank": 0, "entries": []}""", hash)
        assertNull(board.myRank)
    }

    @Test
    fun `missing fields degrade to defaults`() {
        val board = Parsers.parseBoard("""{}""", hash)
        assertEquals(0, board.playerCount)
        assertNull(board.myRank)
        assertNull(board.fetchedAt)
        assertEquals(0, board.clearDistribution.total)
        assertTrue(board.isEmpty)
    }

    @Test
    fun `lamp string is accepted when clear type is absent`() {
        val board = Parsers.parseBoard(
            """{"entries": [{"rank": 1, "lamp": "FULL COMBO"}]}""",
            hash,
        )
        assertEquals(Lamp.FULL_COMBO, board.entries.single().lamp)
    }

    @Test
    fun `non object entries are skipped`() {
        val board = Parsers.parseBoard("""{"entries": [1, "x", null, {"rank": 2}]}""", hash)
        assertEquals(1, board.entries.size)
        assertEquals(2, board.entries.single().rank)
    }

    @Test
    fun `invalid json raises a decoding error`() {
        assertFailsWith<StellairDecodingException> { Parsers.parseBoard("not json", hash) }
        assertFailsWith<StellairDecodingException> { Parsers.parseBoard("[]", hash) }
    }
}
