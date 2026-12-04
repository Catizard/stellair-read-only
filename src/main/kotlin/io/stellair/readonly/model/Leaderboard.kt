package io.stellair.readonly.model

import java.time.Instant

/**
 * Per-lamp player counts for a chart, in LR2 order.
 *
 * The wire field is `clear_distribution`, a six element array. A missing or short
 * array leaves the absent entries at zero.
 */
data class ClearDistribution(
    val noPlay: Int = 0,
    val fail: Int = 0,
    val easy: Int = 0,
    val normal: Int = 0,
    val hard: Int = 0,
    val fullCombo: Int = 0,
) {
    val total: Int
        get() = noPlay + fail + easy + normal + hard + fullCombo

    fun of(lamp: Lamp): Int = when (lamp) {
        Lamp.NO_PLAY -> noPlay
        Lamp.FAIL -> fail
        Lamp.EASY -> easy
        Lamp.NORMAL -> normal
        Lamp.HARD -> hard
        Lamp.FULL_COMBO -> fullCombo
    }

    companion object {
        val EMPTY: ClearDistribution = ClearDistribution()

        /** Builds a distribution from a wire array of up to six counts. */
        @JvmStatic
        fun fromWire(values: List<Int>): ClearDistribution {
            fun at(index: Int): Int = values.getOrElse(index) { 0 }
            return ClearDistribution(
                noPlay = at(0),
                fail = at(1),
                easy = at(2),
                normal = at(3),
                hard = at(4),
                fullCombo = at(5),
            )
        }
    }
}

/**
 * One row of a leaderboard.
 *
 * Field names follow LR2 terminology: `pg`/`gr`/`gd`/`bd`/`pr` are perfect great,
 * great, good, bad and poor counts.
 */
data class LeaderboardEntry(
    val rank: Int,
    val playerId: Int,
    val displayName: String,
    val exscore: Int,
    val notes: Int,
    val lamp: Lamp,
    val pg: Int,
    val gr: Int,
    val gd: Int,
    val bd: Int,
    val pr: Int,
    val maxCombo: Int,
    val minBp: Int,
    val playCount: Int,
    val option: OptionPacked,
    val keyMode: Int,
)

/**
 * A chart (or course) leaderboard snapshot.
 *
 * The endpoint returns the top [entries] in one page plus the caller's own rank,
 * inferred by the service from the API key. There is no separate "me" endpoint.
 */
data class ChartLeaderboard(
    val hash: String,
    val entries: List<LeaderboardEntry>,
    /** Rank of the API key's owner, or `null` when the service did not report one (or reported 0). */
    val myRank: Int?,
    /** Numeric id of the API key's owner, or `null` when unknown. */
    val myPlayerId: Int?,
    /** Total number of players on the chart. */
    val playerCount: Int,
    /** Total number of plays, when the service reports it. */
    val totalPlaycount: Int?,
    val clearDistribution: ClearDistribution,
    /** When the snapshot was produced, when the service reports it. */
    val fetchedAt: Instant?,
) {
    val isEmpty: Boolean get() = entries.isEmpty()
}
