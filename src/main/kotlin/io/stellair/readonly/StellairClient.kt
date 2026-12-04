package io.stellair.readonly

import io.stellair.readonly.auth.HmacSha256
import io.stellair.readonly.http.HttpRequestSpec
import io.stellair.readonly.http.HttpResponseData
import io.stellair.readonly.http.HttpTransport
import io.stellair.readonly.http.JdkHttpTransport
import io.stellair.readonly.internal.Endpoints
import io.stellair.readonly.internal.Parsers
import io.stellair.readonly.internal.Query
import io.stellair.readonly.model.*
import java.net.URI

/**
 * Read-only client for the STELLAVERSE IR HTTP API.
 *
 * Supported operations are exactly the read paths of the service:
 *
 * | method | endpoint |
 * |---|---|
 * | [login] | `GET /api/ir/login` |
 * | [board] / [chartBoard] / [courseBoard] | `GET /api/chart/board`, `GET /api/course/board` |
 * | [replay] | `GET /api/chart/ghost` |
 * | [rivals] | `GET /api/ir/rivals` |
 * | [rivalScores] | `GET /api/ir/rival` |
 *
 * Score submission (`POST /api/chart/score`, `POST /api/course/score`) is deliberately
 * not implemented.
 *
 * Every call performs one HTTP request per attempt, signs it with the configured key
 * and blocks the calling thread. The client is immutable and safe to share between
 * threads; the default transport uses a single thread-safe `java.net.http.HttpClient`.
 *
 * ```kotlin
 * val client = StellairClient(apiKey = System.getenv("STELLAIR_API_KEY"))
 * val board = client.chartBoard("24b84a5f70b67bb54b4da39bcead1e56")
 * val replay = client.replay("24b84a5f70b67bb54b4da39bcead1e56", GhostMode.TOP)
 * ```
 *
 * An empty or `null` key is accepted: requests are then sent without authentication
 * headers and the service answers `401`, surfaced as [StellairUnauthorizedException].
 */
