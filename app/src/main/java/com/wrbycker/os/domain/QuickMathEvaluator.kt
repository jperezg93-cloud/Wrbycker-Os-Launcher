package com.wrbycker.os.domain

import kotlin.math.abs

object QuickMathEvaluator {
    private val allowedRegex = Regex("^[0-9+\\-*/().\\s]+$")
    private val hasOperatorRegex = Regex("[+\\-*/]")

    fun evaluateOrNull(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.length < 3) return null
        if (!allowedRegex.matches(trimmed)) return null
        if (!hasOperatorRegex.containsMatchIn(trimmed)) return null

        val result = runCatching { Parser(trimmed).parse() }.getOrNull() ?: return null
        if (result.isNaN() || result.isInfinite()) return null

        return if (abs(result - result.toLong()) < 1e-9) {
            result.toLong().toString()
        } else {
            String.format("%.4f", result).trimEnd('0').trimEnd('.')
        }
    }

    private class Parser(private val expr: String) {
        private var pos = 0

        fun parse(): Double {
            val value = parseExpression()
            skipWhitespace()
            if (pos < expr.length) error("Unexpected character at $pos")
            return value
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                skipWhitespace()
                x = when {
                    consume('+') -> x + parseTerm()
                    consume('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                skipWhitespace()
                x = when {
                    consume('*') -> x * parseFactor()
                    consume('/') -> {
                        val divisor = parseFactor()
                        if (abs(divisor) < 1e-12) error("Division by zero")
                        x / divisor
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            skipWhitespace()
            if (consume('+')) return parseFactor()
            if (consume('-')) return -parseFactor()
            if (consume('(')) {
                val value = parseExpression()
                skipWhitespace()
                if (!consume(')')) error("Missing closing parenthesis")
                return value
            }
            val start = pos
            while (pos < expr.length && (expr[pos].isDigit() || expr[pos] == '.')) {
                pos++
            }
            if (start == pos) error("Expected number")
            return expr.substring(start, pos).toDouble()
        }

        private fun skipWhitespace() {
            while (pos < expr.length && expr[pos].isWhitespace()) pos++
        }

        private fun consume(ch: Char): Boolean {
            if (pos < expr.length && expr[pos] == ch) {
                pos++
                return true
            }
            return false
        }
    }
}
