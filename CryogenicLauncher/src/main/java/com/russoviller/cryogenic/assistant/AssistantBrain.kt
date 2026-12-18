package com.russoviller.cryogenic.assistant

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.russoviller.cryogenic.assistant.providers.CloudProvider
import com.russoviller.cryogenic.assistant.providers.OllamaProvider
import com.russoviller.cryogenic.assistant.providers.OnDeviceProvider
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
    var hardware by mutableStateOf<DeviceHardware?>(null); private set
    var voiceOn by mutableStateOf(true); private set
    var speaking by mutableStateOf(false); private set
    /** Pedido de autorização para baixar um modelo (a tela mostra o diálogo). */
    var downloadOffer by mutableStateOf<DownloadOffer?>(null)
    var downloadProgress by mutableStateOf<Float?>(null); private set
    var lastError by mutableStateOf<String?>(null)

    sealed interface DownloadOffer {
        data class OnDevice(val model: LocalModel) : DownloadOffer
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

    // ------------------- provedores (adicione novos aqui) -------------------
    private lateinit var onDevice: OnDeviceProvider
    private lateinit var ollama: OllamaProvider
    private lateinit var cloud: CloudProvider
    private val providers: List<AiProvider> get() = listOf(ollama, onDevice, cloud)

    private lateinit var voice: HyokaVoice
    private var job: Job? = null
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        app = context.applicationContext
        initialized = true
        mode = runCatching { AiMode.valueOf(prefs.getString("mode", AiMode.AUTO.name)!!) }.getOrDefault(AiMode.AUTO)
        voiceOn = prefs.getBoolean("voice", true)
        onDevice = OnDeviceProvider(app)
        ollama = OllamaProvider({ ollamaEndpoint }, { hardware ?: DeviceHardware.detect(app) })
        cloud = CloudProvider({ cloudBaseUrl }, { cloudKey }, { cloudModel })
        voice = HyokaVoice(app, scope) { on -> scope.launch(Dispatchers.Main) { speaking = on } }
        voiceInstalled = HyokaVoice.installed(app)
        scope.launch {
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
        val order: List<AiProvider> = when (mode) {
            AiMode.LOCAL -> listOf(ollama, onDevice)
            AiMode.CLOUD -> listOf(cloud)
            //automático: local primeiro quando o aparelho tem desempenho; aparelho fraco vai para a nuvem antes
            AiMode.AUTO -> if (hw.localIsFast) listOf(ollama, onDevice, cloud) else listOf(ollama, cloud, onDevice)
        }
        var firstNeed: ProviderState.NeedsModel? = null
        var needFrom: AiProvider? = null
        var firstReason: String? = null
        for (p in order) {
            when (val st = p.state()) {
                is ProviderState.Ready -> {
                    activeProvider = p.id
                    status = "${p.displayName} · ${st.model}"
                    return p
                }
                is ProviderState.NeedsModel -> if (firstNeed == null) { firstNeed = st; needFrom = p }
                is ProviderState.Unavailable -> if (firstReason == null) firstReason = st.reason
            }
        }
        activeProvider = null
        status = when {
            firstNeed != null -> "${needFrom?.displayName}: baixe o modelo ${firstNeed.suggested}"
            else -> firstReason ?: "Nenhuma IA disponível"
        }
        return null
    }

    suspend fun refresh() { runCatching { choose() }.onFailure { status = it.message ?: "Erro" } }

    /** Modelo local recomendado para este aparelho (para o diálogo de modelos). */
    fun recommendedLocal(): LocalModel? = hardware?.let { LocalModels.recommended(it) }
    fun installedLocal(): List<LocalModel> = if (initialized) LocalModels.installed(app) else emptyList()
    fun selectLocal(model: LocalModel?) { onDevice.preferred = model; scope.launch { refresh() } }
    fun deleteLocal(model: LocalModel) { scope.launch { onDevice.releaseSafely(); withContext(Dispatchers.IO) { LocalModels.delete(app, model) }; refresh() } }
    suspend fun ollamaModels() = ollama.installedModels()
    fun ollamaSuggested() = ollama.suggested()

    fun send(text: String) {
        val msg = text.trim()
        if (msg.isEmpty() || busy) return
        lastError = null
        messages += AiMessage(AiMessage.Role.USER, msg)
        busy = true
        streaming = ""
        job = scope.launch {
            try {
                val provider = choose()
                if (provider == null) {
                    offerDownloadIfPossible()
                    val reply = if (HyokaVoice.isPortuguese(app)) "Ainda não tenho uma IA pronta para responder. ${status}."
                        else "I don't have an AI ready to answer yet. ${status}."
                    messages += AiMessage(AiMessage.Role.ASSISTANT, reply)
                    return@launch
                }
                val history = listOf(AiMessage(AiMessage.Role.SYSTEM, AssistantPersona.systemPrompt(name, HyokaVoice.isPortuguese(app)))) +
                    messages.takeLast(12)
                val answer = provider.reply(history) { partial -> scope.launch { streaming = partial } }
                    .ifBlank { if (HyokaVoice.isPortuguese(app)) "Hmm, não consegui pensar em nada agora." else "Hmm, I couldn't think of anything right now." }
                messages += AiMessage(AiMessage.Role.ASSISTANT, answer)
                speak(answer)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Logger.warning(TAG, "Reply failed", e)
                lastError = (e as? AssistantException)?.message ?: "Erro na IA: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                streaming = null
                busy = false
            }
        }
    }

    fun stop() { providers.forEach { it.cancel() }; job?.cancel(); if (::voice.isInitialized) voice.stop(); speaking = false; busy = false; streaming = null }

    fun clearChat() { stop(); messages.clear() }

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
        if (downloadProgress != null) return
        downloadProgress = 0f
        scope.launch {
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
                refresh()
            }
        }
    }

    // ------------------- voz -------------------
    /** Ela se apresenta quando levanta (uma vez por visita à sala). */
    fun greet() {
        val hello = if (HyokaVoice.isPortuguese(app)) "Olá, meu nome é $name, como posso te ajudar?"
            else "Hello, my name is $name, how can I help you?"
        if (messages.lastOrNull()?.text != hello) messages += AiMessage(AiMessage.Role.ASSISTANT, hello)
        speak(hello)
        //voz neural ainda não baixada: oferece uma vez, depois da apresentação
        if (voiceOn && !voiceInstalled && !prefs.getBoolean("voice_offer_seen", false)) {
            scope.launch {
                delay(4500)
                if (downloadOffer == null && downloadProgress == null) {
                    prefs.edit().putBoolean("voice_offer_seen", true).apply()
                    downloadOffer = DownloadOffer.Voice
                }
            }
        }
    }

    fun warmUpVoice() { if (initialized && voiceOn) voice.warmUp() }

    /** Abertura da boca da voz que está tocando (0..1); -1 = desconhecida (voz do Android). */
    fun voiceLevel(): Float = if (initialized) voice.level() else 0f

    fun deleteVoice() { voice.release(); HyokaVoice.delete(app); voiceInstalled = false }

    private fun speak(text: String) {
        if (!voiceOn) return
        voice.speak(text)
    }

    /** Ao sair da tela: para tudo e libera o modelo carregado (a conversa continua guardada). */
    fun onScreenClosed() {
        stop()
        scope.launch { runCatching { onDevice.releaseSafely() } }
        voice.release()
    }
}
