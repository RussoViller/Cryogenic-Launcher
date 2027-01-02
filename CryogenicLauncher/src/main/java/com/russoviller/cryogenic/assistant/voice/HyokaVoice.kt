/*
 * Cryogenic Launcher
 * Copyright (C) 2026 RussoViller
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 *
 * Additional terms under Section 7 of the License: see RVCLapk1.2.md, Section 3.
 */

package com.russoviller.cryogenic.assistant.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.russoviller.cryogenic.assistant.Lang
import com.russoviller.cryogenic.assistant.HyokaLines
import com.russoviller.cryogenic.assistant.LocalModels
import com.russoviller.cryogenic.assistant.SummerLines
import com.russoviller.cryogenic.assistant.ZhScript
import com.russoviller.cryogenic.assistant.ZhWords
import com.russoviller.cryogenic.assistant.closet.HyokaLook
import com.russoviller.cryogenic.assistant.closet.HyokaPacks
import com.russoviller.cryogenic.utils.logging.Logger
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Voz da Hyoka.
 *
 * - Na nuvem, se a pessoa pôs a chave dela (ver [CloudTts]): é a voz dela em todos os idiomas. Ela espera o som por uns segundos; a do
 *   aparelho só assume a fala que não chegou, ou a conversa enquanto o serviço está fora do ar (ver [CloudHealth]).
 * - No aparelho: voz neural offline (Kokoro via sherpa-onnx), bem menos robótica que a do Android.
 *   O modelo (~142 MB) só é baixado depois da pessoa autorizar.
 * - Sem nenhuma das duas ela não fala (e a boca fica parada).
 *
 * A fala é gerada em frases e só começa quando dá para ir até o fim sem parar no meio (ver [SpeechPacer]). As falas prontas
 * dela saem na hora: na voz do aparelho já vêm gravadas no app, e na da nuvem ficam guardadas (ver [VoiceCache]), com as da
 * próxima visita baixadas antes ([fetchAhead]).
 *
 * Idioma (o do Launcher): português → português do Brasil; chinês simplificado ou tradicional → mandarim, a mesma fala nos dois;
 * qualquer outro → inglês.
 */
