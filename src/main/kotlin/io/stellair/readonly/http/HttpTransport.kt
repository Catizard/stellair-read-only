package io.stellair.readonly.http

import java.net.URI

/**
 * Minimal HTTP abstraction.
 *
 * The default implementation is [JdkHttpTransport] (JDK 11+ `java.net.http`), but the
 * interface is so that callers can plug in OkHttp on Android, a test double,
 * or a transport with custom proxy/TLS settings.
 */
interface HttpTransport {
    fun execute(request: HttpRequestSpec): HttpResponseData
}

/**
 * A transport-agnostic request.
 *
 * [headers] uses the exact header names this library wants to send; transports must
 * not add authentication headers of their own.
 */
class HttpRequestSpec(
    val method: String,
    val url: URI,
    val headers: Map<String, String>,
    val body: ByteArray? = null,
)

/** A transport-agnostic response. [headers] is case-insensitive on lookup. */
class HttpResponseData(
    val statusCode: Int,
    val body: ByteArray = ByteArray(0),
    val headers: Map<String, List<String>> = emptyMap(),
) {
    val bodyText: String get() = String(body, Charsets.UTF_8)

    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull()
}
