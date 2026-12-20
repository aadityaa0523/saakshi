package app.saakshi.core

/**
 * Minimal, pure-Kotlin RFC-8259 JSON parser so app.saakshi.core remains 100% Android-free
 * and requires no external JSON dependencies.
 */
object MiniJsonParser {

    fun parse(input: String): Any? {
        val reader = Reader(input)
        val value = reader.readValue()
        reader.skipWhitespace()
        require(reader.isAtEnd) { "Unexpected trailing characters in JSON at ${reader.pos}" }
        return value
    }

    private class Reader(private val text: String) {
        var pos: Int = 0
        val isAtEnd: Boolean get() = pos >= text.length

        fun skipWhitespace() {
            while (!isAtEnd && text[pos].isWhitespace()) pos++
        }

        private var depth = 0

        fun readValue(): Any? {
            require(++depth <= 32) { "JSON nesting too deep" }
            return try { readNext() } finally { depth-- }
        }

        private fun readNext(): Any? {
            skipWhitespace()
            require(!isAtEnd) { "Unexpected end of JSON" }
            return when (val ch = text[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                '-', in '0'..'9' -> readNumber()
                else -> throw IllegalArgumentException("Unexpected JSON char '$ch' at $pos")
            }
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // '{'
            skipWhitespace()
            val map = linkedMapOf<String, Any?>()
            if (!isAtEnd && text[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                require(!isAtEnd && text[pos] == '"') { "Expected string key at $pos" }
                val key = readString()
                skipWhitespace()
                require(!isAtEnd && text[pos] == ':') { "Expected ':' at $pos" }
                pos++
                map[key] = readValue()
                skipWhitespace()
                require(!isAtEnd) { "Unterminated object at $pos" }
                when (text[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun readArray(): List<Any?> {
            pos++ // '['
            skipWhitespace()
            val list = mutableListOf<Any?>()
            if (!isAtEnd && text[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(readValue())
                skipWhitespace()
                require(!isAtEnd) { "Unterminated array at $pos" }
                when (text[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun readString(): String {
            pos++ // opening '"'
            val sb = StringBuilder()
            while (!isAtEnd) {
                val ch = text[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        require(!isAtEnd) { "Unterminated escape in string" }
                        when (val esc = text[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(pos + 4 <= text.length) { "Invalid unicode escape" }
                                val code = text.substring(pos, pos + 4).toInt(16)
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape \\$esc")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun readBoolean(): Boolean {
            return if (text.startsWith("true", pos)) {
                pos += 4
                true
            } else if (text.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalArgumentException("Invalid boolean at $pos")
            }
        }

        private fun readNull(): Any? {
            require(text.startsWith("null", pos)) { "Invalid null at $pos" }
            pos += 4
            return null
        }

        private fun readNumber(): Number {
            val start = pos
            if (text[pos] == '-') pos++
            while (!isAtEnd && text[pos].isDigit()) pos++
            var isDouble = false
            if (!isAtEnd && text[pos] == '.') {
                isDouble = true
                pos++
                while (!isAtEnd && text[pos].isDigit()) pos++
            }
            if (!isAtEnd && (text[pos] == 'e' || text[pos] == 'E')) {
                isDouble = true
                pos++
                if (!isAtEnd && (text[pos] == '+' || text[pos] == '-')) pos++
                while (!isAtEnd && text[pos].isDigit()) pos++
            }
            val raw = text.substring(start, pos)
            return if (isDouble) {
                raw.toDouble()
            } else {
                raw.toLongOrNull() ?: raw.toDouble()
            }
        }
    }
}