class HyokaVoice(
    private val app: Context,
    private val scope: CoroutineScope,
    private val onSpeaking: (Boolean) -> Unit,
    /** Voz da nuvem configurada (null = não usar). */
    private val cloud: () -> CloudVoiceConfig? = { null },
    /** Avisa a tela quando a voz da nuvem parou de responder (uma vez só, até ela voltar). */
    private val onCloudError: (String) -> Unit = {},
    /** ...e quando a voz do aparelho não abriu ou não conseguiu falar. */
    private val onDeviceError: (String) -> Unit = {}
) {

    companion object {
        private const val TAG = "HyokaVoice"
        /**
         * Sempre a mesma revisão: quem publica o modelo troca os arquivos de vez em quando, e em 26/12/2026 o novo veio com outro
         * tamanho. O Launcher baixava, achava que não estava completo e ela ficava muda, sem avisar.
         */
        private const val REPO = "https://huggingface.co/csukuangfj/kokoro-int8-multi-lang-v1_0/resolve/57adb37fc0e8d4bd430cfc1b8f8c2294945b9af2/"
        private const val MODEL = "model.int8.onnx"
        private const val VOICES = "voices.bin"
        private const val MODEL_BYTES = 114_202_993L
        private const val MODEL_SHA = "75635ea3b85a32d00094dcdd61a258aba87c160f7c264c304a7b3ae9d734195e"
        private const val VOICES_BYTES = 28_200_960L
        const val TOTAL_BYTES = MODEL_BYTES + VOICES_BYTES
        /** Arquivos pequenos (fonemas do espeak-ng, tokens, léxicos do inglês e do chinês) vêm dentro do APK. */
        private const val ASSET_DIR = "companion/kokoro"
        private const val ASSET_VERSION = "2"
        /**
         * Voz fofa e doce: mistura dos estilos do Kokoro v1.0, gravada no lugar de vozes masculinas
         * que não são usadas (o arquivo original fica intacto).
         * - português: 60% pf_dora + 40% jf_tebukuro → vai no lugar de pm_santa (44)
         * - inglês:    60% af_heart + 40% jf_alpha   → vai no lugar de am_santa (19)
         * - mandarim:  55% zf_xiaoyi + 30% jf_tebukuro + 15% pf_dora (o timbre da voz em português) → no lugar de zm_yunjian (49)
         * Testado: fala entendida por um reconhecedor de voz (Whisper; no mandarim, SenseVoice).
         */
        private val MIXES = listOf(44 to listOf(42 to 0.6f, 40 to 0.4f), 19 to listOf(3 to 0.6f, 37 to 0.4f), 49 to listOf(48 to 0.55f, 40 to 0.3f, 42 to 0.15f))
        private fun sid(lang: Lang) = lang.of(44, 19, 49)
        private const val HYOKA_VOICES = "voices_hyoka_v2.bin"
        private const val STYLE_FLOATS = 510 * 256
        /**
         * Tom mais agudo e fofo (~300-320 Hz), sem chegar a voz de "esquilo":
         * gera mais devagar e toca mais rápido, então a velocidade da fala continua a mesma.
         */
        private const val PITCH = 1.32f
        /** no mandarim a mistura já sai aguda (~320 Hz), e mudar muito o tom atrapalharia os tons das palavras */
        private const val PITCH_ZH = 1.05f
        private fun pitch(lang: Lang) = lang.of(PITCH, PITCH, PITCH_ZH)
        /** frases pedidas ao mesmo tempo para a nuvem */
        private const val CLOUD_SLOTS = 2
        private const val KEEP_LINES = 20
        /** com a primeira frase pronta, quanto no máximo ela espera para garantir o resto; e no meio, se a próxima atrasou */
        private const val HOLD_START_MS = 3_000L
        private const val HOLD_RESUME_MS = 1_200L
        /** ...e na nuvem, em que o som toca enquanto chega */
        private const val CLOUD_HOLD_START_MS = 700L
        private const val CLOUD_HOLD_RESUME_MS = 250L
        /** quantas vezes ela pede a mesma frase para a nuvem, e quanto espera antes de cada nova tentativa */
        private val AGAIN_MS = longArrayOf(150L, 500L, 1_200L, 2_500L)
        /**
         * Quanto ela espera o som da nuvem antes de falar na voz do aparelho: numa fala de cena, no começo de uma resposta e no meio dela.
         * Com 2,6 s quase toda frase nova trocava de voz: o plano grátis demora mais que isso para começar.
         */
        private const val LATE_LINE_MS = 6_000L
        private const val LATE_START_MS = 10_000L
        private const val LATE_RESUME_MS = 4_000L
        /** ...e se só existe a da nuvem: normalmente, e com ela fora do ar */
        private const val LATE_ALONE_MS = 5_000L
        private const val LATE_DOWN_MS = 1_200L
        /**
         * ...e numa resposta, com o texto já na tela: sem outra voz para trocar, chegar atrasada é melhor que ficar muda. O pedido também
         * espera o começo do som com calma: cortar e pedir de novo só punha ela outra vez no fim da fila do serviço.
         */
        private const val LATE_REPLY_MS = 25_000L
        private const val PATIENT_OPEN_MS = 20_000L
        /** nesse caso a mesma frase vai por um segundo caminho só depois disto */
        private const val SECOND_PATH_MS = 7_000L
        /** o som já está chegando: mais um pouquinho */
        private const val ALMOST_MS = 1_200L
        /** numa resposta atrasada assim, o modelo do aparelho já vai abrindo (as falas prontas não precisam dele: vêm gravadas no app) */
        private const val SPARE_MS = 6_000L
        /** sem a voz do aparelho para trocar: depois disto ela começa com o que já chegou, juntando de novo se faltar */
        private const val STUBBORN_MS = 12_000L
        /** faltou som no meio de uma frase: junta o bastante para ir até o fim, mas espera no máximo isto */
        private const val REFILL_MS = 4_000L
        /** quanto tempo sem chegar nada, com ela já falando, até desistir do resto daquele som */
        private const val STUCK_MS = 2_800L
        /** depois de um "calma" do serviço, por quanto tempo vai um pedido de cada vez */
        private const val CALM_MS = 60_000L
        /** muda quando a voz do aparelho passa a ler melhor alguma coisa: o que estava guardado do jeito antigo não vale mais */
        private const val READS = 2
        /** as falas prontas dela na voz do aparelho (nome do arquivo = [keyOf]) */
        const val LINES_DIR = "companion/voice"
        /** Um susto falado devagar parece um gemido, e as falas curtinhas saem arrastadas em português e em inglês. */
        private fun tempo(text: String, lang: Lang) = when {
            text in HyokaLines.startled(lang) || text in HyokaLines.startled(lang, HyokaLook.SUMMER) -> 1.3f
            lang != Lang.ZH && SpeechText.weight(text) in 7..14 -> 1.15f
            else -> 1f
        }
        /** letras de cada pedaço gerado de uma vez, na nuvem e no aparelho */
        private const val CLOUD_CHARS = 220
        private const val DEVICE_CHARS = 140
        /** ...e quando ela leva quase tanto tempo para gerar quanto para falar: o próximo pedaço fica pronto antes de o anterior acabar */
        private const val SLOW_CHARS = 64
        private const val SLOW = 0.5f
        private const val RETRY_MS = 15_000L

        private fun cacheDir(context: Context) = File(context.cacheDir, "hyoka_falas")

        //o mandarim é um só: o tradicional vira simplificado antes de falar, e a fala sai igual nos dois (e sem trocar de idioma no meio)
        private fun cleanup(text: String): String = ZhWords.spoken(ZhScript.simplified(text))
            .replace(Regex("[*_#`>~|\\[\\]]"), "")
            .replace(Regex("[\\p{So}\\p{Cn}\\x{1F000}-\\x{1FFFF}]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        private fun keyOf(cfg: CloudVoiceConfig?, text: String, lang: Lang): String =
            if (cfg != null) VoiceCache.key("nuvem", cfg.provider.name, cfg.voice, cfg.model, lang.name, text)
            else VoiceCache.key("aparelho $READS", HYOKA_VOICES, pitch(lang).toString(), lang.name, text)

        /** O texto como a voz do aparelho lê. */
        private fun spelled(text: String, lang: Lang) = when (lang) { Lang.PT -> SpokenPt.of(text); Lang.ZH -> SpokenZh.of(text); Lang.EN -> text }

        /** "1, 2, e 3!" para a voz do aparelho, que gruda os números: um de cada vez. */
        private fun apart(count: String) = count.replace(", ", "! ").replace("，", "！")

        /** O que gravar para [LINES_DIR]: arquivo, texto lido, voz e velocidade de cada pedaço das falas fixas. */
        class Recording(val file: String, val text: String, val sid: Int, val speed: Float, val pitch: Float)
        fun recordings(name: String, lang: Lang): List<Recording> =
            record((HyokaLines.fixed(name, lang).flatMap { SpeechText.pieces(cleanup(it), DEVICE_CHARS) } + SpeechText.pieces(cleanup(apart(HyokaLines.count(lang))), DEVICE_CHARS, false)), lang)
        /** ...e as que vão no pacote da skin de verão */
        fun summerRecordings(name: String, lang: Lang): List<Recording> = record(SummerLines.fixed(name, lang).flatMap { SpeechText.pieces(cleanup(it), DEVICE_CHARS) }, lang)
        private fun record(texts: List<String>, lang: Lang): List<Recording> =
            texts.distinct().map { Recording(keyOf(null, it, lang) + ".mp3", spelled(it, lang), sid(lang), tempo(it, lang) / pitch(lang), pitch(lang)) }

        /**
         * Baixa as falas que ela vai usar na próxima visita, para nenhuma animação esperar a internet: uma de cada vez, só as que
         * ainda não estão guardadas e com um intervalo de [every] ms entre elas. Os planos têm um limite de pedidos por minuto, e dezenas
         * de falas adiantadas de uma vez gastavam ele: depois, a resposta que a pessoa esperava era recusada. [busy] = alguém está
         * esperando uma fala agora. Volta false se o serviço não está respondendo.
         */
        suspend fun fetchAhead(context: Context, cfg: CloudVoiceConfig, lang: Lang, texts: List<String>, every: Long = 0L, busy: () -> Boolean = { false }): Boolean = withContext(Dispatchers.IO) {
            val cache = VoiceCache(cacheDir(context)); var asked = false; var full = 0
            for (p in texts.flatMap { SpeechText.pieces(cleanup(it), CLOUD_CHARS) }) {
                val key = keyOf(cfg, p, lang)
                while (!cache.has(key)) {
                    if (asked) delay(every)
                    while (busy()) delay(250)
                    val from = System.currentTimeMillis(); asked = true
                    try { val file = CloudTts.fetch(cfg, p, lang, stall = CloudTts.PATIENT_MS); cache.save(key, file); CloudHealth.worked(CloudTts.seconds(file), (System.currentTimeMillis() - from) / 1000f); break }
                    catch (e: CancellationException) { throw e }
                    catch (t: Throwable) {
                        Logger.info(TAG, "Lines kept for later: ${t.message}")
                        //o limite encheu: espera a hora que o serviço pediu e continua, sem marcar ele como fora do ar
                        if (t is CloudTts.Busy && full++ < 2) { CloudHealth.pause(t.waitMs); delay(if (t.waitMs > 0L) t.waitMs else 30_000L); continue }
                        //ninguém estava esperando por esta: um atraso aqui não diz que a nuvem caiu
                        if (t !is CloudTts.Late && t !is CloudTts.Busy && t !is java.net.SocketTimeoutException) CloudHealth.failed(t)
                        return@withContext false
                    }
                }
            }
            true
        }

        /** A voz desta fala já está no aparelho: sai na hora, sem depender da internet? */
        fun stored(context: Context, cfg: CloudVoiceConfig?, lang: Lang, text: String): Boolean {
            val dir = cacheDir(context)
            return SpeechText.pieces(cleanup(text), if (cfg != null) CLOUD_CHARS else DEVICE_CHARS).all { p ->
                val key = keyOf(cfg, p, lang)
                File(dir, key).length() >= 16 || (cfg == null && given(context, "$key.mp3"))
            }
        }
        /** as falas gravadas que vêm no app */
        @Volatile private var gifts: Set<String>? = null
        private fun given(context: Context, file: String) = file in gifts(context) || HyokaPacks.hasVoice(file)
        private fun gifts(context: Context): Set<String> = gifts ?: runCatching { context.assets.list(LINES_DIR).orEmpty().toSet() }.getOrDefault(emptySet()).also { gifts = it }

        fun dir(context: Context) = File(context.filesDir, "hyoka_voice")
        fun installed(context: Context): Boolean {
            val d = dir(context)
            return modelIn(d) && File(d, VOICES).length() == VOICES_BYTES
        }
        /** O arquivo só ganha o nome dele depois de baixado inteiro; outra revisão do mesmo modelo (tamanho um pouco diferente) também serve. */
        private fun modelIn(d: File) = File(d, MODEL).length() > MODEL_BYTES * 9 / 10

        /** Baixa o modelo da voz (só depois da autorização). */
        suspend fun download(context: Context, onProgress: (Float) -> Unit) {
            val d = dir(context)
            val total = TOTAL_BYTES.toFloat()
            if (!modelIn(d)) {
                val model = File(d, MODEL)
                LocalModels.downloadFile(context, REPO + MODEL, model, MODEL_BYTES) { p -> onProgress(p * MODEL_BYTES / total) }
                //um pedaço de um download antigo no começo do arquivo estragaria tudo
                if (!intact(model)) { model.delete(); throw java.io.IOException(Lang.say("o arquivo da voz veio estragado, tente de novo", "the voice file came damaged, try again", "语音文件已损坏，请重试")) }
            }
            if (File(d, VOICES).length() != VOICES_BYTES) {
                LocalModels.downloadFile(context, REPO + VOICES, File(d, VOICES), VOICES_BYTES) { p -> onProgress((MODEL_BYTES + p * VOICES_BYTES) / total) }
            }
            if (!installed(context)) throw java.io.IOException(Lang.say("o arquivo da voz não está completo", "the voice file is not complete", "语音文件不完整"))
            onProgress(1f)
        }

        private fun intact(model: File): Boolean = withDigest { sha -> model.inputStream().use { s -> val b = ByteArray(1 shl 18); while (true) { val n = s.read(b); if (n < 0) break; sha.update(b, 0, n) } } } == MODEL_SHA
        private inline fun withDigest(feed: (java.security.MessageDigest) -> Unit): String = java.security.MessageDigest.getInstance("SHA-256").also(feed).digest().joinToString("") { "%02x".format(it) }

        fun delete(context: Context) { dir(context).deleteRecursively() }

        /** Cria (uma vez) a tabela de vozes com as vozes da Hyoka misturadas. */
        private fun hyokaVoices(d: File): File {
            File(d, "voices_hyoka_v1.bin").delete()
            val out = File(d, HYOKA_VOICES)
            if (out.length() == VOICES_BYTES) return out
            val buf = java.nio.ByteBuffer.wrap(File(d, VOICES).readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val f = buf.asFloatBuffer()
            for ((slot, mix) in MIXES) {
                val v = FloatArray(STYLE_FLOATS)
                for ((src, w) in mix) for (i in 0 until STYLE_FLOATS) v[i] += w * f.get(src * STYLE_FLOATS + i)
                for (i in 0 until STYLE_FLOATS) f.put(slot * STYLE_FLOATS + i, v[i])
            }
            val tmp = File(d, "$HYOKA_VOICES.tmp")
            tmp.writeBytes(buf.array())
            if (!tmp.renameTo(out)) throw java.io.IOException("cannot save $HYOKA_VOICES")
            return out
        }
    }

    private val lang get() = Lang.of(app)

    // ------------------- estado -------------------
    /** A voz do aparelho: uma frase de cada vez, um pouco na frente do resto (as threads do modelo herdam a prioridade). */
    private val synthDispatcher = threads("HyokaVoz", 1, android.os.Process.THREAD_PRIORITY_DISPLAY)
    /** Quem entrega o som para o Android: não pode esperar ninguém. */
    private val playDispatcher = threads("HyokaSom", 2, android.os.Process.THREAD_PRIORITY_AUDIO)
    private fun threads(name: String, n: Int, priority: Int) = java.util.concurrent.Executors.newFixedThreadPool(n) { r ->
        Thread({ runCatching { android.os.Process.setThreadPriority(priority) }; r.run() }, name).apply { isDaemon = true }
    }.asCoroutineDispatcher()

    /**
     * Os pedidos da nuvem, separados de Dispatchers.IO de propósito: quem monta a fila já está nele, e no mesmo o pedido rodaria
     * ali mesmo, uma frase esperando a outra.
     */
    private val netDispatcher = Dispatchers.IO.limitedParallelism(CLOUD_SLOTS * 2 + 2)

    private var kokoro: OfflineTts? = null
    private var kokoroLang: Lang? = null
    /** não abriu nem refazendo os arquivos dela: só tenta de novo depois deste horário */
    @Volatile private var deviceRetryAt = 0L
    /** a fala de agora (esperando a hora ou tocando) */
    private var job: Job? = null
    private var textQueue: Channel<String>? = null
    @Volatile private var current: SpeechTake? = null
    /** cada fala nova tem um número: a que foi cortada não pode apagar o estado da que veio depois */
    private val turn = java.util.concurrent.atomic.AtomicInteger()
    @Volatile private var track: AudioTrack? = null
    /** abertura e formato da boca, calculados do áudio que está tocando */
    private val mouthTrack = MouthTrack()
    @Volatile private var trackRate = 24000
    @Volatile private var playedPieces = 0
    @Volatile private var neuralPlaying = false

    // geração
    private val cache = VoiceCache(cacheDir(app))
    /** tudo que está sendo gerado adiantado (continua mesmo se a fala de agora for cortada) */
    private val makers = SupervisorJob()
    /** falas que alguém já está esperando ouvir: as adiantadas dão a vez */
    private val rushing = java.util.concurrent.ConcurrentHashMap.newKeySet<SpeechTake>()
    /** ...e as que têm hora marcada (o susto e a apresentação) passam na frente das outras adiantadas */
    private val soon = java.util.concurrent.ConcurrentHashMap.newKeySet<SpeechTake>()
    private val cloudGate = Semaphore(CLOUD_SLOTS)
    /** as adiantadas têm a fila delas, uma de cada vez: presa na internet, uma delas não pode segurar a fala que a pessoa espera */
    private val aheadGate = Semaphore(1)
    @Volatile private var cloudSlots = CLOUD_SLOTS
    /** quando o serviço pediu calma pela última vez */
    @Volatile private var busyAt = 0L
    private val cloudBusy: Boolean get() = System.currentTimeMillis() - busyAt < CALM_MS
    /** a nuvem parou de responder: por enquanto ela fala na voz do aparelho */
    @Volatile private var spare = false
    /** falas fixas que atrasaram e continuam sendo baixadas, com calma, para a próxima vez */
    private val patient = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val patientGate = Semaphore(1)
    /** quanto a nuvem leva para uma frase inteira, e para o começo do som dela */
    private val cloudSpeed = SynthSpeed(0.7f, 0.15f)
    private val cloudFirst = SynthSpeed(0.55f, 0.03f)
    private val cloudPace = StreamPace()
    private val deviceSpeed = SynthSpeed(0.15f, 0.45f)
    /** segundos de fala por letra */
    @Volatile private var perChar = 0.068f

    val neuralAvailable get() = System.currentTimeMillis() >= deviceRetryAt && installed(app)
    /** A voz da nuvem, se é com ela que ela está falando agora: fora do ar, o aparelho assume; voltou, a próxima fala já é dela. */
    private fun cloudNow(): CloudVoiceConfig? {
        val cfg = cloud()?.takeIf { it.usable } ?: return null
        if (CloudHealth.down) { if (!spare && neuralAvailable) toSpare() } else if (spare && !active) { spare = false; forgetLines() }
        return cfg.takeUnless { spare && neuralAvailable }
    }
    /** ...e a de uma fala pronta: a que já está guardada sai na voz da nuvem mesmo com ela fora do ar. */
    private fun cloudFor(text: String): CloudVoiceConfig? = cloudNow() ?: cloud()?.takeIf { it.usable && stored(app, it, lang, text) }
    private fun toSpare() { spare = true; forgetLines(); Logger.info(TAG, "Cloud voice is not answering in time, using the device voice") }
    /** As falas já prontas são da outra voz: as próximas saem todas na mesma. */
    private fun forgetLines() { synchronized(lines) { lines.entries.removeIf { !it.value.onDevice && it.value !in rushing } } }

    /** A voz desta fala sai na hora, sem gerar nada nem depender da internet? */
    fun stored(text: String): Boolean = stored(app, cloudFor(text), lang, text)
    /** Quanto vale esperar pela voz de uma fala, em ms: com a nuvem fora do ar e sem a voz do aparelho, quase nada. */
    val patience: Long get() = if (cloudNow() == null || neuralAvailable) LATE_LINE_MS + 1_500L else if (CloudHealth.down) LATE_DOWN_MS + 300L else LATE_ALONE_MS

    /** A voz do aparelho está lenta (celular mais fraco, ou ocupado com uma live): as respostas vão para ela em pedaços menores. */
    val slow: Boolean get() = cloudNow() == null && deviceSpeed.guess(4f) > 4f * SLOW

    /** tem alguma voz pra falar (a natural ou uma chave na nuvem) */
    fun hasVoice(): Boolean = cloudNow() != null || neuralAvailable

    /** true enquanto há uma fala começando ou tocando. */
    val active: Boolean get() = job?.isActive == true

    /** Segundo da fala que está saindo agora; -1 = nada tocando. */
    private fun playhead(): Float {
        val t = track ?: return -1f
        if (!neuralPlaying) return -1f
        return runCatching { t.playbackHeadPosition }.getOrDefault(0) / trackRate.toFloat()
    }

    /** Boca agora: [out] = abertura (0..1) e formato (-1 "u/o" .. 0 "a" .. 1 "i/e"). Sem som, fica fechada. */
    fun mouth(out: FloatArray) {
        val at = playhead()
        if (at < 0f) { out[0] = 0f; out[1] = 0f } else mouthTrack.at(at, out)
    }

    /** Quantos segundos de fala ainda faltam (grande quando ainda vem mais texto; 0 = não está falando). */
    fun speechLeft(): Float {
        val at = playhead()
        if (at < 0f) return 0f
        val take = current ?: return 0f
        var next = 0f
        for (p in take.pieces.drop(playedPieces)) p.audio?.let { next += it.seconds } ?: p.flow?.let { next += it.seconds }
        return (mouthTrack.seconds - at).coerceAtLeast(0f) + next + if (take.complete) 0f else 10f
    }

    // ------------------- falar -------------------
    /** Fala um texto inteiro de uma vez. */
    fun speak(text: String) {
        startStream()
        enqueue(text)
        finishStream()
    }

    /**
     * Fala enquanto a resposta ainda está sendo escrita: abra com [startStream], mande as frases prontas com [enqueue] (cada uma
     * começa a ser gerada na hora) e feche com [finishStream]. [held] = ela espera o [startAt] para abrir a boca.
     */
    fun startStream(held: Boolean = false) {
        stop()
        val cfg = cloudNow()
        if (cfg == null && !neuralAvailable) return
        if (cfg != null) scope.launch(Dispatchers.IO) { CloudTts.warm(cfg) }
        val texts = Channel<String>(Channel.UNLIMITED)
        val take = SpeechTake()
        if (held) take.notBefore = Long.MAX_VALUE
        take.cloud = cfg != null
        textQueue = texts; current = take
        val mine = turn.get()
        job = scope.launch(Dispatchers.IO) {
            val maker = launch { produce(take, texts, cfg, keep = false) }
            try { play(take, mine) } finally { maker.cancel() }
        }
    }

    fun enqueue(text: String) {
        val clean = cleanup(text)
        if (clean.isNotBlank()) textQueue?.trySend(clean)
    }

    /** Em que ritmo a IA está escrevendo ([perSecond] letras) e quantas letras já tem a frase que ela não terminou. */
    fun writing(perSecond: Float, left: Int) {
        val take = current ?: return
        take.textRate = perSecond; take.textLeft = left; take.textAt = System.currentTimeMillis()
    }

    fun finishStream() { textQueue?.close() }

    /** Em quanto tempo (ms) a fala de agora pode começar e ir até o fim (null = ainda não dá para saber). */
    fun startsIn(): Long? {
        val take = current ?: return null
        if (CloudHealth.down && onCloud(take)) return 0
        return wait(take, 0, System.currentTimeMillis())?.let { (it * 1000f).toLong() }
    }

    /** A fala segurada pode começar a partir deste horário. */
    fun startAt(time: Long) { current?.notBefore = time }

    fun stop() {
        turn.incrementAndGet()
        textQueue?.close(); textQueue = null
        job?.cancel(); job = null
        track?.let { t -> runCatching { t.pause(); t.flush(); t.stop() }; runCatching { t.release() } }
        track = null; current = null
        neuralPlaying = false
        mouthTrack.clear(); playedPieces = 0
        onSpeaking(false)
    }

    // ------------------- áudio preparado (apresentação e falas com animação) -------------------
    /** Duração de uma fala e onde estão as pausas dela (vírgulas), para os gestos caírem na palavra certa. */
    class SpeechTiming(val total: Float, private val pauses: List<Pair<Float, Float>>, private val from: Float = 0f, private val to: Float = total, private val hush: List<Float> = emptyList()) {
        /**
         * Em que segundo começa cada posição [marks] de [text]. A fala é cortada na pontuação e cada corte é casado com uma pausa do
         * áudio (sem trocar a ordem); dentro de cada trecho o tempo segue o tamanho das palavras.
         */
        fun at(text: String, marks: IntArray): FloatArray {
            //cortes: a primeira letra depois de cada pontuação no meio da fala
            val cuts = ArrayList<Int>(); var i = 0
            while (i < text.length) {
                if (text[i] in ",.!?…;:，。！？、—") { var j = i; while (j < text.length && !text[j].isLetterOrDigit()) j++; if (j < text.length && (cuts.lastOrNull() ?: 0) != j) cuts += j; i = maxOf(j, i + 1) } else i++
            }
            val all = SpeechText.weight(text).coerceAtLeast(1).toFloat(); fun share(k: Int) = SpeechText.weight(text.substring(0, k)) / all
            val speech = (to - from) - pauses.sumOf { (it.second - it.first).toDouble() }.toFloat()
            //quanto de voz (sem as pausas) já passou no fim de cada pausa
            val said = FloatArray(pauses.size); var quiet = 0f
            for ((k, p) in pauses.withIndex()) { said[k] = p.first - from - quiet; quiet += p.second - p.first }
            //melhor casamento em ordem: perto do tempo esperado e de preferência numa pausa de silêncio mesmo (dentro de uma palavra a voz
            //só abaixa, como antes de um "t"); corte sem pausa custa um pouco
            val n = cuts.size; val m = pauses.size; val cost = Array(n + 1) { FloatArray(m + 1) }; val pick = Array(n + 1) { IntArray(m + 1) }
            for (a in 1..n) {
                val want = share(cuts[a - 1]) * speech
                for (b in 0..m) {
                    var best = cost[a - 1][b] + NO_PAUSE; var how = -1
                    if (b > 0) {
                        val skip = cost[a][b - 1]; if (skip < best) { best = skip; how = -2 }
                        val p = pauses[b - 1]; val fit = cost[a - 1][b - 1] + abs(said[b - 1] - want) - 0.4f * minOf(p.second - p.first, 0.4f) - 1.6f * minOf(hush.getOrElse(b - 1) { 0f }, 0.25f)
                        if (fit < best) { best = fit; how = b - 1 }
                    }
                    cost[a][b] = best; pick[a][b] = how
                }
            }
            val fixed = java.util.TreeMap<Int, Pair<Float, Float>>(); fixed[0] = from to from; fixed[text.length] = to to to
            var a = n; var b = m
            while (a > 0) when (val how = pick[a][b]) { -1 -> a--; -2 -> b--; else -> { fixed[cuts[a - 1]] = pauses[how]; a--; b-- } }
            return FloatArray(marks.size) { k ->
                val q = marks[k].coerceIn(0, text.length); val lo = fixed.floorEntry(q)!!
                if (lo.key == q) lo.value.second else {
                    val hi = fixed.higherEntry(q)!!; val u = (share(q) - share(lo.key)) / (share(hi.key) - share(lo.key)).coerceAtLeast(1e-4f)
                    lo.value.second + (hi.value.first - lo.value.second) * u
                }
            }
        }

        /** A palavra que vem depois de uma vírgula começa no fim da pausa mais marcada perto de [sec]. */
        fun afterPause(sec: Float, window: Float = 0.7f): Float = pauses
            .filter { kotlin.math.abs(it.second - sec) < window }
            .maxByOrNull { (it.second - it.first) * (1f - kotlin.math.abs(it.second - sec) / window) }?.second ?: sec

        companion object {
            private const val MIN_PAUSE = 0.09f
            private const val NO_PAUSE = 0.35f

            fun of(chunks: List<Pair<FloatArray, Int>>): SpeechTiming {
                val step = 0.01f
                val level = ArrayList<Float>()
                for ((x, rate) in chunks) {
                    val hop = (rate * step).toInt().coerceAtLeast(1)
                    var i = 0
                    while (i < x.size) {
                        val e = minOf(x.size, i + hop)
                        var sum = 0f
                        for (k in i until e) sum += x[k] * x[k]
                        level += kotlin.math.sqrt(sum / (e - i))
                        i = e
                    }
                }
                val quiet = (level.maxOrNull() ?: 0f) * 0.06f
                val pauses = ArrayList<Pair<Float, Float>>(); val hush = ArrayList<Float>()
                var from = -1
                for (i in level.indices) {
                    if (level[i] < quiet) { if (from < 0) from = i }
                    else {
                        //pausa no meio da fala (o silêncio do começo não conta)
                        if (from > 0 && (i - from) * step >= MIN_PAUSE) { pauses += from * step to i * step; hush += (from until i).count { level[it] < quiet / 3f } * step }
                        from = -1
                    }
                }
                val total = chunks.sumOf { it.first.size.toDouble() / it.second.coerceAtLeast(1) }.toFloat()
                val on = level.indexOfFirst { it >= quiet }.coerceAtLeast(0) * step; val off = (level.indexOfLast { it >= quiet } + 1) * step
                return SpeechTiming(total, pauses, on, if (off > on) off else total, hush)
            }
        }
    }

    private class Prepared(val text: String, val take: SpeechTake, val job: Job)
    private var prepared: Prepared? = null

    /** Começa a gerar o áudio de um texto agora, para tocar depois sem espera (ex.: a apresentação). [within] = em quantos ms a cena precisa dele. */
    fun prepare(text: String, within: Long = 0L) {
        if (prepared?.text == text) return
        prepared?.job?.cancel(); prepared = null
        val take = SpeechTake().apply { if (within > 0L) { due = System.currentTimeMillis() + within; soon += this } }
        prepared = Prepared(text, take, make(take, text) ?: return)
    }

    /** A duração e as pausas do áudio preparado de [text] (null = ainda não está todo pronto). */
    fun timingOf(text: String): SpeechTiming? = prepared?.let { if (it.text == text && it.take.complete && it.take.clips().isNotEmpty()) SpeechTiming.of(it.take.clips()) else null }

    /** true quando o áudio preparado de [text] já está todo pronto (dá pra sincronizar uma animação com o início da fala). */
    fun isPrepared(text: String): Boolean = prepared?.let { it.text == text && it.take.complete } == true

    /** Toca o que [prepare] gerou (ou gera agora, se não houver nada preparado para esse texto). */
    fun speakPrepared(text: String, onStart: ((SpeechTiming) -> Unit)? = null) {
        val ready = prepared?.takeIf { it.text == text && !it.job.isCancelled }?.take
        prepared = null
        val take = ready ?: SpeechTake().also { rush(it); make(it, text) ?: return }
        start(take) {
            //áudio todo pronto: sabe a duração exata (para gestos no tempo certo da frase)
            onStart?.invoke(if (take.complete) SpeechTiming.of(take.clips()) else SpeechTiming(SpeechText.weight(cleanup(text)) * 0.075f, emptyList()))
        }
    }

    // ------------------- falas curtas prontas (reações e cenas) -------------------
    /** As últimas falas geradas, prontas para sair na hora (ex.: quando tocam na cabeça dela). */
    private val lines = object : LinkedHashMap<String, SpeechTake>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SpeechTake>?): Boolean = size > KEEP_LINES
    }
    private fun line(text: String): SpeechTake? = synchronized(lines) { lines[text] }
    private val counting = java.util.concurrent.atomic.AtomicBoolean()

    /** Gera o áudio de uma fala em segundo plano e guarda pronto (não toca). */
    fun prepareLine(text: String, within: Long = 0L) { lineTake(text, within) }

    /** ...e esta a pessoa já está esperando ouvir: passa na frente das adiantadas. */
    fun rushLine(text: String) { lineTake(text, hurry = true) }
    private fun rush(take: SpeechTake) {
        if (take.wantedAt == 0L) take.wantedAt = System.currentTimeMillis()
        rushing.removeAll { it.complete }
        if (!take.complete) rushing += take
    }

    private fun lineTake(text: String, within: Long = 0L, hurry: Boolean = false): SpeechTake? {
        //uma que atrasou e saiu na voz do aparelho não fica assim: da próxima vez ela tenta a da nuvem de novo
        line(text)?.let { if (!it.complete || it.clips().isNotEmpty() && !(it.onDevice && cloudFor(text) != null)) return it.also { t -> if (hurry) rush(t) } }
        //(com pressa antes de ser pedida: o som já vem para tocar enquanto chega, em vez de esperar o arquivo inteiro)
        val take = SpeechTake().apply { if (within > 0L) { due = System.currentTimeMillis() + within; soon += this }; if (hurry) rush(this) }
        make(take, text) ?: return null
        synchronized(lines) { lines[text] = take }
        return take
    }

    /** "1, 2, e 3!" já no ritmo da animação ([gap] = quanto depois do 1 vêm o 2 e o 3). */
    fun prepareCount(text: String, gap: FloatArray) {
        if (isLineReady(text) || !hasVoice() || !counting.compareAndSet(false, true)) return
        //a voz do aparelho gruda os números: ela fala um de cada vez. A da nuvem recebe a frase inteira, senão confunde o idioma
        val raw = SpeechTake()
        val j = make(raw, if (cloudNow() == null) apart(text) else text, join = false) {
            val all = raw.clips()
            if (all.isNotEmpty()) {
                val p = CountPace.pace(all, gap)
                countAt = p?.at
                val take = SpeechTake.of(if (p == null) all else listOf(p.audio to p.rate))
                synchronized(lines) { lines[text] = take }
            }
        }
        if (j == null) counting.set(false) else j.invokeOnCompletion { counting.set(false) }
    }
    @Volatile private var countAt: FloatArray? = null
    /** Em que segundo do áudio cada número começa (null = a fala ainda não está pronta ou não deu para separar). */
    fun countAt(text: String): FloatArray? = countAt?.takeIf { isLineReady(text) }

    fun isLineReady(text: String): Boolean = line(text)?.let { it.complete && it.clips().isNotEmpty() } == true
    /** Não adianta mais esperar por esta fala: ficou pronta, ou não deu para gerar. */
    fun isLineDone(text: String): Boolean = line(text)?.complete != false
    /** O começo desta fala já está na mão: ela pode abrir a boca agora (ou não vai ter voz nenhuma). */
    fun canStart(text: String): Boolean = line(text)?.let { it.complete || it.pieces.firstOrNull()?.playable == true } != false

    /**
     * Fala uma linha: a pronta sai na hora, a que ainda está sendo gerada sai assim que der para ir até o fim. [patience] = quanto
     * vale esperar por ela, em ms: uma reação que chegaria atrasada é melhor nem falar.
     */
    fun speakLine(text: String, patience: Long = Long.MAX_VALUE) {
        start(lineTake(text, hurry = true) ?: return, patience)
    }

    private fun start(take: SpeechTake, patience: Long = Long.MAX_VALUE, onBegin: () -> Unit = {}) {
        stop()
        current = take
        val mine = turn.get()
        job = scope.launch(Dispatchers.IO) { play(take, mine, patience, onBegin) }
    }

    /** A sala está aberta: a conexão com a voz da nuvem não esfria entre uma fala e outra. */
    fun keepWarm() { val cfg = cloudNow() ?: return; scope.launch(Dispatchers.IO) { CloudTts.warm(cfg) } }

    /** Deixa a voz pronta para uma resposta: a conexão aberta ou o modelo do aparelho carregado e já aquecido. */
    fun warmUp() {
        val cfg = cloudNow()
        //com a voz da nuvem o modelo do aparelho é só a reserva: não ocupa memória à toa
        if (cfg != null) scope.launch(Dispatchers.IO) { CloudTts.warm(cfg) }
        else if (neuralAvailable && kokoro == null) scope.launch(synthDispatcher) {
            runCatching {
                val k = ensureKokoro() ?: return@runCatching
                val lang = lang; val from = System.currentTimeMillis()
                //a primeira frase de um modelo recém-aberto é a mais lenta: fica por conta desta, que ninguém ouve
                val a = k.generate(text = lang.of("Oi, tudo bem com você?", "Hi, how are you today?", "你好呀，最近好吗？"), sid = sid(lang), speed = 1f / pitch(lang))
                val sec = a.samples.size / a.sampleRate.coerceAtLeast(1) / pitch(lang); val took = (System.currentTimeMillis() - from) / 1000f
                deviceSpeed.learn(sec, took)
                Logger.info(TAG, "Voice warmed up: %.1f s of speech in %.1f s".format(java.util.Locale.ROOT, sec, took))
            }
        }
    }

    fun release() {
        prepared = null
        makers.cancelChildren()
        synchronized(lines) { lines.clear() }
        stop()
        scope.launch(synthDispatcher) { val k = kokoro; kokoro = null; kokoroLang = null; runCatching { k?.release() } }
    }

    // ---------------------------------------------------------------------------------------------

    private fun copyAssets(target: File) {
        val marker = File(target, ".assets_v$ASSET_VERSION")
        if (marker.exists()) return
        File(target, "espeak-ng-data").deleteRecursively()
        fun copy(path: String, out: File) {
            val children = app.assets.list(path).orEmpty()
            if (children.isEmpty()) {
                out.parentFile?.mkdirs()
                app.assets.open(path).use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            } else {
                out.mkdirs()
                children.forEach { copy("$path/$it", File(out, it)) }
            }
        }
        copy(ASSET_DIR, target)
        marker.createNewFile()
    }

    /** Roda só no synthDispatcher. */
    private fun ensureKokoro(): OfflineTts? {
        val lang = lang
        kokoro?.let { if (kokoroLang == lang) return it; runCatching { it.release() }; kokoro = null }
        if (!neuralAvailable) return null
        return try { open(lang) } catch (first: Throwable) {
            Logger.warning(TAG, "Kokoro failed, rebuilding its files", first)
            //os arquivos que o app prepara para ela podem ter ficado pela metade: refaz e tenta de novo
            val d = dir(app)
            File(d, ".assets_v$ASSET_VERSION").delete(); File(d, HYOKA_VOICES).delete()
            try { open(lang) } catch (t: Throwable) {
                Logger.warning(TAG, "Kokoro failed", t)
                deviceRetryAt = System.currentTimeMillis() + RETRY_MS
                deviceError(t)
                null
            }
        }
    }
    private fun deviceError(t: Throwable) { scope.launch(Dispatchers.Main) { onDeviceError(t.message?.take(160) ?: t.javaClass.simpleName) } }

    private fun open(lang: Lang): OfflineTts {
            val d = dir(app)
            copyAssets(d)
            val cfg = OfflineTtsConfig(
                model = OfflineTtsModelConfig(
                    kokoro = OfflineTtsKokoroModelConfig(
                        model = File(d, MODEL).path,
                        voices = hyokaVoices(d).path,
                        tokens = File(d, "tokens.txt").path,
                        dataDir = File(d, "espeak-ng-data").path,
                        lexicon = lang.of("", File(d, "lexicon-us-en.txt").path, File(d, "lexicon-us-en.txt").path + "," + File(d, "lexicon-zh.txt").path),
                        lang = lang.of("pt-br", "en-us", ""),
                        dictDir = "",
                        lengthScale = 1.0f
                    ),
                    numThreads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4),
                    debug = false,
                    provider = "cpu"
                ),
                //datas, números e telefones por extenso em mandarim
                ruleFsts = lang.of("", "", listOf("date-zh.fst", "number-zh.fst", "phone-zh.fst").joinToString(",") { File(d, it).path }),
                maxNumSentences = 1
            )
            val started = System.currentTimeMillis()
            return OfflineTts(assetManager = null, config = cfg).also {
                kokoro = it; kokoroLang = lang
                Logger.info(TAG, "Kokoro ready (${lang.name}) in ${System.currentTimeMillis() - started} ms")
            }
    }

    // ------------------- gerar -------------------
    /** Gera uma fala pronta dela em segundo plano (guardada no aparelho para as próximas vezes). null = não tem voz nenhuma. */
    private fun make(take: SpeechTake, text: String, join: Boolean = true, then: () -> Unit = {}): Job? {
        val clean = cleanup(text)
        if (clean.isBlank() || !hasVoice()) return null
        val cfg = cloudFor(text)
        val texts = Channel<String>(1).apply { trySend(clean); close() }
        return scope.launch(Dispatchers.IO + makers) { produce(take, texts, cfg, keep = true, join = join); then() }
    }

    /** Transforma [texts] em áudio dentro de [take], na ordem da fala. [keep] = fala pronta: procura e guarda no aparelho. */
    private suspend fun produce(take: SpeechTake, texts: ReceiveChannel<String>, cfg: CloudVoiceConfig?, keep: Boolean, join: Boolean = true) = coroutineScope {
        val lang = lang
        take.cloud = cfg != null
        try {
            while (true) {
              val text = gather(take, texts, cfg != null && !keep) ?: break
              //o que [gather] juntou vai num pedido só; a primeira frase continua sozinha
              for (p in SpeechText.pieces(text, if (cfg != null) CLOUD_CHARS else if (slow && !keep) SLOW_CHARS else DEVICE_CHARS, join, fill = cfg != null && !keep && take.pieces.isNotEmpty())) {
                val piece = take.add(if (keep) p else SpeechText.open(p))
                val key = if (keep) keyOf(cfg, p, lang) else null
                val saved = key?.let { (if (cfg == null) recorded(it) else null) ?: cache.read(it, CloudTts::decode) }
                if (saved != null) piece.audio = saved
                //começa aqui mesmo: assim as frases entram na fila na ordem certa
                else launch(start = CoroutineStart.UNDISPATCHED) { fill(take, piece, cfg, lang, key) }
              }
            }
        } finally { take.closed = true }
    }

    /**
     * O próximo texto para falar (null = acabou). Na nuvem ([many]) a primeira frase vai sozinha, para ela começar logo; enquanto ainda tem
     * fala na frente, as outras vão juntas: são menos pedidos para o serviço (os planos limitam), e a voz não muda de tom a cada frase.
     */
    private suspend fun gather(take: SpeechTake, texts: ReceiveChannel<String>, many: Boolean): String? {
        var text = texts.receiveCatching().getOrNull() ?: return null
        if (!many || take.pieces.isEmpty()) return text
        while (SpeechText.weight(text) < CLOUD_CHARS * 3 / 4) {
            val more = texts.tryReceive()
            if (more.isClosed) break
            val next = more.getOrNull()
            if (next != null) text = if (text.last() in "。！？，；") text + next else "$text $next"
            //já está na hora de pedir: o som tem que chegar antes de a fala de agora acabar
            else if (ahead(take) <= cloudFirst.guess(SpeechText.weight(text) * perChar) + 1.2f) break
            else delay(25)
        }
        return text
    }

    /** Segundos de fala que esta fala ainda tem pela frente, contando o que não chegou. */
    private fun ahead(take: SpeechTake): Float {
        var all = 0f; for (p in take.pieces) all += p.audio?.seconds ?: maxOf(p.flow?.seconds ?: 0f, SpeechText.weight(p.text) * perChar)
        return (all - (if (current === take) playhead().coerceAtLeast(0f) else 0f)).coerceAtLeast(0f)
    }

    /** A fala que já veio gravada no app (null = não veio: gera). */
    private fun recorded(key: String): Clip? {
        //as da skin de um evento vêm no pacote dela
        val file = HyokaPacks.voice("$key.mp3") ?: runCatching { app.assets.open("$LINES_DIR/$key.mp3").use { it.readBytes() } }.getOrNull() ?: return null
        return runCatching { CloudTts.decode(file) }.onFailure { Logger.warning(TAG, "Recorded line failed", it) }.getOrNull()
    }

    private suspend fun fill(take: SpeechTake, piece: SpeechTake.Piece, cfg: CloudVoiceConfig?, lang: Lang, key: String?) {
        if (cfg != null) {
            val trouble = if (take.onDevice || take.cloudDown) null else try { inTime(take, piece, key, lang) { inLine(take) { if (!take.cloudDown && !take.onDevice) fromCloud(take, piece, cfg, lang, key) } }; null }
                catch (t: Throwable) { currentCoroutineContext().ensureActive(); if (t is CancellationException) throw t; t }
                finally {
                    //o serviço reclamou de pedidos ao mesmo tempo: vai um de cada vez por um tempo
                    synchronized(cloudGate) { if (cloudBusy) { if (cloudSlots > 1 && cloudGate.tryAcquire()) cloudSlots-- } else if (cloudSlots < CLOUD_SLOTS) { cloudSlots++; cloudGate.release() } }
                }
            if (trouble != null && !take.onDevice) {
                val refused = trouble is CloudTts.Refused; val news = CloudHealth.failed(trouble)
                Logger.warning(TAG, "Cloud voice failed", trouble)
                if (refused) take.cloudDown = true else if (key != null) keepTrying(cfg, piece.text, lang, key)
                //adiantada, com a nuvem de pé: fica para quando alguém for ouvir, em vez de sair na outra voz
                if (key != null && !refused && !CloudHealth.down && take.wantedAt == 0L && take.due == 0L && piece.flow == null) { piece.audio = FloatArray(0) to 24000; return }
                if (news) scope.launch(Dispatchers.Main) { onCloudError(trouble.message ?: trouble.javaClass.simpleName) }
            }
            if (piece.audio != null) return
            //o som chegou pela metade e ela já estava falando: a voz do aparelho continua da palavra em que parou
            piece.flow?.let { f -> if (!f.drop()) {
                val rest = if (trouble != null && neuralAvailable) remains(piece.text, f.seconds) else ""
                if (rest.isNotEmpty()) { take.onDevice = true; val more = take.after(piece, rest); f.done = true; piece.audio = f.clip(); fromDevice(take, more, lang, null, keep = false) }
                else { f.done = true; piece.audio = f.clip() }
                return
            } }
            piece.flow = null
            //a voz do aparelho termina o que a nuvem não conseguiu
            if (!canSpare(piece, key, lang)) { piece.audio = FloatArray(0) to 24000; return }
            take.onDevice = true
        }
        fromDevice(take, piece, lang, key, keep = cfg == null)
    }

    /** O que falta de [text] depois de [said] segundos de fala, a partir de uma palavra inteira (vazio = quase nada). */
    private fun remains(text: String, said: Float): String {
        val all = SpeechText.weight(text); val done = said / perChar
        if (all - done < 10f) return ""
        var k = 0; while (k < text.length && SpeechText.weight(text.substring(0, k)) < done) k++
        while (k < text.length && k > 0 && text[k - 1].isLetterOrDigit() && text[k].isLetterOrDigit() && !ZhScript.has(text)) k++
        return text.substring(k).trim().trimStart(',', '.', '!', '?', ';', ':', '，', '。', '！', '？')
    }

    /** O aparelho consegue falar este pedaço: tem a voz instalada, ou é uma das falas que vêm gravadas no app. */
    private fun canSpare(piece: SpeechTake.Piece, key: String?, lang: Lang) = neuralAvailable || (key != null && given(app, "${keyOf(null, piece.text, lang)}.mp3"))

    private suspend fun fromDevice(take: SpeechTake, piece: SpeechTake.Piece, lang: Lang, key: String?, keep: Boolean) {
        //uma fala pronta vem gravada no app: sai sem gerar nada
        if (key != null && !keep) { val own = keyOf(null, piece.text, lang); (recorded(own) ?: cache.read(own, CloudTts::decode))?.let { piece.audio = it; return } }
        //uma depois da outra, e as adiantadas esperam a que está sendo ouvida
        while (take.pieces.any { it.audio == null && it !== piece && before(take, it, piece) }) delay(15)
        giveWay(take)
        withContext(synthDispatcher) {
            val text = spelled(piece.text, lang); var clip: Clip? = null
            //não saiu som: abre o modelo de novo e tenta mais uma vez
            for (again in 0..1) {
                val k = ensureKokoro() ?: break
                ensureActive()
                piece.since = System.currentTimeMillis()
                try {
                    val audio = k.generate(text = text, sid = sid(lang), speed = tempo(piece.text, lang) / pitch(lang))
                    clip = (audio.samples to (audio.sampleRate * pitch(lang)).toInt()).takeIf { it.first.isNotEmpty() && it.second > 0 }
                    if (clip != null || piece.text.none { it.isLetterOrDigit() }) break
                    Logger.warning(TAG, "No sound for: ${piece.text.take(40)}")
                } catch (t: Throwable) {
                    Logger.warning(TAG, "Synthesis failed", t)
                    if (again == 1) deviceError(t)
                }
                kokoro = null; runCatching { k.release() }
            }
            if (clip == null) { piece.audio = FloatArray(0) to 24000; return@withContext }
            learned(piece, clip, deviceSpeed, "device")
            if (key != null) cache.save(if (keep) key else keyOf(null, piece.text, lang), clip)
        }
    }

    /** Espera a nuvem só até onde vale a pena: atrasou com alguém esperando ouvir, corta o pedido. */
    private suspend fun inTime(take: SpeechTake, piece: SpeechTake.Piece, key: String?, lang: Lang, block: suspend () -> Unit) = coroutineScope {
        val spareReady = canSpare(piece, key, lang); var warmed = false; var heard = 0f; var heardAt = 0L
        val work = launch(start = CoroutineStart.UNDISPATCHED) { block() }
        while (work.isActive) {
            val first = take.pieces.firstOrNull() === piece
            val since = (if (first) take.wantedAt else if (take.pieces.getOrNull(take.waiting) === piece) take.waitingAt else 0L).let { if (it == 0L) 0L else maxOf(it, piece.born) }
            val waited = if (since == 0L || piece.playable && piece.flow?.used == true) 0L else System.currentTimeMillis() - since
            if (waited > SPARE_MS && key == null && !warmed && neuralAvailable) { warmed = true; scope.launch(synthDispatcher) { ensureKokoro() } }
            val limit = CloudHealth.trust * when { spareReady -> if (!first) LATE_RESUME_MS else if (key != null) LATE_LINE_MS else LATE_START_MS; key == null -> LATE_REPLY_MS; CloudHealth.down -> LATE_DOWN_MS; else -> LATE_ALONE_MS }
            val almost = piece.flow?.let { it.wait(SpeechText.weight(piece.text) * perChar) < ALMOST_MS / 1000f } == true
            //no meio de um pedaço que ela já está falando, o som parou de chegar
            val now = System.currentTimeMillis(); val f = piece.flow?.takeIf { it.used }
            if (f != null && f.seconds != heard) { heard = f.seconds; heardAt = now }
            val stuck = f != null && !f.done && heardAt != 0L && now - heardAt > STUCK_MS
            if (take.onDevice && f == null || stuck || waited > limit.toLong() + (if (almost) ALMOST_MS else 0L) || waited == 0L && f == null && take.due != 0L && now > take.due && spareReady) { work.cancel(); throw CloudTts.Late() }
            delay(20)
        }
    }

    /** Uma fala fixa que atrasou: continua sendo baixada com calma, uma de cada vez, e fica guardada. De quebra mostra quando o serviço voltou. */
    private fun keepTrying(cfg: CloudVoiceConfig, text: String, lang: Lang, key: String) {
        if (!patient.add(key)) return
        scope.launch(Dispatchers.IO + makers) {
            try {
                patientGate.withPermit {
                    val from = System.currentTimeMillis()
                    val file = cuttable { open -> CloudTts.fetch(cfg, text, lang, fresh = true, stall = CloudTts.PATIENT_MS, onOpen = open) }
                    cache.save(key, file)
                    CloudHealth.worked(CloudTts.seconds(file), (System.currentTimeMillis() - from) / 1000f)
                }
            } catch (e: CancellationException) { throw e }
            catch (t: Throwable) { CloudHealth.failed(t); Logger.info(TAG, "Cloud voice: still not answering (${t.message})") }
            finally { patient -= key }
        }
    }

    /** Fala adiantada: espera a que a pessoa já está esperando ouvir. */
    private suspend fun inLine(take: SpeechTake, block: suspend () -> Unit) {
        var ahead = false
        while (take !in rushing) {
            soon.removeAll { it.complete }
            if (rushing.none { !it.complete }) { if (take in soon) break else if (soon.isEmpty() && aheadGate.tryAcquire()) { ahead = true; break } }
            delay(30)
        }
        if (!ahead) { cloudGate.withPermit { block() }; return }
        try { block() } finally { aheadGate.release() }
    }

    private suspend fun giveWay(take: SpeechTake) { while (take !in rushing && rushing.any { !it.complete }) delay(40) }

    private fun before(take: SpeechTake, a: SpeechTake.Piece, b: SpeechTake.Piece): Boolean = take.pieces.let { it.indexOf(a) < it.indexOf(b) }

    /** Entrega o áudio do pedaço e aprende em quanto tempo ele ficou pronto. */
    private fun learned(piece: SpeechTake.Piece, clip: Clip, speed: SynthSpeed, where: String) {
        val took = (System.currentTimeMillis() - piece.since) / 1000f; val sec = clip.seconds
        piece.audio = clip
        if (speed === cloudSpeed) CloudHealth.worked(sec, took)
        speed.learn(sec, took)
        if (SpeechText.weight(piece.text) >= 15 && sec > 0f) perChar += 0.3f * ((sec / SpeechText.weight(piece.text)).coerceIn(0.03f, 0.14f) - perChar)
        Logger.info(TAG, "Voice ($where): %.1f s of speech in %.1f s".format(java.util.Locale.ROOT, sec, took))
    }

    /**
     * Um pedaço da fala na voz da nuvem. O que alguém está esperando ouvir vem como som cru e toca enquanto chega; o adiantado vem em MP3.
     * Falhou: pede de novo, por outra conexão, algumas vezes ([AGAIN_MS]).
     */
    private suspend fun fromCloud(take: SpeechTake, piece: SpeechTake.Piece, cfg: CloudVoiceConfig, lang: Lang, key: String?) {
        var tries = 0
        while (true) {
            piece.since = System.currentTimeMillis()
            try {
                if (CloudTts.rawRate(cfg) > 0 && (key == null || take in rushing)) stream(piece, cfg, lang, key, tries > 0)
                else {
                    val file = download(cfg, piece.text, lang, tries > 0)
                    val clip = withContext(Dispatchers.Default) { CloudTts.decode(file) }
                    if (key != null) cache.save(key, file)
                    learned(piece, clip, cloudSpeed, "cloud")
                }
                return
            } catch (t: Throwable) {
                currentCoroutineContext().ensureActive()
                if (t is CancellationException) throw t
                //este plano ou este modelo não manda som cru: daqui pra frente vai em MP3
                if (t is CloudTts.Refused && t.code in 400..422 && t.code !in 401..403 && CloudTts.rawRate(cfg) > 0) { CloudTts.withoutRaw(cfg.provider); Logger.info(TAG, "Cloud voice: no raw sound (HTTP ${t.code}), using MP3"); continue }
                if (t is CloudTts.Busy) busyAt = System.currentTimeMillis()
                //recusou, ou disse quando volta: insistir só faz ela demorar mais
                if (t is CloudTts.Refused || t is CloudTts.Busy && t.waitMs > 0L || tries >= (if (CloudHealth.down) 1 else AGAIN_MS.size)) throw t
                Logger.info(TAG, "Cloud voice: trying again (${t.message})")
                delay(AGAIN_MS[tries++] * (if (t is CloudTts.Busy) 2 else 1))
            }
        }
    }

    /** Pede uma frase e vai entregando o som em [SpeechTake.Piece.flow] enquanto ele chega. */
    private suspend fun stream(piece: SpeechTake.Piece, cfg: CloudVoiceConfig, lang: Lang, key: String?, retry: Boolean) {
        val usual = cloudFirst.guess(SpeechText.weight(piece.text) * perChar); val sure = paths() == 1; val opened = java.util.concurrent.CopyOnWriteArrayList<CloudTts.Stream>()
        val s = try {
            withTimeoutOrNull(PATIENT_OPEN_MS) {
                //demorou bem mais que o normal: pede também por outro caminho, e vale o que responder primeiro
                firstOf(if (sure) SECOND_PATH_MS else (usual * 1_800f).toLong().coerceIn(1_100L, 3_500L), if (sure && cloudBusy) 1 else 2) { n ->
                    cuttable { open -> CloudTts.open(cfg, piece.text, lang, fresh = retry || n > 0, stall = PATIENT_OPEN_MS.toInt(), open).also { opened += it } }
                }
            } ?: throw CloudTts.Late()
        } catch (t: Throwable) { opened.forEach { it.close(false) }; throw t }
        opened.forEach { if (it !== s) it.close(false) }
        cloudFirst.learn(SpeechText.weight(piece.text) * perChar, (System.currentTimeMillis() - piece.since) / 1000f)
        val flow = Flow(s.rate, cloudPace); var whole = false; var odd = 0; var low = 0
        val x = FloatArray(4_096)
        fun give(b: ByteArray, n: Int) {
            var k = 0
            for (i in 0 until n) { if (odd == 0) { low = b[i].toInt() and 0xFF; odd = 1 } else { x[k++] = ((b[i].toInt() shl 8) or low).toShort() / 32768f; odd = 0; if (k == x.size) { flow.add(x, k); k = 0 } } }
            if (k > 0) flow.add(x, k)
        }
        try {
            give(s.head, s.head.size); piece.flow = flow
            cuttable<Unit>({ s.close(false) }) { val buf = ByteArray(8_192); while (true) { val n = s.read(buf); if (n < 0) break; give(buf, n) } }
            whole = true
        } catch (t: Throwable) {
            currentCoroutineContext().ensureActive()
            if (t is CancellationException) throw t
            //caiu no meio: se ela ainda não começou este pedaço, pede de novo; senão fica com o que chegou
            piece.flow = flow.takeIf { it.used }
            if (!flow.used) { flow.done = true; throw t }
            Logger.warning(TAG, "Cloud voice cut in the middle", t)
        } finally { s.close(whole) }
        flow.done = true
        flow.teach(cloudPace)
        val clip = flow.clip()
        learned(piece, clip, cloudSpeed, "cloud, streamed")
        if (whole && key != null) withContext(Dispatchers.IO) { cache.save(key, clip) }
    }

    /** Uma frase inteira da nuvem, em MP3; se a resposta não vier logo, pede também por uma conexão nova. */
    private suspend fun download(cfg: CloudVoiceConfig, text: String, lang: Lang, retry: Boolean): ByteArray {
        val usual = cloudSpeed.guess(SpeechText.weight(text) * perChar)
        return withTimeoutOrNull((usual * 4_000f).toLong().coerceIn(15_000L, 30_000L)) {
            firstOf((usual * 1_500f).toLong().coerceIn(1_800L, 5_000L), paths()) { n -> cuttable { open -> CloudTts.fetch(cfg, text, lang, retry || n > 0, stall = 30_000, onOpen = open) } }
        } ?: throw CloudTts.Late()
    }
    /** A mesma frase pedida por dois caminhos gasta o limite em dobro: só quando a conexão estava parada e pode ter caído. */
    private fun paths() = if (cloudBusy || !CloudTts.doubtful) 1 else 2

    /** Um pedido que fica preso esperando a internet: se a fala for cortada, a conexão é cortada junto. */
    private suspend fun <T> cuttable(cut: () -> Unit = {}, block: (onOpen: (java.net.HttpURLConnection) -> Unit) -> T): T = coroutineScope {
        var open: java.net.HttpURLConnection? = null
        var done = false
        val guard = launch(Dispatchers.IO, CoroutineStart.UNDISPATCHED) { try { awaitCancellation() } finally { if (!done) runCatching { open?.disconnect(); cut() } } }
        try { withContext(netDispatcher) { block { open = it } } } finally { done = true; guard.cancel() }
    }

    // ------------------- tocar -------------------
    /** Toca os pedaços na ordem, sem começar antes da hora ([SpeechPacer]). [mine] = o número desta fala. */
    private suspend fun play(take: SpeechTake, mine: Int, patience: Long = Long.MAX_VALUE, onBegin: () -> Unit = {}) = withContext(playDispatcher) {
        var t: AudioTrack? = null
        var rate = 0
        var written = 0L
        var i = 0
        var checked = false
        rush(take)
        try {
            while (isActive) {
                if (take.closed && i >= take.pieces.size) break
                if (!checked || take.pieces.getOrNull(i)?.playable != true) {
                    val from = System.currentTimeMillis()
                    if (!ready(take, i, t == null, patience)) break
                    if (t != null) Logger.info(TAG, "Voice waited ${System.currentTimeMillis() - from} ms between sentences")
                    checked = true
                    continue
                }
                val piece = take.pieces[i]; val flow = piece.flow
                val (samples, r) = piece.audio ?: (FloatArray(0) to (flow?.rate ?: continue))
                //acabou de ser trocado pela voz do aparelho: espera o som dela
                if (piece.audio == null && !flow!!.claim()) { checked = false; delay(5); continue }
                i++
                if (samples.isEmpty() && (flow == null || flow.done && flow.seconds == 0f)) { if (t == null) checked = false; continue }
                if (t == null) {
                    rate = r
                    t = newTrack(rate)
                    if (turn.get() != mine) break
                    track = t; trackRate = rate
                    mouthTrack.clear()
                    onBegin()
                    t.play()
                    neuralPlaying = true
                    onSpeaking(true)
                }
                playedPieces = i
                val out = t
                suspend fun hear(x: FloatArray, part: Boolean) {
                    val chunk = if (r == rate) x else resample(x, r, rate)
                    mouthTrack.append(chunk, rate, part)
                    var off = 0
                    while (off < chunk.size && isActive) {
                        val n = out.write(chunk, off, minOf(chunk.size - off, rate / 10), AudioTrack.WRITE_BLOCKING)
                        if (n <= 0) break
                        off += n
                    }
                    written += chunk.size
                }
                if (samples.isNotEmpty()) { hear(samples, false); continue }
                //ainda está chegando: fala o que já veio, em pedaços que a boca consegue acompanhar
                var at = 0; val step = r / 5; flow!!; var dry = 0L; val whole = SpeechText.weight(piece.text) * perChar
                while (isActive) {
                    val over = flow.done; val x = flow.read(at, step); val now = System.currentTimeMillis()
                    //o som acabou antes de chegar mais: uma pausa só, em vez de sair picado a cada pedacinho que chega
                    if (!over && dry != 0L && now - dry < REFILL_MS && flow.wait(whole, now, at / r.toFloat()) > 0f) { delay(8); continue }
                    if (x.size < step && !over) { if (dry == 0L && written - out.playbackHeadPosition < rate / 10) { dry = now; Logger.info(TAG, "Voice ran out of sound in the middle") }; delay(8); continue }
                    dry = 0L
                    if (x.isEmpty()) break
                    at += x.size; hear(x, true)
                }
            }
            if (t != null) while (isActive && t.playbackHeadPosition < written) delay(40)
        } finally {
            rushing -= take; take.waiting = -1
            t?.let { runCatching { it.stop() }; runCatching { it.release() } }
            if (turn.get() == mine) {
                neuralPlaying = false
                if (track === t) track = null
                current = null
                onSpeaking(false)
            }
        }
    }

    /** Espera a hora de tocar a partir do pedaço [from]; false = acabou o texto, ou a fala ([first]) demorou mais que [patience]. */
    private suspend fun ready(take: SpeechTake, from: Int, first: Boolean, patience: Long): Boolean {
        val began = System.currentTimeMillis(); var since = 0L
        take.waiting = from; take.waitingAt = began
        val fast = onCloud(take); val hold = if (first) (if (fast) CLOUD_HOLD_START_MS else HOLD_START_MS) else if (fast) CLOUD_HOLD_RESUME_MS else HOLD_RESUME_MS
        while (currentCoroutineContext().isActive) {
            val all = take.pieces; val now = System.currentTimeMillis()
            val next = all.getOrNull(from)
            if (next?.playable == true) {
                //o som deste pedaço, no ritmo em que está chegando, vai até o fim sem faltar?
                val steady = next.audio != null || (next.flow?.wait(SpeechText.weight(next.text) * perChar, now) ?: 0f) <= 0f
                if (steady && since == 0L) since = now
                if (now >= take.notBefore && (take.complete || steady && (now - since > hold || (wait(take, from, now) ?: 1f) <= 0f) || now - maxOf(began, next.born) > STUBBORN_MS)) return true
            } else if (take.closed && from >= take.pieces.size) return true
            else if (first && now - began > patience) return false
            delay(10)
        }
        return false
    }

    private fun onCloud(take: SpeechTake) = take.cloud && !take.cloudDown && !take.onDevice
    /** Segundos até dar para tocar a partir do pedaço [from] sem parar no meio. */
    private fun wait(take: SpeechTake, from: Int, now: Long): Float? {
        if (!onCloud(take)) return SpeechPacer.wait(take, from, now, deviceSpeed, 1, perChar)
        val cfg = cloud()
        return SpeechPacer.wait(take, from, now, cloudSpeed, cloudSlots, perChar, if (cfg != null && CloudTts.rawRate(cfg) > 0) cloudFirst else cloudSpeed)
    }

    private fun resample(x: FloatArray, from: Int, to: Int): FloatArray {
        if (x.isEmpty() || from == to) return x
        val n = (x.size.toLong() * to / from).toInt().coerceAtLeast(1)
        val out = FloatArray(n)
        val step = from.toDouble() / to
        for (i in 0 until n) {
            val p = i * step; val a = p.toInt().coerceAtMost(x.size - 1); val b = (a + 1).coerceAtMost(x.size - 1)
            val f = (p - a).toFloat(); out[i] = x[a] * (1 - f) + x[b] * f
        }
        return out
    }

    private fun newTrack(rate: Int): AudioTrack {
        val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        return AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            //0,4 s de folga: um engasgo do celular (jogo, live) não corta a fala no meio da palavra
            .setBufferSizeInBytes(maxOf(min, rate * 2 / 5 * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            //...mas o som começa logo, sem esperar a folga encher
            .also { if (android.os.Build.VERSION.SDK_INT >= 31) runCatching { it.setStartThresholdInFrames((rate / 20).coerceAtLeast(1)) } }
    }
}
