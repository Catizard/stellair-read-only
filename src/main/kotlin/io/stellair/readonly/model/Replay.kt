package io.stellair.readonly.model

/**
 * A ghost, i.e. an LR2 replay, returned by `GET /api/chart/ghost`.
 *
 * The payload in [ghostData] is the LR2 ghost string (for example `E@3ZZ`), which is
 * what the game consumes as a replay. This library does not decode that format; it
 * exposes it verbatim so callers can feed it to a game or their own decoder.
 */
data class Replay(
    /** Display name of the player the ghost belongs to. */
    val displayName: String,
    /** LR2 ghost/replay payload, verbatim. */
    val ghostData: String,
    /** Raw `option_packed` value; see [OptionPacked]. */
    val option: OptionPacked,
    val gauge: Gauge,
    val randomP1: RandomOption,
    val randomP2: RandomOption,
    val dpFlip: Boolean,
    /** LR2 random seed, or `-1` when the service does not report one. */
    val randomSeed: Int,
    /** Average exscore of the chart; only meaningful for [GhostMode.AVERAGE]. */
    val averageExscore: Int,
) {
    val hasGhostData: Boolean get() = ghostData.isNotEmpty()
}
