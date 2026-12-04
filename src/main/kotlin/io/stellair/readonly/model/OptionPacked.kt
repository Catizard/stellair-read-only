package io.stellair.readonly.model

/**
 * The `option_packed` integer returned by the ghost endpoint.
 *
 * The value is a decimal number whose digits are read from the least significant
 * digit upwards:
 *
 * | digit | meaning      | values                                                    |
 * |-------|--------------|-----------------------------------------------------------|
 * | 1     | gauge        | 0 groove, 1 survival, 2 death, 3 easy, 4 P-attack, 5 G-attack |
 * | 2     | P1 random    | 0 no, 1 mirror, 2 random, 3 S-random, 4 scatter, 5 converge |
 * | 3     | P2 random    | same as P1                                                |
 * | 4     | DP flip      | non-zero means flipped                                    |
 *
 * A non-positive [raw] value decodes to gauge [Gauge.GROOVE], random [RandomOption.NO]
 * and `dpFlip = false`, which is what the reference client does.
 */
@JvmInline
value class OptionPacked(val raw: Int) {

    /** Returns the 1-based decimal digit, counted from the least significant digit. */
    fun digit(position: Int): Int {
        if (raw <= 0 || position <= 0) return 0
        var value = raw
        repeat(position - 1) { value /= 10 }
        return value % 10
    }

    val gauge: Gauge get() = Gauge.fromOptionDigit(digit(1))
    val randomP1: RandomOption get() = RandomOption.fromOptionDigit(digit(2))
    val randomP2: RandomOption get() = RandomOption.fromOptionDigit(digit(3))
    val dpFlip: Boolean get() = digit(4) != 0

    override fun toString(): String =
        "OptionPacked(raw=$raw, gauge=$gauge, randomP1=$randomP1, randomP2=$randomP2, dpFlip=$dpFlip)"
}
