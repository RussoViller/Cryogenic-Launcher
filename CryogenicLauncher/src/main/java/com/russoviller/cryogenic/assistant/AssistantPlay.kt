package com.russoviller.cryogenic.assistant

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Uma versão instalada, só com o que interessa para achar qual abrir. [time] = quando foi instalada (ms). */
data class InstalledGame(val name: String, val minecraft: String?, val loader: String?, val time: Long = 0L)

/** "Aperta Jogar pra mim", "entra na versão que você acabou de instalar", "abre a 26.4": o pedido de abrir o jogo. */
object PlayIntent {
    /**
     * [version] = versão do Minecraft citada; [just] = a que ela acabou de instalar; [words] = as palavras do pedido, para achar
     * a versão pelo nome; [pick] = escolheu pela posição na lista que ela falou (-1 = a última); [again] = pediu para instalar de
     * novo o que ela acabou de instalar.
     */
    data class Play(
        val version: String? = null, val loader: String? = null, val just: Boolean = false, val words: Set<String> = emptySet(),
        val pick: Int? = null, val name: String? = null, val again: Boolean = false
    )

    /**
     * Abrir o jogo está em assunto. [offered] = a versão que um "sim" (ou um "aperta também") abre; [asked] = ela fez mesmo a
     * pergunta, então um "sim" solto vale; [choices] = as versões que ela acabou de listar.
     */
    data class Topic(val offered: String? = null, val asked: Boolean = false, val choices: List<String> = emptyList())

    private val open = Regex("\\b(abr[aei]|abrir|abri|inici[ae]|iniciar|inicializ[ae]|comec[ae]|rod[ae]|rodar|entr[ae]|entrar|execut[ae]|executar|ligu?[ae]|ligar|open|launch|start|run|enter|boot)\\b")
    private val press = Regex("\\b(apert[ae]|apertar|clica|clique|clicar|toc[ao]|toque|tocar|da play|de play|dar play|press|tap|click|hit)\\b")
    private val gameplay = Regex("\\b(jog[aeo]|jogue|jogar|play)\\b")
    private val want = Regex("\\b(quero|queria|bora|vamos|vamo|vou|deixa eu|me deixa|partiu|simbora|i want|i wanna|let s|let me|lets)\\b")
    private val justNow = Regex("\\b(acab(ou|aste|o|amos) de (instalar|baixar|colocar|por|botar)|(que|q) (voce |vc |ce |tu |a gente |ela )?(ja |agora |me )?(instalou|baixou|instalaste|botou|colocou)|recem (instalad|baixad)[ao]|(just|you|have) (just |ve |have )?(installed|downloaded)|(ultima|ultimo|last)( versao| one| version)? (instalad[ao]|(que|q) (voce |vc |ce )?instalou|installed)|(foi|ta|esta) (recem )?instalad[ao] agora)\\b")
    private val installing = Regex("\\b(instal[ae]|instalar|reinstal[ae]|baix[ae]|baixar|install|download)\\b")
    private val game = Regex("\\b(jogo|joguinho|game|minecraft|mine|minezinho)\\b")
    private val mine = Regex("\\b(minha|meu|my) (versao|version|jogo|game|modpack|mine)\\b|\\b(versao|version) (atual|selecionada|de sempre|current)\\b|\\b(essa|esta|dessa|nessa|that|this) (versao|version|one)\\b")
    private val howTo = Regex("\\b(como|onde|aonde|qual|quais|o que e|que e|por que|porque|quando|how|where|what|which|why|when)\\b")
    private val polite = Regex("\\b((pra|para|por|p) (mim|eu|min|nois|nos|gente)|for me|(voce|vc|ce) (pode|consegue|poderia)|pode (abrir|iniciar|entrar|apertar|clicar|rodar)|consegue (abrir|iniciar|entrar|apertar|clicar|rodar)|tem como (voce|vc)|quero que (voce|vc)|can you|could you)\\b")
    private val no = Regex("\\b(nao|don t|dont|do not|never|nunca) (quero|precisa|preciso|abr|inici|entr|apert|cliqu|clic|rod|jog|want|open|launch|start|play|press)")
    private val never = Regex("^(nao|nop|nope|no|nah|deixa|deixa pra la|esquece|cancela|cancel|forget it|never ?mind|agora nao|depois)\\b")
    private val yes = Regex("^(sim|s|ss|isso|isso mesmo|pode|pode ser|pode sim|quero|quero sim|claro|bora|ok|okay|beleza|blz|manda|manda ver|aham|uhum|vai|fechou|com certeza|por favor|yes|yep|yeah|sure|please|do it|go ahead|let s go|lets go)\\b")
    /** Outras coisas que também se abrem: não é o jogo. */
    private val other = Regex("\\b(config[a-z]*|ajustes?|settings?|aba|abas|menu|tela|site|link|pagina|page|mapas?|mundos?|worlds?|servidor|servidores|server|servers|live|lives|discord|youtube|tiktok|chat|pastas?|folder|arquivos?|files?|musica|music|mods?|texturas?|shaders?|skins?|contas?|account|loja|portal|bau|porta|chest|door|amig[a-z]*|friends?|online|multiplayer|call|gravacao|video|navegador|browser|instagram|curseforge|modrinth|comigo|with me)\\b")
    private val filler = ("a o e as os um uma na no nas nos da do de das dos em com pra para pro por mim eu min me nos nois gente voce vc ce tu ela ele esse essa este esta isso aquele aquela dessa desse nessa nesse agora entao ai la aqui ja so logo sim " +
        "tambem tb tbm ta to tou te lhe ok pode ser consegue poderia quero queria que vai vou bora vamos vamo manda faz favor pfv pfvr plis please hyoka mano meu minha bem amor linda gata bb fofa cara vei veio ne hein botao tecla opcao " +
        "versao versoes edicao modpack mod pack minecraft mine java launcher jogo joguinho game cryogenic fabric forge neo neoforge quilt acabou acabaste de instalar instalou instalada baixar baixou recem ultima ultimo mesma mesmo atual selecionada " +
        "partiu simbora deixa favorzinho rapidinho direto logo novo novamente outra vez again play the an of on in for with to it this that one version just installed downloaded you your can could want wanna need i my now then also and let s lets last button current pls").split(' ').toSet()

