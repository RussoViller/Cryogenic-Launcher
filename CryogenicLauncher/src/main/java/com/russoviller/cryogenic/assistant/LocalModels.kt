package com.russoviller.cryogenic.assistant

import android.content.Context
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * Modelos que rodam no próprio celular (formato .task do MediaPipe), do menor para o maior.
 * Só modelos de licença aberta e sem login para baixar (Qwen: Apache 2.0, Phi-4 mini: MIT).
 */
enum class LocalModel(
    val label: String,
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val minRamGb: Float,
    val tier: DeviceHardware.Tier,
    val template: Template
) {
    QWEN_05B(
        "Qwen 2.5 0.5B (leve)",
        "Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task",
        "https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/main/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task",
        547_000_000L, 3f, DeviceHardware.Tier.LOW, Template.CHATML
    ),
    QWEN_15B(
        "Qwen 2.5 1.5B (equilibrado)",
        "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv1280.task",
        "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv1280.task",
        1_598_000_000L, 5.5f, DeviceHardware.Tier.MID, Template.CHATML
    ),
    PHI4_MINI(
        "Phi-4 mini 3.8B (forte)",
        "Phi-4-mini-instruct_multi-prefill-seq_q8_ekv1280.task",
        "https://huggingface.co/litert-community/Phi-4-mini-instruct/resolve/main/Phi-4-mini-instruct_multi-prefill-seq_q8_ekv1280.task",
        3_944_000_000L, 10f, DeviceHardware.Tier.HIGH, Template.PHI
    );

    enum class Template { CHATML, PHI }

    fun file(context: Context) = File(LocalModels.dir(context), fileName)
    fun isInstalled(context: Context) = file(context).let { it.isFile && it.length() > sizeBytes * 0.9 }

    /** Monta o texto de entrada no formato de conversa que o modelo espera. */
    fun prompt(history: List<AiMessage>): String = buildString {
        when (template) {
            Template.CHATML -> {
                history.forEach { m ->
                    val role = when (m.role) { AiMessage.Role.SYSTEM -> "system"; AiMessage.Role.USER -> "user"; AiMessage.Role.ASSISTANT -> "assistant" }
                    append("<|im_start|>").append(role).append('\n').append(m.text).append("<|im_end|>\n")
                }
                append("<|im_start|>assistant\n")
            }
            Template.PHI -> {
                history.forEach { m ->
                    val role = when (m.role) { AiMessage.Role.SYSTEM -> "system"; AiMessage.Role.USER -> "user"; AiMessage.Role.ASSISTANT -> "assistant" }
                    append("<|").append(role).append("|>").append(m.text).append("<|end|>")
                }
                append("<|assistant|>")
            }
        }
    }
}

object LocalModels {
    private const val TAG = "LocalModels"

    fun dir(context: Context) = File(context.filesDir, "assistant/models").apply { mkdirs() }

    fun installed(context: Context) = LocalModel.entries.filter { it.isInstalled(context) }

    /**
     * Escolha automática: o maior modelo que o aparelho aguenta (RAM e nota).
     * Se já houver um instalado que caiba, ele vem primeiro (sem baixar nada).
     */
    fun recommended(hw: DeviceHardware): LocalModel =
        LocalModel.entries.filter { it.minRamGb <= hw.totalRamGb && it.tier.ordinal <= hw.tier.ordinal }
            .maxByOrNull { it.sizeBytes } ?: LocalModel.QWEN_05B

    fun bestInstalled(context: Context, hw: DeviceHardware): LocalModel? =
        installed(context).filter { it.minRamGb <= hw.totalRamGb }.maxByOrNull { it.sizeBytes }

    /** Espaço livre na pasta dos modelos. */
    fun freeBytes(context: Context) = dir(context).usableSpace

    /**
     * Baixa o modelo (só depois da pessoa autorizar). Continua de onde parou se cair a conexão;
     * o arquivo só ganha o nome final quando termina inteiro.
     */
    suspend fun download(context: Context, model: LocalModel, onProgress: (Float) -> Unit) =
        downloadFile(context, model.url, model.file(context), model.sizeBytes, onProgress)

    /** Download genérico com retomada (.part) e verificação de tamanho; usado pelos modelos e pela voz. */
    suspend fun downloadFile(context: Context, sourceUrl: String, target: File, sizeBytes: Long, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        if (target.parentFile!!.usableSpace < sizeBytes - part.length() + 200_000_000L) {
            throw AssistantException("Espaço insuficiente: o modelo precisa de ${sizeBytes / 1_000_000} MB livres.")
        }
        var url = sourceUrl
        var conn: HttpURLConnection
        var redirects = 0
        while (true) {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "CryogenicLauncher (Android; assistant)")
                if (part.length() > 0) setRequestProperty("Range", "bytes=${part.length()}-")
            }
            val code = conn.responseCode
            if (code in 300..399 && redirects++ < 6) {
                url = URL(URL(url), conn.getHeaderField("Location")).toString(); conn.disconnect(); continue
            }
            if (code !in 200..299) { conn.disconnect(); throw AssistantException("Falha ao baixar o modelo (HTTP $code).") }
            break
        }
        try {
            val resume = conn.responseCode == 206
            if (!resume) part.delete()
            val total = sizeBytes.coerceAtLeast(1)
            var done = if (resume) part.length() else 0L
            var last = 0L
            conn.inputStream.use { input ->
                java.io.FileOutputStream(part, resume).use { out ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val r = input.read(buf); if (r < 0) break
                        out.write(buf, 0, r); done += r
                        val now = System.currentTimeMillis()
                        if (now - last > 150) { last = now; onProgress((done.toFloat() / total).coerceIn(0f, 0.999f)) }
                    }
                }
            }
            if (part.length() < sizeBytes * 0.98) throw IOException("download incompleto")
            if (!part.renameTo(target)) throw IOException("não foi possível salvar o modelo")
            onProgress(1f)
            Logger.info(TAG, "Downloaded: ${target.name} (${target.length()} bytes)")
        } finally {
            conn.disconnect()
        }
    }

    fun delete(context: Context, model: LocalModel) {
        model.file(context).delete()
        File(model.file(context).path + ".part").delete()
    }
}
