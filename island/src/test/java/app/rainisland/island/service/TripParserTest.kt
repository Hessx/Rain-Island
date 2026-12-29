package app.rainisland.island.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Invented wording. Replace it with lines from RideLog, without personal details. */
class TripParserTest {
    private val food = "br.com.brainweb.ifood"

    @Test fun `reads minutes`() =
        assertEquals("12 min", TripParser.parse(food, "Pedido a caminho", "Chega em 12 min")?.eta)

    @Test fun `reads the end of a time window`() =
        assertEquals("19:55", TripParser.parse(food, "Em preparo", "Previsão 19:40 - 19:55")?.eta)

    @Test fun `no time means no invented time`() =
        assertNull(TripParser.parse("com.ubercab", "Motorista a caminho", "", ongoing = true)!!.eta)

    @Test fun `skips offers, finished orders and other apps`() {
        assertNull(TripParser.parse(food, "Cupom de 20 reais", "Só hoje, por 30 min"))
        assertNull(TripParser.parse(food, "Pedido entregue", "Avalie o restaurante"))
        assertNull(TripParser.parse("com.example", "A caminho", "12 min"))
    }
}
