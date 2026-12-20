package app.saakshi.core

/** Fictional scenes, never routed to a live service. Each set contains one unchanged report. */
data class RepeatDrill(val sign: String, val toward: String, val code: String,
                       val heardToward: String, val heardCode: String) {
    val result get() = compareReadback(code, toward, heardCode, heardToward)

    companion object {
        fun round(index: Int, variant: Int): RepeatDrill {
            require(index in 0..2 && variant in 0..2)
            val sign = listOf(RoadDrill.LANDMARK, "Exit 24", "Pillar 61")[index]
            val direction = if (index == 1) RoadDrill.OTHER_SIDE else RoadDrill.TOWARD
            val reverse = if (index == 1) RoadDrill.TOWARD else RoadDrill.OTHER_SIDE
            val pin = requireNotNull(DigiPin.encode(RoadDrill.LAT + index * .001, RoadDrill.LON))
            val wrong = pin.replaceRange(5, 6, if (pin[5] == 'C') "9" else "C")
            return RepeatDrill(sign, direction, pin, if (variant == 0) reverse else direction,
                if (variant == 1) wrong else pin)
        }
    }
}
