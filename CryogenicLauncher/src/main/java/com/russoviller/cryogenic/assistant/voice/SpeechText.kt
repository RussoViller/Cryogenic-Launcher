package com.russoviller.cryogenic.assistant.voice

import com.russoviller.cryogenic.assistant.ZhScript

/** Como o texto dela vira pedaços de fala: sempre frases (ou um trecho até uma vírgula), nunca uma palavra solta. */
internal object SpeechText {
    //em chinês não há espaço depois do ponto
    private val END = Regex("[.!?…][\"')]*(?=\\s)|\\n|[。！？][”」』’）]*")
    private val COMMA = Regex("[,;:](?=\\s)|[，；：]")
    private val SPLIT = Regex("(?<=[.!?…])\\s+|(?<=[。！？])(?![。！？”」』’）])")
    /** menor que isto, a frase vai junto com a próxima */
    private const val SHORT = 24
    /** letras que já valem um corte numa vírgula: no começo pouco (para ela responder logo), depois só se a frase for comprida */
    private const val FIRST = 34
    private const val MIDDLE = 75
    /** sem ponto nem vírgula até aqui, corta num espaço */
    private const val LONG = 170

    /** O tamanho da fala em letras: um caractere chinês é uma sílaba inteira, e vale por três. */
    fun weight(text: String): Int = text.length + 2 * text.count(ZhScript::isHan)

    /** quantos caracteres de [text] cabem em [max] letras */
    private fun reach(text: String, max: Int): Int { var w = 0; for ((i, c) in text.withIndex()) { w += if (ZhScript.isHan(c)) 3 else 1; if (w > max) return i }; return text.length }

    /**
     * Onde cortar o texto que a IA ainda está escrevendo: o fim da última frase completa, ou uma vírgula se a frase é comprida.
     * 0 = ainda não dá. [pending] = o que ainda não foi mandado para a voz; [first] = é o começo da resposta.
     */
    fun cut(pending: String, first: Boolean): Int {
        val end = END.findAll(pending).lastOrNull()?.let { it.range.last + 1 } ?: 0
        if (weight(pending.substring(0, end)) >= SHORT) return end
        //depois da vírgula tem que sobrar texto, senão o resto da frase vira uma palavra solta
        val from = if (first) FIRST else MIDDLE
        COMMA.findAll(pending).map { it.range.last + 1 }.firstOrNull { weight(pending.substring(0, it)) >= from && weight(pending.substring(it)) > 12 }?.let { return it }
        if (weight(pending) < LONG) return 0
        val far = reach(pending, LONG)
        return pending.lastIndexOf(' ', far).takeIf { it > far / 3 }?.plus(1) ?: far
    }

    /** Separa um texto em pedaços de até [max] letras, juntando as frases curtinhas ([join]) com a vizinha. */
    fun pieces(text: String, max: Int, join: Boolean = true): List<String> {
        val out = ArrayList<String>()
        for (s in text.split(SPLIT)) {
            var rest = s.trim()
            while (weight(rest) > max) {
                val far = reach(rest, max)
                val at = maxOf(rest.lastIndexOf(", ", far), rest.lastIndexOf('，', far - 1), rest.lastIndexOf('；', far - 1)).takeIf { it > far / 4 } ?: rest.lastIndexOf(' ', far).takeIf { it > far / 4 } ?: (far - 1)
                out += rest.substring(0, at + 1).trim(); rest = rest.substring(at + 1).trim()
            }
            if (rest.isEmpty()) continue
            val last = out.lastOrNull()
            if (join && last != null && (weight(last) < SHORT || weight(rest) < SHORT) && weight(last) + weight(rest) < max) out[out.size - 1] = if (last.last() in "。！？，；") last + rest else "$last $rest"
            else out += rest
        }
        return out
    }
}
