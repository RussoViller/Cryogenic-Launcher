package com.russoviller.cryogenic.assistant

import com.russoviller.cryogenic.game.download.assets.platform.Platform
import com.russoviller.cryogenic.game.download.assets.platform.PlatformVersion
import com.russoviller.cryogenic.game.download.assets.platform.getProject
import com.russoviller.cryogenic.game.download.assets.platform.getVersions
import com.russoviller.cryogenic.ui.screens.NestedNavKey
import com.russoviller.cryogenic.ui.screens.content.download.assets.elements.initAll
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** O palco 3D visto pelo assistente: ele dá as ordens, ela atua. */
interface StageActor {
    /** Ela está de pé e livre para sair. */
    val standing: Boolean
    fun begin(): Boolean
    fun comeBack(withButton: Boolean)
    fun press()
    fun confirm()
    fun finish()
    fun celebrate()
    /** Texto do botão; [next] = troca no próximo clique, quando ele dá a volta. */
    fun label(small: String?, big: String, next: Boolean)
    /** Avisos da cena: "away", "ready", "tap", "confirm", "rest", "end". */
    var onCue: ((String) -> Unit)?
}

/** Procura a versão certa do ZALITH OPTIMIZED no CurseForge (o mesmo projeto da aba Otimização). */
object ZalithFinder {
    /** [missing]: o que a pessoa pediu a mais (shader, PvP...) e não existe nessa versão do jogo. */
    class Found(val version: PlatformVersion, val game: String, val label: String, val missing: Set<String> = emptySet())
    class NotFound(val games: List<String>) : Exception("version not available")

    private const val PROJECT = NestedNavKey.DownloadModPack.OPTIMIZATION_MODPACK_ID
    private val cache = java.util.concurrent.atomic.AtomicReference<Pair<Long, List<PlatformVersion>>?>(null)

    /** Todas as publicações, da mais recente para a mais antiga. O initAll vem antes de tudo: sem ele o arquivo do CurseForge não tem dados. */
    private suspend fun all(): List<PlatformVersion> {
        cache.get()?.let { (at, list) -> if (System.currentTimeMillis() - at < 5 * 60_000L) return list }
        val list = withContext(Dispatchers.IO) { getVersions(PROJECT, Platform.CURSEFORGE).initAll(PROJECT) }
        if (list.isEmpty()) throw java.io.IOException("CurseForge returned no files")
        cache.set(System.currentTimeMillis() to list)
        return list
    }

    /** O ícone do modpack, para a versão instalada ficar com ele (sem ele a instalação segue do mesmo jeito). */
    suspend fun icon(): String? = withTimeoutOrNull(12_000) {
        var url: String? = null
        withContext(Dispatchers.IO) { getProject<Unit>(PROJECT, Platform.CURSEFORGE, onSuccess = { url = it.platformIconUrl() }, onError = { _, _ -> }) }
        url
    }

    /** Versões do Minecraft que têm o modpack, da mais nova para a mais antiga. */
    suspend fun games(): List<String> = games(all())

    internal fun games(list: List<PlatformVersion>): List<String> =
        list.flatMap { it.platformGameVersion().toList() }.distinct().sortedWith { a, b -> compare(b, a) }

    /** A publicação mais recente para o [game] pedido (null = a versão mais nova do jogo que tiver). */
    suspend fun find(game: String?, extras: Set<String> = emptySet()): Found = choose(all(), game, extras)

    /**
     * A mesma versão do jogo pode ter o modpack normal e os especiais ("+ SHADER", "+ PVP OPTI", "NEO + DH"...): sem pedir
     * nada a mais vai o normal; pedindo, vai o que mais combina. Entre iguais, o mais recente.
     */
    internal fun choose(list: List<PlatformVersion>, game: String?, extras: Set<String>): Found {
        val games = games(list)
        val wanted = when {
            game == null -> games.firstOrNull { g -> list.any { g in it.platformGameVersion() && extrasOf(it.platformDisplayName()) == extras } } ?: games.firstOrNull()
            game in games -> game
            //"26.4" também aceita 26.4.1 se a 26.4 pura não existir
            else -> games.firstOrNull { it.startsWith("$game.") }
        } ?: throw NotFound(games)
        val named = Regex("(?<![\\d.])" + Regex.escape(wanted) + "(?![\\d.]*\\d)")
        //a lista já vem da mais recente para a mais antiga e o minWith fica com a primeira entre iguais
        val v = list.filter { wanted in it.platformGameVersion() }.minWith(compareBy(
            { val has = extrasOf(it.platformDisplayName()); (extras - has).size * 10 + (has - extras).size },
            //há arquivo marcado para uma versão e com o nome de outra: na dúvida, o que tem o nome certo
            { if (named.containsMatchIn(it.platformDisplayName())) 0 else 1 }
        ))
        val has = extrasOf(v.platformDisplayName())
        val tail = has.sorted().joinToString("") { " + $it" }
        return Found(v, wanted, "$wanted$tail - ${packVersion(v, wanted)}", extras - has)
    }

