package com.mytuin.gardenplanner.domain.transfer

import java.math.BigDecimal

/**
 * Dependency-free JSON writer and recursive-descent parser for canonical
 * garden backup export/import. Runs identically on Android and plain JVM tests.
 */
sealed interface JsonValue {
    data class JsonObject(
        val fields: Map<String, JsonValue>,
    ) : JsonValue

    data class JsonArray(
        val items: List<JsonValue>,
    ) : JsonValue

    data class JsonString(
        val value: String,
    ) : JsonValue

    data class JsonNumber(
        val raw: String,
        val doubleValue: Double,
    ) : JsonValue

    data class JsonBoolean(
        val value: Boolean,
    ) : JsonValue

    data object JsonNull : JsonValue
}

fun JsonValue?.asObjectOrNull(): JsonValue.JsonObject? = this as? JsonValue.JsonObject

fun JsonValue?.asArrayOrNull(): JsonValue.JsonArray? = this as? JsonValue.JsonArray

fun JsonValue?.asStringOrNull(): String? = (this as? JsonValue.JsonString)?.value

fun JsonValue?.asDoubleOrNull(): Double? = (this as? JsonValue.JsonNumber)?.doubleValue

fun JsonValue?.asLongOrNull(): Long? {
    val num = this as? JsonValue.JsonNumber ?: return null
    num.raw.toLongOrNull()?.let { return it }
    return try {
        BigDecimal(num.raw).longValueExact()
    } catch (_: ArithmeticException) {
        null
    } catch (_: NumberFormatException) {
        null
    }
}

fun JsonValue?.asIntOrNull(): Int? = asLongOrNull()?.takeIf { it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() }?.toInt()

fun JsonValue?.asBooleanOrNull(): Boolean? = (this as? JsonValue.JsonBoolean)?.value

object SimpleJson {
    private const val HEX_PAD_LEN = 4
    private const val RADIX_HEX = 16
    private const val CONTROL_CHAR_LIMIT = 0x20
    internal const val MAX_DEPTH = 128

    fun encode(
        value: JsonValue,
        pretty: Boolean = true,
    ): String {
        val sb = StringBuilder()
        encodeTo(sb, value, pretty = pretty)
        return sb.toString()
    }

    fun encodeTo(
        out: Appendable,
        value: JsonValue,
        pretty: Boolean = false,
    ) {
        writeValue(out, value, indent = if (pretty) 0 else -1)
    }

    fun parse(input: String): JsonValue = Parser(input).parseRoot()

    private fun writeValue(
        sb: Appendable,
        value: JsonValue,
        indent: Int,
    ) {
        when (value) {
            is JsonValue.JsonNull -> sb.append("null")
            is JsonValue.JsonBoolean -> sb.append(if (value.value) "true" else "false")
            is JsonValue.JsonNumber -> sb.append(value.raw)
            is JsonValue.JsonString -> writeEscapedString(sb, value.value)
            is JsonValue.JsonArray -> writeArray(sb, value.items, indent)
            is JsonValue.JsonObject -> writeObject(sb, value.fields, indent)
        }
    }

    private const val PRECOMPUTED_INDENT_LEVELS = 16
    private val INDENT_CACHE: Array<String> = Array(PRECOMPUTED_INDENT_LEVELS) { "  ".repeat(it) }

    private fun appendIndent(
        sb: Appendable,
        indent: Int,
    ) {
        if (indent <= 0) return
        if (indent < PRECOMPUTED_INDENT_LEVELS) {
            sb.append(INDENT_CACHE[indent])
        } else {
            val fullChunks = indent / (PRECOMPUTED_INDENT_LEVELS - 1)
            val remainder = indent % (PRECOMPUTED_INDENT_LEVELS - 1)
            repeat(fullChunks) { sb.append(INDENT_CACHE[PRECOMPUTED_INDENT_LEVELS - 1]) }
            if (remainder > 0) sb.append(INDENT_CACHE[remainder])
        }
    }