    private fun words(q: String) = q.split(' ').filter { it.length > 1 }.toSet()
    private fun rest(q: String): List<String> = q.split(' ').filter { w ->
        w.isNotEmpty() && w !in filler && !open.matches(w) && !press.matches(w) && !gameplay.matches(w) && w.none(Char::isDigit) }

    /** "...e abre pra mim": o pedido de instalar também quer que o jogo abra depois. */
    fun wantsOpenAfter(text: String): Boolean {
        val q = AssistantIntent.plain(text)
        return installing.containsMatchIn(q) && !no.containsMatchIn(q) &&
            Regex("\\b(e|depois|entao|and|then) (ja |tambem |depois |me |then )?(abr[ae]|abrir|inici[ae]|iniciar|entr[ae]|entrar|rod[ae]|apert[ae]|clica|clique|jog[ae]|open|launch|start|run|play|press)\\b").containsMatchIn(q)
    }

    /** null = não é um pedido para abrir o jogo. [names] = os nomes das versões instaladas. */
    fun understand(text: String, topic: Topic?, names: List<String>): Play? {
        val q = AssistantIntent.plain(text)
        if (q.isEmpty() || no.containsMatchIn(q)) return null
        val just = justNow.containsMatchIn(q)
        val body = if (just) q.replace(justNow, " ") else q
        val version = AssistantIntent.version(text); val loader = AssistantIntent.loader(text)
        val all = words(q)
        fun play(pick: Int? = null, name: String? = null) = Play(version, loader, just, all, pick, name)

        //"instale a versão que você acabou de instalar": já está instalada, então ela avisa e oferece abrir
        if (installing.containsMatchIn(body)) return if (just && !howTo.containsMatchIn(q)) play().copy(again = true) else null

        val opens = open.containsMatchIn(body); val presses = press.containsMatchIn(body); val plays = gameplay.containsMatchIn(body)
        val asking = howTo.containsMatchIn(body) && !polite.containsMatchIn(q)
        if (asking) return null
        //"você joga Minecraft?" é conversa, não pedido
        if (Regex("\\b(voce|vc|ce|tu|you) (ja |tambem |ever )?(jog[a-z]*|gosta|play|like)\\b").containsMatchIn(q)) return null

        val named = names.any { score(it, all) >= 0.5f }
        //ela listou versões ou perguntou se pode abrir: a resposta pode ser curta
        if (topic != null) {
            if (never.containsMatchIn(q) && version == null && !named) return null
            val extra = rest(q).size
            if (topic.choices.isNotEmpty()) {
                position(q)?.let { return play(pick = it) }
                if (version != null || loader != null || named) return play()
            }
            if (topic.offered != null && extra == 0 && version == null) {
                if (presses || opens || (plays && !named)) return play(name = topic.offered)
                if (topic.asked && yes.containsMatchIn(q)) return play(name = topic.offered)
            }
            if (topic.asked && yes.containsMatchIn(q) && topic.choices.isEmpty() && topic.offered != null && extra <= 1 && !named) return play(name = topic.offered)
        }
        //"aperta em Jogar", "clica no botão de jogar"
        if (presses && plays) return play()
        val precise = just || version != null || named
        if (opens && precise && !(other.containsMatchIn(body) && !just && !named)) return play()
        if (opens && !other.containsMatchIn(body) && (game.containsMatchIn(body) || mine.containsMatchIn(body)) && rest(q).isEmpty()) return play()
        //"quero jogar a 26.3", "bora jogar na que você instalou", "joga na 26.4 pra mim"
        if (plays && precise && !other.containsMatchIn(body) && (want.containsMatchIn(q) || polite.containsMatchIn(q) || rest(q).size <= 1)) return play()
        if (plays && want.containsMatchIn(q) && !other.containsMatchIn(body) && rest(q).isEmpty()) return play()
        return null
    }

