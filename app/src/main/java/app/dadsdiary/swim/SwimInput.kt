package app.dadsdiary.swim

/** How Dad enters a swim: straight metres, or lengths of a pool. */
enum class SwimUnit { Metres, Lengths }

sealed interface SwimInputResult {
    /** The box was left empty: no swim. */
    data object Empty : SwimInputResult
    data class Ok(val metres: Int, val lengths: Int?, val poolMetres: Int?) : SwimInputResult
    data class Invalid(val message: String) : SwimInputResult
}

object SwimInput {
    const val MAX_METRES = 20_000
    const val MAX_LENGTHS = 1_000
    val POOL_RANGE = 10..100

    /** Reads what was typed. Spaces and thousands commas are allowed ("1,150"). */
    fun parse(amount: String, unit: SwimUnit, pool: String): SwimInputResult {
        val a = amount.filterNot { it == ',' || it.isWhitespace() }
        if (a.isEmpty()) return SwimInputResult.Empty
        val n = a.toIntOrNull()
        if (n == null || n <= 0) return SwimInputResult.Invalid("Please enter a whole number, like 1000.")
        return when (unit) {
            SwimUnit.Metres ->
                if (n > MAX_METRES) SwimInputResult.Invalid("That's more than ${"%,d".format(MAX_METRES)} metres. Please check the number.")
                else SwimInputResult.Ok(n, null, null)
            SwimUnit.Lengths -> {
                if (n > MAX_LENGTHS) return SwimInputResult.Invalid("That's a lot of lengths. Please check the number.")
                val p = pool.filterNot { it.isWhitespace() }.toIntOrNull()
                if (p == null || p !in POOL_RANGE) {
                    return SwimInputResult.Invalid("Pool length should be between ${POOL_RANGE.first} and ${POOL_RANGE.last} metres.")
                }
                SwimInputResult.Ok(n * p, n, p)
            }
        }
    }
}
