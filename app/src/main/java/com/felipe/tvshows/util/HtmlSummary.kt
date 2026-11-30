package com.felipe.tvshows.util

/**
 * O `summary` do TVmaze vem em HTML, por exemplo:
 *   "<p><b>Postman Pat</b> was based on a series of books by John Cunliffe&#39;s...</p>"
 *
 * Este parser transforma isso em parágrafos com trechos em negrito/itálico, sem tags.
 * Por que não usar HtmlCompat.fromHtml do Android? Porque ele depende do framework Android
 * e não roda num teste unitário comum de JVM. Escrito em Kotlin puro, ele é testável
 * (veja HtmlSummaryTest) e a tela só converte o resultado em texto estilizado.
 *
 * Suporta o que o TVmaze usa na prática: <p>, <br>, <b>/<strong>, <i>/<em> e entidades
 * (&amp; &quot; &#39; &nbsp; &#8217; ...). Qualquer outra tag é removida, o texto fica.
 */
object HtmlSummary {

    data class Span(val text: String, val bold: Boolean = false, val italic: Boolean = false)

    /** Um parágrafo é uma lista de trechos com estilo. */
    data class Paragraph(val spans: List<Span>) {
        val plainText: String get() = spans.joinToString("") { it.text }
    }

    private val tagRegex = Regex("<\\s*(/?)\\s*([a-zA-Z0-9]+)[^>]*>")

    fun parse(html: String?): List<Paragraph> {
        if (html.isNullOrBlank()) return emptyList()

        val paragraphs = mutableListOf<Paragraph>()
        var current = mutableListOf<Span>()
        var bold = 0
        var italic = 0
        val buffer = StringBuilder()

        fun flushText() {
            if (buffer.isEmpty()) return
            val text = decodeEntities(buffer.toString()).replace(Regex("\\s+"), " ")
            buffer.clear()
            if (text.isEmpty()) return
            current.add(Span(text, bold = bold > 0, italic = italic > 0))
        }

        fun closeParagraph() {
            flushText()
            val spans = trim(current)
            if (spans.isNotEmpty()) paragraphs.add(Paragraph(spans))
            current = mutableListOf()
        }

        var index = 0
        for (match in tagRegex.findAll(html)) {
            buffer.append(html, index, match.range.first)
            index = match.range.last + 1
            val closing = match.groupValues[1] == "/"
            when (match.groupValues[2].lowercase()) {
                "p", "div", "li", "ul", "ol", "h1", "h2", "h3", "h4" -> closeParagraph()
                "br" -> { flushText(); current.add(Span("\n")) }
                "b", "strong" -> { flushText(); bold = (bold + if (closing) -1 else 1).coerceAtLeast(0) }
                "i", "em" -> { flushText(); italic = (italic + if (closing) -1 else 1).coerceAtLeast(0) }
                else -> Unit // tag desconhecida: ignora a tag e mantém o texto
            }
        }
        buffer.append(html, index, html.length)
        closeParagraph()
        return paragraphs
    }

    /** Tira espaços sobrando no começo e no fim do parágrafo, mantendo os estilos. */
    private fun trim(spans: List<Span>): List<Span> {
        val list = spans.toMutableList()
        while (list.isNotEmpty() && list.first().text.isBlank()) list.removeAt(0)
        while (list.isNotEmpty() && list.last().text.isBlank()) list.removeAt(list.lastIndex)
        if (list.isEmpty()) return list
        list[0] = list[0].copy(text = list[0].text.trimStart())
        list[list.lastIndex] = list.last().copy(text = list.last().text.trimEnd())
        return list.map { if (it.text == "\n") it else it.copy(text = it.text.replace(" \n", "\n")) }
    }

    private val namedEntities = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'",
        "nbsp" to " ", "hellip" to "…", "mdash" to "—", "ndash" to "–",
        "rsquo" to "’", "lsquo" to "‘", "rdquo" to "”", "ldquo" to "“",
    )
    private val entityRegex = Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);")

    fun decodeEntities(text: String): String = entityRegex.replace(text) { match ->
        val body = match.groupValues[1]
        when {
            body.startsWith("#x") || body.startsWith("#X") ->
                body.drop(2).toIntOrNull(16)?.let(::codePointToString) ?: match.value
            body.startsWith("#") ->
                body.drop(1).toIntOrNull()?.let(::codePointToString) ?: match.value
            else -> namedEntities[body.lowercase()] ?: match.value
        }
    }

    /**
     * `Character.toChars` lança exceção para um número fora do Unicode (ex.: `&#99999999;`).
     * Nesse caso devolve null e a entidade fica como veio, em vez de derrubar o detalhe.
     */
    private fun codePointToString(codePoint: Int): String? =
        runCatching { String(Character.toChars(codePoint)) }.getOrNull()
}
