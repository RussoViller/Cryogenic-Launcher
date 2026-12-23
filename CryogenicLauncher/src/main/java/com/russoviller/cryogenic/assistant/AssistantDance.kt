package com.russoviller.cryogenic.assistant

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import com.russoviller.cryogenic.utils.logging.Logger
import java.io.File
import java.io.IOException

/** "Dança pra mim": entende o pedido, a insistência e a desistência, dos jeitos que as pessoas falam. */
object DanceIntent {
    enum class Said { ASK, MAKE, DROP }

    private val dance = Regex("\\b(danc(a|as|ar|e|es|asse|ando|adinha|inha|inhas|arina)|dance|dances|dancing|dancer|coreografia|choreography|rebol(a|ar|e|ando)|requebr(a|ar|e)|passinhos?)\\b")
    private val her = Regex("\\b(voce|vc|ce|tu|te|ti|sua|seu|hyoka|ela|you|your|u)\\b")
    private val forMe = Regex("\\b((pra|para|p|por|pro) (mim|gente|nos|nois|eu)|pra (eu|gente) ver|aqui|ai|agora|comigo|for (me|us)|with me|here|now)\\b")
    private val want = Regex("\\b(quero|queria|quer|pode|poderia|consegue|sabe|faz|faca|fazer|bora|vai|vamos|vamo|manda|mostra|mostre|da pra|tem como|gostaria|duvido|desafio|solta|can|could|please|pls|let s|lets|show|do|i want|i wanna|i d like|would|dare)\\b")
    /** dança de outra coisa: do jogo, de um mod, de um vídeo; ou pergunta de como fazer */
    private val other = Regex("\\b(mods?|emotes?|papagaios?|parrots?|boneco|skins?|personagem|shaders?|servidor|servidores|server|servers|video|videos|youtube|tiktok|disco|discos|jukebox|vila|villagers?|aldeao|mobs?|escola|festa|aula|fortnite|roblox|danceteria|musica de)\\b")
    private val howTo = Regex("\\b(como|onde|aonde|quem|quando|por que|porque|o que e|que e|how|where|who|when|why|what is)\\b")
    private val praise = Regex("\\b(gostei|adorei|amei|gosta|curte|linda|lindo|bonita|legal|incrivel|parabens|arrasou|perfeita|foi|loved|liked|like|nice|great|cool|cute|amazing|awesome)\\b")
    private val meToo = Regex("\\beu (quero |vou |gosto de |sei |amo |to |estou |adoro |odeio )?danc|\\bi (want to |wanna |will |like to |love to |can |am )?danc")
    private val dont = Regex("\\b(nao|n|nunca|don t|dont|do not|never|not) (quero |precisa |preciso |precisava |vai |va |need to |have to |want you to |want )?(que (voce |vc |ce |tu )?)?(mais )?(danc|rebol)|\\b(para|pare|stop) de? ?(danc|rebol)")

    private val gaveUp = Regex("\\b(desist[a-z]*|deixa (pra la|quieto|isso|assim|baixo)|deixa|esquece[a-z]*|esquec[ae]|nao precisa|precisa nao|nao quero( mais)?|tanto faz|foi mal|desculpa[a-z]*|perdao|ta bom entao|ok entao|entendi|respeito|tudo bem|sem problemas?|cancela[a-z]*|never ?mind|forget (it|about it)|give up|sorry|my bad|cancel|no need|it s okay|it s ok|that s fine|fine then|don t want)\\b")
    private val keepOn = Regex("\\b(nao (vou |quero |pretendo )?(desist|deix|esquec)[a-z]*|nunca (vou )?desist[a-z]*|(won t|don t want to|not going to|never) (give up|forget))\\b")
    private val insist = Regex("\\b(sim|claro|vai|vaai|vamos|vamo|bora|anda|logo|faz|faca|por favor|pfv+r?|porfavor|pf|please|pls|quero|quero sim|insisto|manda|mando|ordeno|obedece|agora|deixa de|para de|so (uma|1)|uma vez|so um pouquinho|rapidinho|come on|do it|go|yes|yeah|yep|now|just once|i insist|i want|let s go|pode|obrig[a-z]*|tem que|vai ter que|eu te|duvido|medrosa|vergonha)\\b")

