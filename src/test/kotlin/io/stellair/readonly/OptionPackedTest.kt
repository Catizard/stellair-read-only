package io.stellair.readonly

import io.stellair.readonly.model.Gauge
import io.stellair.readonly.model.Lamp
import io.stellair.readonly.model.OptionPacked
import io.stellair.readonly.model.RandomOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OptionPackedTest {

    @Test
    fun `digits are read from the least significant position`() {
        val option = OptionPacked(5432)
        assertEquals(2, option.digit(1))
        assertEquals(3, option.digit(2))
        assertEquals(4, option.digit(3))
        assertEquals(5, option.digit(4))
        assertEquals(0, option.digit(5))
        assertEquals(0, option.digit(0))
    }

    @Test
    fun `ghost encoding decodes gauge random and dpflip`() {
        val option = OptionPacked(5432)
        assertEquals(Gauge.DEATH, option.gauge)
        assertEquals(RandomOption.S_RANDOM, option.randomP1)
        assertEquals(RandomOption.SCATTER, option.randomP2)
        assertTrue(option.dpFlip)
    }

    @Test
    fun `non positive values fall back to the defaults of the reference client`() {
        for (raw in listOf(0, -1, -12345)) {
            val option = OptionPacked(raw)
            assertEquals(Gauge.GROOVE, option.gauge, "raw=$raw")
            assertEquals(RandomOption.NO, option.randomP1, "raw=$raw")
            assertEquals(RandomOption.NO, option.randomP2, "raw=$raw")
            assertFalse(option.dpFlip, "raw=$raw")
        }
    }

    @Test
    fun `lamp wire values match LR2 order`() {
        assertEquals(
            listOf(Lamp.NO_PLAY, Lamp.FAIL, Lamp.EASY, Lamp.NORMAL, Lamp.HARD, Lamp.FULL_COMBO),
            (0..5).map(Lamp::fromWire),
        )
        assertEquals(Lamp.NO_PLAY, Lamp.fromWire(99))
    }
}
