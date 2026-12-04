package io.stellair.readonly.internal

import kotlinx.serialization.json.*
import java.time.Instant

/**
 * Field accessors that accept several spellings for the same concept.
 *
 * The service has historically used both `snake_case` and `camelCase` for the same
 * field, so every accessor takes an ordered list of aliases and returns the first
 * non-null value.
 */
internal fun JsonObject.firstValue(vararg keys: String): JsonElement? {
    for (key in keys) {
        val element = this[key] ?: continue
        if (element is JsonNull) continue
        return element
    }
    return null
}

internal fun JsonObject.intValue(vararg keys: String): Int? =
    (firstValue(*keys) as? JsonPrimitive)?.intOrNull

internal fun JsonObject.longValue(vararg keys: String): Long? =
    (firstValue(*keys) as? JsonPrimitive)?.longOrNull

internal fun JsonObject.stringValue(vararg keys: String): String? =
    (firstValue(*keys) as? JsonPrimitive)?.contentOrNull

internal fun JsonObject.boolValue(vararg keys: String): Boolean? =
    (firstValue(*keys) as? JsonPrimitive)?.booleanOrNull

internal fun JsonObject.arrayValue(vararg keys: String): JsonArray? =
    firstValue(*keys) as? JsonArray

internal fun JsonObject.objectValue(vararg keys: String): JsonObject? =
    firstValue(*keys) as? JsonObject

/** Interprets a `JsonPrimitive` as Unix epoch seconds. */
internal fun JsonObject.epochSecondValue(vararg keys: String): Instant? =
    longValue(*keys)?.let { seconds ->
        runCatching { Instant.ofEpochSecond(seconds) }.getOrNull()
    }
