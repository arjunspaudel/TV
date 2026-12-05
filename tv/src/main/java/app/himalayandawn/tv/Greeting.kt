package app.himalayandawn.tv

/** Nepali greeting for an hour of the day (0-23). */
fun greetingFor(hour: Int): String = when (hour) {
    in 5..11 -> "शुभ प्रभात"
    in 12..16 -> "शुभ दिन"
    in 17..20 -> "शुभ सन्ध्या"
    else -> "शुभ रात्रि"
}