    /** "a primeira", "a segunda", "a última": a posição na lista que ela falou. */
    private fun position(q: String): Int? = when {
        Regex("\\b(primeir[ao]|first)\\b").containsMatchIn(q) -> 0
        Regex("\\b(segund[ao]|second)\\b").containsMatchIn(q) -> 1
        Regex("\\b(terceir[ao]|third)\\b").containsMatchIn(q) -> 2
        Regex("\\b(quart[ao]|fourth)\\b").containsMatchIn(q) -> 3
        Regex("\\b(ultim[ao]|last)\\b").containsMatchIn(q) -> -1
        else -> null
    }

    /** Palavras que quase toda versão tem no nome: não servem para reconhecer uma. */
    private val common = setOf("fabric", "forge", "neoforge", "quilt", "optifine", "versao", "version", "minecraft", "java", "mod", "mods", "modpack", "pack", "com", "de", "do", "da", "para", "pra", "the", "and", "jogo", "game", "loader", "release", "client")
    private fun own(name: String): List<String> = AssistantIntent.plain(name).split(' ').filter { it.length > 2 && it.any(Char::isLetter) && it !in common && !Regex("v[\\d.]+").matches(it) }.distinct()

    /** Quanto do nome da versão apareceu no pedido (0 a 1). */
    internal fun score(name: String, words: Set<String>): Float {
        val own = own(name); if (own.isEmpty()) return 0f
        return own.count { it in words } / own.size.toFloat()
    }

    /** O assunto depois de uma resposta da IA: se ela perguntou "quer que eu abra o jogo?", um "sim" abre [current]. */
    fun topicOfReply(answer: String, current: String?): Topic? {
        val question = answer.split('\n', '!').flatMap { it.split(Regex("(?<=\\?)|(?<!\\d)\\.|\\.(?!\\d)")) }.lastOrNull { it.trim().endsWith('?') }?.let { AssistantIntent.plain(it) } ?: return null
        val offers = Regex("\\b(quer|quiser|posso|devo|bora|want|should|shall|can i)\\b.*\\b(abr[aei]|abrir|inici[ae]|iniciar|apert[ae]|apertar|entr[ae]|open|launch|start|press)\\b").containsMatchIn(question)
        if (!offers || other.containsMatchIn(question) || !(game.containsMatchIn(question) || gameplay.containsMatchIn(question) || mine.containsMatchIn(question) || "versao" in question)) return null
        return current?.let { Topic(offered = it, asked = true) }
    }
}

