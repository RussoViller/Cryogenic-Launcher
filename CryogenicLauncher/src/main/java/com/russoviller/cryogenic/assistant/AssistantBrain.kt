package com.russoviller.cryogenic.assistant

import com.russoviller.cryogenic.game.account.AccountsManager
import com.russoviller.cryogenic.game.version.installed.Version
import com.russoviller.cryogenic.game.version.installed.VersionsManager
import kotlin.random.Random

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.russoviller.cryogenic.assistant.providers.CloudProvider
import com.russoviller.cryogenic.assistant.providers.OllamaProvider
import com.russoviller.cryogenic.assistant.providers.OnDeviceProvider
import com.russoviller.cryogenic.assistant.voice.CloudVoiceConfig
import com.russoviller.cryogenic.assistant.voice.CloudVoiceProvider
import com.russoviller.cryogenic.assistant.voice.HyokaVoice
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay

/**
 * Cérebro da personagem: guarda a conversa, escolhe o provedor (automático, local ou nuvem),
 * cuida dos downloads de modelo (sempre com autorização) e fala as respostas.
 * Todo o trabalho pesado fica fora da thread principal; a tela só lê os estados.
 */
@SuppressLint("StaticFieldLeak")
object AssistantBrain {
    private const val TAG = "AssistantBrain"
    private const val PREFS = "cryo_assistant"

    /** Nome da personagem. */
    var name by mutableStateOf("Hyoka")

