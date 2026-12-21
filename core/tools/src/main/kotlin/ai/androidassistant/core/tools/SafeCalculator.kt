package ai.androidassistant.core.tools

/**
 * Small arithmetic parser. Supports + - * / % and parentheses.
 * It never evaluates Kotlin/JavaScript or invokes system commands.
 */
class SafeCalculator {
    fun evaluate(expression: String): Double {
        require(expression.length in 1..160) { "Expression length is invalid." }
        val parser = Parser(expression)
        val value = parser.parseExpression()
        parser.skipWhitespace()
        require(parser.atEnd()) { "Unexpected characters in expression." }
        require(value.isFinite()) { "Result is not finite." }
        return value
    }

    private class Parser(private val input: String) {
        private var index = 0
        fun atEnd() = index >= input.length
        fun skipWhitespace() {
            while (!atEnd() && input[index].isWhitespace()) index++
        }

        fun parseExpression(): Double {
            var value = parseTerm()
            while (true) {
                skipWhitespace()
                value = when {
                    consume('+') -> value + parseTerm()
                    consume('-') -> value - parseTerm()
                    else -> return value
                }
                checkFinite(value)
            }
        }

        private fun parseTerm(): Double {
            var value = parseUnary()
            while (true) {
                skipWhitespace()
                value = when {
                    consume('*') -> value * parseUnary()
                    consume('/') -> {
                        val divisor = parseUnary()
                        require(divisor != 0.0) { "Division by zero." }
                        value / divisor
                    }
                    consume('%') -> {
                        val divisor = parseUnary()
                        require(divisor != 0.0) { "Division by zero." }
                        value % divisor
                    }
                    else -> return value
                }
                checkFinite(value)
            }
        }

        private fun parseUnary(): Double {
            skipWhitespace()
            return when {
                consume('+') -> parseUnary()
                consume('-') -> -parseUnary()
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Double {
            skipWhitespace()
            if (consume('(')) {
                val value = parseExpression()
                skipWhitespace()
                require(consume(')')) { "Missing closing parenthesis." }
                return value
            }
            val start = index
            var dotSeen = false
            while (!atEnd()) {
                val char = input[index]
                if (char.isDigit()) {
                    index++
                } else if (char == '.' && !dotSeen) {
                    dotSeen = true
                    index++
                } else {
                    break
                }
            }
            require(index > start) { "Expected a number." }
            return input.substring(start, index).toDouble()
        }

        private fun consume(char: Char): Boolean {
            if (!atEnd() && input[index] == char) {
                index++
                return true
            }
            return false
        }

        private fun checkFinite(value: Double) {
            require(value.isFinite()) { "Numeric overflow." }
        }
    }
}
