package com.example.androidreal_timestockwatchlist.data

import com.example.androidreal_timestockwatchlist.data.remote.websocket.FinnhubMessageParser
import com.example.androidreal_timestockwatchlist.data.remote.websocket.ParsedMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinnhubMessageParserTest {
    private val parser = FinnhubMessageParser()

    private fun trades(text: String) = (parser.parse(text) as ParsedMessage.Trades).updates

    @Test
    fun `parses a single trade`() {
        val updates = trades("""{"data":[{"p":189.52,"s":"AAPL","t":1700000000000,"v":100,"c":["1"]}],"type":"trade"}""")
        assertEquals(1, updates.size)
        assertEquals("AAPL", updates[0].symbol)
        assertEquals(189.52, updates[0].price, 0.0)
        assertEquals(1700000000000L, updates[0].timestampMillis)
        assertEquals(100.0, updates[0].volume, 0.0)
    }

    @Test
    fun `parses several trades in one message in order`() {
        val updates = trades(
            """{"data":[{"p":1.0,"s":"A","t":1,"v":1},{"p":2.0,"s":"B","t":2,"v":1},{"p":3.0,"s":"A","t":3,"v":1}],"type":"trade"}""",
        )
        assertEquals(listOf("A", "B", "A"), updates.map { it.symbol })
        assertEquals(listOf(1.0, 2.0, 3.0), updates.map { it.price })
    }

    @Test
    fun `normalizes symbol case`() {
        assertEquals("MSFT", trades("""{"data":[{"p":10.0,"s":"msft","t":1,"v":1}],"type":"trade"}""")[0].symbol)
    }

    @Test
    fun `skips trades with missing or invalid fields but keeps valid ones`() {
        val updates = trades(
            """{"data":[{"s":"NOPRICE","t":1},{"p":5.0,"t":1},{"p":-3.0,"s":"NEG","t":1},{"p":0,"s":"ZERO","t":1},{"p":7.5,"s":"OK","t":1}],"type":"trade"}""",
        )
        assertEquals(listOf("OK"), updates.map { it.symbol })
    }

    @Test
    fun `ping messages are ignored`() {
        assertEquals(ParsedMessage.Ignored, parser.parse("""{"type":"ping"}"""))
    }

    @Test
    fun `empty trade list is ignored`() {
        assertEquals(ParsedMessage.Ignored, parser.parse("""{"data":[],"type":"trade"}"""))
        assertEquals(ParsedMessage.Ignored, parser.parse("""{"type":"trade"}"""))
    }

    @Test
    fun `malformed and unexpected input never throws`() {
        listOf("", "   ", "not json", "{", "[]", "null", """{"type":"trade","data":"oops"}""", """{"data":[{"p":"abc","s":1}],"type":"trade"}""")
            .forEach { assertEquals("input: $it", ParsedMessage.Ignored, parser.parse(it)) }
    }

    @Test
    fun `provider error messages are surfaced`() {
        val message = parser.parse("""{"msg":"Invalid API key","type":"error"}""")
        assertTrue(message is ParsedMessage.ProviderError)
        assertEquals("Invalid API key", (message as ParsedMessage.ProviderError).message)
    }

    @Test
    fun `unknown fields are tolerated`() {
        assertEquals(1, trades("""{"data":[{"p":1.5,"s":"X","t":1,"v":1,"extra":true}],"type":"trade","foo":1}""").size)
    }
}
