/*
 * Cryogenic Launcher - Discord Rich Presence.
 * Copyright (C) 2026 RussoViller
 *
 * Based on the Discord Social SDK RPC approach used by Aerix Launcher
 * (https://github.com/entitybrian69-bit/Aerix-launcher, GPL-3.0) and the AIDL interfaces
 * reverse-engineered by Nightdavisao (antisocialcord-kt, MIT).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.russoviller.cryogenic.discord

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.res.Configuration
import android.os.Handler
import android.os.IBinder
import android.os.LocaleList
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.HandlerCompat
import com.discord.socialsdk.rpc.IDiscordRpcCallback
import com.discord.socialsdk.rpc.IDiscordRpcConnection
import com.discord.socialsdk.rpc.IDiscordRpcService
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object CryoDiscordPresence {
    private const val TAG = "CryoDiscordPresence"
    private const val ACTION = "com.discord.socialsdk.rpc.IDiscordRpcService"
    private const val RPC_VERSION = "1"
    private const val HANDLER_PID = 1
    private const val LARGE_IMAGE_KEY = "cryogenic"
    private const val LARGE_IMAGE_ASSET_ID = 1569439131594002493L
    private const val LARGE_IMAGE_TEXT = "Cryogenic Launcher"
    /** Botão do status: leva às versões do Launcher no GitHub (texto no idioma do Launcher). */
    private const val DOWNLOAD_LABEL_FALLBACK = "Download"
    private const val DOWNLOAD_URL = "https://github.com/RussoViller/Cryogenic-Launcher/releases"
    /** O Discord aceita 5 mudanças a cada 20 s: 4 são do status, e a última fica para apagar. */
    private const val SENDS_PER_WINDOW = 4
    private const val SEND_WINDOW_MS = 20_500L
    private const val SEND_GAP_MS = 1_000L
    private const val RATE_LIMIT_BACKOFF_MS = 20_000L
    private const val MAX_TRACKED_FRAMES = 16
    private const val CLOSE_INVALID_CLIENT_ID = 4000
    /** O app do Discord pode estar abrindo do zero só para atender. */
    private const val READY_TIMEOUT_MS = 25_000L
    /** Um ID colocado pela pessoa que nunca responde é deixado de lado; os do Launcher, não (é o Discord que está lento ou parado). */
    private const val MAX_READY_ATTEMPTS = 2
    /** Sem resposta do Discord a um status: manda de novo, uma vez. */
    private const val ANSWER_TIMEOUT_MS = 6_000L
    private const val CONFIRM_MS = 6_000L

    /** Apagar: quanto esperar a resposta, quantas vezes tentar e o intervalo quando ele diz que são mudanças demais. */
    private const val CLEAR_ANSWER_MS = 1_500L
    private const val CLEAR_TRIES = 4
    private const val CLEAR_LIMITED_MS = 5_000L
    /** Depois de apagar, a ligação segue aberta um pouco: solto na mesma hora, o Discord pode ser congelado pelo Android antes de avisar o servidor dele. */
    private const val HOLD_AFTER_CLEAR_MS = 4_000L

    /** Reconexão: começa em 15 s (30 s com o jogo aberto) e dobra até 15 min. Só volta ao começo depois de 2 min de ligação firme. */
    private const val RETRY_LAUNCHER_MS = 15_000L
    private const val RETRY_GAME_MS = 30_000L
    private const val RETRY_MOST_MS = 15 * 60_000L
    private const val STABLE_MS = 2 * 60_000L
    private const val TEXT_LIMIT = 128

    const val CRYOGENIC_APP_ID = 1568342132098465953L
    const val MINECRAFT_PRIMARY_APP_ID = 1402418491272986635L
    const val MINECRAFT_LEGACY_APP_ID = 356875570916753438L

    private val DISCORD_PACKAGES = listOf("com.discord", "cocobo1.pupu.app")

    enum class Status { DISABLED, NOT_INSTALLED, CONNECTING, WAITING, CONNECTED, ERROR }

    data class Snapshot(val status: Status, val appId: Long = 0L, val message: String? = null)

    private val _status = MutableStateFlow(Snapshot(Status.DISABLED))
    val status: StateFlow<Snapshot> = _status.asStateFlow()

    /**
     * Toda a conversa com o Discord roda numa thread própria. As chamadas ao serviço do Discord
     * (sendFrame) são síncronas entre processos: na thread principal, cada troca de página
     * esperava o Discord responder e a tela travava.
     */
    private val main = Handler(
        android.os.HandlerThread("cryo-discord", android.os.Process.THREAD_PRIORITY_BACKGROUND)
            .apply { start() }
            .looper
    )
    private var appContext: Context? = null
    /** O contexto dos textos enviados ao Discord (ver [inLauncherLanguage]). */
    private var textContext: Context? = null

    /**
     * [context] no idioma escolhido no Launcher (sem escolha, no do celular). Antes do Android 13 só algumas telas recebem esse idioma: o
     * gerenciador de arquivos, que é outro processo, e o applicationContext ficam no do celular, e o botão e os textos saíam nele.
     */
    fun inLauncherLanguage(context: Context): Context {
        val chosen = runCatching { AppCompatDelegate.getApplicationLocales().toLanguageTags() }.getOrDefault("")
            .ifEmpty { runCatching { AllSettings.launcherLanguage.getValue().tag }.getOrDefault("") }
        return runCatching {
            val config = Configuration(context.resources.configuration)
            if (chosen.isNotEmpty()) config.setLocales(LocaleList.forLanguageTags(chosen))
            context.applicationContext.createConfigurationContext(config)
        }.getOrDefault(context)
    }

    private fun localized(): Context? = textContext ?: appContext

    private fun downloadLabel(): String =
        runCatching { localized()?.getString(R.string.cryo_discord_download_button) }
            .getOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.take(32) ?: DOWNLOAD_LABEL_FALLBACK

    /**
     * Uma conversa com o Discord. Cada uma tem o próprio callback: antes todas usavam o mesmo, e o aviso de fechamento de uma antiga
     * derrubava a referência da nova, que ficava com o status aberto lá e sem ninguém para apagar.
     */
    private class Session(val appId: Long) : IDiscordRpcCallback.Stub() {
        var remote: IDiscordRpcConnection? = null
        var ready = false
        /** Há um status mandado por aqui que ainda não foi apagado. */
        var showing = false

        override fun onFrame(frame: String?) {
            if (frame != null) post("frame") { if (session === this) handleFrame(this, frame) }
        }

        override fun onClose(code: Int, message: String?) = post("close") {
            if (session === this) handleClose(this, code, message) else logI("Late close of an old connection ignored ($code ${message.orEmpty()})")
        }
    }

    /** A ligação com o serviço do app do Discord. Uma queda chega por até quatro caminhos; só o primeiro conta (ver [lost]). */
    private class Link(val context: Context) : ServiceConnection {
        var service: IDiscordRpcService? = null
        var binder: IBinder? = null
        val since = SystemClock.elapsedRealtime()
        var readyAt = 0L
        val death = IBinder.DeathRecipient { post("death") { lost(this, "the Discord process ended") } }

        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) = post("bound") { if (link === this) onBound(this, name, binder) }
        override fun onServiceDisconnected(name: ComponentName?) = post("disconnected") { lost(this, "the Discord service disconnected") }
        override fun onBindingDied(name: ComponentName?) = post("binding died") { lost(this, "the Discord app was updated or replaced") }
        override fun onNullBinding(name: ComponentName?) = post("null binding") { lost(this, "Discord refused the binding") }
    }

    private var link: Link? = null
    private var session: Session? = null
    private val ready get() = session?.ready == true
    private var wanted = false

    /** Apagando o status para soltar o Discord (ver [finish]). */
    private var finishing = false
    private var clearNonce: String? = null
    private var clearTries = 0
    /** Zera quando não há mais nada deste processo no Discord. */
    @Volatile
    private var cleared = CountDownLatch(0)

    /** Nada que aconteça aqui pode derrubar o Launcher ou o jogo: um erro nesta thread fica nela, e no log. */
    private fun post(what: String, delayMs: Long = 0L, token: Any? = null, block: () -> Unit) {
        HandlerCompat.postDelayed(main, { runCatching(block).onFailure { logW("Step '$what' failed", it) } }, token, delayMs)
    }

    private enum class ImageMode { ASSET_URL, ASSET_ID, ASSET_KEY, NONE }

    private class SentFrame(
        val appId: Long,
        val imageMode: ImageMode,
        val frame: String,
        val serverIcon: Boolean = false,
        val button: Boolean = false
    )

    private var imageMode = ImageMode.ASSET_URL
    private val sentFrames = LinkedHashMap<String, SentFrame>()
    /** Quando saíram as últimas mudanças (para não passar do limite do Discord). */
    private val sends = ArrayDeque<Long>()
    private var limitedUntil = 0L
    private var readyAttempts = 0
    /** Quedas e recusas seguidas, sem uma ligação firme no meio. */
    private var failures = 0
    /** Antes disso não vale tentar de novo por conta própria. */
    private var nextTry = 0L
    private val rejectedIds = HashSet<Long>()

    /** O jogo ou o gerenciador de arquivos está assumindo o status. */
    @Volatile
    private var handingOff = false
    /** A tela do Launcher está aberta: só ela muda o status (uma troca de seção atrasada não o traz de volta). */
    @Volatile
    private var onScreen = false

    private var inGame = false
    /** Uma linha do status: um texto do Launcher, escrito no idioma dele só na hora de mandar, ou um já pronto (nome da versão, servidor). */
    private class Line(@param:StringRes val res: Int = 0, val plain: String = "")
    private fun Line.text(): String = if (res != 0) runCatching { localized()?.getString(res) }.getOrNull().orEmpty() else plain

    private var details = Line()
    private var state = Line()
    private var startedAt = 0L

    /** Endereço público do servidor em que a pessoa está (ícone grande no Discord), ou null. */
    private var serverAddress: String? = null
    /** O Discord recusou a imagem do servidor: volta a usar só a imagem do Launcher. */
    private var serverIconRejected = false
    /** O Discord recusou o botão "Baixar" nesta conexão: manda sem ele. */
    private var buttonsRejected = false

    /** Música que está tocando no player do Launcher (null = nada tocando). */
    private var listening: String? = null
    private var pendingListening: String? = null

    private const val MUSIC = "music"

    private fun applyListening() {
        if (listening == pendingListening) return
        listening = pendingListening
        if (ready) sendActivity()
        confirmLater()
    }

    /**
     * Player de música do Launcher: mostra "Ouvindo: música" abaixo da linha principal.
     * Ao parar, espera um pouco antes de tirar (troca de faixa e carregamento não piscam o status).
     */
    fun setListening(title: String?) {
        post("music") {
            pendingListening = title?.trim()?.takeIf { it.isNotEmpty() }
            cancel(MUSIC)
            if (pendingListening != null) applyListening() else again(MUSIC, 2_000L) { applyListening() }
        }
    }

    private fun showMusic(): Boolean = runCatching { AllSettings.cryoDiscordShowMusic.getValue() }.getOrDefault(true)

    private fun listeningText(): String? {
        val song = listening ?: return null
        if (!showMusic()) return null
        val ctx = localized() ?: return "Listening: $song"
        return ctx.getString(R.string.cryo_discord_listening, song)
    }

    private fun serverIconUrl(address: String) = "https://api.mcsrvstat.us/icon/$address"

    private fun logI(msg: String) = Logger.info(TAG, msg)
    private fun logW(msg: String, t: Throwable? = null) = Logger.warning(TAG, msg, t)

    private fun largeImageUrl(appId: Long) = "https://cdn.discordapp.com/app-assets/$appId/$LARGE_IMAGE_ASSET_ID.png?size=1024"

    private fun publishStatus(status: Status, message: String? = null) {
        _status.value = Snapshot(status, session?.appId ?: 0L, message)
    }

    private const val READY = "ready"
    private const val RETRY = "retry"
    private const val CONFIRM = "confirm"
    private const val FLUSH = "flush"
    private const val ANSWER = "answer"
    private const val FINISH = "finish"
    private const val HOLD = "hold"

    private fun cancel(vararg tokens: String) = tokens.forEach { main.removeCallbacksAndMessages(it) }

    private fun again(token: String, delayMs: Long, block: () -> Unit) {
        cancel(token)
        post(token, delayMs, token, block)
    }

    fun isDiscordInstalled(context: Context): Boolean = resolveService(context.applicationContext) != null

    private fun enabled(): Boolean = runCatching { AllSettings.cryoDiscordPresence.getValue() }.getOrDefault(false)

    private fun customAppId(): Long? =
        runCatching { AllSettings.cryoDiscordAppId.getValue() }.getOrDefault("")
            .trim().trim('"', '\'')
            .takeIf { it.length in 15..20 }
            ?.toLongOrNull()?.takeIf { it > 0L }

    private fun desiredAppId(): Long? {
        val candidates = buildList {
            customAppId()?.let { add(it) }
            add(CRYOGENIC_APP_ID)
            add(MINECRAFT_PRIMARY_APP_ID)
            add(MINECRAFT_LEGACY_APP_ID)
        }
        return candidates.firstOrNull { it !in rejectedIds }
    }

    private fun usingMinecraftId(id: Long) = id == MINECRAFT_PRIMARY_APP_ID || id == MINECRAFT_LEGACY_APP_ID

    private fun resolveService(context: Context): Intent? {
        val pm = context.packageManager
        for (pkg in DISCORD_PACKAGES) {
            val intent = Intent(ACTION).setPackage(pkg)
            val found = runCatching { pm.queryIntentServices(intent, 0) }.getOrNull()
            if (!found.isNullOrEmpty()) {
                val info = found.first().serviceInfo
                return Intent(ACTION).setComponent(ComponentName(info.packageName, info.name))
            }
        }
        return null
    }

    /** Liga (ou reaproveita a ligação) e mostra o status atual. [now] = sem esperar o intervalo depois de uma queda. */
    private fun attach(context: Context, now: Boolean = false) {
        val app = context.applicationContext
        appContext = app
        if (!enabled()) {
            publishStatus(Status.DISABLED)
            return
        }
        //caiu há pouco: trocar de seção não fura o intervalo. A tentativa já marcada mostra o que valer na hora
        if (link == null && !now && SystemClock.elapsedRealtime() < nextTry) return
        cancel(RETRY)
        if (finishing) {
            //estava soltando o Discord e já é preciso dele de novo: aproveita a mesma ligação
            finishing = false
            clearNonce = null
            cancel(FINISH)
            cleared.countDown()
        }
        cancel(HOLD)
        link?.let {
            if (it.service != null) connectDesired()
            return
        }
        val intent = resolveService(app)
        if (intent == null) {
            logI("Discord app with RPC service not found")
            publishStatus(Status.NOT_INSTALLED)
            return
        }
        publishStatus(Status.CONNECTING)
        //BIND_WAIVE_PRIORITY, só com o jogo aberto: a ligação não sobe a prioridade do Discord. Sem isso o Android não podia
        //fechá-lo para liberar RAM, e em celulares de 4 GB o jogo era encerrado por falta de memória (LOW_MEMORY) no lugar dele.
        //O preço é o Discord poder ser fechado a qualquer momento (DeadObjectException): é uma queda esperada, tratada em [lost].
        //No Launcher não há essa disputa, e com a prioridade normal ele não é congelado antes de apagar o status.
        val flags = Context.BIND_AUTO_CREATE or if (inGame) Context.BIND_WAIVE_PRIORITY else 0
        val next = Link(app)
        link = next
        val bound = runCatching { app.bindService(intent, next, flags) }.onFailure { logW("Could not bind the Discord service", it) }
        if (bound.getOrDefault(false)) logI("Binding ${intent.component?.packageName} (${if (inGame) "game" else "launcher"}, failures so far: $failures)")
        else lost(next, bound.exceptionOrNull()?.message ?: "Android did not bind the Discord service")
    }

    private fun onBound(from: Link, name: ComponentName?, binder: IBinder?) {
        if (binder == null) return lost(from, "Discord returned an empty binder")
        from.binder = binder
        from.service = IDiscordRpcService.Stub.asInterface(binder)
        //morreu entre a ligação e aqui: linkToDeath avisa com uma exceção
        runCatching { binder.linkToDeath(from.death, 0) }.onFailure { return lost(from, "the Discord process ended while binding", it) }
        logI("Bound to Discord RPC service: $name (${SystemClock.elapsedRealtime() - from.since} ms)")
        connectDesired()
    }

    private fun connectDesired() {
        if (!wanted || !enabled()) return
        val current = link ?: return
        val rpc = current.service ?: return
        val desired = desiredAppId()
        if (desired == null) {
            publishStatus(Status.ERROR, "Discord rejected every application ID")
            return
        }
        session?.let {
            if (it.appId == desired) {
                if (it.ready) sendActivity()
                return
            }
            closeSession("changing the application ID")
        }
        val next = Session(desired)
        session = next
        val remote = try {
            rpc.connect(desired, RPC_VERSION, next)
        } catch (e: Exception) {
            //o processo do Discord caiu no meio: não é uma recusa. Contar como recusa descartava o ID do Launcher, e o status
            //passava a sair como "Minecraft" até ele ser reaberto
            return lost(current, "connect($desired) failed", e)
        }
        if (remote == null) {
            session = null
            logW("Discord refused the application ID $desired")
            rejectedIds.add(desired)
            if (desiredAppId() != null) connectDesired() else lost(current, "Discord rejected every application ID")
            return
        }
        next.remote = remote
        publishStatus(Status.WAITING)
        again(READY, READY_TIMEOUT_MS) {
            if (session !== next || next.ready) return@again
            readyAttempts++
            if (desired == customAppId() && readyAttempts >= MAX_READY_ATTEMPTS) {
                logW("The custom application ID $desired never answered; using the Launcher's")
                rejectedIds.add(desired)
                readyAttempts = 0
                closeSession("no READY")
                connectDesired()
            } else lost(current, "no READY for $desired in $READY_TIMEOUT_MS ms (attempt $readyAttempts)")
        }
    }

    private fun handleFrame(from: Session, frame: String) {
        val json = runCatching { JSONObject(frame) }.getOrNull()
        val evt = json?.optString("evt").orEmpty()
        val cmd = json?.optString("cmd").orEmpty()
        when {
            evt == "READY" || (json == null && frame.contains("\"READY\"")) -> {
                cancel(READY)
                from.ready = true
                readyAttempts = 0
                link?.readyAt = SystemClock.elapsedRealtime()
                logI("Discord READY for ${from.appId}")
                publishStatus(Status.WAITING)
                sendActivity()
                confirmLater()
            }
            evt == "ERROR" || (json == null && frame.contains("\"ERROR\"")) -> handleError(from, json, cmd, frame)
            cmd == "SET_ACTIVITY" -> {
                val nonce = json?.optString("nonce").orEmpty()
                if (nonce.isNotEmpty() && nonce == clearNonce) {
                    from.showing = false
                    letGo("Discord confirmed that the status is gone")
                    return
                }
                val sent = sentFrames.remove(nonce)
                if (sentFrames.isEmpty()) cancel(ANSWER)
                val assets = json?.optJSONObject("data")?.optJSONObject("assets")
                logI("SET_ACTIVITY accepted by ${from.appId} (image=${sent?.imageMode}, assets=$assets)")
                if (!finishing) publishStatus(Status.CONNECTED)
            }
        }
    }

    private fun handleError(from: Session, json: JSONObject?, cmd: String, frame: String) {
        val data = json?.optJSONObject("data")
        val code = data?.optInt("code", -1) ?: -1
        val message = data?.optString("message")?.takeIf { it.isNotBlank() } ?: frame.take(160)
        val nonce = json?.optString("nonce").orEmpty()
        val sent = sentFrames.remove(nonce)
        if (sentFrames.isEmpty()) cancel(ANSWER)
        logW("Discord RPC ERROR for cmd=$cmd app=${from.appId} code=$code message=$message")
        logW("Discord RPC ERROR frame: $frame")
        if (sent != null) logW("Rejected frame (image=${sent.imageMode}, app=${sent.appId}): ${sent.frame}")
        if (cmd != "SET_ACTIVITY") {
            publishStatus(Status.ERROR, message)
            return
        }
        val lower = message.lowercase()
        val limited = "rate" in lower || "limit" in lower || "too many" in lower
        if (finishing) {
            if (nonce.isEmpty() || nonce == clearNonce) clearAgain("Discord refused to clear the status: $message", if (limited) CLEAR_LIMITED_MS else 0L)
            return
        }
        when {
            limited -> {
                logW("SET_ACTIVITY rate limited, retrying in ${RATE_LIMIT_BACKOFF_MS}ms with the same image")
                limitedUntil = SystemClock.elapsedRealtime() + RATE_LIMIT_BACKOFF_MS
                sendActivity()
            }
            sent != null && sent.button && "button" in lower -> {
                logW("Discord rejected the download button; sending without it")
                buttonsRejected = true
                sendActivity()
            }
            sent != null && sent.serverIcon && isImageError(lower) -> {
                logW("Discord rejected the server icon; using the launcher image only")
                serverIconRejected = true
                sendActivity()
            }
            sent != null && sent.imageMode != ImageMode.NONE && isImageError(lower) -> {
                val next = when (sent.imageMode) {
                    ImageMode.ASSET_URL -> ImageMode.ASSET_ID
                    ImageMode.ASSET_ID -> ImageMode.ASSET_KEY
                    else -> ImageMode.NONE
                }
                logW("Discord rejected image mode ${sent.imageMode}; switching to $next")
                if (next.ordinal > imageMode.ordinal) imageMode = next
                if (next == ImageMode.NONE) publishStatus(Status.ERROR, message)
                sendActivity()
            }
            else -> publishStatus(Status.ERROR, message)
        }
    }

    private fun isImageError(lower: String): Boolean =
        listOf("asset", "image", "large", "small", "url", "media", "external").any { it in lower }

    private fun handleClose(from: Session, code: Int, message: String?) {
        logI("Discord closed RPC for ${from.appId}: $code $message")
        cancel(READY, ANSWER, FLUSH, CONFIRM)
        sentFrames.clear()
        session = null
        if (finishing) return letGo("Discord closed the connection")
        if (!wanted) return
        val lower = message.orEmpty().lowercase()
        if (code == CLOSE_INVALID_CLIENT_ID || "client id" in lower || "client_id" in lower) {
            rejectedIds.add(from.appId)
            publishStatus(Status.ERROR, "Invalid application ID ${from.appId} ($code)")
            connectDesired()
        } else link?.let { lost(it, "Discord closed the connection ($code ${message.orEmpty()})".trim()) }
    }

    /**
     * A ligação caiu. O Android avisa a mesma queda por vários lados (a chamada que falhou, a morte do processo, o serviço que se
     * desligou): o primeiro limpa tudo, e os outros não encontram mais esta ligação. O Discord que caiu leva o status junto.
     */
    private fun lost(from: Link, reason: String, cause: Throwable? = null) {
        if (link !== from) return
        val now = SystemClock.elapsedRealtime()
        val firm = from.readyAt != 0L && now - from.readyAt >= STABLE_MS
        val stood = if (from.readyAt == 0L) "never ready" else "ready for ${(now - from.readyAt) / 1000} s"
        release()
        if (finishing) {
            logI("Discord went away while the status was being cleared: $reason ($stood)")
            done()
            return
        }
        if (!wanted) {
            logI("Discord went away: $reason ($stood)")
            return
        }
        failures = if (firm) 1 else failures + 1
        val delay = retryDelay(failures, inGame)
        nextTry = now + delay
        logW("Discord connection lost: $reason ($stood, ${if (inGame) "game" else "launcher"}, failure $failures, next try in ${delay / 1000} s)", cause)
        publishStatus(Status.ERROR, reason)
        again(RETRY, delay) { appContext?.let { if (wanted) attach(it, now = true) } }
    }

    /** Ligar de novo acorda o app do Discord inteiro: com o jogo aberto e pouca RAM, insistir a cada poucos segundos travava o jogo. */
    internal fun retryDelay(failures: Int, inGame: Boolean): Long =
        ((if (inGame) RETRY_GAME_MS else RETRY_LAUNCHER_MS) shl (failures - 1).coerceIn(0, 6)).coerceAtMost(RETRY_MOST_MS)

    /** Uma mudança que se perca no caminho não pode deixar o status antigo para sempre: manda o atual mais uma vez, depois da última. */
    private fun confirmLater(): Unit = again(CONFIRM, CONFIRM_MS) {
        if (!ready) return@again
        //é só uma garantia: não gasta a vez de uma mudança de verdade
        val now = SystemClock.elapsedRealtime()
        if (sends.count { now - it < SEND_WINDOW_MS } <= SENDS_PER_WINDOW / 2) sendActivity() else confirmLater()
    }

    /** Última seção do Launcher enviada (para reenviar a mesma ao voltar do jogo). */
    @Volatile
    var lastLauncherSection: Int? = null
        private set

    /** A pessoa está no Launcher; [section] diz em que parte dele. [opened] = a tela acabou de aparecer (ao abrir ou ao voltar do jogo). */
    fun inLauncher(context: Context, @StringRes section: Int, opened: Boolean = false) {
        lastLauncherSection = section
        if (opened) {
            handingOff = false
            onScreen = true
        } else if (handingOff || !onScreen) return
        val app = context.applicationContext
        val texts = inLauncherLanguage(context)
        post("in launcher") {
            //saiu da tela antes de chegar a vez deste
            if (handingOff || !onScreen) return@post
            textContext = texts
            appContext = app
            wanted = true
            inGame = false
            serverAddress = null
            details = Line(R.string.cryo_discord_in_launcher)
            state = Line(section)
            if (startedAt == 0L) startedAt = System.currentTimeMillis()
            show(app, now = opened)
        }
    }

    /** O que mostrar mudou: manda agora, ou liga primeiro. */
    private fun show(app: Context, now: Boolean = true) {
        attach(app, now)
        confirmLater()
    }

    fun playing(context: Context, playingDetails: String, playingState: String) {
        val app = context.applicationContext
        val texts = inLauncherLanguage(context)
        post("playing") {
            textContext = texts
            appContext = app
            wanted = true
            inGame = true
            serverAddress = null
            details = Line(plain = playingDetails)
            state = Line(plain = playingState)
            startedAt = System.currentTimeMillis()
            show(app)
        }
    }

    /** Troca só a linha de baixo do status (ex.: servidor em que está jogando), mantendo o resto. */
    fun updatePlayingState(playingState: String, serverIconAddress: String? = null) = post("place") {
        if (!inGame || !wanted || (state.plain == playingState && serverAddress == serverIconAddress)) return@post
        state = Line(plain = playingState)
        serverAddress = serverIconAddress
        if (ready) sendActivity()
        confirmLater()
    }

    /** O jogo (ou o gerenciador de arquivos) vai abrir e tem o status dele: o do Launcher sai antes, senão ficaria preso atrás. */
    fun handoffToGame() {
        handingOff = true
        finish("another screen of the Launcher takes over")
    }

    /** A tela do Launcher saiu da frente. */
    fun launcherStopped() {
        onScreen = false
        if (!handingOff) finish("the Launcher left the screen")
    }

    fun stop() = finish("closed")

    /**
     * O processo vai acabar agora: apaga o status e espera o Discord confirmar, até [timeoutMs]. Um processo que morre sem avisar pode
     * deixar o último status aberto no Discord.
     */
    fun stopAndWait(timeoutMs: Long) {
        if (Looper.myLooper() == main.looper) return
        val asked = CountDownLatch(1)
        finish("the process is ending") { asked.countDown() }
        val until = SystemClock.elapsedRealtime() + timeoutMs
        val gone = runCatching { asked.await(timeoutMs, TimeUnit.MILLISECONDS) && cleared.await((until - SystemClock.elapsedRealtime()).coerceAtLeast(0L), TimeUnit.MILLISECONDS) }.getOrDefault(false)
        if (!gone) logW("The process is ending and Discord has not confirmed yet ($timeoutMs ms)")
    }

    /**
     * Tira o status do Discord e solta a ligação, nesta ordem: apagar, esperar a confirmação, desligar e só depois de uns segundos
     * soltar o serviço. Antes o pedido saía sem a parte que diz "nenhuma atividade", ninguém olhava a resposta e a ligação era cortada
     * em 0,4 s: se o pedido se perdesse, o Discord continuava mostrando o que já tinha acabado.
     */
    private fun finish(why: String, asked: () -> Unit = {}) = post("finish") {
        wanted = false
        startedAt = 0L
        cancel(RETRY, CONFIRM, FLUSH, ANSWER, READY)
        //sem conversa nem ligação a caminho, já não há nada deste processo no Discord
        if (!finishing && (session != null || link?.let { it.service == null } == true)) {
            finishing = true
            cleared = CountDownLatch(1)
            clearTries = 0
            clearNonce = null
            val current = session
            logI("Clearing the Discord status: $why (showing=${current?.showing == true})")
            if (current?.ready == true && current.showing) clear() else letGo("nothing was shown")
        }
        asked()
        publishStatus(Status.DISABLED)
    }

    private fun clear() {
        val current = link ?: return
        val target = session?.remote ?: return letGo("no connection")
        clearTries++
        val nonce = UUID.randomUUID().toString()
        clearNonce = nonce
        try {
            target.sendFrame(clearFrame(nonce))
        } catch (e: Exception) {
            return lost(current, "clearing failed", e)
        }
        noteSend()
        if (finishing) again(FINISH, CLEAR_ANSWER_MS) { clearAgain("no answer in $CLEAR_ANSWER_MS ms", 0L) }
    }

    private fun clearAgain(why: String, waitMs: Long) {
        cancel(FINISH)
        if (clearTries >= CLEAR_TRIES) return letGo("$why; gave up after $clearTries tries")
        logW("$why; clearing again${if (waitMs > 0L) " in $waitMs ms" else ""} (try ${clearTries + 1} of $CLEAR_TRIES)")
        if (waitMs > 0L) again(FINISH, waitMs) { clear() } else clear()
    }

    /** O status já saiu (ou nunca apareceu): fecha a conversa e segura o serviço mais um pouco. */
    private fun letGo(why: String) {
        cancel(FINISH)
        clearNonce = null
        session?.showing = false
        closeSession(why)
        done()
        again(HOLD, HOLD_AFTER_CLEAR_MS) { if (!wanted) release() }
    }

    private fun done() {
        finishing = false
        clearNonce = null
        cancel(FINISH)
        cleared.countDown()
    }

    fun reconnect(context: Context) {
        val app = context.applicationContext
        val texts = inLauncherLanguage(context)
        post("reconnect") {
            textContext = texts
            rejectedIds.clear()
            failures = 0
            readyAttempts = 0
            imageMode = ImageMode.ASSET_URL
            serverIconRejected = false
            buttonsRejected = false
            closeSession("reconnecting")
            wanted = true
            if (details.text().isBlank()) {
                details = Line(R.string.cryo_discord_in_launcher)
                state = Line(lastLauncherSection ?: R.string.cryo_discord_state_menu)
            }
            if (startedAt == 0L) startedAt = System.currentTimeMillis()
            show(app)
        }
    }

    /** Reenvia a atividade atual (ex.: depois de mudar uma opção que só afeta o texto). */
    fun refresh() {
        post("refresh") { if (ready) sendActivity() }
    }

    fun settingsChanged(context: Context) {
        if (enabled()) {
            post("settings") {
                details = Line(R.string.cryo_discord_in_launcher)
                state = Line(lastLauncherSection ?: R.string.cryo_discord_state_menu)
            }
            reconnect(context)
        } else {
            stop()
        }
    }

    /** Fecha a conversa atual, apagando antes o que ela ainda mostrar. A ligação com o serviço continua. */
    private fun closeSession(why: String) {
        cancel(READY, FLUSH, ANSWER)
        sentFrames.clear()
        val old = session ?: return
        session = null
        val remote = old.remote ?: return
        if (old.showing) runCatching { remote.sendFrame(clearFrame(UUID.randomUUID().toString())); noteSend() }.onFailure { logW("Could not clear before closing", it) }
        runCatching { remote.disconnect() }.onFailure { logW("Could not close the connection", it) }
        logI("Discord connection closed: $why")
    }

    /** Solta o serviço do Discord. */
    private fun release() {
        cancel(READY, FLUSH, ANSWER, CONFIRM, HOLD)
        sentFrames.clear()
        session = null
        val old = link ?: return
        link = null
        runCatching { old.binder?.unlinkToDeath(old.death, 0) }
        runCatching { old.context.unbindService(old) }
    }

    /** "Nenhuma atividade" vai escrito (activity: null), como os outros apps que usam este serviço fazem; antes o campo só faltava. */
    internal fun clearFrame(nonce: String): String = JSONObject()
        .put("cmd", "SET_ACTIVITY")
        .put("nonce", nonce)
        .put("args", JSONObject().put("pid", HANDLER_PID).put("activity", JSONObject.NULL))
        .toString()

    private fun noteSend() {
        sends.addLast(SystemClock.elapsedRealtime())
        while (sends.size > SENDS_PER_WINDOW + 1) sends.removeFirst()
    }

    /** Quanto falta para poder mandar outra mudança: a primeira sai na hora, e uma sequência respeita o limite do Discord. */
    private fun sendWait(now: Long): Long {
        while (sends.isNotEmpty() && now - sends.first() >= SEND_WINDOW_MS) sends.removeFirst()
        val gap = (sends.lastOrNull() ?: return limitedUntil - now) + SEND_GAP_MS
        val window = if (sends.size >= SENDS_PER_WINDOW) sends.first() + SEND_WINDOW_MS else 0L
        return maxOf(gap, window, limitedUntil) - now
    }

    private fun fit(text: String, fallback: String): String {
        val clean = text.trim().ifBlank { fallback }
        val padded = if (clean.length < 2) "$clean " else clean
        return if (padded.length > TEXT_LIMIT) padded.take(TEXT_LIMIT - 1) + "…" else padded
    }

    private fun sendActivity() {
        val current = link ?: return
        val open = session ?: return
        val target = open.remote ?: return
        if (!open.ready || !wanted || !enabled()) return
        val wait = sendWait(SystemClock.elapsedRealtime())
        if (wait > 0L) {
            //sai sempre o mais novo: quando chegar a hora, o texto é montado de novo
            again(FLUSH, wait) { sendActivity() }
            return
        }
        cancel(FLUSH)
        if (current.binder?.isBinderAlive == false) return lost(current, "the Discord process ended")
        val appId = open.appId
        val usingMinecraft = usingMinecraftId(appId)
        val mode = when {
            usingMinecraft -> ImageMode.NONE
            appId != CRYOGENIC_APP_ID && imageMode != ImageMode.NONE -> ImageMode.ASSET_URL
            else -> imageMode
        }
        val activity = JSONObject()
            .put("name", if (usingMinecraft) "Minecraft" else "Cryogenic Launcher")
            .put("type", 0)
            .put("details", fit(details.text(), "Cryogenic Launcher"))
        //No jogo, a segunda linha só existe quando há um servidor/mundo (ou música) para mostrar.
        //O Discord só tem duas linhas de texto: a música divide a segunda com o que já estava lá.
        val music = listeningText()
        val base = state.text().trim()
        val second = when {
            music == null -> base
            base.isEmpty() -> music
            else -> "$base · $music"
        }
        if (!inGame || second.isNotBlank()) {
            activity.put("state", fit(second, if (inGame) "Minecraft" else "Launcher"))
        }
        activity
            .put("timestamps", JSONObject().put("start", startedAt.coerceAtLeast(1L)))
            .put("instance", false)
        //botão à direita do status, para quem vê o perfil baixar o Launcher
        val withButton = !buttonsRejected
        if (withButton) {
            activity.put(
                "buttons",
                org.json.JSONArray().put(JSONObject().put("label", downloadLabel()).put("url", DOWNLOAD_URL))
            )
        }
        val launcherImage = when (mode) {
            ImageMode.ASSET_KEY -> LARGE_IMAGE_KEY
            ImageMode.ASSET_ID -> LARGE_IMAGE_ASSET_ID.toString()
            ImageMode.ASSET_URL -> largeImageUrl(CRYOGENIC_APP_ID)
            ImageMode.NONE -> null
        }
        //Em um servidor: ícone do servidor grande e a imagem do Launcher pequena no canto
        val server = serverAddress?.takeIf { inGame && !serverIconRejected && launcherImage != null }
        if (launcherImage != null) {
            val assets = JSONObject()
            if (server != null) {
                assets.put("large_image", serverIconUrl(server))
                    .put("large_text", fit(server, LARGE_IMAGE_TEXT))
                    .put("small_image", launcherImage)
                    .put("small_text", LARGE_IMAGE_TEXT)
            } else {
                assets.put("large_image", launcherImage)
                    .put("large_text", LARGE_IMAGE_TEXT)
            }
            activity.put("assets", assets)
        }
        val nonce = UUID.randomUUID().toString()
        val frame = JSONObject()
            .put("cmd", "SET_ACTIVITY")
            .put("nonce", nonce)
            .put("args", JSONObject().put("pid", HANDLER_PID).put("activity", activity))
            .toString()
        try {
            target.sendFrame(frame)
        } catch (e: Exception) {
            return lost(current, "sending the status failed", e)
        }
        noteSend()
        open.showing = true
        sentFrames[nonce] = SentFrame(appId, mode, frame, server != null, withButton)
        while (sentFrames.size > MAX_TRACKED_FRAMES) sentFrames.remove(sentFrames.keys.first())
        logI("SET_ACTIVITY sent to $appId (image=$mode): $frame")
        if (_status.value.status != Status.ERROR) publishStatus(Status.CONNECTED)
        again(ANSWER, ANSWER_TIMEOUT_MS) {
            if (session !== open || sentFrames.isEmpty()) return@again
            logW("Discord has not answered ${sentFrames.size} status update(s) in $ANSWER_TIMEOUT_MS ms")
            sentFrames.clear()
        }
    }
}