/** Acha qual versão instalada a pessoa quer abrir. */
object PlayFinder {
    sealed interface Pick {
        data class One(val game: InstalledGame) : Pick
        /** Mais de uma serve: ela pergunta qual. */
        data class Many(val games: List<InstalledGame>) : Pick
        /** Nenhuma serve ([asked] = o que foi pedido); [games] = as que existem. */
        data class None(val asked: String?, val games: List<InstalledGame>) : Pick
    }

    /** [last] = a que ela instalou nesta conversa; [current] = a selecionada na tela inicial; [choices] = as que ela acabou de listar. */
    fun choose(list: List<InstalledGame>, play: PlayIntent.Play, last: String?, current: String?, choices: List<String> = emptyList()): Pick {
        if (list.isEmpty()) return Pick.None(play.version, list)
        fun named(n: String?) = n?.let { x -> list.firstOrNull { it.name == x } }
        play.pick?.let { p -> named(choices.getOrNull(if (p < 0) choices.size - 1 else p))?.let { return Pick.One(it) } }
        named(play.name)?.let { return Pick.One(it) }
        val just = if (play.just) named(last) ?: list.maxByOrNull { it.time }?.takeIf { it.time > 0L } else null
        if (just != null && play.version == null && play.loader == null) return Pick.One(just)

        var left = list.filter { it.name in choices }.ifEmpty { list }
        var filtered = false
        //pelo nome
        val best = left.maxOf { PlayIntent.score(it.name, play.words) }
        if (best >= 0.34f) { left = left.filter { PlayIntent.score(it.name, play.words) >= best - 0.001f }; filtered = true }
        //pela versão do Minecraft: "26.1" também acha a 26.1.2 se não houver a 26.1 pura
        play.version?.let { v ->
            val exact = left.filter { it.minecraft == v }
            left = exact.ifEmpty { left.filter { it.minecraft?.startsWith("$v.") == true } }.ifEmpty { left.filter { Regex("(?<![\\d.])${Regex.escape(v)}(?![\\d])").containsMatchIn(it.name) } }
            if (left.isEmpty()) return Pick.None(v, list)
            filtered = true
        }
        play.loader?.let { l ->
            val same = left.filter { it.loader.equals(l, true) }
            if (same.isEmpty()) return Pick.None(listOfNotNull(play.version, l).joinToString(" "), list)
            left = same; filtered = true
        }
        if (just != null) left.firstOrNull { it.name == just.name }?.let { return Pick.One(it) }
        if (!filtered) return Pick.One(named(current) ?: named(last) ?: list.first())
        if (left.size == 1) return Pick.One(left[0])
        //"abre a 1.21.1" e existe uma que se chama exatamente assim
        if (play.loader == null && best < 0.34f) left.firstOrNull { it.name == play.version }?.let { return Pick.One(it) }
        //empate: a que ela acabou de instalar, depois a selecionada
        left.firstOrNull { it.name == last }?.let { return Pick.One(it) }
        left.firstOrNull { it.name == current }?.let { return Pick.One(it) }
        return Pick.Many(left)
    }
}

/**
 * A cena de abrir o jogo: ela junta o frio entre as mãos e puxa dele o botão Jogar, que fica na palma; pergunta se a pessoa tá
 * pronta, espera uns dois segundos, toca nele com o indicador e se despede. O jogo só abre depois que ela termina de falar e o
 * tchauzinho dá pra ver. Se a pessoa cancelar, [giveUp] é o que ela fala.
 */
