package io.stellair.readonly

/**
 * Base type for every failure raised by this library.
 *
 * Failures are separated into three families:
 *
 *  - [StellairTransportException] – the request never produced an HTTP response
 *    (DNS, TLS, connect/read timeout, socket error),
 *  - [StellairHttpException] – a response arrived with a non-2xx status,
 *  - [StellairDecodingException] – a 2xx response arrived but could not be parsed.
 */
open class StellairException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

/** The request could not be completed at the transport level (network, TLS, timeout). */
class StellairTransportException(
    message: String,
    cause: Throwable? = null,
) : StellairException(message, cause)

/**
 * The service answered with a non-2xx status.
 *
 * [error] and [serverMessage] come from the JSON error envelope
 * (`{"error": "...", "message": "..."}`) when the body contains one.
 */
open class StellairHttpException(
    val statusCode: Int,
    val error: String?,
    val serverMessage: String?,
    val endpoint: String,
    message: String,
    cause: Throwable? = null,
) : StellairException(message, cause) {

    /** Whether this status is worth retrying (408, 429, 5xx). */
    val isRetryable: Boolean
        get() = statusCode == 408 || statusCode == 429 || statusCode in 500..599
}

/**
 * `401 Unauthorized`: the request had no key, the key is unknown, or the signature
 * did not match.
 */
class StellairUnauthorizedException(
    statusCode: Int,
    error: String?,
    serverMessage: String?,
    endpoint: String,
    message: String,
) : StellairHttpException(statusCode, error, serverMessage, endpoint, message)

/**
 * `403 Forbidden`: most commonly the `User-Agent` does not advertise a supported
 * client version (the service requires a `STELLAVERSE_IR_<version>` marker).
 */
class StellairForbiddenException(
    statusCode: Int,
    error: String?,
    serverMessage: String?,
    endpoint: String,
    message: String,
    /** True when the server reported an outdated or unsupported client. */
    val outdatedClient: Boolean,
) : StellairHttpException(statusCode, error, serverMessage, endpoint, message)

/** `404 Not Found`: the chart, course or rival does not exist. */
class StellairNotFoundException(
    statusCode: Int,
    error: String?,
    serverMessage: String?,
    endpoint: String,
    message: String,
) : StellairHttpException(statusCode, error, serverMessage, endpoint, message)

/** A 2xx response whose body did not match the expected shape. */
class StellairDecodingException(
    message: String,
    cause: Throwable? = null,
) : StellairException(message, cause)
