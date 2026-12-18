package com.russoviller.cryogenic.assistant

import android.annotation.SuppressLint
import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.russoviller.cryogenic.assistant.providers.CloudProvider
import com.russoviller.cryogenic.assistant.providers.OllamaProvider
import com.russoviller.cryogenic.assistant.providers.OnDeviceProvider
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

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
    }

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

    private var tts: TextToSpeech? = null
    private var ttsReady = false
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
        scope.launch {
            hardware = withContext(Dispatchers.IO) { DeviceHardware.detect(app) }
            refresh()
        }
    }

    fun changeMode(m: AiMode) { mode = m; prefs.edit().putString("mode", m.name).apply(); scope.launch { refresh() } }

    fun changeVoice(on: Boolean) {
        voiceOn = on; prefs.edit().putBoolean("voice", on).apply()
        if (!on) { tts?.stop(); speaking = false }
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
                    val reply = "Ainda não tenho uma IA pronta para responder. ${status}."
                    messages += AiMessage(AiMessage.Role.ASSISTANT, reply)
                    return@launch
                }
                val history = listOf(AiMessage(AiMessage.Role.SYSTEM, AssistantPersona.systemPrompt(name))) +
                    messages.takeLast(12)
                val answer = provider.reply(history) { partial -> scope.launch { streaming = partial } }
                    .ifBlank { "Hmm, não consegui pensar em nada agora." }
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

    fun stop() { providers.forEach { it.cancel() }; job?.cancel(); tts?.stop(); speaking = false; busy = false; streaming = null }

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
    private fun ensureTts() {
        if (tts != null) return
        tts = TextToSpeech(app) { st ->
            ttsReady = st == TextToSpeech.SUCCESS
            tts?.let { t ->
                val br = Locale("pt", "BR")
                t.language = br
                //voz feminina em português do Brasil, se o aparelho tiver (melhor a offline)
                runCatching {
                    val voices = t.voices.orEmpty().filter { it.locale.language == "pt" && (it.locale.country == "BR" || it.locale.country.isBlank()) }
                    fun female(v: android.speech.tts.Voice): Boolean {
                        val n = v.name.lowercase()
                        return "female" in n || "smtf" in n || "#f" in n || n.contains("-afs-") || n.contains("-pte-")
                    }
                    (voices.filter { female(it) && !it.isNetworkConnectionRequired }.firstOrNull()
                        ?: voices.firstOrNull { female(it) }
                        ?: voices.firstOrNull { !it.isNetworkConnectionRequired })?.let { t.voice = it }
                }
                //doce e agradável: um pouco mais aguda e calma, sem ficar estridente
                t.setPitch(1.3f)
                t.setSpeechRate(0.97f)
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { scope.launch { speaking = true } }
                    override fun onDone(utteranceId: String?) { scope.launch { speaking = false } }
                    @Deprecated("Deprecated in Java") override fun onError(utteranceId: String?) { scope.launch { speaking = false } }
                })
                pendingSpeech?.let { p -> pendingSpeech = null; t.speak(p, TextToSpeech.QUEUE_FLUSH, null, "cryo-${System.nanoTime()}") }
            }
        }
    }

    private var pendingSpeech: String? = null

    /** Ela se apresenta quando levanta (uma vez por visita à sala). */
    fun greet() {
        val hello = "Oi, meu nome é $name, como posso te ajudar?"
        if (messages.lastOrNull()?.text != hello) messages += AiMessage(AiMessage.Role.ASSISTANT, hello)
        speak(hello)
    }

    fun warmUpVoice() { if (initialized && voiceOn) ensureTts() }

    private fun speak(text: String) {
        if (!voiceOn) return
        val clean = text.replace(Regex("[*_#`>]"), "")
        ensureTts()
        val t = tts ?: return
        if (ttsReady) t.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "cryo-${System.nanoTime()}")
        else pendingSpeech = clean
    }

    /** Ao sair da tela: para tudo e libera o modelo carregado (a conversa continua guardada). */
    fun onScreenClosed() {
        stop()
        scope.launch { runCatching { onDevice.releaseSafely() } }
        tts?.shutdown(); tts = null; ttsReady = false
    }
}
