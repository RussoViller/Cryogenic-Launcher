package com.russoviller.cryogenic.assistant.voice

/**
 * Como a voz offline em português deve ler nomes em inglês, siglas e versões. O espeak lê "mods" como "môds", "GL4ES"
 * como "gê-éle quatro és" e "26.4" sem o ponto. Só vale para a voz do aparelho: as vozes da nuvem recebem o texto original.
 */
internal object SpokenPt {
    private val names = listOf(
        "gl4es" to "gê éle quatro é ésse",
        "mobile ?glues" to "Mobail Glús",
        "mobile ?gl" to "Mobail gê éle",
        "krypton wrapper" to "Crípton Répper",
        "krypton" to "Crípton",
        "minecraft" to "Maincráft",
        "launcher" to "lóntcher",
        "snapdragon" to "Esnépi drégon",
        "sodium" to "Sódium",
        "iris" to "Íris",
        "fabric" to "Fébric",
        "shaders" to "chêiders",
        "shader" to "chêider",
        "mods" to "móds",
        "mod" to "mód",
        "modpacks" to "módpéquis",
        "modpack" to "módpéqui",
        "gpus" to "gê pê us",
        "gpu" to "gê pê u"
    ).map { (from, to) -> Regex("(?i)(?<![\\p{L}\\d])$from(?![\\p{L}\\d])") to to }

    //"26.4", "1.21.4", "25.1.1"; "1.000" continua sendo mil
    private val version = Regex("(?<![\\d.])\\d+(?:\\.\\d+)+(?![\\d])")

    fun of(text: String): String {
        var s = version.replace(text) { m ->
            if (Regex("\\d{1,3}(\\.\\d{3})+").matches(m.value)) m.value else m.value.replace(".", " ponto ")
        }
        for ((from, to) in names) s = from.replace(s, to)
        return s
    }
}
