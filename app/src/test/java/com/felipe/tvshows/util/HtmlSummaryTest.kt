package com.felipe.tvshows.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlSummaryTest {

    @Test
    fun `remove as tags e mantem negrito`() {
        val result = HtmlSummary.parse("<p><b>Postman Pat</b> was based on a series of books.</p>")

        assertEquals(1, result.size)
        assertEquals("Postman Pat was based on a series of books.", result[0].plainText)
        assertTrue(result[0].spans.first().bold)
        assertEquals(false, result[0].spans.last().bold)
    }

    @Test
    fun `cada tag p vira um paragrafo`() {
        val result = HtmlSummary.parse("<p>Primeiro.</p><p>Segundo <i>em itálico</i>.</p>")

        assertEquals(listOf("Primeiro.", "Segundo em itálico."), result.map { it.plainText })
        assertTrue(result[1].spans.any { it.italic && it.text == "em itálico" })
    }

    @Test
    fun `decodifica entidades HTML`() {
        val result = HtmlSummary.parse("<p>Tom &amp; Jerry&#39;s &quot;show&quot;&nbsp;&#8217;</p>")

        assertEquals("Tom & Jerry's \"show\" ’", result.single().plainText)
    }

    @Test
    fun `summary nulo ou vazio vira lista vazia`() {
        assertTrue(HtmlSummary.parse(null).isEmpty())
        assertTrue(HtmlSummary.parse("   ").isEmpty())
        assertTrue(HtmlSummary.parse("<p></p>").isEmpty())
    }

    @Test
    fun `texto sem tags vira um paragrafo so`() {
        assertEquals("Só texto", HtmlSummary.parse("  Só texto ").single().plainText)
    }
}