    /** "ZALITH OPTIMIZED NEO + DH - 26.1.2 • v1.0" → [NEO, DH]; o modpack normal não tem nenhum. */
    internal fun extrasOf(name: String): Set<String> {
        val head = name.uppercase().substringBefore(" - ").substringAfter("OPTIMIZED", "")
        return head.split('+', ' ').map { it.trim() }.mapNotNull { w ->
            when {
                w.isEmpty() || w == "OPTI" || w == "FABRIC" || w.none(Char::isLetter) || Regex("V[\\d.]+").matches(w) -> null
                w.startsWith("NEO") -> "NEO"
                w.startsWith("SHADER") -> "SHADER"
                w.startsWith("DISTANT") || w.startsWith("HORIZON") -> "DH"
                else -> w
            }
        }.toSet()
    }

    /** "ZALITH OPTIMIZED - 26.4 • v1.5" → "v1.5" */
    internal fun packVersion(v: PlatformVersion, game: String): String = packVersion(listOf(v.platformDisplayName(), v.platformFileName()), game)

    internal fun packVersion(names: List<String>, game: String): String {
        for (n in names) {
            val clean = n.removeSuffix(".zip").removeSuffix(".mrpack")
            Regex("(?i)\\bv\\.? ?(\\d+(?:\\.\\d+)*[a-z]?)").findAll(clean).map { it.groupValues[1] }.lastOrNull { it != game }?.let { return "v$it" }
            Regex("\\d+(?:\\.\\d+)+").findAll(clean).map { it.value }.lastOrNull { it != game }?.let { return "v$it" }
        }
        return names.first().take(24)
    }

    private fun compare(a: String, b: String): Int {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }; val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) { val d = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 }); if (d != 0) return d }
        return 0
    }
}

/** Uma instalação pronta para começar: a tela abre a instalação padrão de modpack do Launcher com ela. */
class InstallOrder(val version: PlatformVersion, val label: String, val icon: String?)

/**
 * "Instala o Zalith Optimized pra mim": ela reclama da preguiça, sai da tela, volta com o botão Otimização, põe do lado,
 * clica, mostra a versão mais nova, confirma e aí começa a instalação padrão. A cena anda no ritmo da voz.
 */
