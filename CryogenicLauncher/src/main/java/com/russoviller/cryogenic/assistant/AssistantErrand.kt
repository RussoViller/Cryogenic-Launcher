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
    /** Abre a palma da mão, com o botão Jogar surgindo dela. */
    fun offer(): Boolean
    /** Toca no botão da palma e se despede ([kiss] = com um beijinho antes do tchau). */
    fun tapOffer(kiss: Boolean)
    /** Texto do botão Jogar. */
    fun playLabel(text: String, next: Boolean)
    /** Cruza os braços e vira o rosto: não quer dançar. */
    fun refuse(): Boolean
    /** Desistiram da ideia: aliviada. */
    fun relief()
    /** Vai dançar, reclamando; false = ela não está de braços cruzados. */
    fun huff(): Boolean
    /** Vai andando até o meio da sala (aviso "center" quando chega). */
    fun toCenter()
    /** Dança no tempo de [music] (segundos; negativo = ainda não tocou): avisos "pose" e "danced". */
    fun dance(music: () -> Float)
    /** Avisos da cena: "away", "ready", "tap", "confirm", "rest", "offer", "bye", "end", "center", "pose", "danced". */
    var onCue: ((String) -> Unit)?
}

/** Procura a versão certa do ZALITH OPTIMIZED no CurseForge (o mesmo projeto da aba Otimização). */
object ZalithFinder {
    /** [missing]: o que a pessoa pediu a mais (shader, PvP...) e não existe nessa versão do jogo. */
    class Found(val version: PlatformVersion, val game: String, val label: String, val missing: Set<String> = emptySet())
    /** Não tem para essa versão do jogo; [games] = as que têm (já com o loader pedido, se houver). */
    class NotFound(val games: List<String>, val loader: String?) : Exception("version not available")
    /** Tem para essa versão do jogo, mas não com o loader pedido; [games] = onde esse loader existe; [has] = os que [game] tem. */
    class WrongLoader(val game: String, val loader: String, val games: List<String>, val has: List<String>) : Exception("loader not available")

    private const val PROJECT = NestedNavKey.DownloadModPack.OPTIMIZATION_MODPACK_ID
    private val cache = java.util.concurrent.atomic.AtomicReference<Pair<Long, List<PlatformVersion>>?>(null)

    /** Uma publicação já entendida: para que jogo, com que loader e o que tem a mais. */
    internal class Entry(val version: PlatformVersion, val games: List<String>, val loader: String, val extras: Set<String>)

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

    /** Versões do Minecraft que têm o modpack (com o [loader], se pedido), da mais nova para a mais antiga. */
    suspend fun games(loader: String? = null): List<String> = games(read(all()), loader)

    internal fun games(list: List<Entry>, loader: String? = null): List<String> =
        list.filter { loader == null || it.loader == loader }.flatMap { it.games }.distinct().sortedWith { a, b -> compare(b, a) }

    /** A publicação mais recente que atende ao pedido. */
    suspend fun find(request: AssistantIntent.InstallZalith): Found = choose(read(all()), request)

    internal fun read(list: List<PlatformVersion>): List<Entry> = list.map { v ->
        val name = v.platformDisplayName()
        //o nome manda: há arquivo marcado como 26.3 no site que na verdade é da 26.1.2
        val named = GAME.find(name)?.value
        val tags = v.platformLoaders().map { it.getDisplayName() }
        Entry(v, if (named != null) listOf(named) else v.platformGameVersion().toList(), loaderOf(name, tags), extrasOf(name))
    }

    internal fun choose(list: List<Entry>, request: AssistantIntent.InstallZalith): Found {
        //edições com nome próprio (Wonderland...): valem se a pessoa falou o nome
        val extras = request.extras + list.flatMap { it.extras }.toSet().filter { it.lowercase() in request.words }
        val loader = request.loader
        val everywhere = games(list)
        val same = if (loader == null) list else list.filter { it.loader == loader }
        val games = games(same)
        fun match(g: String) = everywhere.firstOrNull { it == g } ?: everywhere.firstOrNull { it.startsWith("$g.") }
        val wanted = when (val g = request.version) {
            null -> games.firstOrNull { v -> same.any { v in it.games && it.extras == extras } } ?: games.firstOrNull() ?: throw NotFound(everywhere, loader)
            else -> {
                //"26.1" também aceita 26.1.2 se a 26.1 pura não existir
                val exact = games.firstOrNull { it == g } ?: games.firstOrNull { it.startsWith("$g.") }
                exact ?: match(g)?.let { real -> throw WrongLoader(real, loader ?: "", games, list.filter { real in it.games }.map { it.loader }.distinct()) }
                    ?: throw NotFound(games.ifEmpty { everywhere }, loader)
            }
        }
        //a lista já vem da mais recente para a mais antiga e o minWith fica com a primeira entre iguais. Sem pedir nada a
        //mais vai o modpack normal; sem dizer o loader vai o Fabric, se existir
        val e = same.filter { wanted in it.games }.minWith(compareBy(
            { (extras - it.extras).size * 10 + (it.extras - extras).size },
            { if (loader != null || it.loader == AssistantIntent.FABRIC) 0 else 1 }
        ))
        val tail = (if (e.loader == AssistantIntent.FABRIC) "" else " ${e.loader}") + e.extras.sorted().joinToString("") { " + $it" }
        return Found(e.version, wanted, "$wanted$tail - ${packVersion(e.version, wanted)}", extras - e.extras)
    }

