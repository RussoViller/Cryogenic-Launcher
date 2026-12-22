package com.russoviller.cryogenic.assistant

/** Pedidos que a Hyoka cumpre com as próprias mãos (em vez de só explicar o caminho). */
object AssistantIntent {
    /** Instalar o ZALITH OPTIMIZED; [version] = versão do Minecraft pedida (null = não disse), [latest] = "a mais nova". */
    data class InstallZalith(val version: String?, val latest: Boolean, val extras: Set<String> = emptySet())

    private val pack = Regex("\\b(zal+[iy]?[a-z]{0,4}|zal[a-z]*th)\\b")
    private val packWords = Regex("\\bmod ?pack\\b.*\\b(otimiza|optimiz|fps|desempenho)|\\b(otimiza|optimiz)[a-z]*\\b.*\\bmod ?pack\\b")
    private val verb = Regex("\\b(instal[a-z]*|baix[aeo][a-z]*|bota|bote|botar|coloca|coloque|colocar|poe|ponha|por|download|install|get|put|add|pega|pegue|pegar)\\b")
    private val order = Regex("\\b(instala|instale|baixa|baixe|bota|bote|coloca|coloque|poe|ponha|pega|pegue|install|download)\\b")
    private val howTo = Regex("\\b(como|onde|aonde|qual|quais|o que e|que e|por que|porque|pra que|how|where|what|which|why)\\b")
    private val forMe = Regex("\\b((pra|para|por|p) (mim|eu|min)|for me|(voce|vc|ce) (pode|consegue|poderia|instala|baixa)|pode (instalar|baixar|colocar|botar|por)|consegue (instalar|baixar)|tem como (voce|vc)|quero que (voce|vc)|preguica|can you|could you|please|por favor|pfv|pfvr|to com preguica|faz isso)\\b")
    private val wish = Regex("\\b(quero|queria|preciso|gostaria de) (de )?(instalar|baixar|colocar|botar|o zal|zal)|\\b(i want|i wanna|i need) ")
    private val no = Regex("\\b(nao|don t|dont|do not|never|nunca) (quero|precisa|preciso|instal|baix|want|install|download)")
    private val newest = Regex("\\b(mais nova|mais recente|ultima|mais atual|qualquer|tanto faz|latest|newest|any|whatever)\\b")
    /** 1.21.11, 26.4, 26.4.1... */
    private val mc = Regex("(?<![\\d.])(1\\.\\d{1,2}(?:\\.\\d{1,2})?|[2-9]\\d\\.\\d{1,2}(?:\\.\\d{1,2})?)(?![\\d.]*\\d)")

    fun version(text: String): String? = mc.find(LauncherGuide.plain(text))?.value

    fun wantsLatest(text: String): Boolean = newest.containsMatchIn(LauncherGuide.plain(text))

    /** O que ela pediu além do modpack normal, com os nomes usados nas publicações do CurseForge. */
    fun extras(text: String): Set<String> {
        val q = LauncherGuide.plain(text); val out = LinkedHashSet<String>()
        if (Regex("\\bshaders?\\b").containsMatchIn(q)) out += "SHADER"
        if (Regex("\\bpvp\\b").containsMatchIn(q)) out += "PVP"
        if (Regex("\\b(dh|distant horizons?)\\b").containsMatchIn(q)) out += "DH"
        if (Regex("\\bneo ?forge\\b").containsMatchIn(q)) out += "NEO"
        return out
    }

    fun installZalith(text: String): InstallZalith? {
        val q = LauncherGuide.plain(text)
        if (!pack.containsMatchIn(q) && !packWords.containsMatchIn(q)) return null
        if (no.containsMatchIn(q) || !verb.containsMatchIn(q)) return null
        val mine = forMe.containsMatchIn(q)
        //"como eu instalo?" é pergunta: ela explica; "instala pra mim?" é pedido: ela faz
        if (howTo.containsMatchIn(q) && !mine) return null
        if (!mine && !order.containsMatchIn(q) && !wish.containsMatchIn(q)) return null
        return InstallZalith(version(text), wantsLatest(text), extras(text))
    }
}
