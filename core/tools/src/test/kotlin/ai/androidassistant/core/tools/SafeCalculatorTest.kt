package ai.androidassistant.core.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SafeCalculatorTest {
    private val calculator = SafeCalculator()

    @Test fun respectsOperatorPrecedence() {
        assertEquals(14.0, calculator.evaluate("2 + 3 * 4"), 0.000001)
    }

    @Test fun supportsParenthesesAndUnaryMinus() {
        assertEquals(-9.0, calculator.evaluate("-(2 + 1) * 3"), 0.000001)
    }

    @Test fun rejectsDivisionByZero() {
        assertThrows(IllegalArgumentException::class.java) {
            calculator.evaluate("10 / 0")
        }
    }

    @Test fun rejectsCodeLikeInput() {
        assertThrows(IllegalArgumentException::class.java) {
            calculator.evaluate("1 + System.exit(0)")
        }
    }

    @Test fun rejectsExcessiveInput() {
        assertThrows(IllegalArgumentException::class.java) {
            calculator.evaluate("1".repeat(161))
        }
    }
}