    private fun writeArray(
        sb: Appendable,
        items: List<JsonValue>,
        indent: Int,
    ) {
        if (items.isEmpty()) {
            sb.append("[]")
            return
        }
        sb.append('[')
        items.forEachIndexed { index, item ->
            if (index > 0) sb.append(',')
            if (indent >= 0) {
                sb.append('\n')
                appendIndent(sb, indent + 1)
            }
            writeValue(sb, item, if (indent >= 0) indent + 1 else -1)
        }
        if (indent >= 0) {
            sb.append('\n')
            appendIndent(sb, indent)
        }
        sb.append(']')
    }

    private fun writeObject(
        sb: Appendable,
        fields: Map<String, JsonValue>,
        indent: Int,
    ) {
        if (fields.isEmpty()) {
            sb.append("{}")
            return
        }
        sb.append('{')
        var first = true
        for ((k, v) in fields) {
            if (!first) sb.append(',')
            first = false
            if (indent >= 0) {
                sb.append('\n')
                appendIndent(sb, indent + 1)
            }
            writeEscapedString(sb, k)
            sb.append(if (indent >= 0) ": " else ":")
            writeValue(sb, v, if (indent >= 0) indent + 1 else -1)
        }
        if (indent >= 0) {
            sb.append('\n')
            appendIndent(sb, indent)
        }
        sb.append('}')
    }