internal class ZalithErrand(
    private val pt: Boolean,
    private val actor: () -> StageActor?,
    /** fala (e escreve no chat) uma linha e volta quando ela terminou; o segundo parâmetro é chamado quando a voz começa */
    private val speak: suspend (String, () -> Unit) -> Unit,
    /** vai gerando a voz de uma linha que vem depois */
    private val prepare: (String) -> Unit,
    private val install: (InstallOrder) -> Unit
) {
    private var lastCue = HashMap<String, CompletableDeferred<Unit>>()
    private fun cue(name: String) = synchronized(lastCue) { lastCue.getOrPut(name) { CompletableDeferred() } }
    private suspend fun await(name: String, ms: Long) = withTimeoutOrNull(ms) { cue(name).await() } != null

    private suspend fun say(text: String) = speak(text) {}

    suspend fun run(scope: CoroutineScope, request: AssistantIntent.InstallZalith) {
        val stage = withTimeoutOrNull(14_000) { while (actor()?.standing != true) { if (actor() == null) return@withTimeoutOrNull null; delay(120) }; actor() }
        val search = scope.async { lookUp(request) }
        val icon = scope.async { ZalithFinder.icon() }
        val leave = pick(if (pt) leavePt else leaveEn); val back = pick(if (pt) backPt else backEn)
        prepare(leave); prepare(back)
        stage?.onCue = { cue(it).complete(Unit) }
        val acting = stage != null
        try {
            var walking = false
            val voice = CompletableDeferred<Unit>()
            val talk = scope.async { speak(leave) { voice.complete(Unit) } }
            if (acting) {
                //o gesto de "ai ai ai" sai junto com a voz
                withTimeoutOrNull(10_000) { voice.await() }
                walking = stage!!.begin()
                if (walking) { await("away", 14_000); delay(3_000) }
            }
            talk.await()
            //internet lenta: ela avisa lá de longe que ainda está procurando
            if (withTimeoutOrNull(6_000) { search.join() } == null) say(pick(if (pt) slowPt else slowEn))
            val found = search.await()
            val pack = found.getOrNull()
            if (pack == null) {
                val e = found.exceptionOrNull()
                Logger.warning("ZalithErrand", "Modpack lookup failed", e)
                if (walking) stage!!.comeBack(false)
                say(if (e is ZalithFinder.NotFound) missing(request.version, e.games) else failure(e))
                if (walking) { await("rest", 9_000); stage!!.finish() }
                return
            }
            val show = lacking(pack) + pick(if (pt) showPt else showEn).replace("%", spoken(pack.label)); val go = pick(if (pt) goPt else goEn)
            prepare(show); prepare(go)
            if (walking) {
                stage!!.label(null, if (pt) "Otimização" else "Optimization", next = false)
                stage.comeBack(true)
                stage.label("ZALITH OPTIMIZED", pack.label, next = true)
                val line = scope.async { delay(700); say(back) }
                await("ready", 12_000); line.await()
                stage.press(); await("tap", 5_000)
                delay(650)
                say(show)
                delay(250)
                stage.label("ZALITH OPTIMIZED", if (pt) "Instalando…" else "Installing…", next = true)
                val last = scope.async { say(go) }
                stage.confirm(); await("confirm", 5_000)
                last.await(); await("rest", 4_000)
            } else { say(show); say(go) }
            install(InstallOrder(pack.version, pack.label, icon.await()))
        } catch (t: Throwable) {
            stage?.finish()
            throw t
        }
    }

    /** Procura o modpack; se a conexão falhar no meio, tenta mais uma vez antes de desistir. */
    private suspend fun lookUp(request: AssistantIntent.InstallZalith): kotlin.Result<ZalithFinder.Found> {
        var last: Throwable? = null
        repeat(2) { n ->
            val r = runCatching { withTimeout(40_000) { ZalithFinder.find(request.version, request.extras) } }
            r.onSuccess { return kotlin.Result.success(it) }
            val e = r.exceptionOrNull()
            if (e is ZalithFinder.NotFound || (e is kotlinx.coroutines.CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException)) return r
            Logger.warning("ZalithErrand", "Modpack lookup failed (attempt ${n + 1})", e)
            last = e
            delay(1_200)
        }
        return kotlin.Result.failure(last ?: IllegalStateException())
    }

    /** O que ela fala quando a instalação acaba. */
    fun ending(result: Result): String = when (result) {
        Result.DONE -> pick(if (pt) donePt else doneEn)
        Result.FAILED -> pick(if (pt) failPt else failEn)
        Result.CANCELLED -> pick(if (pt) cancelPt else cancelEn)
    }

    enum class Result { DONE, FAILED, CANCELLED }

    private fun pick(l: List<String>) = l[(Math.random() * l.size).toInt().coerceIn(0, l.size - 1)]
    private fun spoken(label: String) = label.replace(" - v", if (pt) ", versão " else ", version ").replace(" + ", if (pt) " com " else " with ")

    private fun missing(game: String?, games: List<String>): String = when {
        games.isEmpty() -> if (pt) "Poxa, não achei nenhuma versão do Zalith Optimized agora." else "Aw, I found no Zalith Optimized version right now."
        else -> if (pt) "Poxa, meu bem, ainda não tem o Zalith Optimized na $game. Mas tem na ${games.take(4).joinToString(", ")}. Quer uma dessas?"
            else "Aw sweetie, there's no Zalith Optimized for $game yet. But there is one for ${games.take(4).joinToString(", ")}. Want one of those?"
    }

    /** Só culpa a internet quando o problema é mesmo a conexão. */
    private fun failure(e: Throwable?): String {
        val chain = generateSequence(e) { it.cause }.take(6).toList()
        return when {
            chain.any { it is java.net.UnknownHostException || it is java.net.ConnectException || it is java.net.NoRouteToHostException } ->
                if (pt) "Ih, não consegui me conectar no CurseForge. Dá uma olhadinha na sua internet e me pede de novo, tá?"
                else "Oops, I couldn't connect to CurseForge. Check your internet and ask me again, okay?"
            chain.any { it is java.io.IOException || it is kotlinx.coroutines.TimeoutCancellationException } ->
                if (pt) "Ih, o CurseForge não está respondendo agora. Me pede de novo daqui a pouquinho, tá?"
                else "Oops, CurseForge isn't answering right now. Ask me again in a little while, okay?"
            else ->
                if (pt) "Ai, me atrapalhei aqui e deu erro do meu lado. Dessa vez vai em Download, aba Otimização, que lá funciona direitinho."
                else "Oh no, I messed something up on my side. This time go to Download, Optimization tab, it works fine there."
        }
    }

    /** Pediu com shader, PvP... e essa versão do jogo não tem: avisa que vai o que existe. */
    private fun lacking(pack: ZalithFinder.Found): String {
        if (pack.missing.isEmpty()) return ""
        val what = pack.missing.joinToString(if (pt) " e " else " and ") { it.lowercase() }
        return if (pt) "Com $what não tem na ${pack.game}, então vou pegar a que tem. " else "There's none with $what for ${pack.game}, so I'll take what there is. "
    }

    private companion object {
        val leavePt = listOf(
            "Hum, você é um preguiçoso mesmo, hein! Calma aí que eu já volto!",
            "Aff, que preguiça é essa, hein? Espera aí que eu vou lá buscar!",
            "Ai, ai... tudo eu, tudo eu! Fica aí quietinho que eu já volto, tá?")
        val leaveEn = listOf(
            "Hmm, you really are lazy, huh! Hold on, I'll be right back!",
            "Ugh, so lazy! Wait there, I'll go get it!",
            "Oh my... it's always me! Stay right there, I'll be back in a sec, okay?")
        val backPt = listOf(
            "Olha, não é pra ser assim, viu? Enfim, só porque eu sou boazinha, eu vou fazer isso pra você, tá bom, meu bem?",
            "Voltei! Ó, você tá ficando muito mal acostumado comigo... mas tá bom, eu faço, só porque é você!",
            "Prontinho, achei o botão! Da próxima vez é você que vai buscar, combinado?")
        val backEn = listOf(
            "Look, it's not supposed to be like this, you know? Anyway, just because I'm nice, I'll do it for you, okay sweetie?",
            "I'm back! You're getting way too used to this... but fine, I'll do it, just because it's you!",
            "There, I found the button! Next time you go get it, deal?")
        val slowPt = listOf("Só um minutinho, tô procurando aqui!", "Calma aí, tá demorando um pouquinho pra achar!")
        val slowEn = listOf("Just a minute, I'm still looking for it!", "Hold on, it's taking a little while to find!")
        val showPt = listOf("Deixa eu ver a mais nova... achei! É a %.", "Hum, a mais recente é essa aqui: %.", "Olha só, já tem a %!")
        val showEn = listOf("Let me see the newest one... found it! It's %.", "Hmm, the latest is this one: %.", "Look, there's already %!")
        val goPt = listOf("Agora é só confirmar e... pronto, tá instalando!", "E... clique! Pode deixar que agora ele instala sozinho.", "Confirmar, e... prontinho! Agora é só esperar um pouquinho.")
        val goEn = listOf("Now I just confirm and... there, it's installing!", "And... click! Now it installs by itself.", "Confirm, and... done! Now just wait a little.")
        val donePt = listOf("Prontinho, meu bem! O Zalith Optimized tá instalado. Agora é só escolher ele em Versões e jogar!", "Terminou! Viu como eu sou eficiente? É só escolher ele em Versões e tocar em Jogar.")
        val doneEn = listOf("All done, sweetie! Zalith Optimized is installed. Just pick it in Versions and play!", "Finished! See how efficient I am? Pick it in Versions and tap Play.")
        val failPt = listOf("Ih, deu um probleminha na instalação. Dá uma olhada no aviso e depois me pede de novo, tá?")
        val failEn = listOf("Oops, something went wrong with the install. Check the message and ask me again later, okay?")
        val cancelPt = listOf("Ué, desistiu? Depois de todo esse meu trabalho? Tá bom, quando quiser é só pedir.")
        val cancelEn = listOf("Huh, you gave up? After all my work? Fine, just ask whenever you want.")
    }
}