    /** [asked] = ela acabou de recusar e está esperando a decisão. null = a conversa é outra. */
    fun understand(text: String, asked: Boolean): Said? {
        val q = AssistantIntent.plain(text).replace('.', ' ').replace(Regex(" +"), " ").trim()
        if (q.isEmpty()) return null
        val about = dance.containsMatchIn(q)
        if (asked) {
            if (keepOn.containsMatchIn(q)) return Said.MAKE
            if (dont.containsMatchIn(q)) return Said.DROP
            if (about && !howTo.containsMatchIn(q) && !praise.containsMatchIn(q)) return Said.MAKE
            //uma resposta curta decide; uma frase comprida sobre outra coisa é outro assunto
            val short = q.count { it == ' ' } < 9
            if (short && gaveUp.containsMatchIn(q)) return Said.DROP
            if (short && Regex("^(nao|no|nah|nope|n|ah nao|ok|okay|ta|ta bom|ta certo|beleza|blz)$").matches(q)) return Said.DROP
            if (short && insist.containsMatchIn(q)) return Said.MAKE
            return null
        }
        if (!about || dont.containsMatchIn(q) || other.containsMatchIn(q)) return null
        //"como eu faço pra você dançar?" continua sendo um pedido
        val asks = Regex("\\b((voce|vc|ce|tu|you) (danc|dance)|te (ver|vejo) danc|ver (voce|vc|ce|tu) danc|see you danc)").containsMatchIn(q)
        if (asks && !praise.containsMatchIn(q)) return Said.ASK
        if (howTo.containsMatchIn(q) || praise.containsMatchIn(q) || meToo.containsMatchIn(q)) return null
        val words = q.split(' ').size
        return if (words <= 3 || her.containsMatchIn(q) || forMe.containsMatchIn(q) || want.containsMatchIn(q)) Said.ASK else null
    }
}

/** As falas dela sobre dançar. */
object DanceLines {
    const val REFUSE_PT = "O quê!? Você quer que eu dance aqui pra você ver!? Nem pensar!!!"
    const val REFUSE_EN = "What!? You want me to dance here for you to watch!? No way!!!"
    val againPt = listOf(
        "De novo essa história de dançar!? Nem pensar!!!",
        "Outra dança!? Tá achando que eu sou o quê, hein!? Nem pensar!!!",
        "Dançar!? Eu!? De jeito nenhum! Que vergonha!!!",
        "Hunf! Eu já falei que não vou ficar dançando pra você!")
    val againEn = listOf(
        "The dancing thing again!? No way!!!",
        "Another dance!? What do you think I am, huh!? No way!!!",
        "Dance!? Me!? Absolutely not! How embarrassing!!!",
        "Hmph! I already told you I'm not dancing for you!")
    /** desistiram da ideia */
    val relievedPt = listOf(
        "Desistiu da ideia? Aii, que bom!",
        "Não vai mais querer que eu dance? Ufa!",
        "Não quer mais me ver dançar? Então tá!",
        "Ufa... Eu ia morrer de vergonha!",
        "Desistiu? Aii, obrigada, meu bem! Vamos falar de outra coisa.",
        "Ufa, essa foi por pouco! Esquece essa história, tá?",
        "Já desistiu? Nossa, que fácil... Quer dizer, ainda bem!",
        "Aii, que alívio! Você é um amor, sabia?")
    val relievedEn = listOf(
        "You gave up on it? Aww, thank goodness!",
        "You don't want me to dance anymore? Phew!",
        "You don't want to see me dance anymore? Okay then!",
        "Phew... I would have died of embarrassment!",
        "Phew, that was close! Let's forget about this, okay?",
        "Gave up already? Wow, that was easy... I mean, thank goodness!")
    /** vai dançar, reclamando */
    val grumblePt = listOf(
        "Aff... Tá bom, tá bom! Mas é só dessa vez, viu!?",
        "Ai, que vergonha! Tá, eu danço. Mas não ri de mim, hein!",
        "Hunf! Que insistente! Eu danço, mas se contar pra alguém eu te congelo!",
        "Eu não acredito que você vai me fazer passar por isso... Tá bom, eu danço!",
        "Tá, tá, eu danço! Mas olha bem, porque não vai ter de novo!")
    val grumbleEn = listOf(
        "Ugh... Fine, fine! But only this once, okay!?",
        "This is so embarrassing! Fine, I'll dance. But don't you laugh at me!",
        "Hmph! You're so stubborn! I'll dance, but if you tell anyone I'll freeze you!",
        "I can't believe you're making me do this... Fine, I'll dance!",
        "Okay, okay, I'll dance! But watch closely, because I won't do it again!")
    val donePt = listOf(
        "Pronto, dancei! Tá feliz agora!?",
        "Ufa, cansei! E aí, gostou? N-não que eu me importe!",
        "Prontinho! E não conta pra ninguém, tá?",
        "Até que foi divertido... Mas não acostuma, hein!")
    val doneEn = listOf(
        "There, I danced! Happy now!?",
        "Phew, I'm tired! So, did you like it? N-not that I care!",
        "All done! And don't tell anyone, okay?",
        "That was actually fun... But don't get used to it!")
    val stoppedPt = listOf("Ué, já cansou de ver? Melhor pra mim!", "Mandou parar logo na melhor parte! Hunf!", "Parei, parei! Que alívio!")
    val stoppedEn = listOf("Oh, tired of watching already? Better for me!", "You stopped me at the best part! Hmph!", "Okay, I stopped! What a relief!")