class StellairClient @JvmOverloads constructor(
    val config: StellairConfig = StellairConfig(),
    private val transport: HttpTransport = JdkHttpTransport(
        connectTimeout = config.connectTimeout,
        requestTimeout = config.requestTimeout,
    ),
) {

    /** Convenience constructor for the common case of "only a key is configured". */
    constructor(apiKey: String?) : this(StellairConfig(apiKey = apiKey))

    /** Whether a non-empty API key was configured. */
    val hasApiKey: Boolean
        get() = !config.apiKey.isNullOrEmpty()

    /**
     * Calls `GET /api/ir/login` and reports the `logged_in` flag.
     *
     * This endpoint always answers `200` for a well-formed request, including for
     * unknown or missing keys, where it returns `false`. It is therefore the cheapest
     * way to validate a key.
     */
    fun login(): Boolean {
        val body = get(Endpoints.LOGIN, "")
        return Parsers.parseLogin(body)
    }

    /**
     * Fetches a leaderboard page.
     *
     * @param hash chart or course hash; courses are selected automatically when the
     *   hash is at least 64 characters long (see [BoardKind.AUTO]).
     * @param limit page size, at most [MAX_LIMIT].
     * @param offset zero-based index of the first entry.
     */
    fun board(
        hash: String,
        kind: BoardKind = BoardKind.AUTO,
        limit: Int = DEFAULT_LIMIT,
        offset: Int = 0,
    ): ChartLeaderboard {
        require(hash.isNotBlank()) { "hash must not be blank" }
        require(limit in 1..MAX_LIMIT) { "limit must be in 1..$MAX_LIMIT, was $limit" }
        require(offset >= 0) { "offset must be >= 0, was $offset" }

        val path = when (resolveKind(hash, kind)) {
            BoardKind.COURSE -> Endpoints.COURSE_BOARD
            else -> Endpoints.CHART_BOARD
        }
        return Parsers.parseBoard(
            get(path, Query.board(hash, limit, offset)),
            hash,
        )
    }

    /** [board] restricted to `GET /api/chart/board`. */
    fun chartBoard(
        hash: String,
        limit: Int = DEFAULT_LIMIT,
        offset: Int = 0,
    ): ChartLeaderboard = board(hash, BoardKind.CHART, limit, offset)

    /** [board] restricted to `GET /api/course/board`. */
    fun courseBoard(
        hash: String,
        limit: Int = DEFAULT_LIMIT,
        offset: Int = 0,
    ): ChartLeaderboard = board(hash, BoardKind.COURSE, limit, offset)

    /**
     * Fetches a ghost, i.e. a replay, for a chart.
     *
     * @param targetPlayerId player whose ghost is requested; used when [mode] is
     *   [GhostMode.TARGET], and ignored otherwise. The service requires the parameter
     *   to be present, so it is always sent (default `0`).
     */
    fun replay(
        hash: String,
        mode: GhostMode = GhostMode.TARGET,
        targetPlayerId: Int = 0,
    ): Replay {
        require(hash.isNotBlank()) { "hash must not be blank" }
        require(targetPlayerId >= 0) { "targetPlayerId must be >= 0, was $targetPlayerId" }
        val body = get(Endpoints.CHART_GHOST, Query.ghost(hash, targetPlayerId, mode))
        return Parsers.parseReplay(body)
    }

    /** Alias for [replay]; the wire endpoint is `/api/chart/ghost`. */
    fun ghost(
        hash: String,
        mode: GhostMode = GhostMode.TARGET,
        targetPlayerId: Int = 0,
    ): Replay = replay(hash, mode, targetPlayerId)

    fun rivals(): List<Rival> = Parsers.parseRivals(get(Endpoints.RIVALS, ""))

    /** Fetches the full score snapshot of one rival (`GET /api/ir/rival?rival_id=...`). */
    fun rivalScores(rivalId: Int): List<RivalScore> {
        require(rivalId >= 1) { "rivalId must be >= 1, was $rivalId" }
        return Parsers.parseRivalScores(get(Endpoints.RIVAL, Query.rival(rivalId)))
    }

    // ---------------------------------------------------------------------------------
    // Internals
    // ---------------------------------------------------------------------------------

    private fun get(path: String, query: String): String {
        val url = buildUrl(path, query)
        for (attempt in 1..config.maxAttempts) {
            try {
                return executeOnce(url, query, path)
            } catch (e: StellairHttpException) {
                if (!e.isRetryable || attempt == config.maxAttempts) throw e
            } catch (e: StellairTransportException) {
                if (attempt == config.maxAttempts) throw e
            }
            sleepBeforeRetry(attempt)
        }
        throw StellairException("$path: request failed")
    }

    private fun executeOnce(url: URI, payload: String, path: String): String {
        val headers = LinkedHashMap<String, String>(8)
        headers["Content-Type"] = "application/json"
        headers["User-Agent"] = config.effectiveUserAgent
        headers.putAll(authHeaders(payload))

        val response = transport.execute(
            HttpRequestSpec(method = "GET", url = url, headers = headers),
        )
        if (response.statusCode in 200..299) {
            return response.bodyText
        }
        throw mapError(response, path)
    }

    /**
     * Builds the authentication headers for one attempt.
     *
     * The timestamp is regenerated for every attempt because it is part of the signed
     * message; reusing a stale timestamp would eventually fall outside the server's
     * tolerated clock skew.
     */
    private fun authHeaders(payload: String): Map<String, String> {
        val apiKey = config.apiKey
        if (apiKey.isNullOrEmpty()) return emptyMap()
        val timestamp = config.clock.instant().epochSecond
        return mapOf(
            "x-api-key" to apiKey,
            "x-timestamp" to timestamp.toString(),
            "x-signature" to HmacSha256.sign(apiKey, timestamp, payload),
        )
    }

    private fun mapError(response: HttpResponseData, path: String): StellairHttpException {
        val envelope = Parsers.parseError(response.bodyText)
        val status = response.statusCode
        val detail = envelope?.message
            ?: envelope?.error
            ?: response.bodyText.take(400).ifBlank { "<empty body>" }
        val base = "HTTP $status from $path: $detail"

        return when (status) {
            401 -> StellairUnauthorizedException(
                statusCode = status,
                error = envelope?.error,
                serverMessage = envelope?.message,
                endpoint = path,
                message = if (hasApiKey) base else "$base (no API key configured)",
            )

            403 -> {
                val outdated = detail.contains("outdated", ignoreCase = true) ||
                        detail.contains("unsupported", ignoreCase = true)
                StellairForbiddenException(
                    statusCode = status,
                    error = envelope?.error,
                    serverMessage = envelope?.message,
                    endpoint = path,
                    message = if (outdated) {
                        "$base (client version rejected; raise StellairConfig.clientVersion)"
                    } else {
                        base
                    },
                    outdatedClient = outdated,
                )
            }

            404 -> StellairNotFoundException(
                statusCode = status,
                error = envelope?.error,
                serverMessage = envelope?.message,
                endpoint = path,
                message = base,
            )

            else -> StellairHttpException(
                statusCode = status,
                error = envelope?.error,
                serverMessage = envelope?.message,
                endpoint = path,
                message = base,
            )
        }
    }

    private fun buildUrl(path: String, query: String): URI {
        val base = config.baseUrl.toString().trimEnd('/')
        val url = buildString(base.length + path.length + query.length + 2) {
            append(base)
            if (!path.startsWith('/')) append('/')
            append(path)
            if (query.isNotEmpty()) {
                append('?')
                append(query)
            }
        }
        return URI.create(url)
    }

    private fun resolveKind(hash: String, kind: BoardKind): BoardKind = when (kind) {
        BoardKind.AUTO ->
            if (hash.length >= COURSE_HASH_MIN_LENGTH) BoardKind.COURSE else BoardKind.CHART

        BoardKind.CHART, BoardKind.COURSE -> kind
    }

    private fun sleepBeforeRetry(attempt: Int) {
        val millis = backoffMillis(attempt)
        if (millis <= 0L) return
        try {
            Thread.sleep(millis)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw StellairTransportException("interrupted while waiting to retry", e)
        }
    }

    private fun backoffMillis(attempt: Int): Long {
        val base = config.initialBackoff.toMillis()
        if (base <= 0L) return 0L
        val shift = (attempt - 1).coerceIn(0, 30)
        val scaled = if (base > Long.MAX_VALUE ushr shift) Long.MAX_VALUE else base shl shift
        return scaled.coerceAtMost(config.maxBackoff.toMillis())
    }

    companion object {
        /** Default page size, matching the reference client. */
        const val DEFAULT_LIMIT: Int = 999

        /** Largest page size the service accepts in practice. */
        const val MAX_LIMIT: Int = 999

        /**
         * Minimum hash length that makes [BoardKind.AUTO] pick the course board.
         *
         * Chart hashes are 32 hex characters; course hashes concatenate several of
         * them, so they are always longer.
         */
        private const val COURSE_HASH_MIN_LENGTH: Int = 64
    }
}
