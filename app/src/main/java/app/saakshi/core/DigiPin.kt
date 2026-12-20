package app.saakshi.core

/**
 * Local Kotlin implementation of the India Post DIGIPIN grid (CEPT, Apache 2.0).
 * Reference INDIAPOST-gov/digipin a15339e. Uses integer cell indices rather than
 * iteratively changing geographic bounds. License in assets/licenses/DIGIPIN.txt.
 * A grid reference describes the measured position, not the accuracy of the GPS.
 */
object DigiPin {
    // Rows from south to north, columns from west to east.
    private const val ALPHABET = "LMPTK456J327FC98"
    private const val SIDE = 1 shl 20
    private const val SPAN = 36.0
    private const val SOUTH = 2.5
    private const val WEST = 63.5
    data class Center(val latitude: Double, val longitude: Double)

    fun encode(latitude: Double?, longitude: Double?): String? {
        if (latitude == null || longitude == null || latitude !in SOUTH..(SOUTH + SPAN) ||
            longitude !in WEST..(WEST + SPAN)) return null
        fun index(value: Double, start: Double) =
            ((value - start) * SIDE / SPAN).toInt().coerceIn(0, SIDE - 1)
        val y = index(latitude, SOUTH)
        val x = index(longitude, WEST)
        return buildString(10) {
            for (shift in 18 downTo 0 step 2) {
                append(ALPHABET[4 * ((y shr shift) and 3) + ((x shr shift) and 3)])
            }
        }
    }

    fun center(input: String): Center? {
        val code = input.trim()
        if (code.length != 10) return null
        var x = 0
        var y = 0
        for (symbol in code) {
            val cell = ALPHABET.indexOf(symbol.uppercaseChar())
            if (cell < 0) return null
            x = 4 * x + cell % 4
            y = 4 * y + cell / 4
        }
        return Center(SOUTH + (y + 0.5) * SPAN / SIDE, WEST + (x + 0.5) * SPAN / SIDE)
    }
}

/** Practice includes a deliberately incorrect road direction on the first read-back. */
object RoadDrill {
    const val LANDMARK = "Lake Gate 7"
    const val TOWARD = "Bengaluru"
    const val OTHER_SIDE = "Hyderabad"
    const val LAT = 17.4401
    const val LON = 78.3489
    const val ROAD = "NH 44"
    val code = requireNotNull(DigiPin.encode(LAT, LON))
}

enum class Readback { INCOMPLETE, INVALID_CODE, DIFFERENT_CODE, DIFFERENT_DIRECTION, MATCH }

fun compareReadback(code: String?, toward: String?, heardCode: String, heardToward: String): Readback {
    val expected = toward?.let(Landmark::clean)
    if (code == null || expected == null || heardCode.isBlank() || heardToward.isBlank())
        return Readback.INCOMPLETE
    if (DigiPin.center(heardCode) == null) return Readback.INVALID_CODE
    if (!code.equals(heardCode.trim(), ignoreCase = true)) return Readback.DIFFERENT_CODE
    if (!Landmark.sameSpelling(expected, heardToward))
        return Readback.DIFFERENT_DIRECTION
    return Readback.MATCH
}