internal class PlayErrand(
    private val pt: Boolean,
    private val actor: () -> StageActor?,
    /** fala (e escreve no chat) uma linha e volta quando ela terminou; o segundo parâmetro é chamado quando a voz começa */
    private val speak: suspend (String, () -> Unit) -> Unit,
    private val prepare: (String) -> Unit,
    private val launch: () -> Unit
) {
    /** já apertou o botão: a desistência a partir daqui tem outra graça */
    @Volatile private var pressed = false

    suspend fun run(scope: CoroutineScope, name: String) {
        val stage = withTimeoutOrNull(14_000) { while (actor()?.standing != true) { if (actor() == null) return@withTimeoutOrNull null; delay(120) }; actor() }
        val ready = pick(if (pt) readyPt else readyEn).replace("%", spoken(name)); val bye = pick(if (pt) byePt else byeEn)
        prepare(ready); prepare(bye)
        val offered = CompletableDeferred<Unit>(); val tapped = CompletableDeferred<Unit>(); val waving = CompletableDeferred<Unit>()
        stage?.onCue = { when (it) { "offer" -> offered.complete(Unit); "tap" -> tapped.complete(Unit); "bye" -> waving.complete(Unit) } }
        try {
            stage?.playLabel(if (pt) "Jogar" else "Play", next = false)
            val acting = stage?.offer() == true
            //a voz entra quando o botão já se abriu na mão dela
            if (acting) withTimeoutOrNull(8_000) { offered.await() }
            speak(ready) {}
            //o tempo da pessoa se ajeitar
            delay(WAIT_MS)
            if (acting) {
                stage.playLabel(if (pt) "Abrindo…" else "Opening…", next = true)
                stage.tapOffer(kiss = isKiss(bye))
                withTimeoutOrNull(6_000) { tapped.await() }
                delay(420)
            }
            pressed = true
            val line = scope.async { speak(bye) {} }
            //o tchauzinho aparece inteiro, mesmo com uma frase curtinha
            if (acting) { withTimeoutOrNull(4_000) { waving.await() }; delay(if (isKiss(bye)) 4_200L else 2_700L) }
            line.await()
            delay(350)
            launch()
            //o jogo está abrindo por cima: ela guarda o botão e volta pro lugar
            delay(1_600)
        } finally {
            stage?.finish()
        }
    }

    /** A pessoa cancelou: o que ela fala. */
    fun giveUp(): String = pick((if (pt) cancelPt else cancelEn) + (if (pressed) (if (pt) cancelLatePt else cancelLateEn) else (if (pt) cancelSoonPt else cancelSoonEn)))

    private fun spoken(name: String) = name.replace(Regex("\\s*[-+_|•]\\s*"), " ").trim()

    companion object {
        /** quanto ela espera depois do "tá pronto?" */
        private const val WAIT_MS = 2_000L
        internal fun isKiss(line: String) = line.contains("beij", true) || line.contains("kiss", true)
        private val used = ArrayDeque<String>()
        /** Sorteia sem repetir as últimas que ela já usou. */
        private fun pick(l: List<String>): String = synchronized(used) {
            val fresh = l.filter { it !in used }.ifEmpty { l }
            fresh[(Math.random() * fresh.size).toInt().coerceIn(0, fresh.size - 1)].also { used.addLast(it); while (used.size > 20) used.removeFirst() }
        }
        val readyPt = listOf(
            "Tá pronto?",
            "Deixa comigo! Tá pronto?",
            "Olha só o que eu tenho aqui na mão... Tá pronto?",
            "Tcharam! O botão de jogar! Tá pronto, meu bem?",
            "É pra já! Separei a % pra você. Tá pronto?",
            "Prontinho, a % tá aqui na minha mão. Tá pronto?",
            "Hihi, essa parte eu adoro! Tá pronto?",
            "Tá na mão, literalmente! Tá pronto?")
        val readyEn = listOf(
            "Are you ready?",
            "Leave it to me! Are you ready?",
            "Look what I've got in my hand... Are you ready?",
            "Ta-da! The play button! Are you ready, sweetie?",
            "Right away! I picked % for you. Are you ready?",
            "Here it is, % is right here in my hand. Are you ready?",
            "Hehe, I love this part! Are you ready?")
        val byePt = listOf(
            "Tchauzinho, meu bem!",
            "Até logo, meu anjo!",
            "Tchauzinho, meu amor!",
            "Vai lá, meu amor! Bom jogo!",
            "Até já, meu docinho! Eu fico te esperando aqui, tá?",
            "Se diverte bastante, meu bem! Depois me conta tudo!",
            "Um beijinho, meu amor! Volta logo, hein?",
            "Até mais tarde, meu floquinho de neve!",
            "Tchauzinho, coração! Não esquece de mim, tá?",
            "Vai com cuidado, meu anjinho! Nada de cavar reto pra baixo, hein?",
            "Bom jogo, minha estrelinha! Vou ficar torcendo por você!",
            "Já tô com saudade... Tchauzinho, meu bem!",
            "Até logo, meu amorzinho! Traz um diamante pra mim?",
            "Beijinho, beijinho e tchau, tchau, meu bem!",
            "Vai lá e arrasa, meu amor! Eu acredito em você!",
            "Até daqui a pouquinho, meu dengo!",
            "Tchau, tchau, meu chuchuzinho! Cuidado com os creepers!",
            "Te vejo daqui a pouco, meu tesouro! Boa sorte!",
            "Um beijo bem gelado, meu anjo! Até já!",
            "Pode ir tranquilo, meu bem, que eu cuido de tudo aqui. Até logo!")
        val byeEn = listOf(
            "Bye-bye, sweetie!",
            "See you soon, my angel!",
            "Bye-bye, my love!",
            "Off you go, my love! Have fun!",
            "See you in a bit, sweetheart! I'll be waiting right here, okay?",
            "Have lots of fun! Tell me everything later!",
            "A little kiss, my love! Come back soon, okay?",
            "See you later, my little snowflake!",
            "Bye, sweetheart! Don't forget about me!",
            "Be careful, my angel! No digging straight down, okay?",
            "Have a good game, my little star! I'll be cheering for you!",
            "I miss you already... Bye-bye, sweetie!",
            "See you soon, my love! Bring me a diamond?",
            "Kiss, kiss and bye-bye, sweetie!",
            "Go get them, my love! I believe in you!",
            "Bye-bye, honey! Watch out for creepers!")
        //desistiu de abrir o jogo: em qualquer hora, antes dela apertar o botão e depois de apertar
        val cancelPt = listOf(
            "Ué, desistiu? Depois de todo esse meu show com o botão? Tá bom, quando quiser é só pedir.",
            "Ué, não vai mais jogar? Tudo bem, então fica aqui comigo mais um pouquinho.",
            "Hum, mudou de ideia, é? Tá bom, meu bem, quando der vontade é só me chamar.",
            "Desistiu, preguiçoso? Nem jogar você quer mais? Hihi, tá bom, quando quiser eu abro.",
            "Cancelou? Poxa, e eu caprichei tanto! Tudo bem, quando quiser é só pedir.",
            "Ué, voltou atrás? Foi saudade de mim, né? Pode falar! Quando quiser jogar é só pedir.")
        val cancelSoonPt = listOf(
            "Ah, desistiu? E eu aqui, toda animada pra apertar Jogar... Tá bom, guardei o botão pra você.",
            "Ué, logo agora que eu ia apertar? Tá bom, tá bom, guardei o botão. É só pedir de novo.",
            "Aff, me faz tirar um botão do nada e depois desiste! Brincadeira, quando quiser eu faço outro.",
            "Tá bom, parei! Olha, juntar esse gelo todo dá trabalho, viu? Quando quiser é só pedir.")
        val cancelLatePt = listOf(
            "Ué, desistiu? Eu já tinha até me despedido! Tá bom, quando quiser é só pedir.",
            "Ué, já voltou? Eu nem terminei de sentir saudade! Quando quiser jogar é só falar, tá?",
            "Desistiu na porta do jogo? Ai, ai... Tá bom, meu bem, quando quiser eu aperto de novo.",
            "Hum, me fez dar tchauzinho à toa, foi? Tudo bem, eu gosto quando você fica.")
        val cancelEn = listOf(
            "Huh, you gave up? After my whole show with the button? Fine, just ask whenever you want.",
            "Huh, not playing anymore? That's okay, stay here with me a little longer then.",
            "Hmm, changed your mind? Okay sweetie, just call me whenever you feel like it.",
            "Gave up, lazybones? You don't even want to play now? Hehe, fine, I'll open it whenever you want.",
            "Cancelled? Aw, and I did my best! It's okay, just ask whenever you want.",
            "Huh, you came back? You missed me, didn't you? Just ask whenever you want to play.")
        val cancelSoonEn = listOf(
            "Oh, you gave up? And I was so excited to press Play... Fine, I put the button away for you.",
            "Huh, right when I was about to press it? Okay, okay, I put the button away. Just ask again.",
            "Hmph, you make me pull a button out of thin air and then give up! Just kidding, I'll make another one whenever you want.")
        val cancelLateEn = listOf(
            "Huh, you gave up? I had already said goodbye! Fine, just ask whenever you want.",
            "Huh, back already? I didn't even have time to miss you! Just tell me when you want to play, okay?",
            "You made me wave goodbye for nothing? That's okay, I like it when you stay.")
    }
}
