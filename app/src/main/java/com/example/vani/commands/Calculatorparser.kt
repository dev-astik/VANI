package com.example.vani.commands

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Understands spoken and symbolic maths:
 * "calculate 25 plus 30"
 * "5 + 10"
 * "subtract 10 from 50"
 * "multiply 12 by 8"
 * "divide 100 by 5"
 */
object CalculatorParser {

    private val OPERATOR_WORDS = Regex(
        """\b(?:plus|minus|times|multiply|multiplied|divide|divided|add|subtract|take away|over|percent of)\b|[+\-*/%]"""
    )

    private val LEADING = Regex(
        """^(?:calculate|compute|solve|work out|what is|what s|whats|how much is|how much|tell me)\s+"""
    )

    private const val NUM = """(\d+(?:\.\d+)?)"""

    private val WAKE = Regex(
        """^(?:(?:hey|hi|hello|ok|okay)\s+)?(?:vani|vaani|controller|assistant)[,\s]+"""
    )

    private val NOISE_TAIL = Regex(
        """\s+(?:kitna\s+hota\s+hai|kitne\s+hote\s+hain|kitna\s+hoga|kitna\s+hai|kitne\s+hain|kya\s+hota\s+hai|kya\s+hoga|calculate\s+kar\s+do|calculate\s+karo|calculate|batao|bata\s+do|hota\s+hai|hoga)$"""
    )

    private const val ADD_V =
        """(?:add\s+karo|add\s+kar\s+do|ka\s+addition(?:\s+karo|\s+kar\s+do)?|ka\s+total|ka\s+sum|ka\s+yog)"""
    private const val SUB_V =
        """(?:ko\s+)?(?:minus\s+karo|minus\s+kar\s+do|ghatao|ghata\s+do|kam\s+karo|kam\s+kar\s+do|nikalo|nikal\s+do|subtract\s+karo|subtract\s+kar\s+do)"""

    /**
     * Turns Hinglish maths into the English sentences toExpression() knows:
     * "25 aur 30 add karo"          -> "add 25 and 30"
     * "50 mein se 20 ghatao"        -> "subtract 20 from 50"
     * "12 ko 8 se guna karo"        -> "multiply 12 by 8"
     * "100 ko 5 se bhaag karo"      -> "divide 100 by 5"
     * "500 ka 20 percent"           -> "20 percent of 500"
     * "25 plus 30 kitna hota hai"   -> "25 plus 30"
     */
    private fun hinglishToEnglish(input: String): String {

        var s = input
        repeat(2) { s = s.replace(NOISE_TAIL, "").trim() }

        Regex("^$NUM (?:aur|and) $NUM $ADD_V$").matchEntire(s)?.let {
            return "add ${it.groupValues[1]} and ${it.groupValues[2]}"
        }

        Regex("^$NUM mein $NUM (?:jodo|jod do|jod de|add karo)$").matchEntire(s)?.let {
            return "add ${it.groupValues[1]} and ${it.groupValues[2]}"
        }

        Regex("^$NUM (?:mein se|mein|se) $NUM $SUB_V$").matchEntire(s)?.let {
            return "subtract ${it.groupValues[2]} from ${it.groupValues[1]}"
        }

        Regex("^$NUM (?:aur|and) $NUM ka (?:subtraction|difference|antar)(?: karo| kar do)?$")
            .matchEntire(s)?.let {
                return "subtract ${it.groupValues[2]} from ${it.groupValues[1]}"
            }

        Regex("^$NUM ko $NUM se (?:guna|gunaa|multiply)(?: karo| kar do)?$").matchEntire(s)?.let {
            return "multiply ${it.groupValues[1]} by ${it.groupValues[2]}"
        }

        Regex("^$NUM (?:aur|and) $NUM ka (?:multiplication|guna|gunan|product)(?: karo| kar do)?$")
            .matchEntire(s)?.let {
                return "multiply ${it.groupValues[1]} by ${it.groupValues[2]}"
            }

        Regex("^$NUM ko $NUM se (?:bhaag|bhag|divide)(?: karo| kar do)?$").matchEntire(s)?.let {
            return "divide ${it.groupValues[1]} by ${it.groupValues[2]}"
        }

        Regex("^$NUM (?:aur|and) $NUM ka (?:division|bhaag|bhag)(?: karo| kar do)?$")
            .matchEntire(s)?.let {
                return "divide ${it.groupValues[1]} by ${it.groupValues[2]}"
            }

        Regex("^$NUM (?:ka|ke|ki) $NUM (?:percent|pratishat)$").matchEntire(s)?.let {
            return "${it.groupValues[2]} percent of ${it.groupValues[1]}"
        }

        return s
            .replace(Regex("""\b(?:guna|gunaa|into)\b"""), "times")
            .replace(Regex("""\b(?:bhaag|bhag)\b"""), "divided by")
    }

    private class Expr(
        val symbolic: String,
        val spoken: String
    )

