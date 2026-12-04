package io.stellair.readonly.internal

import io.stellair.readonly.StellairDecodingException
import io.stellair.readonly.model.*
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*

/**
 * Response parsers.
 *
 * Every field lookup accepts the `snake_case` and `camelCase` spellings that the
 * service has used over time, and every scalar has a defined default so a partially
 * filled response still yields a usable object instead of throwing.
 */
internal object Parsers {

    private val json = Json

    internal data class ErrorEnvelope(val error: String?, val message: String?)

    internal fun parseBoard(body: String, hash: String): ChartLeaderboard =
        decode(body, "board") { element ->
            val obj = element as? JsonObject
                ?: throw StellairDecodingException("board: expected a JSON object")

            val entries = obj.arrayValue("entries")
                ?.mapNotNull { row -> (row as? JsonObject)?.let(::parseEntry) }
                .orEmpty()

            val declaredPlayerCount = maxOf(
                obj.intValue("player_count", "playerCount") ?: 0,
                obj.intValue("total_player", "totalPlayer") ?: 0,
            )
            val playerCount = maxOf(
                declaredPlayerCount,
                entries.size,
                entries.maxOfOrNull { it.rank } ?: 0,
            )

            ChartLeaderboard(
                hash = hash,
                entries = entries,
                myRank = (obj.intValue("my_rank", "myRank") ?: obj.intValue("rank"))?.takeIf { it > 0 },
                myPlayerId = obj.intValue("my_player_id", "myPlayerId")?.takeIf { it > 0 },
                playerCount = playerCount,
                totalPlaycount = obj.intValue("total_playcount", "totalPlaycount"),
                clearDistribution = obj.arrayValue("clear_distribution")?.let { array ->
                    ClearDistribution.fromWire(
                        array.mapNotNull { (it as? JsonPrimitive)?.intOrNull },
                    )
                } ?: ClearDistribution.EMPTY,
                fetchedAt = obj.epochSecondValue("fetched_at", "fetchedAt"),
            )
        }

    internal fun parseReplay(body: String): Replay =
        decode(body, "ghost") { element ->
            val obj = element as? JsonObject
                ?: throw StellairDecodingException("ghost: expected a JSON object")
            val option = OptionPacked(obj.intValue("option_packed", "optionPacked") ?: 0)
            Replay(
                displayName = obj.stringValue("display_name", "displayName") ?: "",
                ghostData = obj.stringValue("ghost_data", "ghostData") ?: "",
                option = option,
                gauge = option.gauge,
                randomP1 = option.randomP1,
                randomP2 = option.randomP2,
                dpFlip = option.dpFlip,
                randomSeed = obj.intValue("random_seed", "randomSeed") ?: -1,
                averageExscore = obj.intValue("average_exscore", "averageExscore") ?: 0,
            )
        }

    internal fun parseLogin(body: String): Boolean =
        decode(body, "login") { element ->
            val obj = element as? JsonObject
                ?: throw StellairDecodingException("login: expected a JSON object")
            obj.boolValue("logged_in", "loggedIn") ?: false
        }

    internal fun parseRivals(body: String): List<Rival> =
        decode(body, "rivals") { element ->
            val obj = element as? JsonObject
                ?: throw StellairDecodingException("rivals: expected a JSON object")
            val rows = obj.arrayValue("rivals")
                ?: throw StellairDecodingException("rivals: missing 'rivals' array")
            rows.mapNotNull { row ->
                val rival = row as? JsonObject ?: return@mapNotNull null
                val id = rival.intValue("id") ?: 0
                if (id <= 0) return@mapNotNull null
                Rival(
                    id = id,
                    name = rival.stringValue("name") ?: id.toString(),
                    lastUpdate = rival.epochSecondValue("lastupdate", "lastUpdate"),
                )
            }
        }

