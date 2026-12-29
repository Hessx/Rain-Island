package app.rainisland.island.service

/** What a ride or delivery notification says, once the noise is gone. */
data class Trip(val status: String, val text: String, val eta: String?, val progress: Float?)

/**
 * Reads ride and delivery notifications. Plain Kotlin, so it can be tested
 * without a phone. The wording rules are a first guess: correct them with the
 * notifications RideLog records.
 */
object TripParser {
    // Check these against the package names in RideLog.
    val Apps = setOf("com.ubercab", "com.taxis99", "br.com.brainweb.ifood")

    private val promo = Regex("""cupom|desconto|promo|oferta|gr[áa]tis|% off|ganhe""", RegexOption.IGNORE_CASE)
    private val finished = Regex("""entregue|conclu[íi]d|finalizad|cancelad|avalie|recibo|delivered|completed""", RegexOption.IGNORE_CASE)
    private val moving = Regex(
        """a caminho|saiu para entrega|chega|chegou|chegando|preparo|preparando|confirmad|motorista|entregador|on the way|arriving""",
        RegexOption.IGNORE_CASE,
    )
    private val minutes = Regex("""\b(\d{1,3})\s*min""", RegexOption.IGNORE_CASE)
    private val clock = Regex("""\b(?:[01]?\d|2[0-3])[:h][0-5]\d\b""")

    /** Null means this is not a trip in progress. */
    fun parse(pkg: String, title: String, text: String, progress: Int = 0, max: Int = 0, ongoing: Boolean = false): Trip? {
        if (pkg !in Apps) return null
        val all = "$title $text"
        if (promo.containsMatchIn(all) || finished.containsMatchIn(all)) return null
        val eta = minutes.find(all)?.let { "${it.groupValues[1]} min" } ?: clock.findAll(all).lastOrNull()?.value
        if (!ongoing && eta == null && !moving.containsMatchIn(all)) return null
        return Trip(
            status = title.ifEmpty { text },
            text = if (title.isEmpty()) "" else text,
            eta = eta,
            progress = if (max > 0) (progress.toFloat() / max).coerceIn(0f, 1f) else null,
        )
    }
}