    fun tryCalculate(cleanText: String): CommandResult? {

        val spaced = NumberWords.toDigits(
            cleanText.lowercase()
                .replace(WAKE, "")
                .trim()
                .trimEnd('?', '!', '.', ',')
        )
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(Regex("""\s*([+\-*/%])\s*"""), " $1 ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        // Hinglish -> the English forms handled below
        val text = hinglishToEnglish(spaced)

        if (!text.any { it.isDigit() } ||
            !OPERATOR_WORDS.containsMatchIn(text)
        ) {
            return null
        }

        val expression = toExpression(
            text.replace(LEADING, "").trim()
        ) ?: return null

        val value = try {
            Evaluator(expression.symbolic).evaluate()
        } catch (error: ArithmeticException) {
            return fail("Sorry, I can't divide by zero.")
        } catch (error: Exception) {
            return null
        }

        return ok("${expression.spoken} is ${format(value)}.")
    }

    private fun toExpression(t: String): Expr? {

        // Direct mathematical expressions:
        // 5 + 10, 20 - 5, 12 * 8, 100 / 5

        val directExpression = Regex(
            """^([\d.]+)\s*([+\-*/])\s*([\d.]+)$"""
        ).matchEntire(t)

        if (directExpression != null) {

            val (a, operator, b) =
                directExpression.destructured

            val spokenOperator = when (operator) {
                "+" -> "plus"
                "-" -> "minus"
                "*" -> "times"
                "/" -> "divided by"
                else -> return null
            }

            return Expr(
                "$a $operator $b",
                "$a $spokenOperator $b"
            )
        }

        // Subtract 10 from 50
        Regex("^subtract $NUM from $NUM$")
            .matchEntire(t)?.let {

                val (a, b) = it.destructured

                return Expr(
                    "$b - $a",
                    "$b minus $a"
                )
            }

        // Add 10 and 20
        Regex("^add $NUM (?:and|to|with) $NUM$")
            .matchEntire(t)?.let {

                val (a, b) = it.destructured

                return Expr(
                    "$a + $b",
                    "$a plus $b"
                )
            }

        // Multiply 12 by 8
        Regex("^multiply $NUM (?:by|and|with) $NUM$")
            .matchEntire(t)?.let {

                val (a, b) = it.destructured

                return Expr(
                    "$a * $b",
                    "$a times $b"
                )
            }

        // Divide 100 by 5
        Regex("^divide $NUM by $NUM$")
            .matchEntire(t)?.let {

                val (a, b) = it.destructured

                return Expr(
                    "$a / $b",
                    "$a divided by $b"
                )
            }

        // 20 percent of 500
        Regex("^$NUM percent of $NUM$")
            .matchEntire(t)?.let {

                val (a, b) = it.destructured

                return Expr(
                    "$b * $a / 100",
                    "$a percent of $b"
                )
            }

        // Convert spoken operators into symbols.

        val spoken = " $t "
            .replace(" take away ", " minus ")
            .replace(" multiplied by ", " times ")
            .replace(" over ", " divided by ")
            .trim()

        val symbolic = " $spoken "
            .replace(" plus ", " + ")
            .replace(" minus ", " - ")
            .replace(" times ", " * ")
            .replace(" divided by ", " / ")
            .trim()

        // Allow only valid mathematical characters.

        if (!Regex("""^[\d.\s+\-*/()]+$""").matches(symbolic)) {
            return null
        }

        if (!Regex("""[+\-*/]""").containsMatchIn(symbolic)) {
            return null
        }

        return Expr(symbolic, spoken)
    }

    private fun format(value: Double): String {

        if (value.isNaN() || value.isInfinite()) {
            return "not a number"
        }

        val rounded = Math.round(value)

        if (abs(value - rounded) < 1e-9) {
            return rounded.toString()
        }

        return BigDecimal(value)
            .setScale(6, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    /**
     * Evaluates mathematical expressions
     * using normal operator precedence.
     */
    private class Evaluator(
        private val s: String
    ) {

        private var pos = 0

        fun evaluate(): Double {

            val value = parseSum()

            skip()

            if (pos != s.length) {
                throw IllegalArgumentException("Unexpected text")
            }

            return value
        }

        private fun skip() {
            while (pos < s.length && s[pos].isWhitespace()) {
                pos++
            }
        }

        private fun peek(c: Char): Boolean {
            skip()
            return pos < s.length && s[pos] == c
        }

        private fun parseSum(): Double {

            var value = parseProduct()

            while (true) {

                value = when {

                    peek('+') -> {
                        pos++
                        value + parseProduct()
                    }

                    peek('-') -> {
                        pos++
                        value - parseProduct()
                    }

                    else -> return value
                }
            }
        }

        private fun parseProduct(): Double {

            var value = parseFactor()

            while (true) {

                value = when {

                    peek('*') -> {
                        pos++
                        value * parseFactor()
                    }

                    peek('/') -> {

                        pos++

                        val divisor = parseFactor()

                        if (divisor == 0.0) {
                            throw ArithmeticException("Divide by zero")
                        }

                        value / divisor
                    }

                    else -> return value
                }
            }
        }

        private fun parseFactor(): Double {

            skip()

            if (peek('-')) {
                pos++
                return -parseFactor()
            }

            if (peek('+')) {
                pos++
                return parseFactor()
            }

            if (peek('(')) {

                pos++

                val value = parseSum()

                if (!peek(')')) {
                    throw IllegalArgumentException("Missing closing bracket")
                }

                pos++

                return value
            }

            val start = pos

            while (
                pos < s.length &&
                (s[pos].isDigit() || s[pos] == '.')
            ) {
                pos++
            }

            if (start == pos) {
                throw IllegalArgumentException("Number expected")
            }

            return s.substring(start, pos).toDouble()
        }
    }
}