    private fun writeEscapedString(
        sb: Appendable,
        text: String,
    ) {
        sb.append('"')
        for (ch in text) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else ->
                    if (ch.code < CONTROL_CHAR_LIMIT) {
                        sb.append("\\u").append(ch.code.toString(RADIX_HEX).padStart(HEX_PAD_LEN, '0'))
                    } else {
                        sb.append(ch)
                    }
            }
        }
        sb.append('"')
    }

    private class Parser(
        private val src: String,
    ) {
        private var pos = 0
        private var depth = 0

        fun parseRoot(): JsonValue {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            require(pos == src.length) { "Unexpected trailing characters at position $pos" }
            return value
        }

        private fun parseValue(): JsonValue {
            skipWhitespace()
            require(pos < src.length) { "Unexpected end of JSON input" }
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JsonValue.JsonString(parseString())
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected character '$ch' at position $pos")
            }
        }

        private fun parseObject(): JsonValue.JsonObject {
            enterContainer()
            return try {
                pos++
                skipWhitespace()
                val map = linkedMapOf<String, JsonValue>()
                if (peek('}')) {
                    pos++
                    return JsonValue.JsonObject(map)
                }
                while (true) {
                    skipWhitespace()
                    require(peek('"')) { "Expected string key at position $pos" }
                    val key = parseString()
                    skipWhitespace()
                    require(consume(':')) { "Expected ':' after key at position $pos" }
                    map[key] = parseValue()
                    skipWhitespace()
                    if (consume('}')) break
                    require(consume(',')) { "Expected ',' or '}' at position $pos" }
                }
                JsonValue.JsonObject(map)
            } finally {
                depth--
            }
        }

        private fun parseArray(): JsonValue.JsonArray {
            enterContainer()
            return try {
                pos++
                skipWhitespace()
                val list = mutableListOf<JsonValue>()
                if (peek(']')) {
                    pos++
                    return JsonValue.JsonArray(list)
                }
                while (true) {
                    list += parseValue()
                    skipWhitespace()
                    if (consume(']')) break
                    require(consume(',')) { "Expected ',' or ']' at position $pos" }
                }
                JsonValue.JsonArray(list)
            } finally {
                depth--
            }
        }

        private fun enterContainer() {
            depth++
            require(depth <= MAX_DEPTH) { "JSON nesting exceeds maximum depth of $MAX_DEPTH" }
        }

        private fun parseString(): String {
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    sb.append(parseEscape())
                } else {
                    require(ch.code >= CONTROL_CHAR_LIMIT) {
                        "Unescaped control character in string at position ${pos - 1}"
                    }
                    sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string literal")
        }

        private fun parseEscape(): Char {
            require(pos < src.length) { "Unterminated escape sequence" }
            return when (val esc = src[pos++]) {
                '"', '\\', '/' -> esc
                'b' -> '\b'
                'f' -> '\u000C'
                'n' -> '\n'
                'r' -> '\r'
                't' -> '\t'
                'u' -> {
                    require(pos + HEX_PAD_LEN <= src.length) { "Invalid unicode escape at $pos" }
                    val hex = src.substring(pos, pos + HEX_PAD_LEN)
                    pos += HEX_PAD_LEN
                    hex.toInt(RADIX_HEX).toChar()
                }
                else -> throw IllegalArgumentException("Invalid escape '\\$esc' at position $pos")
            }
        }

        private fun parseBoolean(): JsonValue.JsonBoolean {
            val isTrue = src.startsWith("true", pos)
            val isFalse = !isTrue && src.startsWith("false", pos)
            require(isTrue || isFalse) { "Invalid boolean at position $pos" }
            pos += if (isTrue) "true".length else "false".length
            return JsonValue.JsonBoolean(isTrue)
        }

        private fun parseNull(): JsonValue.JsonNull {
            require(src.startsWith("null", pos)) { "Invalid null literal at position $pos" }
            pos += "null".length
            return JsonValue.JsonNull
        }

        private fun parseNumber(): JsonValue.JsonNumber {
            val start = pos
            if (peek('-')) pos++
            require(isDigitAt(pos)) { "Expected digit in number at position $pos" }
            if (src[pos] == '0') {
                pos++
                require(!isDigitAt(pos)) { "Leading zero in number at position $start" }
            } else {
                consumeDigits()
            }
            if (peek('.')) {
                pos++
                require(isDigitAt(pos)) { "Expected digit after decimal at $pos" }
                consumeDigits()
            }
            if (peek('e') || peek('E')) {
                pos++
                if (peek('+') || peek('-')) pos++
                require(isDigitAt(pos)) { "Expected digit in exponent at $pos" }
                consumeDigits()
            }
            val raw = src.substring(start, pos)
            val value = requireNotNull(raw.toDoubleOrNull()?.takeIf { it.isFinite() }) { "Invalid number '$raw'" }
            return JsonValue.JsonNumber(raw, value)
        }

        private fun isDigitAt(index: Int): Boolean = index < src.length && src[index].isDigit()

        private fun consumeDigits() {
            while (isDigitAt(pos)) pos++
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(c: Char): Boolean = pos < src.length && src[pos] == c

        private fun consume(c: Char): Boolean {
            if (!peek(c)) return false
            pos++
            return true
        }
    }
}

fun jsonObj(vararg pairs: Pair<String, JsonValue?>): JsonValue.JsonObject {
    val map = linkedMapOf<String, JsonValue>()
    for ((k, v) in pairs) {
        map[k] = v ?: JsonValue.JsonNull
    }
    return JsonValue.JsonObject(map)
}

fun String?.toJson(): JsonValue = if (this == null) JsonValue.JsonNull else JsonValue.JsonString(this)

fun Number?.toJson(): JsonValue {
    if (this == null) return JsonValue.JsonNull
    val doubleValue = toDouble()
    require(doubleValue.isFinite()) { "JSON numbers must be finite, got $this" }
    return JsonValue.JsonNumber(this.toString(), doubleValue)
}

fun Boolean?.toJson(): JsonValue = if (this == null) JsonValue.JsonNull else JsonValue.JsonBoolean(this)

fun <T> List<T>.toJsonArray(mapper: (T) -> JsonValue): JsonValue.JsonArray = JsonValue.JsonArray(map(mapper))
