package com.russoviller.cryogenic.assistant

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * A memória da conversa de agora. Fica numa pasta só dela, dentro dos dados do Launcher: as mensagens vão para um arquivo e o
 * que importa lembrar (o que ela instalou e abriu, o que a pessoa contou de si) para outro. Antes de responder ela consulta a
 * pasta. Limpou o chat ou saiu da sala, a pasta inteira é apagada; se o app foi fechado no meio, ela some na próxima abertura.
 *
 * Todas as chamadas vêm de uma única fila de segundo plano (ver AssistantBrain), então os arquivos nunca se misturam.
 */
class AssistantMemory(private val dir: File) {
    private val chat get() = File(dir, "conversa.jsonl")
    private val facts get() = File(dir, "lembrancas.json")

    class Line(val mine: Boolean, val text: String)

    /** Guarda uma mensagem; [mine] = foi ela quem falou. */
    fun add(mine: Boolean, text: String) {
        dir.mkdirs()
        chat.appendText(JSONObject().put("quem", if (mine) "hyoka" else "pessoa").put("texto", text).put("hora", System.currentTimeMillis()).toString() + "\n")
        if (!mine) notes(text).forEach { remember("pessoa", it) }
    }

    /** Lembra de um acontecimento ("instalou", "abriu", "pessoa"...). O mais novo fica no fim; repetido sobe. */
    fun remember(kind: String, what: String) {
        dir.mkdirs()
        val all = read(); val list = all.optJSONArray(kind) ?: JSONArray()
        val kept = (0 until list.length()).map { list.getString(it) }.filter { it != what } + what
        all.put(kind, JSONArray(kept.takeLast(12)))
        facts.writeText(all.toString())
    }

    /** Não aconteceu, no fim das contas: tira da memória. */
    fun drop(kind: String, what: String) {
        val all = read(); val list = all.optJSONArray(kind) ?: return
        all.put(kind, JSONArray((0 until list.length()).map { list.getString(it) }.filter { it != what }))
        facts.writeText(all.toString())
    }

    fun recall(kind: String): List<String> = read().optJSONArray(kind)?.let { l -> (0 until l.length()).map { l.getString(it) } }.orEmpty()

    fun lines(): List<Line> = if (!chat.isFile) emptyList() else chat.readLines().mapNotNull { l ->
        runCatching { JSONObject(l).let { Line(it.getString("quem") == "hyoka", it.getString("texto")) } }.getOrNull()
    }

    private fun read(): JSONObject = runCatching { if (facts.isFile) JSONObject(facts.readText()) else JSONObject() }.getOrDefault(JSONObject())

    /** Apaga a pasta inteira. */
    fun wipe() { dir.deleteRecursively() }

    /**
     * O que ela deve lembrar para responder [question]: os acontecimentos, o que a pessoa contou e os trechos antigos da conversa
     * que têm a ver com a pergunta ([recent] = quantas das últimas mensagens já vão inteiras para a IA). "" = nada a lembrar.
     */
    fun notesFor(question: String, recent: Int, limit: Int, pt: Boolean): String {
        val out = ArrayList<String>()
        recall("instalou").takeIf { it.isNotEmpty() }?.let { out += if (pt) "- Você instalou nesta conversa: ${it.joinToString("; ")}. A última foi ${it.last()}." else "- You installed in this chat: ${it.joinToString("; ")}. The last one was ${it.last()}." }
        recall("abriu").lastOrNull()?.let { out += if (pt) "- Você abriu o jogo na versão $it." else "- You opened the game on $it." }
        recall("desistiu").lastOrNull()?.let { out += if (pt) "- Você ia abrir o jogo na versão $it, mas a pessoa cancelou." else "- You were going to open the game on $it, but the person cancelled." }
        recall("pessoa").takeLast(8).forEach { out += if (pt) "- A pessoa disse: \"$it\"" else "- The person said: \"$it\"" }
        val said = recall("pessoa").toSet()
        val old = lines().dropLast(recent); val keys = keys(question)
        if (old.isNotEmpty() && keys.isNotEmpty()) {
            old.withIndex().map { (i, l) -> Triple(i, l, keys(l.text).count { k -> keys.any { it == k || (it.length > 4 && k.length > 4 && it.take(5) == k.take(5)) } }) }
                .filter { it.third > 0 && it.second.text !in said }.sortedWith(compareByDescending<Triple<Int, Line, Int>> { it.third }.thenByDescending { it.first }).take(4)
                //a resposta dela vem junto da pergunta
                .flatMap { (i, l, _) -> listOfNotNull(i to l, old.getOrNull(i + 1)?.takeIf { !l.mine && it.mine }?.let { i + 1 to it }) }.distinctBy { it.first }.sortedBy { it.first }
                .forEach { (_, l) -> val who = if (l.mine) (if (pt) "Você respondeu" else "You answered") else (if (pt) "A pessoa disse" else "The person said"); out += "- $who: \"${l.text.replace('\n', ' ').take(180)}\"" }
        }
        if (out.isEmpty()) return ""
        val head = if (pt) "SUA MEMÓRIA DESTA CONVERSA (já aconteceu; use quando tiver a ver, sem repetir à toa):" else "YOUR MEMORY OF THIS CHAT (it already happened; use it when relevant, don't repeat it for nothing):"
        val sb = StringBuilder(head)
        for (l in out.distinct()) { if (sb.length + l.length + 1 > limit) break; sb.append('\n').append(l) }
        return sb.toString()
    }

    private companion object {
        val aboutMe = Regex("\\b(meu nome|me chamo|me chama de|eu sou|sou o|sou a|meu celular|meu aparelho|meu telefone|minha versao|meu launcher|eu (gosto|adoro|amo|odeio|prefiro|uso|jogo|tenho|to usando|estou usando)|nao gosto|my name|call me|i am|i m|my phone|my device|i (like|love|hate|prefer|use|play|have))\\b")
        val dull = setOf("para", "pra", "com", "que", "voce", "uma", "por", "mas", "isso", "esse", "essa", "como", "qual", "quais", "onde", "tem", "ter", "ser", "foi", "sao", "esta", "muito", "mais", "sim", "nao", "aqui", "agora", "entao", "meu", "minha", "seu", "sua", "the", "and", "you", "that", "this", "what", "which", "how", "for", "are", "was", "with", "bem", "amor", "hyoka", "quero", "pode", "fala", "falou", "disse", "lembra")
        /** O que a pessoa contou de si, na frase dela. */
        fun notes(text: String): List<String> = text.split('\n', '!', '?', ';').map { it.trim() }.filter { it.length in 6..160 && aboutMe.containsMatchIn(LauncherGuide.plain(it)) }.take(2)
        fun keys(text: String): Set<String> = LauncherGuide.plain(text).split(' ').map { it.trim('.') }.filter { it.length > 2 && it !in dull }.toSet()
    }
}
