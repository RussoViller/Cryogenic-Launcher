package com.russoviller.cryogenic.assistant.voice

/**
 * Como a voz do aparelho deve ler, em mandarim, os nomes em inglês e as versões: "1.21.11" vira "一点二十一点十一", do jeito que se
 * fala. Só vale para a voz do aparelho: as vozes da nuvem recebem o texto original.
 */
internal object SpokenZh {
    private val names = listOf(
        //junto, a voz engole o "亲" ("qí nài de"); a vírgula aqui não vira pausa, só separa as duas sílabas
        "亲爱的" to "亲，爱的",
        "hyoka" to "希优卡", "zalith" to "扎利斯", "russo ?viller" to "Russo Viller", "gl4es" to "G L 四 E S", "mobile ?glues" to "Mobile Glues", "mobile ?gl" to "Mobile G L",
        "neo ?forge" to "Neo Forge", "opti ?fine" to "Opti Fine", "curse ?forge" to "Curse Forge", "chunk ?base" to "Chunk Base", "del ?chunk" to "Del Chunk", "cryo ?mods?" to "Cryo Mods",
        "tik ?tok" to "Tick Tock", "mod ?pack" to "mod pack", "\\.cryoconf" to "cryo conf", "\\.cryo" to "cryo", "\\.cmod" to "C mod"
    ).map { (from, to) -> Regex("(?i)(?<![a-z\\d])$from(?![a-z\\d])") to to }

    private val version = Regex("(?<![\\d.])\\d{1,3}(?:\\.\\d{1,3})+(?![\\d])")
    private const val DIGITS = "零一二三四五六七八九"

    private fun number(n: Int): String = when {
        n < 10 -> DIGITS[n].toString()
        n < 20 -> "十" + if (n % 10 == 0) "" else DIGITS[n % 10]
        n < 100 -> DIGITS[n / 10] + "十" + if (n % 10 == 0) "" else DIGITS[n % 10]
        else -> n.toString().map { DIGITS[it - '0'] }.joinToString("")
    }

    fun of(text: String): String {
        //"！？" juntos ela leria em voz alta ("exclamation")
        var s = version.replace(text.replace(Regex("[！!]+[？?]+|[？?]+[！!]+"), "？")) { m -> m.value.split('.').joinToString("点") { number(it.toInt()) } }
        for ((from, to) in names) s = from.replace(s, to)
        return s
    }
}