    private val used = ArrayDeque<String>()
    /** Sorteia sem repetir as últimas. */
    fun pick(l: List<String>): String {
        val fresh = l.filter { it !in used }.ifEmpty { l }
        return fresh.random().also { used.addLast(it); while (used.size > 12) used.removeFirst() }
    }
}

/**
 * A música da dança: a trilha do Launcher (composta para ela) ou um áudio que a pessoa escolheu, copiado só para os dados do
 * Launcher neste aparelho. O tempo que ela devolve é o do som que está saindo, para os passos caírem na batida.
 */
class DanceMusic(private val context: Context) {
    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    /** é o áudio da pessoa: não acaba junto com a dança, então precisa baixar o volume no fim */
    var custom = false; private set
    private var volume = 1f

    fun prepare() {
        custom = false
        val own = file(context).takeIf { it.isFile && it.length() > 0 }
        if (own != null) runCatching { player = open { setDataSource(own.absolutePath) }; custom = true }.onFailure { Logger.warning(TAG, "Custom dance music failed, using the default", it) }
        if (player == null) runCatching {
            player = context.assets.openFd(ASSET).use { fd -> open { setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) } }
        }.onFailure { Logger.warning(TAG, "Dance music unavailable", it) }
    }

    private fun open(source: MediaPlayer.() -> Unit): MediaPlayer {
        val p = MediaPlayer()
        try {
            p.setAudioAttributes(ATTRIBUTES); p.source(); p.prepare()
            return p
        } catch (t: Throwable) { p.release(); throw t }
    }

    fun start() {
        val p = player ?: return
        runCatching {
            val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(ATTRIBUTES).build().also { manager.requestAudioFocus(it) }
        }
        runCatching { p.start() }.onFailure { Logger.warning(TAG, "Dance music did not start", it) }
    }

    /** Segundos de música que já saíram no alto-falante; negativo = ainda não começou (ou não há música). */
    fun position(): Float {
        val p = player ?: return -1f
        return runCatching {
            val at = p.timestamp
            if (at == null || at.mediaClockRate <= 0f) return@runCatching -1f
            (at.anchorMediaTimeUs / 1e6f + (System.nanoTime() - at.anchorSystemNanoTime) / 1e9f * at.mediaClockRate).coerceAtLeast(0f)
        }.getOrDefault(-1f)
    }

    fun pause() { runCatching { player?.takeIf { it.isPlaying }?.pause() } }
    fun resume() { runCatching { player?.start() } }
    fun volume(v: Float) { volume = v.coerceIn(0f, 1f); runCatching { player?.setVolume(volume, volume) } }

    fun release() {
        player?.let { p -> runCatching { p.stop() }; runCatching { p.release() } }
        player = null
        focus?.let { f -> runCatching { (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(f) } }
        focus = null
    }

    companion object {
        private const val TAG = "DanceMusic"
        private const val ASSET = "companion/danca_hyoka.ogg"
        private const val MAX_BYTES = 40L * 1024 * 1024
        private val ATTRIBUTES = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        //fora da pasta "hyoka", que guarda a conversa e é apagada ao sair da sala
        private fun file(context: Context) = File(context.filesDir, "hyoka_danca/musica")

        /** Copia o áudio escolhido para os dados do Launcher e confere se ele toca. Devolve o nome, ou null se não deu. */
        fun use(context: Context, uri: Uri): String? {
            val target = file(context); val temp = File(target.parentFile, "novo")
            return runCatching {
                target.parentFile?.mkdirs()
                val input = context.contentResolver.openInputStream(uri) ?: throw IOException("cannot open $uri")
                input.use { i ->
                    temp.outputStream().use { o ->
                        val buf = ByteArray(1 shl 16); var total = 0L
                        while (true) { val n = i.read(buf); if (n < 0) break; total += n; if (total > MAX_BYTES) throw IOException("audio too big"); o.write(buf, 0, n) }
                    }
                }
                val probe = MediaPlayer()
                try { probe.setDataSource(temp.absolutePath); probe.prepare() } finally { probe.release() }
                target.delete()
                if (!temp.renameTo(target)) throw IOException("cannot save the audio")
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    ?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment ?: "audio"
            }.onFailure { temp.delete(); Logger.warning(TAG, "Dance music rejected", it) }.getOrNull()
        }

        fun reset(context: Context) { file(context).delete() }
    }
}