    private lateinit var app: Context
    private val prefs by lazy { app.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // ------------------- estado que a tela lê -------------------
    val messages = mutableStateListOf<AiMessage>()
    var streaming by mutableStateOf<String?>(null); private set
    var busy by mutableStateOf(false); private set
    var mode by mutableStateOf(AiMode.AUTO); private set
    var status by mutableStateOf("…"); private set
    var activeProvider by mutableStateOf<String?>(null); private set
    /** Nome do modelo que vai responder agora (null = nenhum pronto). */
    var activeModel by mutableStateOf<String?>(null); private set
    /** O modelo do aparelho que está em uso (null = quem responde é a nuvem, o Ollama ou ninguém). */
    var localInUse by mutableStateOf<LocalModel?>(null); private set
    /** O modelo do aparelho escolhido à mão (null = automático). Fica salvo para as próximas vezes. */
    var localChoice by mutableStateOf<LocalModel?>(null); private set
    var hardware by mutableStateOf<DeviceHardware?>(null); private set
    var voiceOn by mutableStateOf(true); private set
    var speaking by mutableStateOf(false); private set
    /** Pedido de autorização para baixar um modelo (a tela mostra o diálogo). */
    var downloadOffer by mutableStateOf<DownloadOffer?>(null)
    var downloadProgress by mutableStateOf<Float?>(null); private set
    /** Aviso com o passo a passo da voz realista na nuvem (Fish Audio etc.). */
    var voiceTip by mutableStateOf(false)
    private var voiceTipAfterOffer = false
    private var chainVoiceOffer = false
    private var chainVoice = false
    /** downloads um depois do outro (a IA e a voz podem ser aceitas em seguida) */
    private val downloadLock = kotlinx.coroutines.sync.Mutex()
    private var setupTipsShown = false
    var lastError by mutableStateOf<String?>(null)

    sealed interface DownloadOffer {
        /** [intro] = recomendação que aparece depois da apresentação (em seguida vem a dica da voz). */
        data class OnDevice(val model: LocalModel, val intro: Boolean = false) : DownloadOffer
        data class Ollama(val model: String) : DownloadOffer
        /** Voz neural da Hyoka (Kokoro). */
        data object Voice : DownloadOffer
    }

    /** true quando a voz neural já está baixada. */
    var voiceInstalled by mutableStateOf(false); private set

    // ------------------- configurações -------------------
    var ollamaEndpoint: String
        get() = prefs.getString("ollama_endpoint", OllamaProvider.DEFAULT_ENDPOINT) ?: OllamaProvider.DEFAULT_ENDPOINT
        set(v) { prefs.edit().putString("ollama_endpoint", v.trim()).apply() }
    var cloudBaseUrl: String
        get() = prefs.getString("cloud_base", "") ?: ""
        set(v) { prefs.edit().putString("cloud_base", v.trim()).apply() }
    var cloudKey: String
        get() = prefs.getString("cloud_key", "") ?: ""
        set(v) { prefs.edit().putString("cloud_key", v.trim()).apply() }
    var cloudModel: String
        get() = prefs.getString("cloud_model", "") ?: ""
        set(v) { prefs.edit().putString("cloud_model", v.trim()).apply() }

    // ------------------- voz da nuvem (chave da própria pessoa) -------------------
    var cloudVoiceProvider: CloudVoiceProvider
        get() = runCatching { CloudVoiceProvider.valueOf(prefs.getString("cv_provider", CloudVoiceProvider.FISH.name)!!) }.getOrDefault(CloudVoiceProvider.FISH)
        set(v) { prefs.edit().putString("cv_provider", v.name).apply() }
    var cloudVoiceKey: String
        get() = prefs.getString("cv_key", "") ?: ""
        set(v) { prefs.edit().putString("cv_key", v.trim()).apply() }
    var cloudVoiceId: String
        //vazio no Fish Audio = a voz oficial da Hyoka (fica salva como padrão)
        get() = (prefs.getString("cv_voice", "") ?: "").ifBlank { if (cloudVoiceProvider == CloudVoiceProvider.FISH) com.russoviller.cryogenic.assistant.voice.HYOKA_FISH_VOICE else "" }
        set(v) { prefs.edit().putString("cv_voice", v.trim()).apply() }
    var cloudVoiceModel: String
        get() = prefs.getString("cv_model", "") ?: ""
        set(v) { prefs.edit().putString("cv_model", v.trim()).apply() }

    fun cloudVoiceConfig(): CloudVoiceConfig? =
        if (!initialized || cloudVoiceKey.isBlank()) null
        else CloudVoiceConfig(cloudVoiceProvider, cloudVoiceKey, cloudVoiceId, cloudVoiceModel)

    /** Toca a apresentação para testar a voz escolhida. */
    fun testVoice() { if (initialized) { lastError = null; voice.speak(greeting()) } }

    // ------------------- provedores (adicione novos aqui) -------------------
    private lateinit var onDevice: OnDeviceProvider
    private lateinit var ollama: OllamaProvider
    private lateinit var cloud: CloudProvider
    private val providers: List<AiProvider> get() = listOf(ollama, onDevice, cloud)

    private lateinit var voice: HyokaVoice
    private var job: Job? = null
    private var initialized = false
    private const val SPEECH_START_MS = 1200L

    fun init(context: Context) {
        if (initialized) return
        app = context.applicationContext
        initialized = true
        //sobrou memória de uma conversa cortada no meio (app fechado de repente): apaga
        forget()
        mode = runCatching { AiMode.valueOf(prefs.getString("mode", AiMode.AUTO.name)!!) }.getOrDefault(AiMode.AUTO)
        voiceOn = prefs.getBoolean("voice", true)
        danceMusicName = prefs.getString("dance_music", null)
        onDevice = OnDeviceProvider(app)
        localChoice = prefs.getString("local_model", null)?.let { n -> LocalModel.entries.firstOrNull { it.name == n } }?.takeIf { it.isInstalled(app) }
        onDevice.preferred = localChoice
        ollama = OllamaProvider({ ollamaEndpoint }, { hardware ?: DeviceHardware.detect(app) })
        cloud = CloudProvider({ cloudBaseUrl }, { cloudKey }, { cloudModel })
        voice = HyokaVoice(
            app, scope,
            onSpeaking = { on -> scope.launch(Dispatchers.Main) { speaking = on } },
            cloud = { cloudVoiceConfig() },
            onCloudError = { msg ->
                lastError = if (HyokaVoice.isPortuguese(app)) "Voz da nuvem: $msg (usando a voz do aparelho)."
                    else "Cloud voice: $msg (using the device voice)."
            }
        )
        voiceInstalled = HyokaVoice.installed(app)
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { LocalModels.cleanupLegacy(app) } }
            hardware = withContext(Dispatchers.IO) { DeviceHardware.detect(app) }
            refresh()
        }
    }

    fun changeMode(m: AiMode) { mode = m; prefs.edit().putString("mode", m.name).apply(); scope.launch { refresh() } }

    fun changeVoice(on: Boolean) {
        voiceOn = on; prefs.edit().putBoolean("voice", on).apply()
        if (!on) { voice.stop(); speaking = false }
    }

    /** Escolhe o provedor conforme o modo; null = nenhum pronto (status explica o porquê). */
    private suspend fun choose(): AiProvider? {
        val hw = hardware ?: withContext(Dispatchers.IO) { DeviceHardware.detect(app) }.also { hardware = it }
        //modelo do aparelho escolhido à mão: é ele que responde, antes do Ollama e da nuvem
        val picked = withContext(Dispatchers.IO) { onDevice.chosen() } != null
        val order: List<AiProvider> = when (mode) {
            AiMode.LOCAL -> if (picked) listOf(onDevice, ollama) else listOf(ollama, onDevice)
            AiMode.CLOUD -> listOf(cloud)
            //automático: local primeiro quando o aparelho tem desempenho; aparelho fraco vai para a nuvem antes
            AiMode.AUTO -> if (picked) listOf(onDevice, ollama, cloud) else if (hw.localIsFast) listOf(ollama, onDevice, cloud) else listOf(ollama, cloud, onDevice)
        }
        var firstNeed: ProviderState.NeedsModel? = null
        var needFrom: AiProvider? = null
        var firstReason: String? = null
        for (p in order) {
            when (val st = p.state()) {
                is ProviderState.Ready -> {
                    activeProvider = p.id
                    activeModel = st.model
                    localInUse = if (p === onDevice) onDevice.modelToUse() else null
                    status = "${st.model} · ${where(p)}"
                    return p
                }
                is ProviderState.NeedsModel -> if (firstNeed == null) { firstNeed = st; needFrom = p }
                is ProviderState.Unavailable -> if (firstReason == null) firstReason = st.reason
            }
        }
        activeProvider = null; activeModel = null; localInUse = null
        val pt = HyokaVoice.isPortuguese(app)
        status = when {
            firstNeed != null -> if (pt) "${needFrom?.displayName}: baixe o modelo ${firstNeed.suggested}" else "Download the ${firstNeed.suggested} model"
            else -> firstReason ?: if (pt) "Nenhuma IA disponível" else "No AI available"
        }
        return null
    }

    private fun where(p: AiProvider): String {
        val pt = HyokaVoice.isPortuguese(app)
        return when (p) { onDevice -> if (pt) "no aparelho" else "on device"; cloud -> if (pt) "nuvem" else "cloud"; else -> p.displayName }
    }

    suspend fun refresh() { runCatching { choose() }.onFailure { status = it.message ?: "Erro" } }

    /** Modelo local recomendado para este aparelho (para o diálogo de modelos). */
    fun recommendedLocal(): LocalModel? = hardware?.let { LocalModels.recommended(it) }
    fun installedLocal(): List<LocalModel> = if (initialized) LocalModels.installed(app) else emptyList()
    /** Passa a usar este modelo do aparelho (null = volta para o automático). A escolha fica salva. */
    fun selectLocal(model: LocalModel?) {
        onDevice.preferred = model; localChoice = model
        prefs.edit().apply { if (model == null) remove("local_model") else putString("local_model", model.name) }.apply()
        //no modo Nuvem ele nunca responderia: escolher um modelo do aparelho é pedir para usar ele
        if (model != null && mode == AiMode.CLOUD) changeMode(AiMode.LOCAL) else scope.launch { refresh() }
    }
    fun deleteLocal(model: LocalModel) { if (localChoice == model) selectLocal(null); scope.launch { onDevice.releaseSafely(); withContext(Dispatchers.IO) { LocalModels.delete(app, model) }; refresh() } }
    suspend fun ollamaModels() = ollama.installedModels()
    fun ollamaSuggested() = ollama.suggested()

    fun send(text: String) {
        val msg = text.trim()
        if (msg.isEmpty() || busy) return
        lastError = null
        touch()
        post(AiMessage(AiMessage.Role.USER, msg))
        //"dança pra mim": ela recusa; depois, insistir ou desistir também vale por escrito
        when (DanceIntent.understand(msg, danceAsk)) {
            DanceIntent.Said.ASK -> { refuseDance(); return }
            DanceIntent.Said.MAKE -> { makeDance(); return }
            DanceIntent.Said.DROP -> { dropDance(); return }
            null -> if (danceAsk) { danceAsk = false; actor?.finish() }
        }
        //pedido que ela cumpre com as próprias mãos: instalar o ZALITH OPTIMIZED
        val before = zalithTopic()
        //"aperta também", "entra na versão que você acabou de instalar", "abre a 26.4"
        val names = VersionsManager.versions.value.map { it.getVersionName() }
        val play = PlayIntent.understand(msg, playTopic(), names, asked)
        if (play != null) { runPlay(play); return }
        val order = AssistantIntent.understand(msg, before)
        if (order != null) { setTopic(null); openAfterInstall = PlayIntent.wantsOpenAfter(msg); runZalith(order); return }
        //falou do modpack sem pedir pra instalar: fica em assunto ("instala então" na mensagem seguinte já basta)
        AssistantIntent.topicOf(msg, before)?.let { setTopic(it) } ?: before?.takeIf { it.asked }?.let { setTopic(it.copy(asked = false, offer = null)) }
        busy = true
        streaming = ""
        job = scope.launch {
            try {
                val guide = LauncherGuide.context(msg, HyokaVoice.isPortuguese(app))
                val provider = choose()
                if (provider == null) {
                    //sem IA, mas é sobre o launcher: ela sabe de cor
                    LauncherGuide.answer(msg, HyokaVoice.isPortuguese(app))?.let { known ->
                        streaming = null
                        post(AiMessage(AiMessage.Role.ASSISTANT, known))
                        if (voiceOn) voice.speak(known)
                        return@launch
                    }
                    offerDownloadIfPossible()
                    val reply = if (HyokaVoice.isPortuguese(app)) "Ainda não tenho uma IA pronta para responder. ${status}."
                        else "I don't have an AI ready to answer yet. ${status}."
                    post(AiMessage(AiMessage.Role.ASSISTANT, reply))
                    return@launch
                }
                val pt = HyokaVoice.isPortuguese(app)
                //pergunta de jogo: busca rapidinho na Minecraft Wiki para não inventar
                val wiki = if (guide == null && AssistantKnowledge.wantsWiki(msg)) AssistantKnowledge.wikiContext(msg, pt) else null
                val system = AssistantPersona.systemPrompt(name, pt) + (guide?.let { "\n\n$it" } ?: "") + (wiki?.let {
                    if (pt) "\n\nTRECHO DA MINECRAFT WIKI SOBRE A PERGUNTA (fonte confiável, use se for relevante):\n$it"
                    else "\n\nMINECRAFT WIKI EXCERPT ABOUT THE QUESTION (reliable, use it if relevant):\n$it"
                } ?: "")
                //a memória da conversa: o que já aconteceu e os trechos antigos que têm a ver com a pergunta
                val recent = if (provider === onDevice) 12 else 24
                val notes = withContext(memoryLine) { runCatching { memory.notesFor(msg, recent, if (provider === onDevice) 1_100 else 2_600, pt) }.getOrDefault("") }
                //falando de versões: a IA precisa saber os nomes certos para não inventar um
                val owned = if (names.isEmpty() || !PlayIntent.aboutVersions(msg, playTopic())) "" else (if (pt) "\n\nVersões instaladas no Launcher: " else "\n\nVersions installed in the launcher: ") + names.take(12).joinToString("; ") + "."
                val history = listOf(AiMessage(AiMessage.Role.SYSTEM, (if (notes.isEmpty()) system else "$system\n\n$notes") + owned)) + forModel(messages.takeLast(recent))
                //voz acompanhando o texto: começa a falar assim que a 1ª frase (ou ~2 s de texto) fica pronta
                val talk = if (voiceOn) VoiceFeeder().also { voice.startStream() } else null
                val answer = provider.reply(history) { partial -> scope.launch { streaming = partial; talk?.feed(partial, false) } }
                    .ifBlank { if (HyokaVoice.isPortuguese(app)) "Hmm, não consegui pensar em nada agora." else "Hmm, I couldn't think of anything right now." }
                //o nome vem do modelo que está aberto de verdade, não do que foi pedido
                post(AiMessage(AiMessage.Role.ASSISTANT, answer, by = if (provider === onDevice) onDevice.loaded?.shortLabel ?: activeModel else activeModel))
                //a IA disse que está abrindo o jogo, mas só falou: ela cumpre de verdade
                val promised = PlayIntent.promised(answer, msg, playTopic(), names, asked)
                AssistantIntent.topicOfReply(answer, zalithTopic())?.let { setTopic(it) }
                if (promised == null) PlayIntent.topicOfReply(answer, installedHere ?: VersionsManager.currentVersion.value?.getVersionName())?.let { setPlayTopic(it) }
                talk?.feed(answer, true)
                if (promised != null) {
                    streaming = null
                    if (talk != null) speechOver(answer)
                    openGame(this, promised, playTopic()?.choices.orEmpty(), pt)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Logger.warning(TAG, "Reply failed", e)
                lastError = (e as? AssistantException)?.message ?: "Erro na IA: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                streaming = null
                busy = false
                //resposta acabou (ou deu erro): a voz fala o que já recebeu e termina
                if (voiceOn) voice.finishStream()
            }
        }
    }

    // ------------------- "instala pra mim" -------------------
    /** O palco 3D da sala (a tela liga); null = sem 3D, ela só fala e instala. */
    @Volatile var actor: StageActor? = null
    /** Instalação confirmada por ela: a tela abre a instalação padrão de modpack do Launcher. */
    var installOrder by mutableStateOf<InstallOrder?>(null); private set
    private var errand: ZalithErrand? = null
    /** O modpack está em assunto? Vale por alguns minutos e algumas mensagens. */
    private var topic: AssistantIntent.Topic? = null
    private var topicAt = 0L
    private var topicMessages = 0
    private fun setTopic(t: AssistantIntent.Topic?) {
        topic = t; topicAt = System.currentTimeMillis(); topicMessages = messages.count { it.role == AiMessage.Role.USER }
        //a última pergunta dela é a que vale para um "sim"
        if (t?.asked == true) playTopic = null
    }
    private fun zalithTopic(): AssistantIntent.Topic? = topic?.takeIf {
        System.currentTimeMillis() - topicAt < 10 * 60_000L && messages.count { m -> m.role == AiMessage.Role.USER } - topicMessages <= 4
    }

    // ------------------- a memória desta conversa (numa pasta só dela) -------------------
    private val memory by lazy { AssistantMemory(java.io.File(app.filesDir, "hyoka/memoria_da_conversa")) }
    /** uma coisa de cada vez, na ordem: guardar, consultar e apagar nunca se atropelam */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val memoryLine = Dispatchers.IO.limitedParallelism(1)
    /** Põe a mensagem no chat e na memória. */
    private fun post(m: AiMessage) {
        messages += m
        scope.launch(memoryLine) { runCatching { memory.add(m.role == AiMessage.Role.ASSISTANT, m.text) }.onFailure { Logger.warning(TAG, "Memory write failed", it) } }
    }
    private fun remember(kind: String, what: String) { scope.launch(memoryLine) { runCatching { memory.remember(kind, what) } } }
    /** O histórico para a IA: as falas de cena viram uma nota curta (ou somem) e quem falou duas vezes seguidas fala uma só. */
    private fun forModel(list: List<AiMessage>): List<AiMessage> {
        val out = ArrayList<AiMessage>()
        for (m in list) {
            val t = m.note ?: m.text; if (t.isBlank()) continue
            val last = out.lastOrNull()
            if (last != null && last.role == m.role) out[out.size - 1] = last.copy(text = last.text + "\n" + t) else out += AiMessage(m.role, t)
        }
        return out
    }
    /** Limpou o chat, saiu da sala ou abriu o app de novo: a pasta inteira some. */
    private fun forget() {
        installedHere = null; playTopic = null; openAfterInstall = false
        asked.clear(); installs.clear()
        scope.launch(memoryLine) { runCatching { memory.wipe() } }
    }

    // ------------------- "dança pra mim" -------------------
    /** Ela recusou e está de braços cruzados: o chat mostra "Fazer ela dançar" e "Desistir da ideia". */
    var danceAsk by mutableStateOf(false); private set
    /** Ela está dançando (ou indo dançar): o chat sai para a sala ficar inteira para ela. */
    var danceShow by mutableStateOf(false); private set
    private var danceMusic: DanceMusic? = null
    private var danceRefusals = 0
    /** o quadro desenhado agora só chega na tela um instante depois */
    private const val DISPLAY_LEAD = 0.03f
    private fun danceLine(pt: Boolean, ptLines: List<String>, enLines: List<String>) = DanceLines.pick(if (pt) ptLines else enLines)

    private fun danceJob(what: suspend CoroutineScope.(Boolean) -> Unit) {
        val before = job
        stop()
        busy = true
        job = scope.launch {
            try { before?.join(); busy = true; what(HyokaVoice.isPortuguese(app)) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Throwable) {
                Logger.warning(TAG, "Dance scene failed", e)
                lastError = e.message ?: e.javaClass.simpleName
            } finally { busy = false; touch() }
        }
    }

    /** A fala fica pronta antes do gesto, para os dois saírem juntos. */
    private suspend fun lineReady(line: String, maxMs: Long) {
        if (!voiceOn || !voice.hasVoice()) return
        voice.prepareLine(line)
        var w = 0L
        while (!voice.isLineReady(line) && w < maxMs) { delay(50); w += 50 }
    }

    private fun refuseDance() = danceJob { pt ->
        val line = if (danceRefusals++ == 0) (if (pt) DanceLines.REFUSE_PT else DanceLines.REFUSE_EN) else danceLine(pt, DanceLines.againPt, DanceLines.againEn)
        lineReady(line, 6_000)
        kotlinx.coroutines.withTimeoutOrNull(14_000) { while (actor != null && actor?.standing != true) delay(100) }
        actor?.refuse()
        sayLine(line)
        danceAsk = true
    }

    /** Botão "Desistir da ideia" ([said] = o texto dele, que entra no chat como fala da pessoa). */
    fun dropDance(said: String? = null) {
        if (!danceAsk) return
        danceAsk = false
        said?.let { post(AiMessage(AiMessage.Role.USER, it)) }
        danceJob { pt ->
            val line = danceLine(pt, DanceLines.relievedPt, DanceLines.relievedEn)
            lineReady(line, 4_000)
            actor?.relief()
            delay(450)
            sayLine(line)
        }
    }

    /** Botão "Fazer ela dançar". */
    fun makeDance(said: String? = null) {
        if (!danceAsk) return
        danceAsk = false
        said?.let { post(AiMessage(AiMessage.Role.USER, it)) }
        danceJob { pt ->
            val grumble = danceLine(pt, DanceLines.grumblePt, DanceLines.grumbleEn)
            val done = danceLine(pt, DanceLines.donePt, DanceLines.doneEn)
            val music = DanceMusic(app)
            try {
                withContext(Dispatchers.IO) { music.prepare() }
                lineReady(grumble, 5_000)
                val a = actor
                val center = kotlinx.coroutines.CompletableDeferred<Unit>(); val pose = kotlinx.coroutines.CompletableDeferred<Unit>(); val danced = kotlinx.coroutines.CompletableDeferred<Unit>()
                a?.onCue = { when (it) { "center" -> center.complete(Unit); "pose" -> pose.complete(Unit); "danced" -> danced.complete(Unit) } }
                if (a == null || (!a.huff() && !(a.refuse() && a.huff()))) {
                    sayLine(if (pt) "Ih... desse jeito não dá pra eu dançar. Preciso estar de pé aqui na sala, com o 3D funcionando." else "Oh... I can't dance like this. I need to be standing here in the room, with the 3D working.")
                    return@danceJob
                }
                //a fala do fim é gerada agora, enquanto ela reclama: na dança o processador fica livre
                if (voiceOn) voice.prepareLine(done)
                delay(280)
                sayLine(grumble)
                danceShow = true
                a.toCenter()
                if (kotlinx.coroutines.withTimeoutOrNull(12_000) { center.await() } == null) return@danceJob
                delay(350)
                danceMusic = music
                music.start()
                a.dance { music.position().let { if (it < 0f) it else it + DISPLAY_LEAD } }
                //o áudio da pessoa continua depois da pose final: baixa aos poucos
                kotlinx.coroutines.withTimeoutOrNull(300_000) { pose.await() }
                if (music.custom) { delay(700); for (i in 20 downTo 0) { music.volume(i / 20f); delay(75) } }
                kotlinx.coroutines.withTimeoutOrNull(20_000) { danced.await() }
                remember("fez", if (pt) "dançou para a pessoa" else "danced for the person")
            } finally {
                danceMusic = null
                music.release()
                danceShow = false
                actor?.finish()
            }
            delay(900)
            sayLine(done)
        }
    }

    /** Botão de parar, no meio da dança. */
    fun stopDance() {
        if (!danceShow) return
        danceJob { pt -> delay(700); sayLine(danceLine(pt, DanceLines.stoppedPt, DanceLines.stoppedEn)) }
    }

    /** O app foi para segundo plano no meio da dança (ou voltou): a música para junto com ela. */
    fun roomPaused(paused: Boolean) { danceMusic?.let { if (paused) it.pause() else it.resume() } }

    /** O nome do áudio escolhido para a dança; null = a trilha do Launcher. */
    var danceMusicName by mutableStateOf<String?>(null); private set
    /** Usa um áudio da pessoa na dança. [onResult]: false = o arquivo não toca ou é grande demais. */
    fun chooseDanceMusic(uri: android.net.Uri, onResult: (Boolean) -> Unit) {
        scope.launch {
            val name = withContext(Dispatchers.IO) { DanceMusic.use(app, uri) }
            if (name != null) { danceMusicName = name; prefs.edit().putString("dance_music", name).apply() }
            onResult(name != null)
        }
    }
    fun resetDanceMusic() {
        danceMusicName = null; prefs.edit().remove("dance_music").apply()
        scope.launch(Dispatchers.IO) { DanceMusic.reset(app) }
    }

    // ------------------- "aperta Jogar pra mim" -------------------
    /** Pedido de abrir o jogo: a tela manda para o Launcher, igual ao botão Jogar. */
    var playOrder by mutableStateOf<Version?>(null); private set
    fun playSent() { playOrder = null }
    /** a cena de abrir o jogo de agora, e a versão que o Launcher está abrindo a pedido dela */
    private var playScene: PlayErrand? = null
    private var playName: String? = null
    private var opening = false
    /** a última versão que ela instalou nesta conversa */
    private var installedHere: String? = null
    /** tudo que ela instalou e tudo que a pessoa pediu para abrir nesta conversa, na ordem ("a primeira que eu pedi") */
    private val installs = ArrayList<String>()
    private val asked = ArrayList<Asked>()
    private fun keepAsked() {
        val pt = HyokaVoice.isPortuguese(app)
        val list = asked.map { if (it.cancelled) it.name + (if (pt) " (a pessoa cancelou)" else " (the person cancelled)") else it.name }
        scope.launch(memoryLine) { runCatching { memory.set("pediu", list) } }
    }
    /** "instala e já abre pra mim" */
    private var openAfterInstall = false
    private var playTopic: PlayIntent.Topic? = null
    private var playTopicAt = 0L
    private var playTopicMessages = 0
    private fun setPlayTopic(t: PlayIntent.Topic?) {
        playTopic = t; playTopicAt = System.currentTimeMillis(); playTopicMessages = messages.count { it.role == AiMessage.Role.USER }
        if (t?.asked == true) topic = topic?.copy(asked = false, offer = null)
    }
    private fun playTopic(): PlayIntent.Topic? = playTopic?.takeIf {
        System.currentTimeMillis() - playTopicAt < 10 * 60_000L && messages.count { m -> m.role == AiMessage.Role.USER } - playTopicMessages <= 4
    }

    private suspend fun installedGames(): List<Pair<InstalledGame, Version>> {
        kotlinx.coroutines.withTimeoutOrNull(6_000) { VersionsManager.waitForRefresh() }
        return withContext(Dispatchers.IO) {
            VersionsManager.versions.value.filter { it.isValid() }.map { v ->
                val info = v.getVersionInfo(); val n = v.getVersionName()
                InstalledGame(n, info?.minecraftVersion, info?.primaryLoader?.loader?.displayName, java.io.File(v.getVersionPath(), "$n.json").lastModified()) to v
            }
        }
    }

    private fun runPlay(play: PlayIntent.Play) {
        val pt = HyokaVoice.isPortuguese(app)
        val choices = playTopic()?.choices.orEmpty()
        busy = true
        job = scope.launch {
            try { openGame(this, play, choices, pt) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Throwable) {
                Logger.warning(TAG, "Opening the game failed", e)
                lastError = e.message ?: e.javaClass.simpleName
            } finally { busy = false; touch() }
        }
    }

    private suspend fun openGame(scope: CoroutineScope, play: PlayIntent.Play, choices: List<String>, pt: Boolean) {
        val games = installedGames(); val list = games.map { it.first }
        val last = installedHere ?: withContext(memoryLine) { runCatching { memory.recall("instalou").lastOrNull() }.getOrNull() }
        fun names(l: List<InstalledGame>) = l.take(5).map { it.name }.let { if (it.size < 2) it.joinToString() else it.dropLast(1).joinToString(", ") + (if (pt) " e " else " and ") + it.last() }
        if (list.isEmpty()) {
            setTopic(AssistantIntent.Topic(asked = true, offer = AssistantIntent.InstallZalith(null, false)))
            sayLine(if (pt) "Ih, meu bem, você ainda não tem nenhuma versão instalada. Quer que eu instale o Zalith Optimized pra você?" else "Oh sweetie, you don't have any version installed yet. Want me to install Zalith Optimized for you?")
            return
        }
        when (val found = PlayFinder.choose(list, play, last, VersionsManager.currentVersion.value?.getVersionName(), choices, asked, installs)) {
            is PlayFinder.Pick.Ask -> {
                setPlayTopic(PlayIntent.Topic(offered = found.games.singleOrNull()?.name, asked = true, choices = found.games.take(5).map { it.name }, opening = true))
                sayLine(PlayFinder.askLine(found, names(found.games), pt))
            }
            is PlayFinder.Pick.Many -> {
                setPlayTopic(PlayIntent.Topic(asked = true, choices = found.games.map { it.name }, opening = true))
                sayLine(if (pt) "Você tem mais de uma assim: ${names(found.games)}. Qual delas eu abro?" else "You have more than one like that: ${names(found.games)}. Which one should I open?")
            }
            is PlayFinder.Pick.None -> {
                setPlayTopic(PlayIntent.Topic(asked = true, choices = list.take(5).map { it.name }, opening = true))
                sayLine(if (pt) "Poxa, não achei a ${found.asked} nas suas versões. Você tem ${names(list)}. Qual eu abro?" else "Aw, I couldn't find ${found.asked} in your versions. You have ${names(list)}. Which one should I open?")
            }
            is PlayFinder.Pick.One -> {
                val name = found.game.name; val version = games.first { it.first.name == name }.second
                if (play.tell) {
                    //"qual foi a primeira que eu pedi?"
                    setPlayTopic(PlayIntent.Topic(offered = name, asked = true, opening = true))
                    sayLine(PlayFinder.tellLine(play.recall, name, pt))
                    return
                }
                if (play.again) {
                    setPlayTopic(PlayIntent.Topic(offered = name, asked = true, opening = true))
                    sayLine(if (pt) "Mas essa eu já instalei, meu bem! A $name tá prontinha aqui. Quer que eu abra ela pra você?" else "But I already installed that one, sweetie! $name is ready right here. Want me to open it for you?")
                    return
                }
                if (AccountsManager.currentAccountFlow.value == null) {
                    setPlayTopic(PlayIntent.Topic(offered = name, opening = true))
                    sayLine(if (pt) "Quase! Pra eu abrir o jogo você precisa entrar numa conta primeiro. Vai em Contas, no menu da esquerda, e depois me chama de novo, tá?" else "Almost! I need you to sign in to an account before I open the game. Go to Accounts on the left menu and call me again, okay?")
                    return
                }
                setPlayTopic(null)
                //cancelou e voltou atrás: ela brinca com isso
                val gaveUpOnIt = asked.filter { it.name == name }.takeLastWhile { it.cancelled }.size
                val mood = when {
                    gaveUpOnIt > 1 -> PlayErrand.Mood.BACK_AGAIN
                    gaveUpOnIt == 1 -> PlayErrand.Mood.BACK
                    asked.lastOrNull()?.cancelled == true -> PlayErrand.Mood.SWITCHED
                    else -> PlayErrand.Mood.FIRST
                }
                asked += Asked(name); keepAsked()
                //para a IA a cena vira só o que aconteceu: repetindo as falas daqui ela prometia abrir e não abria nada
                var lines = 0
                val scene = PlayErrand(pt, { actor }, { line, started -> sayLine(line, if (lines++ > 0) "" else if (pt) "Pronto, abri a versão $name." else "Done, I opened $name.", started) }, { if (voiceOn) voice.prepareLine(it) }, mood) {
                    opening = true
                    playOrder = version
                }
                playScene = scene; playName = name; opening = false
                //depois de abrir, a janela do Launcher ainda pode ser cancelada: a cena só é esquecida na próxima ou ao sair da sala
                try { scene.run(scope, name) } finally { if (!opening && playScene === scene) playScene = null }
            }
        }
    }

    private fun runZalith(order: AssistantIntent.InstallZalith) {
        val pt = HyokaVoice.isPortuguese(app)
        busy = true
        job = scope.launch {
            try {
                if (order.version == null && !order.latest) {
                    //não disse a versão: mostra as que existem e espera a resposta
                    val games = kotlinx.coroutines.withTimeoutOrNull(9_000) { runCatching { ZalithFinder.games(order.loader) }.getOrNull() }.orEmpty()
                    setTopic(AssistantIntent.Topic(extras = order.extras, loader = order.loader, words = order.words, asked = true))
                    val list = games.take(6).joinToString(", ")
                    val kind = order.loader?.takeIf { it != AssistantIntent.FABRIC }?.let { if (pt) " (a $it)" else " (the $it one)" }.orEmpty()
                    sayLine(if (pt) "Claro que eu instalo$kind! Mas em qual versão do Minecraft?" + (if (list.isEmpty()) "" else " Tem na $list.") + " Se quiser, é só falar: a mais nova."
                        else "Of course I'll install it$kind! But on which Minecraft version?" + (if (list.isEmpty()) "" else " There's $list.") + " Or just say: the latest.")
                    return@launch
                }
                val e = ZalithErrand(pt, { actor }, { line, started -> sayLine(line, onStart = started) }, { if (voiceOn) voice.prepareLine(it) }, { installOrder = it }, { setTopic(it) }).also { errand = it }
                e.run(this, order)
                //"agora instala a 26.3 também": o modpack continua em assunto depois de instalar
                if (zalithTopic() == null) setTopic(AssistantIntent.Topic(installing = true))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Logger.warning(TAG, "Errand failed", e)
                lastError = e.message ?: e.javaClass.simpleName
            } finally {
                busy = false
                touch()
            }
        }
    }

    /** Escreve no chat, fala e só volta quando a fala termina (sem voz, espera o tempo de ler). */
    private suspend fun sayLine(text: String, note: String? = null, onStart: () -> Unit = {}) {
        post(AiMessage(AiMessage.Role.ASSISTANT, text, note = note))
        lastActivity = System.currentTimeMillis()
        if (!voiceOn || !voice.hasVoice()) { onStart(); delay(700L + text.length * 45L); return }
        //a voz desta linha pode ainda estar sendo gerada: espera ficar pronta em vez de gerar de novo
        var w = 0L
        while (!voice.isLineReady(text) && voice.isLineBusy(text) && w < 9_000L) { delay(60); w += 60 }
        voice.speakLine(text)
        w = 0L
        while (!speaking && w < 6_000L) { delay(40); w += 40 }
        onStart()
        speechOver(text, begun = true)
    }

    /** Espera ela terminar de falar [text] (com um limite, para nunca ficar presa). */
    private suspend fun speechOver(text: String, begun: Boolean = false) {
        if (voiceOn && voice.hasVoice()) {
            var w = 0L
            while (!begun && !speaking && w < 2_500L) { delay(40); w += 40 }
            val limit = 3_000L + text.length * 130L
            w = 0L
            while (speaking && w < limit) { delay(40); w += 40 }
        }
        lastActivity = System.currentTimeMillis()
    }

    /** A tela avisa como a instalação terminou. */
    fun installFinished(result: String, installed: String?) {
        installOrder = null
        val e = errand ?: return
        errand = null
        val r = when (result) { "done" -> ZalithErrand.Result.DONE; "failed" -> ZalithErrand.Result.FAILED; else -> ZalithErrand.Result.CANCELLED }
        val name = installed?.takeIf { r == ZalithErrand.Result.DONE }
        if (name != null) { installedHere = name; installs += name; remember("instalou", name) }
        val open = openAfterInstall && name != null; openAfterInstall = false
        job = scope.launch {
            busy = true
            try {
                actor?.finish()
                delay(500)
                if (open) {
                    //"instala e já abre pra mim": emenda direto no botão Jogar
                    openGame(this, PlayIntent.Play(name = name), emptyList(), HyokaVoice.isPortuguese(app))
                } else {
                    if (r == ZalithErrand.Result.DONE) actor?.celebrate()
                    val line = e.ending(r)
                    //daqui pra frente "aperta também", "abre ela" ou "sim" (se ela perguntou) abre a que acabou de instalar
                    if (name != null) setPlayTopic(PlayIntent.Topic(offered = name, asked = '?' in line))
                    //(sem "opening": aqui "a 26.3" sozinha ainda é instalar outra)
                    sayLine(line)
                }
            } catch (t: kotlinx.coroutines.CancellationException) {
                throw t
            } catch (t: Throwable) {
                Logger.warning(TAG, "After install failed", t)
                lastError = t.message ?: t.javaClass.simpleName
            } finally { busy = false; touch() }
        }
    }

    fun stop() { providers.forEach { it.cancel() }; job?.cancel(); if (::voice.isInitialized) voice.finishStream(); if (::voice.isInitialized) voice.stop(); speaking = false; busy = false; streaming = null }

    /** O botão de parar do chat. No meio da cena de abrir o jogo é desistir: ela guarda o botão e comenta. */
    fun stopByUser() {
        val scene = playScene.takeIf { busy && !opening }
        if (scene == null) stop() else gaveUp(scene)
    }

    /** A pessoa cancelou a abertura do jogo que ela tinha apertado (na janela do Launcher). */
    fun playCancelled() {
        if (!opening) return
        playScene?.let { gaveUp(it) }
    }

    private fun gaveUp(play: PlayErrand) {
        val name = playName; val before = job
        playScene = null; playName = null; opening = false; playOrder = null
        stop()
        busy = true
        job = scope.launch {
            try {
                //a cena para e ela guarda o botão antes de falar
                before?.join()
                busy = true
                actor?.finish()
                if (name != null) {
                    asked.indexOfLast { it.name == name }.takeIf { it >= 0 }?.let { asked[it] = asked[it].copy(cancelled = true); keepAsked() }
                    //"abre então": continua em assunto, mas um "sim" solto (ela pergunta "desistiu?") não abre
                    setPlayTopic(PlayIntent.Topic(offered = name, opening = true))
                }
                delay(450)
                sayLine(play.giveUp(), if (name == null) null else if (HyokaVoice.isPortuguese(app)) "Tudo bem, você cancelou a versão $name." else "That's okay, you cancelled $name.")
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Throwable) { Logger.warning(TAG, "Cancel line failed", e) }
            finally { busy = false; touch() }
        }
    }

    fun clearChat() { stop(); if (danceAsk) { danceAsk = false; actor?.finish() }; playScene = null; opening = false; messages.clear(); topic = null; lastError = null; forget() }

    private suspend fun offerDownloadIfPossible() {
        val hw = hardware ?: return
        when {
            mode != AiMode.CLOUD && ollama.state() is ProviderState.NeedsModel -> downloadOffer = DownloadOffer.Ollama(ollama.suggested())
            mode != AiMode.CLOUD && hw.is64Bit -> downloadOffer = DownloadOffer.OnDevice(LocalModels.recommended(hw))
        }
    }

    /** Só roda depois de a pessoa aceitar no diálogo. */
    fun acceptDownload(offer: DownloadOffer) {
        downloadOffer = null
        afterOffer(offer)
        scope.launch {
          downloadLock.lock()
          downloadProgress = 0f
            try {
                when (offer) {
                    is DownloadOffer.OnDevice -> LocalModels.download(app, offer.model) { p -> scope.launch { downloadProgress = p } }
                    is DownloadOffer.Ollama -> ollama.pull(offer.model) { p -> scope.launch { downloadProgress = p } }
                    is DownloadOffer.Voice -> {
                        HyokaVoice.download(app) { p -> scope.launch { downloadProgress = p } }
                        voiceInstalled = HyokaVoice.installed(app)
                        voice.warmUp()
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Logger.warning(TAG, "Model download failed", e)
                lastError = (e as? AssistantException)?.message ?: "Falha no download: ${e.message}"
            } finally {
                downloadProgress = null
                downloadLock.unlock()
                refresh()
            }
        }
    }

    // ------------------- voz -------------------
    /** Apresentações: uma diferente a cada visita (nunca repete a da visita anterior). */
    private fun greetings(pt: Boolean) = if (pt) listOf(
        "Olá querido, bem vindo ao Cryogenic, meu nome é $name e eu serei sua assistente pessoal.",
        "Olá meu bem, eu me chamo $name, no que posso te ajudar?",
        "Eai manooo!! Eu me chamo $name, e tô aqui pra te ajudar no que você precisar.",
        "Olá querido, eu sou a $name, prazer em te conhecer.",
        "Ohh, bem vindo a minha sala meu bem, eu sou a $name, tô aqui pra te ajudar!",
        "Oiiieee, eu me chamo $name, sou sua assistente pessoal e sou todinha sua!"
    ) else listOf(
        "Hello dear, welcome to Cryogenic, my name is $name and I will be your personal assistant.",
        "Hi sweetie, my name is $name, how can I help you?",
        "Heyyy buddy!! I'm $name, and I'm here to help you with whatever you need.",
        "Hello dear, I'm $name, nice to meet you.",
        "Ohh, welcome to my room sweetie, I'm $name, I'm here to help!",
        "Hiiiii, my name is $name, I'm your personal assistant and I'm all yours!"
    )
    /** Trechos da apresentação em que ela aponta o indicador pra pessoa. */
    private val POINT_WORDS = listOf("pra te ajudar", "te ajudar", "todinha sua", "help you", "to help", "all yours")
    /** A tela liga isso ao 3D: aponta daqui a N segundos. */
    @Volatile var onPointAt: ((Float) -> Unit)? = null
    /** Trechos da apresentação em que ela põe as duas mãos no peito. */
    private val HEART_WORDS = listOf("sou sua assistente", "i'm your personal assistant")
    /** A tela liga isso ao 3D: mãos no peito daqui a N segundos. */
    @Volatile var onHeartAt: ((Float) -> Unit)? = null
    private var greetingText: String? = null
    private fun greeting(): String {
        greetingText?.let { return it }
        val list = greetings(HyokaVoice.isPortuguese(app))
        val last = prefs.getInt("greet_last", -1)
        val idx = (list.indices.filter { it != last }).random()
        prefs.edit().putInt("greet_last", idx).apply()
        return list[idx].also { greetingText = it }
    }

    /** Falas soltas quando ela fica parada esperando (só voz). A última é bem rara. */
    /** Fala solta + a animação que vai junto (null = só olha em volta antes). Peso maior = mais comum. */
    private class Remark(val text: String, val weight: Int, val anim: String?)
    /** A tela liga isso ao 3D: "look_around", "look_back" ou "angry". */
    @Volatile var onReaction: ((String) -> Unit)? = null

    fun idleRemark() {
        if (!initialized || !voiceOn || busy || speaking || danceAsk) return
        val pt = HyokaVoice.isPortuguese(app)
        val lines = if (pt) listOf(
            Remark("Humm, eu gostei do seu plano de fundo, ele é bem bonito.", 300, "look_back"),
            Remark("Você vai perguntar algo ou vai ficar no mundo da lua?", 300, null),
            Remark("Vai perguntar ou vai ficar me admirando?", 300, null),
            Remark("Pergunta algo logo seu besta!", 103, "angry"),
            Remark("Meu bem, você sabia que o Cryogenic é o melhor Launcher de Minecraft Java para celular?", 300, null),
            //a mais rara de todas (1 a cada 42 falas; a bravinha é 1 a cada 11)
            Remark("Humm, querido, sabia que eu odeio quem tenta copiar o nosso Launcher?", 25, null)
        ) else listOf(
            Remark("Hmm, I like your wallpaper, it's really pretty.", 300, "look_back"),
            Remark("Are you going to ask something or keep daydreaming?", 300, null),
            Remark("Gonna ask or just keep admiring me?", 300, null),
            Remark("Just ask something already, silly!", 103, "angry"),
            Remark("Sweetie, did you know Cryogenic is the best Minecraft Java launcher for phones?", 300, null),
            Remark("Hmm, sweetie, did you know I hate people who try to copy our Launcher?", 25, null)
        )
        val pool = lines.filter { it.text != lastRemark }
        var r = Random.nextInt(pool.sumOf { it.weight })
        val pick = pool.first { r -= it.weight; r < 0 }
        lastRemark = pick.text
        scope.launch {
            //gera o áudio antes: a animação começa junto com a voz (sem a voz chegar atrasada)
            voice.prepare(pick.text)
            suspend fun waitReady(maxMs: Long) {
                var w = 0L
                while (voice.hasVoice() && !voice.isPrepared(pick.text) && w < maxMs) { delay(50); w += 50 }
            }
            when (pick.anim) {
                //olha pra trás (o plano de fundo), volta pra frente e só então fala
                "look_back" -> { onReaction?.invoke("look_back"); delay(2900); waitReady(4000) }
                //bravinha: espera a voz ficar pronta, aí a pose, o símbolo de raiva e a fala saem juntos
                "angry" -> { waitReady(8000); if (busy || speaking) return@launch; onReaction?.invoke("angry"); delay(280) }
                else -> { onReaction?.invoke("look_around"); delay(900); waitReady(4000) }
            }
            if (!busy && !speaking && voiceOn) voice.speakPrepared(pick.text)
        }
    }
    private var lastRemark: String? = null

    /** tocaram na cabeça dela */
    private fun headLine() = if (HyokaVoice.isPortuguese(app)) "Ham? Quem tá aí?" else "Huh? Who's there?"

    /** carinho na cabeça por trás: ela alisa o próprio cabelo */
    private fun patLine() = if (HyokaVoice.isPortuguese(app)) "Aahh... Isso é tão bom..." else "Aahh... That feels so nice..."

    /** contando nos dedos quando está à toa */
    private fun countLine() = if (HyokaVoice.isPortuguese(app)) "1, 2, e 3!" else "1, 2, and 3!"

    fun counted() {
        if (!initialized || !voiceOn || busy || speaking) return
        voice.speakLine(countLine())
        prepareCount()
    }
    private fun prepareCount() { val b = com.russoviller.cryogenic.ui.screens.content.companion.BeatWarp.BEATS; voice.prepareCount(countLine(), floatArrayOf(b[1] - b[0], b[2] - b[0])) }
    /** Quando a voz fala cada número (null = ela vai contar calada, ou a fala ainda não está pronta). */
    fun countBeats(): FloatArray? = if (!initialized || !voiceOn || busy || speaking) null else voice.countAt(countLine())

    fun headPatted() {
        touch()
        if (!initialized || !voiceOn || busy || speaking) return
        voice.speakLine(patLine())
        voice.prepareLine(patLine())
    }

    fun headTouched() {
        touch()
        if (!initialized || !voiceOn || busy || speaking) return
        //áudio já gerado antes: sai na hora em que ela olha pra cima, sem travar
        voice.speakLine(headLine())
        voice.prepareLine(headLine())
    }
    /**
     * Corta a resposta que está chegando em pedaços falados. A voz começa ~1,2 s depois de a
     * mensagem começar a ser escrita: o 1º pedaço sai cedo, descontando o tempo que a voz leva
     * para gerar o áudio; depois segue por frases (ou vírgulas, se o texto demorar).
     */
    private class VoiceFeeder {
        private var sent = 0
        private var done = false
        private var firstText = 0L
        private var lastSend = 0L

        fun feed(text: String, final: Boolean) {
            if (done || text.length <= sent) { if (final && !done) { done = true; voice.finishStream() }; return }
            val now = System.currentTimeMillis()
            if (firstText == 0L) { firstText = now; lastSend = now }
            val pending = text.substring(sent)
            var cut = -1
            //fim de frase
            Regex("[.!?…:;\\n](\\s|$)").findAll(pending).lastOrNull()?.let { cut = it.range.first + 1 }
            if (cut < 0) {
                cut = if (sent == 0) {
                    //1º pedaço: sai a tempo de a voz começar em ~1,2 s
                    val deadline = (SPEECH_START_MS - voice.audioLatencyMs()).coerceIn(250L, SPEECH_START_MS)
                    if (now - firstText >= deadline) pending.lastIndexOf(' ').takeIf { it >= 6 }?.plus(1) ?: -1 else -1
                } else if (now - lastSend > SPEECH_START_MS && pending.length > 40) {
                    //texto demorando: corta numa vírgula ou espaço
                    (pending.lastIndexOf(',').takeIf { it > 15 } ?: pending.lastIndexOf(' ').takeIf { it > 25 } ?: -1).let { if (it >= 0) it + 1 else -1 }
                } else -1
            }
            if (final) cut = pending.length
            if (cut > 0) {
                voice.enqueue(pending.substring(0, cut))
                sent += cut
                lastSend = now
            }
            if (final) { done = true; voice.finishStream() }
        }
    }

    /** Gera o áudio da apresentação enquanto ela ainda está sentada: na hora do aceno a voz sai na hora. */
    fun prepareGreeting() {
        if (initialized && voiceOn) voice.prepare(greeting())
        if (initialized && voiceOn) voice.prepareLine(headLine())
        if (initialized && voiceOn) prepareCount()
    }

    /** Ela se apresenta (só com a voz) quando levanta a mão, uma vez por visita à sala; a fala não entra no chat. */
    /** Última vez que a pessoa fez algo na sala (ms); 0 = ela ainda não se apresentou. */
    @Volatile var lastActivity = 0L
    fun touch() { if (lastActivity != 0L) lastActivity = System.currentTimeMillis() }

    fun greet() {
        lastActivity = System.currentTimeMillis()
        val hello = greeting()
        if (voiceOn) voice.speakPrepared(hello) { timing ->
            val total = timing.total
            val lower = hello.lowercase()
            //"...sou sua assistente pessoal": as duas mãos vão pro peito, logo depois da pausa da vírgula
            val heart = HEART_WORDS.map { lower.indexOf(it) }.filter { it >= 0 }.minOrNull()
            if (heart != null && total > 0f) {
                onHeartAt?.invoke((timing.afterPause(total * heart / hello.length) - 0.35f).coerceAtLeast(0f))
            }
            //"...pra te ajudar" / "...todinha sua": fecha a mão e aponta pra pessoa bem nessa hora
            val at = POINT_WORDS.map { lower.indexOf(it) }.filter { it >= 0 }.minOrNull()
            if (at != null && total > 0f) {
                val delaySec = (total * at / hello.length.coerceAtLeast(1) - 0.55f).coerceAtLeast(0f)
                onPointAt?.invoke(delaySec)
            }
        }
    }

    /**
     * Ao entrar na sala (depois do fade): 1º a IA local recomendada, depois a voz natural dela,
     * depois o aviso da voz personalizada (Fish Audio com a chave da própria pessoa).
     */
    fun onRoomEntered() {
        if (setupTipsShown || !initialized) return
        setupTipsShown = true
        scope.launch { showSetupTips() }
    }

    private suspend fun showSetupTips() {
        if (downloadOffer != null || downloadProgress != null) return
        val hw = hardware ?: withContext(Dispatchers.IO) { DeviceHardware.detect(app) }.also { hardware = it }
        val cloudAi = mode == AiMode.CLOUD && cloudKey.isNotBlank()
        val needsModel = hw.is64Bit && !cloudAi && LocalModels.installed(app).isEmpty()
        val noCloudVoice = cloudVoiceConfig() == null
        chainVoiceOffer = noCloudVoice && !HyokaVoice.installed(app)
        voiceTipAfterOffer = noCloudVoice
        when {
            needsModel -> downloadOffer = DownloadOffer.OnDevice(LocalModels.recommended(hw), intro = true)
            else -> nextSetupStep(fromModel = true)
        }
    }

    /** Próximo aviso da sequência de boas-vindas. */
    private fun nextSetupStep(fromModel: Boolean) {
        if (fromModel && chainVoiceOffer) { chainVoiceOffer = false; chainVoice = true; downloadOffer = DownloadOffer.Voice; return }
        if (voiceTipAfterOffer) { voiceTipAfterOffer = false; voiceTip = true }
    }

    /** A pessoa fechou o aviso de download (cancelou). */
    fun dismissOffer() {
        val offer = downloadOffer ?: return
        downloadOffer = null
        afterOffer(offer)
    }

    private fun afterOffer(offer: DownloadOffer) {
        when {
            offer is DownloadOffer.OnDevice && offer.intro -> nextSetupStep(fromModel = true)
            offer is DownloadOffer.Voice && chainVoice -> { chainVoice = false; nextSetupStep(fromModel = false) }
        }
    }

    fun warmUpVoice() { if (initialized && voiceOn) voice.warmUp() }

    /** Boca da voz que está tocando: abertura (0..1) e formato (-1 "u/o" .. 1 "i/e"). */
    fun voiceMouth(out: FloatArray) { if (initialized) voice.mouth(out) else out.fill(0f) }
    /** Segundos de fala que ainda faltam: ela só começa um gesto novo se der tempo de terminar. */
    fun speechLeft(): Float = if (initialized) voice.speechLeft() else 0f

    fun deleteVoice() { voice.release(); HyokaVoice.delete(app); voiceInstalled = false }

    private fun speak(text: String) {
        if (!voiceOn) return
        voice.speak(text)
    }

    /** Ao sair da tela: para tudo e libera o modelo carregado (a conversa continua guardada). */
    fun onScreenClosed() {
        stop()
        //próxima visita: outra apresentação
        greetingText = null
        topic = null; installOrder = null; errand = null; actor = null; playOrder = null
        playScene = null; playName = null; opening = false
        danceAsk = false; danceShow = false; danceRefusals = 0
        lastActivity = 0L
        //sair da sala zera a conversa: na próxima visita o chat começa limpo
        messages.clear()
        forget()
        scope.launch { runCatching { onDevice.releaseSafely() } }
        voice.release()
    }
}