    private val GAME = Regex("(?<![\\d.v])(1\\.\\d{1,2}(\\.\\d{1,2})?|[2-9]\\d\\.\\d{1,2}(\\.\\d{1,2})?)(?![\\d.]*\\d)")

    internal fun loaderOf(name: String, tags: List<String>): String {
        val n = name.uppercase()
        return when {
            tags.any { it.equals("NeoForge", true) } || Regex("\\bNEO(FORGE)?\\b").containsMatchIn(n) -> AssistantIntent.NEOFORGE
            tags.any { it.equals("Forge", true) } || Regex("\\bFORGE\\b").containsMatchIn(n) -> AssistantIntent.FORGE
            else -> AssistantIntent.FABRIC
        }
    }

    /** "ZALITH OPTIMIZED + WONDERLAND - FORGE - 1.20.1 • v1.0" → [WONDERLAND]; o modpack normal não tem nenhum. */
    internal fun extrasOf(name: String): Set<String> {
        val all = name.uppercase().substringAfter("OPTIMIZED", "")
        val head = GAME.find(all)?.let { all.substring(0, it.range.first) } ?: all.substringBefore(" • ")
        return head.split('+', ' ', '-').map { it.trim() }.mapNotNull { w ->
            when {
                w.isEmpty() || w.none(Char::isLetter) || w in PLAIN || Regex("V[\\d.]+").matches(w) -> null
                w.startsWith("SHADER") -> "SHADER"
                w.startsWith("DISTANT") || w.startsWith("HORIZON") -> "DH"
                else -> w
            }
        }.toSet()
    }
    private val PLAIN = setOf("OPTI", "FABRIC", "FORGE", "NEO", "NEOFORGE", "QUILT", "AND", "E")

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
    private val install: (InstallOrder) -> Unit,
    /** ela fez uma pergunta (essa versão não tem, quer outra?): a próxima mensagem é a resposta */
    private val ask: (AssistantIntent.Topic) -> Unit
) {
    private var lastCue = HashMap<String, CompletableDeferred<Unit>>()
    private fun cue(name: String) = synchronized(lastCue) { lastCue.getOrPut(name) { CompletableDeferred() } }
    private suspend fun await(name: String, ms: Long) = withTimeoutOrNull(ms) { cue(name).await() } != null

    private suspend fun say(text: String) = speak(text) {}

    suspend fun run(scope: CoroutineScope, request: AssistantIntent.InstallZalith) {
        val stage = withTimeoutOrNull(14_000) { while (actor()?.standing != true) { if (actor() == null) return@withTimeoutOrNull null; delay(120) }; actor() }
        val search = scope.async { lookUp(request) }
        val icon = scope.async { ZalithFinder.icon() }
        //já dá pra saber que não tem? então nem sai do lugar: fala e oferece o que existe
        withTimeoutOrNull(1_300) { search.join() }
        if (search.isCompleted) refusal(request, search.await().exceptionOrNull())?.let { icon.cancel(); say(it); return }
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
                say(refusal(request, e) ?: failure(e))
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
            val r = runCatching { withTimeout(40_000) { ZalithFinder.find(request) } }
            r.onSuccess { return kotlin.Result.success(it) }
            val e = r.exceptionOrNull()
            if (e is ZalithFinder.NotFound || e is ZalithFinder.WrongLoader || (e is kotlinx.coroutines.CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException)) return r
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

    /** Sorteia sem repetir as últimas que ela já usou. */
    private fun pick(l: List<String>): String = synchronized(used) {
        val fresh = l.filter { it !in used }.ifEmpty { l }
        fresh[(Math.random() * fresh.size).toInt().coerceIn(0, fresh.size - 1)].also { used.addLast(it); while (used.size > 24) used.removeFirst() }
    }
    private fun spoken(label: String) = label.replace(" - v", if (pt) ", versão " else ", version ").replace(" + ", if (pt) " com " else " with ")

    /** O pedido não existe no CurseForge: o que ela fala, já deixando a pergunta no ar (null = o erro foi outro). */
    private fun refusal(request: AssistantIntent.InstallZalith, e: Throwable?): String? = when (e) {
        is ZalithFinder.NotFound -> {
            val near = e.games.firstOrNull()
            ask(AssistantIntent.Topic(extras = request.extras, loader = request.loader, words = request.words, asked = true,
                offer = near?.let { AssistantIntent.InstallZalith(it, false, request.extras, request.loader, request.words) }))
            val kind = request.loader?.takeIf { it != AssistantIntent.FABRIC }?.let { " $it" }.orEmpty(); val list = e.games.take(4).joinToString(", ")
            when {
                near == null -> if (pt) "Poxa, não achei nenhuma versão do Zalith Optimized agora." else "Aw, I found no Zalith Optimized version right now."
                pt -> "Poxa, meu bem, ainda não tem o Zalith Optimized$kind na ${request.version}. Mas tem na $list. Quer que eu instale na $near?"
                else -> "Aw sweetie, there's no Zalith Optimized$kind for ${request.version} yet. But there is one for $list. Want me to install the $near one?"
            }
        }
        is ZalithFinder.WrongLoader -> {
            val near = e.games.firstOrNull(); val has = e.has.joinToString(if (pt) " e " else " and "); val list = e.games.take(4).joinToString(", ")
            ask(AssistantIntent.Topic(version = e.game, extras = request.extras, words = request.words, asked = true,
                offer = if (near != null) AssistantIntent.InstallZalith(near, false, request.extras, e.loader, request.words) else AssistantIntent.InstallZalith(e.game, false, request.extras, null, request.words)))
            when {
                near == null -> if (pt) "Hum, não tem Zalith Optimized ${e.loader} ainda. Na ${e.game} tem $has. Quer essa?" else "Hmm, there's no ${e.loader} Zalith Optimized yet. For ${e.game} there's $has. Want that one?"
                pt -> "Olha, na ${e.game} o Zalith Optimized só tem $has. De ${e.loader} tem na $list. Quer a $near ${e.loader}, ou prefere a ${e.game} $has mesmo?"
                else -> "Look, for ${e.game} Zalith Optimized only has $has. ${e.loader} exists for $list. Want the $near ${e.loader} one, or the ${e.game} $has one?"
            }
        }
        else -> null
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
        private val used = ArrayDeque<String>()
        val leavePt = listOf(
            "Hum, você é um preguiçoso mesmo, hein! Calma aí que eu já volto!",
            "Aff, que preguiça é essa, hein? Espera aí que eu vou lá buscar!",
            "Ai, ai... tudo eu, tudo eu! Fica aí quietinho, seu preguiçoso, que eu já volto!",
            "Nossa, nem pra apertar um botãozinho? Que preguiçoso! Tá bom, eu vou lá.",
            "Seu preguiçoso! São só três toques, sabia? Mas tá, deixa que eu pego.",
            "Olha o folgado! Se preguiça desse FPS, seu jogo rodava liso. Já volto!",
            "Atenção: preguiçoso nível máximo detectado! Fica aí que eu resolvo rapidinho.",
            "Hmpf! Até um bicho-preguiça tem mais pique que você. Espera que eu já venho!",
            "Você quer que eu jogue por você também, seu preguiçoso? Tá, tá, eu vou buscar!",
            "Que preguiça, hein? Eu devia cobrar por isso... Já volto!",
            "Ah, pronto! O preguiçoso chamou e lá vou eu de novo. Segura aí!",
            "Preguiçoso, preguiçoso, preguiçoso! Pronto, falei. Agora espera que eu vou pegar.",
            "Deixa eu adivinhar... você tá deitado, né? Preguiçoso! Fica aí que eu busco.",
            "Se preguiça fosse minério, você era um bloco de diamante! Já volto, tá?",
            "Eu sabia que ia sobrar pra mim, seu preguiçoso! Não sai daí, hein?",
            "Tá com o dedo cansado, é? Preguiçoso! Deixa comigo, eu já volto.")
        val leaveEn = listOf(
            "Hmm, you really are lazy, huh! Hold on, I'll be right back!",
            "Ugh, so lazy! Wait there, I'll go get it!",
            "Oh my... it's always me! Stay right there, lazybones, I'll be back in a sec!",
            "Wow, you can't even press one little button? So lazy! Fine, I'll go.",
            "You lazybones! It's only three taps, you know? But okay, I'll get it.",
            "If laziness gave FPS, your game would run perfectly. Be right back!",
            "Warning: maximum laziness detected! Stay there, I'll sort it out.",
            "Hmph! Even a sloth has more energy than you. Wait, I'm coming!",
            "Want me to play for you too, lazy? Fine, fine, I'll go get it!",
            "So lazy! I should charge for this... Be right back!",
            "Lazy, lazy, lazy! There, I said it. Now wait while I get it.",
            "Let me guess... you're lying down, right? Lazybones! I'll fetch it.",
            "If laziness were an ore, you'd be a diamond block! Be right back, okay?")
        val backPt = listOf(
            "Olha, não é pra ser assim, viu? Enfim, só porque eu sou boazinha, eu vou fazer isso pra você, tá bom, meu bem?",
            "Voltei! Ó, você tá ficando muito mal acostumado comigo... mas tá bom, eu faço, só porque é você!",
            "Prontinho, achei o botão! Da próxima vez é você que vai buscar, combinado?",
            "Voltei, seu preguiçoso! Esse botão é pesado, sabia? Agora fica olhando como se faz.",
            "Cheguei! E você nem se mexeu, né, preguiçoso? Deixa que eu aperto também...",
            "Ufa, trouxe! Olha o trabalho que a sua preguiça me dá. Mas eu faço com carinho, tá?",
            "Aqui, ó! Presta atenção, preguiçoso, que da próxima vez vai ser você, hein?")
        val backEn = listOf(
            "Look, it's not supposed to be like this, you know? Anyway, just because I'm nice, I'll do it for you, okay sweetie?",
            "I'm back! You're getting way too used to this... but fine, I'll do it, just because it's you!",
            "There, I found the button! Next time you go get it, deal?",
            "I'm back, lazybones! This button is heavy, you know? Now watch how it's done.",
            "Here I am! And you didn't even move, did you, lazy? Let me press it too...",
            "Phew, got it! Look at the work your laziness gives me. But I do it with love, okay?")
        val slowPt = listOf("Só um minutinho, tô procurando aqui!", "Calma aí, tá demorando um pouquinho pra achar!")
        val slowEn = listOf("Just a minute, I'm still looking for it!", "Hold on, it's taking a little while to find!")
        val showPt = listOf("Deixa eu ver a mais nova... achei! É a %.", "Hum, a mais recente é essa aqui: %.", "Olha só, já tem a %!")
        val showEn = listOf("Let me see the newest one... found it! It's %.", "Hmm, the latest is this one: %.", "Look, there's already %!")
        val goPt = listOf("Agora é só confirmar e... pronto, tá instalando!", "E... clique! Pode deixar que agora ele instala sozinho.", "Confirmar, e... prontinho! Agora é só esperar um pouquinho.")
        val goEn = listOf("Now I just confirm and... there, it's installing!", "And... click! Now it installs by itself.", "Confirm, and... done! Now just wait a little.")
        val donePt = listOf("Prontinho, meu bem! O Zalith Optimized tá instalado. Agora é só escolher ele em Versões e jogar!", "Terminou! Viu como eu sou eficiente? É só escolher ele em Versões e tocar em Jogar.",
            "Pronto, preguiçoso! Instalei tudinho. Agora só falta você apertar Jogar... ou quer que eu aperte também?", "Tá na mão! O Zalith Optimized tá nas suas Versões. Pelo menos jogar você joga, né?")
        val doneEn = listOf("All done, sweetie! Zalith Optimized is installed. Just pick it in Versions and play!", "Finished! See how efficient I am? Pick it in Versions and tap Play.",
            "There you go, lazybones! All installed. Now you just have to tap Play... or should I do that too?")
        val failPt = listOf("Ih, deu um probleminha na instalação. Dá uma olhada no aviso e depois me pede de novo, tá?")
        val failEn = listOf("Oops, something went wrong with the install. Check the message and ask me again later, okay?")
        val cancelPt = listOf("Ué, desistiu? Depois de todo esse meu trabalho? Tá bom, quando quiser é só pedir.")
        val cancelEn = listOf("Huh, you gave up? After all my work? Fine, just ask whenever you want.")
    }
}
