package app.dadsdiary.golf

/** The scorecard details Dad can fill in or correct, checked before saving. */
data class CourseDetails(
    val name: String,
    val holes: Int?,
    val par: Int?,
    val courseRating: Double?,
    val slope: Int?,
    val yards: Int?,
    val notes: String?,
) {
    companion object {
        /** Returns the details, or a message saying what to fix. Blank boxes are fine. */
        fun parse(
            name: String, holes: String, par: String, rating: String, slope: String, yards: String, notes: String,
        ): Result<CourseDetails> {
            fun int(s: String) = s.trim().replace(",", "").takeIf { it.isNotEmpty() }?.toIntOrNull()
            fun bad(s: String) = s.isNotBlank() && int(s) == null
            val n = name.trim()
            if (n.isEmpty()) return fail("The course needs a name.")
            if (bad(holes) || int(holes)?.let { it !in 1..36 } == true) return fail("Holes should be a number like 9 or 18.")
            val h = int(holes)
            if (bad(par) || int(par)?.let { it !in 18..90 } == true) return fail("Par should be a number like 72.")
            val cr = rating.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.let { it.toDoubleOrNull() ?: return fail("Course rating should be like 70.4.") }
            if (cr != null && cr !in 20.0..85.0) return fail("Course rating should be like 70.4 (it's on the scorecard).")
            if (bad(slope) || int(slope)?.let { it !in 55..155 } == true) return fail("Slope should be between 55 and 155.")
            if (bad(yards) || int(yards)?.let { it !in 300..8500 } == true) return fail("Yards should be like 6,200.")
            return Result.success(
                CourseDetails(n, h, int(par), cr?.let { Math.round(it * 10) / 10.0 }, int(slope), int(yards), notes.trim().ifEmpty { null }),
            )
        }

        private fun fail(message: String) = Result.failure<CourseDetails>(IllegalArgumentException(message))
    }
}
