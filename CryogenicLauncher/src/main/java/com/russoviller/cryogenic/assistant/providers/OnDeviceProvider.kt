package com.russoviller.cryogenic.assistant.providers

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import com.russoviller.cryogenic.assistant.AiMessage
import com.russoviller.cryogenic.assistant.AiProvider
import com.russoviller.cryogenic.assistant.AssistantException
import com.russoviller.cryogenic.assistant.DeviceHardware
import com.russoviller.cryogenic.assistant.LocalModel
import com.russoviller.cryogenic.assistant.LocalModels
import com.russoviller.cryogenic.assistant.ProviderKind
import com.russoviller.cryogenic.assistant.ProviderState
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * IA no próprio Android (o Ollama não roda nativo no Android): MediaPipe LLM Inference com
 * modelos .task. Roda na CPU para não disputar a GPU com o 3D da personagem, e numa única
 * thread de fundo, então a interface continua lisa.
 */
class OnDeviceProvider(private val context: Context) : AiProvider {
    override val id = "on_device"
    override val displayName = "IA no aparelho"
    override val kind = ProviderKind.LOCAL

    private val lock = Mutex()
    private var engine: LlmInference? = null
    private var loadedModel: LocalModel? = null
    @Volatile private var session: LlmInferenceSession? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private val worker = Dispatchers.IO.limitedParallelism(1)

    private val hw by lazy { DeviceHardware.detect(context) }

    /** Modelo escolhido à mão (null = automático). */
    var preferred: LocalModel? = null

    fun modelToUse(): LocalModel? = preferred?.takeIf { it.isInstalled(context) } ?: LocalModels.bestInstalled(context, hw)

    override suspend fun state(): ProviderState = withContext(Dispatchers.IO) {
        if (!hw.is64Bit) return@withContext ProviderState.Unavailable("Este aparelho é 32 bits; a IA local precisa de 64 bits.")
        val model = modelToUse()
        if (model != null) ProviderState.Ready(model.label)
        else LocalModels.recommended(hw).let { ProviderState.NeedsModel(it.label, it.sizeBytes) }
    }

    private fun ensureEngine(model: LocalModel): LlmInference {
        engine?.let { if (loadedModel == model) return it }
        release()
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(model.file(context).absolutePath)
            .setMaxTokens(1024)
            .setPreferredBackend(LlmInference.Backend.CPU)
            .build()
        Logger.info("OnDeviceAI", "Loading ${model.fileName} (${hw.summary()})")
        return LlmInference.createFromOptions(context, options).also { engine = it; loadedModel = model }
    }

    override suspend fun reply(history: List<AiMessage>, onPartial: (String) -> Unit): String = lock.withLock {
        withContext(worker) {
            val model = modelToUse() ?: throw AssistantException("Nenhum modelo local baixado ainda.")
            val llm = try { ensureEngine(model) } catch (t: Throwable) {
                throw AssistantException("Não foi possível carregar o modelo local (${t.message ?: t.javaClass.simpleName}).", t)
            }
            //conversa curta: só as últimas mensagens cabem na memória do modelo
            val trimmed = history.takeLast(9).let { if (it.first().role != AiMessage.Role.SYSTEM) listOf(history.first()) + it else it }
            val s = LlmInferenceSession.createFromOptions(
                llm,
                LlmInferenceSession.LlmInferenceSessionOptions.builder().setTemperature(0.7f).setTopK(40).setTopP(0.9f).build()
            )
            session = s
            //a sessão só pode fechar depois que o motor terminar de verdade (mesmo se cancelada)
            val finished = kotlinx.coroutines.CompletableDeferred<Unit>()
            try {
                s.addQueryChunk(model.prompt(trimmed))
                val sb = StringBuilder()
                suspendCancellableCoroutine { cont ->
                    val future = s.generateResponseAsync { partial, done ->
                        if (partial != null) { sb.append(partial); onPartial(clean(sb.toString())) }
                        if (done && cont.isActive) cont.resume(Unit)
                    }
                    future.addListener({
                        finished.complete(Unit)
                        runCatching { future.get() }.onFailure { e -> if (cont.isActive) cont.resumeWithException(AssistantException("A IA local falhou: ${e.message}", e)) }
                    }, Runnable::run)
                    cont.invokeOnCancellation { runCatching { s.cancelGenerateResponseAsync() } }
                }
                clean(sb.toString())
            } finally {
                session = null
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    kotlinx.coroutines.withTimeoutOrNull(8000) { finished.await() }
                    runCatching { s.close() }
                }
            }
        }
    }

    /** Tira marcas de fim de turno que alguns modelos deixam no texto. */
    private fun clean(t: String) = t.replace("<|im_end|>", "").replace("<|end|>", "").replace("<|endoftext|>", "").trim()

    override fun cancel() { runCatching { session?.cancelGenerateResponseAsync() } }

    override fun release() {
        runCatching { engine?.close() }
        engine = null; loadedModel = null
    }

    /** Libera o modelo só depois que a geração em andamento terminar (fechar no meio derruba o app). */
    suspend fun releaseSafely() {
        cancel()
        lock.withLock { withContext(worker) { release() } }
    }
}
