package io.stellair.readonly.model

import java.time.Instant

/** One entry of `GET /api/ir/rivals`. */
data class Rival(
    val id: Int,
    val name: String,
    /** Service-side last update of this rival's snapshot, when reported. */
    val lastUpdate: Instant?,
)

/**
 * One row of `GET /api/ir/rival?rival_id=...`.
 *
 * [option] is exposed raw because the rival endpoint does not document it as the
 * packed digit encoding used by ghosts; use [OptionPacked] if you know your server
 * uses that encoding.
 */
data class RivalScore(
    val hash: String,
    /** Raw `clear` value; see [lamp] for the decoded form. */
    val clearType: Int,
    val notes: Int,
    val combo: Int,
    val pg: Int,
    val gr: Int,
    val gd: Int,
    val bd: Int,
    val pr: Int,
    val minBp: Int,
    val option: Int,
    val lastUpdate: Instant?,
) {
    val lamp: Lamp get() = Lamp.fromWire(clearType)
}
