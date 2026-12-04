package io.stellair.readonly.http

import io.stellair.readonly.StellairTransportException
import java.io.IOException
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * [HttpTransport] backed by the JDK's `java.net.http.HttpClient` (Java 11+).
 *
 * HTTP/2 is requested; the JDK transparently falls back to HTTP/1.1 when the server
 * does not negotiate h2. Redirects are followed. Gzip/deflate decoding is set up by
 * the JDK only when the caller asks for it, so this class does not send an
 * `Accept-Encoding` header; the service answers uncompressed either way.
 */
public class JdkHttpTransport(
    private val connectTimeout: Duration = Duration.ofSeconds(10),
    private val requestTimeout: Duration = Duration.ofSeconds(30),
    private val client: HttpClient = HttpClient.newBuilder()
        .connectTimeout(connectTimeout)
        .followRedirects(HttpClient.Redirect.NORMAL)
        .version(HttpClient.Version.HTTP_2)
        .build(),
) : HttpTransport {

    override fun execute(request: HttpRequestSpec): HttpResponseData {
        val builder = HttpRequest.newBuilder(request.url)
            .timeout(requestTimeout)
            .method(
                request.method,
                request.body
                    ?.let { HttpRequest.BodyPublishers.ofByteArray(it) }
                    ?: HttpRequest.BodyPublishers.noBody(),
            )
        request.headers.forEach { (name, value) -> builder.header(name, value) }

        val response: HttpResponse<ByteArray> = try {
            client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray())
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw StellairTransportException("HTTP request interrupted: ${request.url}", e)
        } catch (e: IOException) {
            throw StellairTransportException("HTTP request failed: ${request.url}: ${e.message}", e)
        }

        return HttpResponseData(
            statusCode = response.statusCode(),
            body = response.body(),
            headers = response.headers().map(),
        )
    }
}
