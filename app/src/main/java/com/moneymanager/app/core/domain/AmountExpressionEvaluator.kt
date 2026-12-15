package com.moneymanager.app.core.domain

import com.moneymanager.app.core.common.MoneyFormatter
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Exact BigDecimal arithmetic expression evaluator for the transaction calculator keypad.
 * Supports +, -, *, / (and Unicode ÷, ×, −) with standard operator precedence (* / before + -).
 * Never uses Double or Float.
 */
object AmountExpressionEvaluator {

    sealed interface EvalResult {
        data class Value(val amount: BigDecimal) : EvalResult
        data class Error(val message: String) : EvalResult
    }

    private const val DIVISION_SCALE = 8
    private val MAX_AMOUNT = BigDecimal("99999999999.99")

    fun normalize(raw: String): String = raw
        .replace('×', '*')
        .replace('x', '*')
        .replace('X', '*')
        .replace('÷', '/')
        .replace('−', '-')
        .replace(" ", "")

    fun isOperatorChar(c: Char): Boolean = c == '+' || c == '-' || c == '*' || c == '/'

    fun containsOperator(raw: String): Boolean {
        val norm = normalize(raw)
        if (norm.isEmpty()) return false
        return norm.drop(if (norm.startsWith('-')) 1 else 0).any { isOperatorChar(it) }
    }

    /**
     * Returns the operand after the last operator, useful for preventing duplicate decimals
     * inside a single number (e.g., "12.5+3.4" -> "3.4").
     */
    fun currentOperand(raw: String): String {
        val norm = normalize(raw)
        val idx = norm.indexOfLast { isOperatorChar(it) }
        return if (idx >= 0) norm.substring(idx + 1) else norm
    }

    /**
     * Evaluates an arithmetic expression. When [allowTrailingOperator] is true,
     * trailing operators (e.g. "500+") are trimmed so live preview stays smooth while typing.
     */
    fun evaluate(raw: String, allowTrailingOperator: Boolean = false): EvalResult? {
        var expr = normalize(raw)
        if (expr.isEmpty()) return null
        if (allowTrailingOperator) {
            while (expr.isNotEmpty() && isOperatorChar(expr.last())) {
                expr = expr.dropLast(1)
            }
        }
        if (expr.isEmpty()) return null
        if (isOperatorChar(expr.last())) {
            return EvalResult.Error("Complete the expression.")
        }

        val parser = Parser(expr)
        return try {
            val value = parser.parseExpression()
            if (!parser.isAtEnd()) {
                EvalResult.Error("Invalid expression.")
            } else if (value.abs() > MAX_AMOUNT) {
                EvalResult.Error("Amount exceeds maximum limit.")
            } else {
                EvalResult.Value(value)
            }
        } catch (e: ArithmeticException) {
            EvalResult.Error(e.message ?: "Cannot divide by 0.")
        } catch (e: IllegalArgumentException) {
            EvalResult.Error(e.message ?: "Invalid expression.")
        }
    }

    fun formatEditable(value: BigDecimal): String {
        val rounded = value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        val plain = if (rounded.compareTo(BigDecimal.ZERO) == 0) "0" else rounded.toPlainString()
        return plain
    }

    fun toMinorUnits(raw: String): Long? {
        return when (val res = evaluate(raw, allowTrailingOperator = true)) {
            is EvalResult.Value -> {
                if (res.amount <= BigDecimal.ZERO) return null
                MoneyFormatter.parseToMinorUnits(formatEditable(res.amount))
            }
            else -> null
        }
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= s.length

        private fun peek(): Char? = if (pos < s.length) s[pos] else null

        fun parseExpression(): BigDecimal {
            var left = parseTerm()
            while (true) {
                val op = peek()
                if (op == '+' || op == '-') {
                    pos++
                    val right = parseTerm()
                    left = if (op == '+') left.add(right) else left.subtract(right)
                } else {
                    break
                }
            }
            return left
        }

        private fun parseTerm(): BigDecimal {
            var left = parseFactor()
            while (true) {
                val op = peek()
                if (op == '*' || op == '/') {
                    pos++
                    val right = parseFactor()
                    if (op == '*') {
                        left = left.multiply(right)
                    } else {
                        if (right.compareTo(BigDecimal.ZERO) == 0) {
                            throw ArithmeticException("Cannot divide by 0.")
                        }
                        left = left.divide(right, DIVISION_SCALE, RoundingMode.HALF_UP)
                    }
                } else {
                    break
                }
            }
            return left
        }

        private fun parseFactor(): BigDecimal {
            val ch = peek() ?: throw IllegalArgumentException("Incomplete expression.")
            if (ch == '+') {
                pos++
                return parseFactor()
            }
            if (ch == '-') {
                pos++
                return parseFactor().negate()
            }
            val start = pos
            var dotSeen = false
            while (pos < s.length) {
                val c = s[pos]
                if (c.isDigit()) {
                    pos++
                } else if (c == '.' && !dotSeen) {
                    dotSeen = true
                    pos++
                } else {
                    break
                }
            }
            if (pos == start) {
                throw IllegalArgumentException("Invalid number.")
            }
            val token = s.substring(start, pos)
            if (token == ".") throw IllegalArgumentException("Invalid number.")
            return BigDecimal(token)
        }
    }
}
