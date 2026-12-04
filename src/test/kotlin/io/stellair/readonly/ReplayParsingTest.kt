package io.stellair.readonly

import io.stellair.readonly.internal.Parsers
import io.stellair.readonly.model.Gauge
import io.stellair.readonly.model.RandomOption
import kotlin.test.*

class ReplayParsingTest {

    @Test
    fun `parses ghost payload`() {
        val replay = Parsers.parseReplay(
            """
            {
              "display_name": "RAY",
              "ghost_data": "E@3ZZ....",
              "option_packed": 5432,
              "random_seed": 1234,
              "average_exscore": 2100
            }
            """.trimIndent(),
        )

        assertEquals("RAY", replay.displayName)
        assertEquals("E@3ZZ....", replay.ghostData)
        assertEquals(5432, replay.option.raw)
        assertEquals(Gauge.DEATH, replay.gauge)
        assertEquals(RandomOption.S_RANDOM, replay.randomP1)
        assertEquals(RandomOption.SCATTER, replay.randomP2)
        assertTrue(replay.dpFlip)
        assertEquals(1234, replay.randomSeed)
        assertEquals(2100, replay.averageExscore)
        assertTrue(replay.hasGhostData)
    }

    @Test
    fun `parses camel case aliases`() {
        val replay = Parsers.parseReplay(
            """{"displayName": "x", "ghostData": "abc", "optionPacked": 1, "randomSeed": 7}""",
        )
        assertEquals("x", replay.displayName)
        assertEquals("abc", replay.ghostData)
        assertEquals(Gauge.SURVIVAL, replay.gauge)
        assertEquals(7, replay.randomSeed)
    }

    @Test
    fun `unknown seed defaults to minus one`() {
        val replay = Parsers.parseReplay("""{"ghost_data": "x"}""")
        assertEquals(-1, replay.randomSeed)
        assertEquals(0, replay.averageExscore)
        assertFalse(replay.dpFlip)
        assertEquals(Gauge.GROOVE, replay.gauge)
        assertEquals(RandomOption.NO, replay.randomP1)
    }

    @Test
    fun `empty object yields no ghost data`() {
        val replay = Parsers.parseReplay("{}")
        assertEquals("", replay.ghostData)
        assertFalse(replay.hasGhostData)
    }

    @Test
    fun `invalid json raises a decoding error`() {
        assertFailsWith<StellairDecodingException> { Parsers.parseReplay("<html>") }
    }
}
