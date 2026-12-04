package io.stellair.readonly.model

/**
 * Clear lamp of a score, matching LR2 / STELLAVERSE IR wire values
 * (`clear_type` on leaderboard entries, `clear` on rival score rows).
 */
enum class Lamp(val wireValue: Int) {
    NO_PLAY(0),
    FAIL(1),
    EASY(2),
    NORMAL(3),
    HARD(4),
    FULL_COMBO(5),
    ;

    companion object {
        /**
         * Maps a wire value to a lamp.
         *
         * Unknown values fall back to [NO_PLAY], mirroring the reference CustomIR module
         * (which leaves the lamp at its default when `clear_type` is out of range).
         */
        @JvmStatic
        fun fromWire(value: Int): Lamp = Lamp.entries.firstOrNull { it.wireValue == value } ?: NO_PLAY
    }
}

/**
 * Gauge used for the play, decoded from digit 1 (least significant) of
 * the `option_packed` / `option` field returned by the ghost endpoint.
 */
enum class Gauge {
    UNKNOWN,
    GROOVE,
    SURVIVAL,
    DEATH,
    EASY,
    P_ATTACK,
    G_ATTACK,
    ;

    companion object {
        @JvmStatic
        fun fromOptionDigit(digit: Int): Gauge = when (digit) {
            0 -> GROOVE
            1 -> SURVIVAL
            2 -> DEATH
            3 -> EASY
            4 -> P_ATTACK
            5 -> G_ATTACK
            else -> UNKNOWN
        }
    }
}

/**
 * Random modifier, decoded from digit 2 (player 1) or digit 3 (player 2) of
 * the `option_packed` field.
 *
 * Unknown digits fall back to [NO], matching the reference CustomIR module.
 */
enum class RandomOption {
    NO,
    MIRROR,
    RANDOM,
    S_RANDOM,
    SCATTER,
    CONVERGE,
    ;

    companion object {
        @JvmStatic
        fun fromOptionDigit(digit: Int): RandomOption = when (digit) {
            0 -> NO
            1 -> MIRROR
            2 -> RANDOM
            3 -> S_RANDOM
            4 -> SCATTER
            5 -> CONVERGE
            else -> NO
        }
    }
}

/**
 * Ghost selection mode accepted by `GET /api/chart/ghost`.
 */
enum class GhostMode(val wireValue: String) {
    /** Ghost of [io.stellair.readonly.StellairClient.replay]'s `targetPlayerId`. */
    TARGET("target"),

    /** Ghost of the current #1 on the leaderboard. */
    TOP("top"),

    /** Ghost of the player ranked directly above the API key's owner. */
    NEXT("next"),

    /** Synthetic "average" replay; see [io.stellair.readonly.model.Replay.averageExscore]. */
    AVERAGE("average"),
}

/**
 * Which board endpoint to call.
 *
 * The service exposes separate chart and course boards; there is no field in the
 * request that tells it which one you want. The reference module picks the course
 * board when the hash is 64 characters or longer (course hashes are concatenations
 * of the stage chart hashes, whereas chart hashes are 32 hex characters).
 */
enum class BoardKind {
    /** Choose [CHART] or [COURSE] from the hash length. */
    AUTO,
    CHART,
    COURSE,
}
