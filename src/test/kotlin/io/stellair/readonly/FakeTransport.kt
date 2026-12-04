package io.stellair.readonly

import io.stellair.readonly.http.HttpRequestSpec
import io.stellair.readonly.http.HttpResponseData
import io.stellair.readonly.http.HttpTransport

/** Transport double that records every request and replies with a scripted response. */
internal class FakeTransport(
    private val handler: (HttpRequestSpec) -> HttpResponseData,
) : HttpTransport {

    val requests: MutableList<HttpRequestSpec> = mutableListOf()

    override fun execute(request: HttpRequestSpec): HttpResponseData {
        requests += request
        return handler(request)
    }
}

internal fun jsonResponse(body: String, status: Int = 200): HttpResponseData =
    HttpResponseData(
        statusCode = status,
        body = body.toByteArray(Charsets.UTF_8),
        headers = mapOf("content-type" to listOf("application/json")),
    )

/** A transport that throws for the first [failures] calls, then returns [body]. */
internal fun flakyTransport(
    failures: Int,
    body: String,
    status: Int = 500,
): FakeTransport {
    var calls = 0
    return FakeTransport {
        calls += 1
        if (calls <= failures) jsonResponse("""{"error":"boom","message":"try later"}""", status)
        else jsonResponse(body)
    }
}
