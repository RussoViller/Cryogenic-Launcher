package com.russoviller.cryogenic.assistant.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.russoviller.cryogenic.assistant.Lang
import com.russoviller.cryogenic.assistant.LocalModels
import com.russoviller.cryogenic.assistant.ZhScript
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * Voz da Hyoka.
 *
 * - Principal: voz neural offline (Kokoro via sherpa-onnx), bem menos robótica.
 *   O modelo (~142 MB) só é baixado depois da pessoa autorizar.
 * - Reserva: a voz do Android (TextToSpeech), quando a neural não está baixada ou falha.
 *
 * Idioma (o do Launcher): português → português do Brasil; chinês simplificado ou tradicional → mandarim, a mesma fala nos dois;
 * qualquer outro → inglês.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HyokaVoice(
    private val app: Context,
    private val scope: CoroutineScope,
    private val onSpeaking: (Boolean) -> Unit,
    /** Voz da nuvem configurada (null = não usar). */
    private val cloud: () -> CloudVoiceConfig? = { null },
    /** Avisa a tela quando a voz da nuvem falha (a fala continua com a voz do aparelho). */
    private val onCloudError: (String) -> Unit = {}
) {

    companion object {
        private const val TAG = "HyokaVoice"
        private const val REPO = "https://huggingface.co/csukuangfj/kokoro-int8-multi-lang-v1_0/resolve/main/"
        private const val MODEL = "model.int8.onnx"
        private const val VOICES = "voices.bin"
        private const val MODEL_BYTES = 114_202_993L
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

        fun dir(context: Context) = File(context.filesDir, "hyoka_voice")
        fun installed(context: Context): Boolean {
            val d = dir(context)
            return File(d, MODEL).length() == MODEL_BYTES && File(d, VOICES).length() == VOICES_BYTES
        }

        /** Baixa o modelo da voz (só depois da autorização). */
        suspend fun download(context: Context, onProgress: (Float) -> Unit) {
            val d = dir(context)
            val total = TOTAL_BYTES.toFloat()
            if (File(d, MODEL).length() != MODEL_BYTES) {
                LocalModels.downloadFile(context, REPO + MODEL, File(d, MODEL), MODEL_BYTES) { p -> onProgress(p * MODEL_BYTES / total) }
            }
            if (File(d, VOICES).length() != VOICES_BYTES) {
                LocalModels.downloadFile(context, REPO + VOICES, File(d, VOICES), VOICES_BYTES) { p -> onProgress((MODEL_BYTES + p * VOICES_BYTES) / total) }
            }
            onProgress(1f)
        }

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

    // ------------------- voz neural -------------------
    private val synthDispatcher = Dispatchers.IO.limitedParallelism(1)
    private var kokoro: OfflineTts? = null
    private var kokoroLang: Lang? = null
    private var kokoroFailed = false
    private var job: Job? = null
    private var textQueue: Channel<String>? = null
    private var androidStream = false
    @Volatile private var track: AudioTrack? = null
    /** abertura e formato da boca, calculados do áudio que está tocando */
    private val mouthTrack = MouthTrack()
    @Volatile private var trackRate = 24000
    /** fila de áudio que está tocando (para saber se ainda vem mais fala) */
    @Volatile private var playing: ReceiveChannel<Pair<FloatArray, Int>>? = null
    @Volatile private var neuralPlaying = false

    // ------------------- reserva: voz do Android -------------------
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pending: String? = null
    @Volatile private var androidSpeaking = false
    private val pendingAndroid = java.util.concurrent.atomic.AtomicInteger(0)

    val neuralAvailable get() = !kokoroFailed && installed(app)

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
        val more = playing?.isClosedForReceive == false
        return (mouthTrack.seconds - at).coerceAtLeast(0f) + if (more) 10f else 0f
    }

    /** Fala um texto inteiro de uma vez (ex.: a apresentação). */
    fun speak(text: String) {
        startStream()
        enqueue(text)
        finishStream()
    }

    /**
     * Fala enquanto a resposta ainda está sendo escrita: abra com [startStream], mande os
     * pedaços prontos com [enqueue] (cada um começa a ser gerado na hora) e feche com [finishStream].
     */
    fun startStream() {
        stop()
        val c = cloud()?.takeIf { it.usable }
        if (c != null || neuralAvailable) startPipeline(c) else androidStream = true
    }

    fun enqueue(text: String) {
        val clean = cleanup(text)
        if (clean.isBlank()) return
        val q = textQueue
        if (q != null) { if (firstEnqueue == 0L) firstEnqueue = System.currentTimeMillis(); q.trySend(clean) } else speakAndroid(clean)
    }

    // ------------------- áudio preparado (apresentação) -------------------
    /** Duração de uma fala e onde estão as pausas dela (vírgulas), para os gestos caírem na palavra certa. */
    class SpeechTiming(val total: Float, private val pauses: List<Pair<Float, Float>>) {
        /** A palavra que vem depois de uma vírgula começa no fim da pausa mais marcada perto de [sec]. */
        fun afterPause(sec: Float, window: Float = 0.7f): Float = pauses
            .filter { kotlin.math.abs(it.second - sec) < window }
            .maxByOrNull { (it.second - it.first) * (1f - kotlin.math.abs(it.second - sec) / window) }?.second ?: sec

        companion object {
            private const val MIN_PAUSE = 0.09f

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
                val pauses = ArrayList<Pair<Float, Float>>()
                var from = -1
                for (i in level.indices) {
                    if (level[i] < quiet) { if (from < 0) from = i }
                    else {
                        //pausa no meio da fala (o silêncio do começo não conta)
                        if (from > 0 && (i - from) * step >= MIN_PAUSE) pauses += from * step to i * step
                        from = -1
                    }
                }
                val total = chunks.sumOf { it.first.size.toDouble() / it.second.coerceAtLeast(1) }.toFloat()
                return SpeechTiming(total, pauses)
            }
        }
    }

    private class Prepared(val text: String, val chunks: Channel<Pair<FloatArray, Int>>, val pending: StringBuilder, val job: Job)
    private var prepared: Prepared? = null

    /** Começa a gerar o áudio de um texto agora, para tocar depois sem espera (ex.: a apresentação). */
    fun prepare(text: String) {
        if (prepared?.text == text) return
        prepared?.job?.cancel(); prepared = null
        val c = cloud()?.takeIf { it.usable }
        if (c == null && !neuralAvailable) return
        val clean = cleanup(text)
        if (clean.isBlank()) return
        val texts = Channel<String>(1).apply { trySend(clean); close() }
        //sem limite: a geração adianta tudo enquanto ela ainda está sentada
        val out = Channel<Pair<FloatArray, Int>>(Channel.UNLIMITED)
        val pending = StringBuilder()
        val j = scope.launch(synthDispatcher) { synthesizeInto(texts, out, c, lang, pending) }
        prepared = Prepared(text, out, pending, j)
    }

    /** true quando o áudio preparado de [text] já está todo pronto (dá pra sincronizar uma animação com o início da fala). */
    /** tem alguma voz pra falar (a natural ou uma chave na nuvem) */
    fun hasVoice(): Boolean = cloud()?.usable == true || neuralAvailable

    fun isPrepared(text: String): Boolean = prepared?.let { it.text == text && it.job.isCompleted && !it.job.isCancelled } == true

    /** Toca o que [prepare] gerou (ou fala normalmente se não houver nada preparado para esse texto). */
    fun speakPrepared(text: String, onStart: ((SpeechTiming) -> Unit)? = null) {
        val p = prepared?.takeIf { it.text == text && !it.job.isCancelled }
        prepared = null
        if (p == null) { speak(text); return }
        stop()
        job = scope.launch(Dispatchers.Default) {
            try {
                if (onStart != null && p.job.isCompleted) {
                    //áudio todo pronto: sabe a duração exata (para gestos no tempo certo da frase)
                    val all = mutableListOf<Pair<FloatArray, Int>>()
                    while (true) { val c = p.chunks.tryReceive().getOrNull() ?: break; all += c }
                    val timing = SpeechTiming.of(all)
                    val q = Channel<Pair<FloatArray, Int>>(Channel.UNLIMITED)
                    all.forEach { q.trySend(it) }; q.close()
                    onStart(timing)
                    playQueue(q, p.pending)
                } else {
                    onStart?.invoke(SpeechTiming(cleanup(text).let { it.length + 2 * it.count(ZhScript::isHan) } * 0.075f, emptyList()))
                    playQueue(p.chunks, p.pending)
                }
            } finally { p.job.cancel() }
        }
    }

    // ------------------- falas curtas prontas (reações) -------------------
    /** Áudio já gerado de falas curtas que precisam sair na hora (ex.: quando tocam na cabeça dela). */
    private val lineCache = java.util.concurrent.ConcurrentHashMap<String, List<Pair<FloatArray, Int>>>()
    private val lineBusy = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Gera o áudio de uma fala curta em segundo plano e guarda pronto (não toca). */
    fun prepareLine(text: String) { prepareLine(text, text) { it } }

    /** "1, 2, e 3!" já no ritmo da animação ([gap] = quanto depois do 1 vêm o 2 e o 3). */
    fun prepareCount(text: String, gap: FloatArray) {
        //a voz do aparelho gruda os números: ela fala um de cada vez. A da nuvem recebe a frase inteira, senão confunde o idioma
        val apart = text.replace(", ", "! ").replace("，", "！")
        prepareLine(text, apart) { all ->
            val p = CountPace.pace(all, gap)
            countAt = p?.at
            if (p == null) all else listOf(p.audio to p.rate)
        }
    }
    @Volatile private var countAt: FloatArray? = null
    /** Em que segundo do áudio cada número começa (null = a fala ainda não está pronta ou não deu para separar). */
    fun countAt(text: String): FloatArray? = countAt?.takeIf { lineCache.containsKey(text) }

    private fun prepareLine(text: String, apart: String, shape: (List<Pair<FloatArray, Int>>) -> List<Pair<FloatArray, Int>>) {
        if (lineCache.containsKey(text) || !lineBusy.add(text)) return
        val c = cloud()?.takeIf { it.usable }
        if (c == null && !neuralAvailable) { lineBusy.remove(text); return }
        val clean = cleanup(if (c == null) apart else text)
        if (clean.isBlank()) { lineBusy.remove(text); return }
        val lang = lang
        scope.launch(synthDispatcher) {
            try {
                val texts = Channel<String>(1).apply { trySend(clean); close() }
                val out = Channel<Pair<FloatArray, Int>>(Channel.UNLIMITED)
                synthesizeInto(texts, out, c, lang, StringBuilder())
                val all = mutableListOf<Pair<FloatArray, Int>>()
                for (ch in out) all += ch
                if (all.isNotEmpty()) lineCache[text] = shape(all)
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                Logger.warning(TAG, "Line prepare failed", t)
            } finally { lineBusy.remove(text) }
        }
    }

    fun isLineReady(text: String): Boolean = lineCache.containsKey(text)
    fun isLineBusy(text: String): Boolean = lineBusy.contains(text)

    /** Toca uma fala curta já pronta, sem espera; se ainda não estiver pronta, fala do jeito normal. */
    fun speakLine(text: String) {
        val chunks = lineCache[text]
        if (chunks == null) { speak(text); return }
        stop()
        val q = Channel<Pair<FloatArray, Int>>(Channel.UNLIMITED)
        chunks.forEach { q.trySend(it) }; q.close()
        job = scope.launch(Dispatchers.Default) { playQueue(q, StringBuilder()) }
    }

    /** Tempo médio entre mandar o 1º pedaço de texto e o som começar (para a voz entrar na hora certa). */
    fun audioLatencyMs(): Long = latencyEma.toLong()
    @Volatile private var latencyEma = 450.0
    @Volatile private var firstEnqueue = 0L

    fun finishStream() { textQueue?.close(); androidStream = false }

    fun stop() {
        textQueue?.close(); textQueue = null
        firstEnqueue = 0L
        job?.cancel(); job = null
        track?.let { t -> runCatching { t.pause(); t.flush(); t.stop() }; runCatching { t.release() } }
        track = null
        neuralPlaying = false
        mouthTrack.clear()
        tts?.stop()
        pendingAndroid.set(0)
        androidSpeaking = false
        onSpeaking(false)
    }

    fun warmUp() {
        if (neuralAvailable) scope.launch(synthDispatcher) { runCatching { ensureKokoro() } }
        else ensureAndroidTts()
    }

    fun release() {
        prepared?.job?.cancel(); prepared = null
        lineCache.clear()
        stop()
        val k = kokoro; kokoro = null; kokoroLang = null
        if (k != null) scope.launch(synthDispatcher) { runCatching { k.release() } }
        tts?.shutdown(); tts = null; ttsReady = false
    }

    // ---------------------------------------------------------------------------------------------

    //o mandarim é um só: o tradicional vira simplificado antes de falar, e a fala sai igual nos dois
    private fun cleanup(text: String): String = ZhScript.simplified(text)
        .replace(Regex("[*_#`>~|\\[\\]]"), "")
        .replace(Regex("[\\p{So}\\p{Cn}\\x{1F000}-\\x{1FFFF}]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    /** Frases curtas: a primeira começa a tocar enquanto a próxima é gerada. */
    private fun sentences(text: String): List<String> {
        val out = mutableListOf<String>()
        for (s in text.split(Regex("(?<=[.!?…])\\s+|(?<=[。！？])(?![。！？”」])"))) {
            var rest = s.trim()
            //um caractere chinês é uma sílaba inteira: o mesmo tempo de fala cabe em menos letras
            val max = if (ZhScript.has(rest)) 70 else 220
            while (rest.length > max) {
                val cut = maxOf(rest.lastIndexOf(',', max), rest.lastIndexOf('，', max), rest.lastIndexOf('；', max)).takeIf { it > max / 4 } ?: rest.lastIndexOf(' ', max).takeIf { it > max / 4 } ?: max
                out += rest.substring(0, cut + 1).trim(); rest = rest.substring(cut + 1).trim()
            }
            if (rest.isNotEmpty()) out += rest
        }
        return out
    }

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
        if (kokoroFailed || !installed(app)) return null
        return try {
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
            OfflineTts(assetManager = null, config = cfg).also {
                kokoro = it; kokoroLang = lang
                Logger.info(TAG, "Kokoro ready (${lang.name}) in ${System.currentTimeMillis() - started} ms")
            }
        } catch (t: Throwable) {
            Logger.warning(TAG, "Kokoro failed, using Android TTS", t)
            kokoroFailed = true
            null
        }
    }

    /** Gera e toca frase por frase: voz da nuvem (se configurada), senão a voz neural do aparelho. */
    private fun startPipeline(cloudCfg: CloudVoiceConfig?) {
        val lang = lang
        val texts = Channel<String>(Channel.UNLIMITED)
        textQueue = texts
        val queue = Channel<Pair<FloatArray, Int>>(capacity = 3)
        val pending = StringBuilder()
        job = scope.launch(Dispatchers.Default) {
            val producer = launch(synthDispatcher) { synthesizeInto(texts, queue, cloudCfg, lang, pending) }
            try { playQueue(queue, pending) } finally { producer.cancel() }
        }
    }

    /** Roda no synthDispatcher: transforma cada texto em áudio e fecha [out] no fim. */
    private suspend fun synthesizeInto(
        texts: ReceiveChannel<String>,
        out: SendChannel<Pair<FloatArray, Int>>,
        cloudCfg: CloudVoiceConfig?,
        lang: Lang,
        pending: StringBuilder
    ) {
        var useCloud = cloudCfg != null
        try {
            for (piece in texts) {
                for (p in sentences(piece)) {
                    if (!kotlin.coroutines.coroutineContext.isActive) break
                    var chunk: Pair<FloatArray, Int>? = null
                    if (useCloud && cloudCfg != null) {
                        chunk = try {
                            CloudTts.synthesize(cloudCfg, p, lang)
                        } catch (t: Throwable) {
                            if (t is kotlinx.coroutines.CancellationException) throw t
                            Logger.warning(TAG, "Cloud voice failed, using device voice", t)
                            useCloud = false
                            scope.launch(Dispatchers.Main) { onCloudError(t.message ?: t.javaClass.simpleName) }
                            null
                        }
                    }
                    if (chunk == null) {
                        val k = ensureKokoro()
                        if (k == null) {
                            //sem voz neural: o resto vai para a voz do Android
                            synchronized(pending) { pending.append(p).append(' ') }
                            continue
                        }
                        val audio = k.generate(text = when (lang) { Lang.PT -> SpokenPt.of(p); Lang.ZH -> SpokenZh.of(p); Lang.EN -> p }, sid = sid(lang), speed = 1.0f / pitch(lang))
                        chunk = audio.samples to (audio.sampleRate * pitch(lang)).toInt()
                    }
                    if (chunk.first.isNotEmpty()) out.send(chunk)
                }
            }
        } catch (t: Throwable) {
            if (t !is kotlinx.coroutines.CancellationException) Logger.warning(TAG, "Synthesis failed", t)
        } finally { out.close() }
    }

    /** Toca os pedaços de áudio na ordem; no fim fala com a voz do Android o que não deu para gerar. */
    private suspend fun playQueue(queue: ReceiveChannel<Pair<FloatArray, Int>>, pending: StringBuilder) = coroutineScope {
        var t: AudioTrack? = null
        var rate = 0
        var written = 0L
        try {
            for ((samples, r) in queue) {
                if (t == null) {
                    rate = r
                    t = newTrack(rate)
                    track = t
                    trackRate = rate
                    mouthTrack.clear()
                    playing = queue
                    t.play()
                    neuralPlaying = true
                    onSpeaking(true)
                    val sent = firstEnqueue
                    if (sent > 0L) {
                        val lat = (System.currentTimeMillis() - sent).toDouble().coerceIn(50.0, 3000.0)
                        latencyEma = latencyEma * 0.6 + lat * 0.4
                        firstEnqueue = 0L
                    }
                }
                val chunk = if (r == rate) samples else resample(samples, r, rate)
                mouthTrack.append(chunk, rate)
                var off = 0
                while (off < chunk.size && isActive) {
                    val n = t.write(chunk, off, chunk.size - off, AudioTrack.WRITE_BLOCKING)
                    if (n <= 0) break
                    off += n
                }
                written += chunk.size
            }
            if (t != null) while (isActive && t.playbackHeadPosition < written) delay(40)
            val rest = synchronized(pending) { pending.toString().trim() }
            if (isActive && rest.isNotEmpty()) scope.launch(Dispatchers.Main) { speakAndroid(rest) }
        } finally {
            neuralPlaying = false
            if (playing === queue) playing = null
            if (track === t) track = null
            t?.let { runCatching { it.stop() }; runCatching { it.release() } }
            onSpeaking(false)
        }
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
            .setBufferSizeInBytes(maxOf(min, rate / 5 * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    // ------------------- voz do Android -------------------
    private fun ensureAndroidTts() {
        if (tts != null) return
        tts = TextToSpeech(app) { st ->
            ttsReady = st == TextToSpeech.SUCCESS
            tts?.let { t ->
                val loc = lang.of(Locale("pt", "BR"), Locale.US, Locale.SIMPLIFIED_CHINESE)
                t.language = loc
                runCatching {
                    val voices = t.voices.orEmpty().filter {
                        it.locale.language == loc.language && (it.locale.country == loc.country || it.locale.country.isBlank())
                    }
                    fun female(v: android.speech.tts.Voice): Boolean {
                        val n = v.name.lowercase()
                        return "female" in n || "smtf" in n || "#f" in n || "-afs-" in n || "-pte-" in n || "-tpf-" in n || "-sfg-" in n || "-iob-" in n
                    }
                    (voices.firstOrNull { female(it) && !it.isNetworkConnectionRequired }
                        ?: voices.firstOrNull { female(it) }
                        ?: voices.firstOrNull { !it.isNetworkConnectionRequired })?.let { t.voice = it }
                }
                //tom natural: subir muito o tom deixa a voz robótica
                t.setPitch(1.06f)
                t.setSpeechRate(1.0f)
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { androidSpeaking = true; onSpeaking(true) }
                    override fun onDone(utteranceId: String?) { if (pendingAndroid.decrementAndGet() <= 0) { androidSpeaking = false; onSpeaking(false) } }
                    @Deprecated("Deprecated in Java") override fun onError(utteranceId: String?) { onDone(utteranceId) }
                })
                pending?.let { p -> pending = null; t.speak(p, TextToSpeech.QUEUE_FLUSH, null, "cryo-${System.nanoTime()}") }
            }
        }
    }

    /**
     * Voz do sistema desligada: sem a voz natural (offline) ou uma chave de voz na nuvem, a Hyoka
     * não fala nada (e a boca fica parada, porque ninguém liga o "falando").
     */
    @Suppress("UNUSED_PARAMETER")
    private fun speakAndroid(text: String) = Unit

    @Suppress("unused")
    private fun speakAndroidLegacy(text: String) {
        ensureAndroidTts()
        val t = tts ?: return
        //pedaços da mesma resposta entram na fila; uma resposta nova começa do zero
        val mode = if (androidStream && pendingAndroid.get() > 0) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH
        if (mode == TextToSpeech.QUEUE_FLUSH) pendingAndroid.set(0)
        pendingAndroid.incrementAndGet()
        if (ttsReady) t.speak(text, mode, null, "cryo-${System.nanoTime()}") else pending = (pending?.let { "$it " } ?: "") + text
    }
}