    internal fun parseRivalScores(body: String): List<RivalScore> =
        decode(body, "rival") { element ->
            val obj = element as? JsonObject
                ?: throw StellairDecodingException("rival: expected a JSON object")
            val rows = obj.arrayValue("scores")
                ?: throw StellairDecodingException("rival: missing 'scores' array")
            rows.mapNotNull { row ->
                val score = row as? JsonObject ?: return@mapNotNull null
                val hash = score.stringValue("hash") ?: return@mapNotNull null
                if (hash.isEmpty()) return@mapNotNull null
                RivalScore(
                    hash = hash,
                    clearType = score.intValue("clear", "clear_type", "clearType") ?: 0,
                    notes = score.intValue("notes") ?: 0,
                    combo = score.intValue("combo", "maxcombo", "maxCombo") ?: 0,
                    pg = score.intValue("pg", "pgreat") ?: 0,
                    gr = score.intValue("gr", "great") ?: 0,
                    gd = score.intValue("gd", "good") ?: 0,
                    bd = score.intValue("bd", "bad") ?: 0,
                    pr = score.intValue("pr", "poor") ?: 0,
                    minBp = score.intValue("minbp", "minBp") ?: 0,
                    option = score.intValue("option") ?: 0,
                    lastUpdate = score.epochSecondValue("lastupdate", "lastUpdate"),
                )
            }
        }

    /** Parses the JSON error envelope `{"error": ..., "message": ...}`; never throws. */
    internal fun parseError(body: String): ErrorEnvelope? = runCatching {
        val obj = json.parseToJsonElement(body) as? JsonObject ?: return@runCatching null
        ErrorEnvelope(
            error = obj.stringValue("error", "code"),
            message = obj.stringValue("message", "detail"),
        )
    }.getOrNull()

    private fun parseEntry(row: JsonObject): LeaderboardEntry = LeaderboardEntry(
        rank = row.intValue("rank") ?: 0,
        playerId = row.intValue("player_id", "playerId") ?: 0,
        displayName = row.stringValue("display_name", "displayName") ?: "",
        exscore = row.intValue("exscore") ?: 0,
        notes = row.intValue("notes") ?: 0,
        lamp = parseLamp(row),
        pg = row.intValue("pgreat", "pg") ?: 0,
        gr = row.intValue("great", "gr") ?: 0,
        gd = row.intValue("good", "gd") ?: 0,
        bd = row.intValue("bad", "bd") ?: 0,
        pr = row.intValue("poor", "pr") ?: 0,
        maxCombo = row.intValue("maxcombo", "maxCombo") ?: 0,
        minBp = row.intValue("minbp", "minBp") ?: 0,
        playCount = row.intValue("playcount", "playCount") ?: 0,
        option = OptionPacked(row.intValue("option_packed", "optionPacked") ?: 0),
        keyMode = row.intValue("keymode", "keyMode") ?: 0,
    )

    private fun parseLamp(row: JsonObject): Lamp {
        row.intValue("clear_type", "clearType")?.let { return Lamp.fromWire(it) }
        return when (row.stringValue("lamp")?.trim()?.uppercase()?.replace('_', ' ')) {
            "NO PLAY" -> Lamp.NO_PLAY
            "FAIL" -> Lamp.FAIL
            "EASY" -> Lamp.EASY
            "NORMAL" -> Lamp.NORMAL
            "HARD" -> Lamp.HARD
            "FULL COMBO", "FULLCOMBO", "FC" -> Lamp.FULL_COMBO
            else -> Lamp.NO_PLAY
        }
    }

    private inline fun <T> decode(body: String, stage: String, block: (JsonElement) -> T): T {
        val element = try {
            json.parseToJsonElement(body)
        } catch (e: SerializationException) {
            throw StellairDecodingException(
                "$stage: response is not valid JSON (${body.length} chars)",
                e,
            )
        }
        return try {
            block(element)
        } catch (e: StellairDecodingException) {
            throw e
        } catch (e: RuntimeException) {
            throw StellairDecodingException("$stage: unexpected response shape", e)
        }
    }
}
