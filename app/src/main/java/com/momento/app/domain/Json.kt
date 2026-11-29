package com.momento.app.domain

/**
 * Minimal JSON reader and writer used by the backup format.
 *
 * Values are represented as: null, Boolean, Long, Double, String, List, and
 * Map with String keys. Written by hand so the domain layer has no Android or
 * third-party dependency and can be tested on the JVM.
 */
object Json {

    class ParseException(message: String) : Exception(message)

    private const val MAX_DEPTH = 32

    fun write(value: Any?): String {
        val out = StringBuilder()
        writeValue(out, value)
        return out.toString()
    }

    fun parse(text: String): Any? {
        val parser = Parser(text)
        val value = parser.readValue(depth = 0)
        parser.skipWhitespace()
        if (!parser.atEnd()) parser.fail("unexpected content after the JSON value")
        return value
    }

    private fun writeValue(out: StringBuilder, value: Any?) {
        when (value) {
            null -> out.append("null")
            is Boolean -> out.append(if (value) "true" else "false")
            is Int -> out.append(value)
            is Long -> out.append(value)
            is String -> writeString(out, value)
            is Map<*, *> -> {
                out.append('{')
                var first = true
                for ((key, item) in value) {
                    if (!first) out.append(',')
                    first = false
                    writeString(out, key as String)
                    out.append(':')
                    writeValue(out, item)
                }
                out.append('}')
            }
            is Iterable<*> -> {
                out.append('[')
                var first = true
                for (item in value) {
                    if (!first) out.append(',')
                    first = false
                    writeValue(out, item)
                }
                out.append(']')
            }
            else -> throw IllegalArgumentException("Unsupported JSON value: ${value::class.simpleName}")
        }
    }

    private fun writeString(out: StringBuilder, text: String) {
        out.append('"')
        for (ch in text) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else -> if (ch < ' ') {
                    out.append(String.format("\\u%04x", ch.code))
                } else {
                    out.append(ch)
                }
            }
        }
        out.append('"')
    }

    private class Parser(private val text: String) {
        private var pos = 0

        fun atEnd(): Boolean = pos >= text.length

        fun fail(message: String): Nothing = throw ParseException("$message (position $pos)")

        fun skipWhitespace() {
            while (pos < text.length) {
                val ch = text[pos]
                if (ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r') pos++ else break
            }
        }

        fun readValue(depth: Int): Any? {
            if (depth > MAX_DEPTH) fail("nesting is too deep")
            skipWhitespace()
            if (atEnd()) fail("unexpected end of input")
            return when (text[pos]) {
                '{' -> readObject(depth)
                '[' -> readArray(depth)
                '"' -> readString()
                't' -> readLiteral("true", true)
                'f' -> readLiteral("false", false)
                'n' -> readLiteral("null", null)
                else -> readNumber()
            }
        }

        private fun readLiteral(word: String, value: Any?): Any? {
            if (!text.startsWith(word, pos)) fail("invalid value")
            pos += word.length
            return value
        }

        private fun readObject(depth: Int): Map<String, Any?> {
            pos++ // consume '{'
            val result = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (!atEnd() && text[pos] == '}') {
                pos++
                return result
            }
            while (true) {
                skipWhitespace()
                if (atEnd() || text[pos] != '"') fail("expected a string key")
                val key = readString()
                skipWhitespace()
                if (atEnd() || text[pos] != ':') fail("expected ':' after key")
                pos++
                if (result.containsKey(key)) fail("duplicate key \"$key\"")
                result[key] = readValue(depth + 1)
                skipWhitespace()
                if (atEnd()) fail("unterminated object")
                when (text[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return result
                    }
                    else -> fail("expected ',' or '}'")
                }
            }
        }

        private fun readArray(depth: Int): List<Any?> {
            pos++ // consume '['
            val result = ArrayList<Any?>()
            skipWhitespace()
            if (!atEnd() && text[pos] == ']') {
                pos++
                return result
            }
            while (true) {
                result.add(readValue(depth + 1))
                skipWhitespace()
                if (atEnd()) fail("unterminated array")
                when (text[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return result
                    }
                    else -> fail("expected ',' or ']'")
                }
            }
        }

        private fun readString(): String {
            pos++ // consume opening quote
            val sb = StringBuilder()
            while (true) {
                if (atEnd()) fail("unterminated string")
                val ch = text[pos++]
                when {
                    ch == '"' -> return sb.toString()
                    ch == '\\' -> readEscape(sb)
                    ch < ' ' -> fail("control character inside a string")
                    else -> sb.append(ch)
                }
            }
        }

        private fun readEscape(sb: StringBuilder) {
            if (atEnd()) fail("unterminated escape")
            when (val escaped = text[pos++]) {
                '"', '\\', '/' -> sb.append(escaped)
                'b' -> sb.append('\b')
                'f' -> sb.append('\u000C')
                'n' -> sb.append('\n')
                'r' -> sb.append('\r')
                't' -> sb.append('\t')
                'u' -> {
                    if (pos + 4 > text.length) fail("incomplete unicode escape")
                    val hex = text.substring(pos, pos + 4)
                    if (!hex.all { Character.digit(it, 16) >= 0 }) fail("invalid unicode escape")
                    sb.append(hex.toInt(16).toChar())
                    pos += 4
                }
                else -> fail("invalid escape")
            }
        }

        private fun readNumber(): Any {
            val start = pos
            if (!atEnd() && text[pos] == '-') pos++
            if (atEnd() || !text[pos].isAsciiDigit()) fail("invalid value")
            if (text[pos] == '0') {
                pos++
            } else {
                while (!atEnd() && text[pos].isAsciiDigit()) pos++
            }
            var isInteger = true
            if (!atEnd() && text[pos] == '.') {
                isInteger = false
                pos++
                if (atEnd() || !text[pos].isAsciiDigit()) fail("invalid number")
                while (!atEnd() && text[pos].isAsciiDigit()) pos++
            }
            if (!atEnd() && (text[pos] == 'e' || text[pos] == 'E')) {
                isInteger = false
                pos++
                if (!atEnd() && (text[pos] == '+' || text[pos] == '-')) pos++
                if (atEnd() || !text[pos].isAsciiDigit()) fail("invalid number")
                while (!atEnd() && text[pos].isAsciiDigit()) pos++
            }
            val token = text.substring(start, pos)
            return if (isInteger) {
                token.toLongOrNull() ?: fail("number out of range")
            } else {
                token.toDouble()
            }
        }

        // Only ASCII digits are numbers; Character.isDigit also accepts Arabic-Indic digits.
        private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'
    }
}
