package io.stellair.readonly

import java.net.URI
import java.time.Clock
import java.time.Duration

/**
 * Immutable client configuration.
 *
 * [apiKey] is the key issued from the STELLAVERSE IR settings page. It is used
 * verbatim as the HMAC key, so it must not contain a trailing newline or a BOM:
 * the service signs with the exact bytes it received, not with a trimmed version.
 * A `key.txt` produced by `echo` typically ends with `\n` and will produce
 * `401 invalid signature`; write it with `printf '%s'` instead.
 *
 * Leaving [apiKey] `null` or empty is allowed: the client simply sends no
 * authentication headers, and the service answers `401`. [StellairClient.hasApiKey]
 * reports whether a key is configured.
 */
data class StellairConfig(
    /** API key, at most [MAX_API_KEY_LENGTH] characters, or `null` for unauthenticated calls. */
    val apiKey: String? = null,
    /** Service base URL. Paths are appended to it. */
    val baseUrl: URI = DEFAULT_BASE_URL,
    /**
     * Client version advertised in the `User-Agent`.
     *
     * The service rejects requests whose `User-Agent` lacks a
     * `STELLAVERSE_IR_<version>` marker, and refuses versions below `0.1.0`
     * with `403 outdated or unsupported IR client`.
     */
    val clientVersion: String = DEFAULT_CLIENT_VERSION,
    val userAgent: String? = null,
    val connectTimeout: Duration = Duration.ofSeconds(10),
    /** Per-request timeout for the default transport. */
    val requestTimeout: Duration = Duration.ofSeconds(30),
    /** Total attempts per logical call, including the first one. */
    val maxAttempts: Int = 4,
    /** Backoff before the second attempt; doubles for every further attempt. */
    val initialBackoff: Duration = Duration.ofSeconds(1),
    val maxBackoff: Duration = Duration.ofSeconds(30),
    val clock: Clock = Clock.systemUTC(),
) {
    init {
        require(maxAttempts >= 1) { "maxAttempts must be >= 1, was $maxAttempts" }
        require(!initialBackoff.isNegative) { "initialBackoff must not be negative" }
        require(!maxBackoff.isNegative) { "maxBackoff must not be negative" }
        require(apiKey == null || apiKey.length <= MAX_API_KEY_LENGTH) {
            "apiKey must be at most $MAX_API_KEY_LENGTH characters, was ${apiKey!!.length}. " +
                    "If you read it from a file, check for a trailing newline or BOM."
        }
        require(apiKey == null || apiKey.none { it < ' ' || it == '\u007F' || it == '\uFEFF' }) {
            "apiKey must not contain control characters or a BOM. A `key.txt` written with " +
                    "`echo` ends with a newline, which changes the HMAC key and breaks signing."
        }
        require(userAgent == null || userAgent.isNotBlank()) { "userAgent must not be blank" }
    }

    val effectiveUserAgent: String
        get() = userAgent ?: defaultUserAgent(clientVersion)

    companion object {
        const val MAX_API_KEY_LENGTH: Int = 32
        const val DEFAULT_CLIENT_VERSION: String = "1.0.0"
        val DEFAULT_BASE_URL: URI = URI.create("https://ir.stellabms.xyz")

        /** Builds the reference `User-Agent` for [clientVersion]. */
        fun defaultUserAgent(clientVersion: String): String =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 STELLAVERSE_IR_$clientVersion"
    }
}
