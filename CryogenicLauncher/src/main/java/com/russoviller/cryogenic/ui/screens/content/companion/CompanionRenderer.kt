package com.russoviller.cryogenic.ui.screens.content.companion

import android.content.Context
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Colors
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.ToneMapper
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.russoviller.cryogenic.utils.logging.Logger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 3D da sala da Hyoka (Filament, fundo transparente sobre o wallpaper).
 *
 * Abertura: ela está sentada no sofá de pernas cruzadas, mãos no joelho, olhando para o nada →
 * olha para a pessoa → levanta e vira para a frente → uns 3 s depois o sofá some (fade) →
 * acena e se apresenta. Depois fica "viva": respira, olha para os lados quando está à toa,
 * gesticula enquanto fala, pisca sempre, mexe a boca com a voz, o cabelo balança com os
 * movimentos e, ao tocar nela, dá pulinhos sorrindo.
 *
 * As animações vêm do próprio GLB (hyoka.glb): sit_idle, sit_look, stand_up, idle, wave,
 * look_around, jump, head_touch, head_pat e talk. Rosto: texturas trocadas na hora (olhos abertos/fechados,
 * boca fechada/meio/aberta e o rostinho feliz).
 */
/** Movimentos aleatórios de quando ela está parada. */
private val IDLE_EXTRAS = listOf("look_around", "idle_b", "idle_hand_l", "idle_hand_r", "count", "look_up")

class CompanionRenderer(private val context: Context) : Choreographer.FrameCallback {
    private val tag = "CompanionRenderer"
    private val engine: Engine
    private val renderer: Renderer
    private val scene: Scene
    private val view: View
    private val camera: Camera
    private val cameraEntity: Int
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private var swapChain: SwapChain? = null
    private val materials: UbershaderProvider
    private val assetLoader: AssetLoader
    private val resourceLoader: ResourceLoader
    private var character: FilamentAsset? = null
    private var sofa: FilamentAsset? = null
    private var sofaInScene = false
    private val choreographer = Choreographer.getInstance()
    private var startNanos = 0L
    private var lastNanos = 0L
    private var running = false

    /** Chamado uma vez quando ela vai acenar (hora do "oi"). */
    @Volatile var onGreeting: (() -> Unit)? = null
    /** true enquanto a voz está falando. */
    @Volatile var talking = false
    /** Abertura da boca vinda da voz (0..1); -1 = desconhecida (a boca anima sozinha). */
    @Volatile var mouthLevel: () -> Float = { 0f }
    /** Arrastar com o dedo gira a personagem livremente (360°, com embalo ao soltar). */
    private var yaw = 0f
    private var yawVel = 0f
    private val pendingDrag = java.util.concurrent.atomic.AtomicReference(0f)
    @Volatile var dragging = false
    fun dragBy(dx: Float) { pendingDrag.getAndUpdate { it + dx } }
    private val poked = AtomicBoolean(false)
    /** toque na tela (pixels da view): o quadro decide se foi na cabeça, no corpo ou fora dela */
    private val pendingTap = java.util.concurrent.atomic.AtomicReference<FloatArray?>(null)
    fun tap(x: Float, y: Float) { pendingTap.set(floatArrayOf(x, y)) }
    @Volatile var onHeadTouch: (() -> Unit)? = null
    /** carinho na cabeça por trás (ela alisa o cabelo e fala) */
    @Volatile var onHeadPat: (() -> Unit)? = null
    private var headSayAt = -1f
    private var patSayAt = -1f
    /** contando nos dedos: fala "1, 2, 3" */
    @Volatile var onCount: (() -> Unit)? = null
    private var countSayAt = -1f
    /** reação de uma fala: "look_around", "look_back" (olha o plano de fundo) ou "angry" (bravinha) */
    private val reactRequest = java.util.concurrent.atomic.AtomicReference<String?>(null)
    private var reaction: String? = null
    fun react(name: String) { if (name == "look_around") lookRequest.set(true) else reactRequest.set(name) }
    /** símbolo de raiva na testa: (x, y, tamanho em px, opacidade) na tela; null = escondido */
    val angerMark = androidx.compose.runtime.mutableStateOf<FloatArray?>(null)
    private var angerFrom = 0f
    private var angerUntil = -1f
    /** apontar pra pessoa durante a apresentação (segundos a partir de agora; NaN = nada pedido) */
    private val pointRequest = java.util.concurrent.atomic.AtomicReference<Float?>(null)
    fun pointIn(delaySec: Float) { pointRequest.set(delaySec) }
    private var pointAt = -1f
    private var lastExtra = ""
    /** olhos fechados (gostando do carinho), a boca continua seguindo a voz */
    private var eyesShutFrom = 0f
    private var eyesShutUntil = -1f
    private var vpW = 1
    private var vpH = 1
    private val hitBones = HashMap<String, Int>()

    // ---------------- animações ----------------
    private val anims = HashMap<String, Int>()
    private enum class Phase { SIT, LOOK, STAND, WAVE_IN, WAVE_LOOP, WAVE_OUT, LIVE }
    private var speechSeen = false
    private var waveOutPending = false
    private var phase = Phase.SIT
    private var phaseStart = 0f
    private var cur = -1
    private var curStart = 0f
    private var curLoop = false
    private var prev = -1
    private var prevLoop = false
    private var prevTime0 = 0f
    private var fadeStart = 0f
    private var fadeDur = 0f
    /**
     * Pose "congelada" do esqueleto no instante em que um movimento novo começou no meio de outra mistura.
     * O Filament só mistura duas animações; trocar de novo no meio de uma mistura jogava fora a mistura
     * e o corpo dava um salto (o "corte seco" dos primeiros pulos). Agora o movimento novo sai suave dessa pose.
     */
    private var joints = IntArray(0)
    private var snap: Array<FloatArray>? = null
    private var snapStart = 0f
    private var snapDur = 0f
    private var nextLook = 0f
    private var happyUntil = -1f
    private var happyFrom = 0f
    private var greeted = false

    // ---------------- rosto ----------------
    /** Uma malha de rosto por expressão: só a atual fica na cena (não depende de trocar textura). */
    private val faceEntities = HashMap<String, Int>()
    private var faceKey = ""
    private var nextBlink = 1.5f
    private var blinkEnd = 0f
    private var mouth = 0f
    private var lastVoiceLevel = 0f

    // ---------------- cabelo (molas) ----------------
    /**
     * Uma "ponta" com física presa a um osso pai: mechas do cabelo (na cabeça) e abas da roupa (no quadril).
     * [pull] = quão rápido volta ao formato, [damp] = quanto perde de velocidade, [maxAngle] = balanço máximo.
     */
    private class Strand(
        val entity: Int, val length: Float, val rest: FloatArray, val parent: Int,
        val pull: Float, val damp: Float, val maxAngle: Float, val collide: Boolean, val sway: Float = 0f
    ) {
        val phase = Random.nextFloat() * 6.28f
        val tip = FloatArray(3); val prevTip = FloatArray(3); var init = false
        /** saia: o "repouso" acompanha as coxas (sentada a saia deita nas pernas) e a ponta não entra nelas */
        var legF = 0f
        var legW = 0.5f
        val legDirL = FloatArray(3); val legDirR = FloatArray(3)
        var thighs = false
    }
    private var legUpL = 0; private var legUpR = 0; private var legLoL = 0; private var legLoR = 0
    private val strands = ArrayList<Strand>()
    private var headEntity = 0

    companion object {
        /** Onde ela fica em pé (na frente do sofá), em metros. */
        private const val STAND_Z = 0.34f
        /** raio da coxa para a saia não atravessar */
        private const val THIGH_R = 0.06f
        /** Altura do assento e frente do encosto do sofá (metros), para as abas da roupa. */
        //poltrona da Hyoka v1.2: assento ~0.435 m, almofada de encosto na frente em z ~ -0.09
        private const val SEAT_Y = 0.47f
        private const val BACK_Z = -0.09f
        private const val SEAT_HALF_W = 0.26f
        private val FACE_KEYS = listOf("e0m0", "e0m1", "e0m2", "e1m0", "e1m1", "e1m2", "happy")
    }

    init {
        Filament.init()
        Gltfio.init()
        engine = Engine.create()
        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()
        cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity)
        camera.setExposure(1f)
        view.scene = scene
        view.camera = camera
        view.blendMode = View.BlendMode.TRANSLUCENT
        view.colorGrading = ColorGrading.Builder().toneMapper(ToneMapper.Linear()).build(engine)
        view.multiSampleAntiAliasingOptions = View.MultiSampleAntiAliasingOptions().apply { enabled = true; sampleCount = 4 }
        view.dithering = View.Dithering.NONE
        renderer.clearOptions = Renderer.ClearOptions().apply { clear = true; setClearColor(0.0, 0.0, 0.0, 0.0) }
        materials = UbershaderProvider(engine)
        assetLoader = AssetLoader(engine, materials, EntityManager.get())
        resourceLoader = ResourceLoader(engine)
        uiHelper.isOpaque = false
        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface, uiHelper.swapChainFlags)
            }
            override fun onDetachedFromSurface() {
                swapChain?.let { engine.destroySwapChain(it); engine.flushAndWait() }
                swapChain = null
            }
            override fun onResized(width: Int, height: Int) {
                view.viewport = Viewport(0, 0, width, height)
                vpW = max(1, width); vpH = max(1, height)
                camera.setProjection(28.0, width.toDouble() / max(1, height), 0.05, 50.0, Camera.Fov.VERTICAL)
            }
        }
    }

    fun attach(textureView: TextureView) {
        uiHelper.attachTo(textureView)
        if (character == null) load()
        start()
    }

    private fun readAsset(path: String): ByteBuffer? = runCatching {
        context.assets.open(path).use { input ->
            val bytes = input.readBytes()
            ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).also { it.flip() }
        }
    }.onFailure { Logger.warning(tag, "Missing asset $path", it) }.getOrNull()

    private fun loadGlb(path: String): FilamentAsset? {
        val buf = readAsset(path) ?: return null
        val asset = assetLoader.createAsset(buf) ?: return null
        resourceLoader.loadResources(asset)
        asset.releaseSourceData()
        scene.addEntities(asset.entities)
        return asset
    }

    private fun load() {
        character = loadGlb("companion/hyoka.glb")
        sofa = loadGlb("companion/sofa.glb")
        sofaInScene = sofa != null
        //o sofá é transparente só durante o fade; com depth write ele se desenha como opaco
        sofa?.instance?.materialInstances?.forEach { runCatching { it.setDepthWrite(true) } }
        val ch = character ?: return
        ch.instance.animator.let { a ->
            for (i in 0 until a.animationCount) anims[a.getAnimationName(i)] = i
            Logger.info(tag, "Animations: ${anims.keys}")
        }
        //rosto: uma malha por expressão; começa com olhos abertos e boca fechada
        FACE_KEYS.forEach { k -> ch.getFirstEntityByName("Face_$k").takeIf { it != 0 }?.let { faceEntities[k] = it } }
        faceEntities.forEach { (k, e) -> if (k != "e0m0") scene.remove(e) }
        faceKey = "e0m0"
        Logger.info(tag, "Face expressions: ${faceEntities.keys}")
        for (n in listOf("Head", "headfront", "neck", "Hips", "Spine02", "LeftArm", "RightArm", "LeftForeArm", "RightForeArm",
                "LeftHand", "RightHand", "LeftUpLeg", "RightUpLeg", "LeftLeg", "RightLeg")) {
            ch.getFirstEntityByName(n).takeIf { it != 0 }?.let { hitBones[n] = it }
        }
        joints = runCatching { if (ch.instance.skinCount > 0) ch.instance.getJointsAt(0) else IntArray(0) }.getOrDefault(IntArray(0))
        //cabelo: ossos com mola
        val tm = engine.transformManager
        headEntity = ch.getFirstEntityByName("Head")
        //cabelo solto (balança bem quando ela pula ou vira a cabeça)
        for ((name, len) in listOf("HairB" to 0.34f, "HairL" to 0.26f, "HairR" to 0.26f)) {
            val e = ch.getFirstEntityByName(name)
            if (e == 0 || headEntity == 0) continue
            val m = FloatArray(16); tm.getTransform(tm.getInstance(e), m)
            strands += Strand(e, len, m, headEntity, pull = 2.1f, damp = 1.5f, maxAngle = 0.95f, collide = false, sway = 0.11f)
        }
        //abas compridas da roupa: penduradas no quadril, com gravidade, e deitam no assento do sofá
        val hips = ch.getFirstEntityByName("Hips")
        for ((name, len) in listOf("TailL" to 0.30f, "TailR" to 0.30f, "TailB" to 0.22f)) {
            val e = ch.getFirstEntityByName(name)
            if (e == 0 || hips == 0) continue
            val m = FloatArray(16); tm.getTransform(tm.getInstance(e), m)
            strands += Strand(e, len, m, hips, pull = 2.4f, damp = 3.0f, maxAngle = 1.45f, collide = true)
        }
        //saia inteira: anel de ossos na cintura com mola, inércia (girar, pular) e colisão com as coxas e o sofá
        legUpL = ch.getFirstEntityByName("LeftUpLeg"); legUpR = ch.getFirstEntityByName("RightUpLeg")
        legLoL = ch.getFirstEntityByName("LeftLeg"); legLoR = ch.getFirstEntityByName("RightLeg")
        if (hips != 0 && legUpL != 0 && legUpR != 0) {
            val hw0 = FloatArray(16); tm.getWorldTransform(tm.getInstance(hips), hw0)
            val lw = FloatArray(16); tm.getWorldTransform(tm.getInstance(legUpL), lw)
            val rw = FloatArray(16); tm.getWorldTransform(tm.getInstance(legUpR), rw)
            val hr0 = rot3(hw0); val lr0 = rot3(lw); val rr0 = rot3(rw)
            for (k in 0 until 8) {
                val e = ch.getFirstEntityByName("Skirt$k")
                if (e == 0) continue
                val m = FloatArray(16); tm.getTransform(tm.getInstance(e), m)
                val st = Strand(e, 0.17f, m, hips, pull = 3.2f, damp = 3.2f, maxAngle = 1.2f, collide = true)
                //direção de repouso no mundo (eixo -Y do osso) e o mesmo vetor guardado no espaço de cada coxa
                val lx = -m[4]; val ly = -m[5]; val lz = -m[6]
                val wx = hr0[0] * lx + hr0[3] * ly + hr0[6] * lz
                val wy = hr0[1] * lx + hr0[4] * ly + hr0[7] * lz
                val wz = hr0[2] * lx + hr0[5] * ly + hr0[8] * lz
                for ((r3, out) in listOf(lr0 to st.legDirL, rr0 to st.legDirR)) {
                    out[0] = r3[0] * wx + r3[1] * wy + r3[2] * wz
                    out[1] = r3[3] * wx + r3[4] * wy + r3[5] * wz
                    out[2] = r3[6] * wx + r3[7] * wy + r3[8] * wz
                }
                //lado: esquerda segue a coxa esquerda, direita a direita, o meio um pouco de cada
                val px = (hw0[0] * m[12] + hw0[4] * m[13] + hw0[8] * m[14] + hw0[12]) - hw0[12]
                val u = ((px + 0.07f) / 0.14f).coerceIn(0f, 1f)
                st.legW = u * u * (3 - 2 * u); st.legF = 0.85f; st.thighs = true
                strands += st
            }
        }
        camera.lookAt(0.0, 0.98, 4.2, 0.0, 0.80, 0.25, 0.0, 1.0, 0.0)
    }

    /** rotação 3x3 (coluna principal, sem escala) de uma matriz 4x4 */
    private fun rot3(w: FloatArray): FloatArray {
        val r = FloatArray(9)
        for (c in 0..2) {
            val l = sqrt(w[c * 4] * w[c * 4] + w[c * 4 + 1] * w[c * 4 + 1] + w[c * 4 + 2] * w[c * 4 + 2]).coerceAtLeast(1e-6f)
            r[c * 3] = w[c * 4] / l; r[c * 3 + 1] = w[c * 4 + 1] / l; r[c * 3 + 2] = w[c * 4 + 2] / l
        }
        return r
    }
    private val legTmp = FloatArray(16)
    private fun legRot(e: Int): FloatArray { val tm = engine.transformManager; tm.getWorldTransform(tm.getInstance(e), legTmp); return rot3(legTmp) }
    private fun legPos(e: Int): FloatArray { val tm = engine.transformManager; tm.getWorldTransform(tm.getInstance(e), legTmp); return floatArrayOf(legTmp[12], legTmp[13], legTmp[14]) }

    /** empurra a ponta pra fora da coxa (cápsula do quadril até o joelho) */
    private fun collideThigh(p: FloatArray, a: FloatArray, b: FloatArray, r: Float) {
        val vx = b[0] - a[0]; val vy = b[1] - a[1]; val vz = b[2] - a[2]
        val l2 = (vx * vx + vy * vy + vz * vz).coerceAtLeast(1e-6f)
        val u = (((p[0] - a[0]) * vx + (p[1] - a[1]) * vy + (p[2] - a[2]) * vz) / l2).coerceIn(0f, 1f)
        val qx = a[0] + vx * u; val qy = a[1] + vy * u; val qz = a[2] + vz * u
        var dx = p[0] - qx; var dy = p[1] - qy; var dz = p[2] - qz
        val d = sqrt(dx * dx + dy * dy + dz * dz)
        if (d >= r) return
        if (d < 1e-5f) { dx = 0f; dy = 0f; dz = 1f } else { dx /= d; dy /= d; dz /= d }
        p[0] = qx + dx * r; p[1] = qy + dy * r; p[2] = qz + dz * r
    }

    fun start() {
        if (running) return
        running = true
        lastNanos = 0L
        choreographer.postFrameCallback(this)
    }

    fun pause() {
        running = false
        choreographer.removeFrameCallback(this)
    }

    private val lookRequest = java.util.concurrent.atomic.AtomicBoolean(false)
    /** Faz ela olhar em volta agora (quando solta uma frase parada). */
    fun lookAround() { lookRequest.set(true) }

    private fun pickTalk(not: String): String {
        val options = listOf("talk", "talk_b", "talk_c").filter { it != not && anims.containsKey(it) }
        return if (options.isEmpty()) "talk" else options[Random.nextInt(options.size)]
    }

    /** Laço atual chegando no fim de uma volta. */
    private fun loopEnd(now: Float, margin: Float): Boolean {
        val d = max(0.01f, dur(cur)); val local = (now - curStart) % d
        return now - curStart > d * 0.9f && (local > d - margin || local < 0.02f)
    }

    /** Toque nela: pulinhos felizes (depois que ela já levantou). */
    fun poke() { poked.set(true) }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        choreographer.postFrameCallback(this)
        if (startNanos == 0L) startNanos = frameTimeNanos
        //pausado: o tempo da cena não anda
        if (lastNanos != 0L && frameTimeNanos - lastNanos > 250_000_000L) startNanos += frameTimeNanos - lastNanos - 16_000_000L
        val dt = if (lastNanos == 0L) 1f / 60f else ((frameTimeNanos - lastNanos) / 1e9f).coerceIn(1f / 240f, 1f / 20f)
        lastNanos = frameTimeNanos
        val t = (frameTimeNanos - startNanos) / 1e9f
        runCatching { update(t, dt) }.onFailure { Logger.warning(tag, "update failed", it) }
        val sc = swapChain ?: return
        if (!uiHelper.isReadyToRender) return
        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
    }

    /** posição na tela (pixels) de um ponto do mundo; null se estiver atrás da câmera */
    private fun toScreen(p: DoubleArray, view: DoubleArray, proj: DoubleArray): FloatArray? {
        fun mul(m: DoubleArray, v: DoubleArray) = DoubleArray(4) { r -> m[r] * v[0] + m[4 + r] * v[1] + m[8 + r] * v[2] + m[12 + r] * v[3] }
        val c = mul(proj, mul(view, doubleArrayOf(p[0], p[1], p[2], 1.0)))
        if (c[3] <= 1e-6) return null
        return floatArrayOf(((c[0] / c[3] * 0.5 + 0.5) * vpW).toFloat(), ((0.5 - c[1] / c[3] * 0.5) * vpH).toFloat())
    }

    private fun boneWorld(name: String): DoubleArray? {
        val e = hitBones[name] ?: return null
        val tm = engine.transformManager
        val w = FloatArray(16); tm.getWorldTransform(tm.getInstance(e), w)
        return doubleArrayOf(w[12].toDouble(), w[13].toDouble(), w[14].toDouble())
    }

    /**
     * 0 = fora dela, 1 = tronco/braços/mãos (do pescoço até a cintura, sem saia nem pernas),
     * 2 = cabeça pela frente (vendo o rosto), 3 = cabeça por trás.
     * Usa a posição real dos ossos no quadro atual, então funciona com ela girada, pulando etc.
     */
    private fun hitTest(x: Float, y: Float): Int {
        val view = DoubleArray(16).also { camera.getViewMatrix(it) }
        val proj = DoubleArray(16).also { camera.getProjectionMatrix(it) }
        val head = boneWorld("Head") ?: return 0
        val hc = doubleArrayOf(head[0], head[1] + 0.14, head[2])
        val c = toScreen(hc, view, proj) ?: return 0
        val up = toScreen(doubleArrayOf(hc[0], hc[1] + 0.17, hc[2]), view, proj) ?: return 0
        val rad = kotlin.math.abs(c[1] - up[1])
        val dxh = x - c[0]; val dyh = y - c[1]
        if (dxh * dxh + dyh * dyh <= rad * rad) {
            //frente ou trás: para onde o rosto aponta comparado com a câmera
            val front = boneWorld("headfront") ?: return 2
            val cam = DoubleArray(3).also { camera.getPosition(it) }
            val fx = front[0] - head[0]; val fz = front[2] - head[2]
            val tx = cam[0] - head[0]; val tz = cam[2] - head[2]
            return if (fx * tx + fz * tz >= 0.0) 2 else 3
        }
        /** raio em pixels de r metros na profundidade de p */
        fun pxRad(p: DoubleArray, r: Double): Float {
            val a = toScreen(p, view, proj) ?: return 0f
            val b = toScreen(doubleArrayOf(p[0], p[1] + r, p[2]), view, proj) ?: return 0f
            return kotlin.math.abs(a[1] - b[1])
        }
        /** distância do toque até o segmento a-b na tela; caps=false: só a faixa entre as pontas */
        fun near(a: DoubleArray?, b: DoubleArray?, r: Double, caps: Boolean): Boolean {
            if (a == null || b == null) return false
            val sa = toScreen(a, view, proj) ?: return false
            val sb = toScreen(b, view, proj) ?: return false
            val vx = sb[0] - sa[0]; val vy = sb[1] - sa[1]
            val l2 = (vx * vx + vy * vy).coerceAtLeast(1e-4f)
            var u = ((x - sa[0]) * vx + (y - sa[1]) * vy) / l2
            if (!caps && (u < 0f || u > 1f)) return false
            u = u.coerceIn(0f, 1f)
            val px = sa[0] + vx * u - x; val py = sa[1] + vy * u - y
            val mid = DoubleArray(3) { k -> a[k] * (1 - u) + b[k] * u }
            val rp = pxRad(mid, r)
            return px * px + py * py <= rp * rp
        }
        //tronco: do pescoço até a cintura (o cinto), sem descer pra saia
        val neck = boneWorld("neck") ?: head
        val hips = boneWorld("Hips")
        val waist = hips?.let { doubleArrayOf(it[0], it[1] + 0.02, it[2]) }
        if (near(neck, waist, 0.14, caps = false)) return 1
        //braços e mãos (as mangas são fofas: raio maior em cima)
        for (sd in listOf("Left", "Right")) {
            val sh = boneWorld(sd + "Arm"); val el = boneWorld(sd + "ForeArm"); val wr = boneWorld(sd + "Hand")
            if (near(sh, el, 0.08, caps = true) || near(el, wr, 0.07, caps = true)) return 1
            if (el != null && wr != null) {
                val dx = wr[0] - el[0]; val dy = wr[1] - el[1]; val dz = wr[2] - el[2]
                val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6)
                val tip = doubleArrayOf(wr[0] + dx / l * 0.10, wr[1] + dy / l * 0.10, wr[2] + dz / l * 0.10)
                if (near(wr, tip, 0.05, caps = true)) return 1
            }
        }
        return 0
    }

    private val bm = FloatArray(16)
    /** mistura a pose guardada (w=0) com a pose atual da animação (w=1): posição, rotação (quaternion) e escala */
    private fun blendFromSnapshot(sp: Array<FloatArray>, w: Float) {
        val tm = engine.transformManager
        for (k in joints.indices) {
            val inst = tm.getInstance(joints[k])
            tm.getTransform(inst, bm)
            val s0 = sp[k]
            val qa = quatOf(s0); val qb = quatOf(bm)
            val dot = qa[0] * qb[0] + qa[1] * qb[1] + qa[2] * qb[2] + qa[3] * qb[3]
            val sign = if (dot < 0f) -1f else 1f
            val q = FloatArray(4) { j -> qa[j] * (1f - w) + qb[j] * sign * w }
            val n = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3]).coerceAtLeast(1e-6f)
            for (j in 0..3) q[j] /= n
            val sa = colLen(s0); val sb = colLen(bm)
            val sc = FloatArray(3) { j -> sa[j] * (1f - w) + sb[j] * w }
            val x = q[0]; val y = q[1]; val z = q[2]; val ww = q[3]
            val out = FloatArray(16)
            out[0] = (1 - 2 * (y * y + z * z)) * sc[0]; out[1] = (2 * (x * y + z * ww)) * sc[0]; out[2] = (2 * (x * z - y * ww)) * sc[0]
            out[4] = (2 * (x * y - z * ww)) * sc[1]; out[5] = (1 - 2 * (x * x + z * z)) * sc[1]; out[6] = (2 * (y * z + x * ww)) * sc[1]
            out[8] = (2 * (x * z + y * ww)) * sc[2]; out[9] = (2 * (y * z - x * ww)) * sc[2]; out[10] = (1 - 2 * (x * x + y * y)) * sc[2]
            out[12] = s0[12] * (1f - w) + bm[12] * w
            out[13] = s0[13] * (1f - w) + bm[13] * w
            out[14] = s0[14] * (1f - w) + bm[14] * w
            out[15] = 1f
            tm.setTransform(inst, out)
        }
    }

    private fun colLen(m: FloatArray) = FloatArray(3) { c ->
        sqrt(m[c * 4] * m[c * 4] + m[c * 4 + 1] * m[c * 4 + 1] + m[c * 4 + 2] * m[c * 4 + 2]).coerceAtLeast(1e-6f)
    }

    /** quaternion (x, y, z, w) da parte de rotação de uma matriz coluna-maior (tirando a escala) */
    private fun quatOf(m: FloatArray): FloatArray {
        val s = colLen(m)
        val m00 = m[0] / s[0]; val m10 = m[1] / s[0]; val m20 = m[2] / s[0]
        val m01 = m[4] / s[1]; val m11 = m[5] / s[1]; val m21 = m[6] / s[1]
        val m02 = m[8] / s[2]; val m12 = m[9] / s[2]; val m22 = m[10] / s[2]
        val tr = m00 + m11 + m22
        return if (tr > 0f) {
            val r = sqrt(tr + 1f) * 2f
            floatArrayOf((m21 - m12) / r, (m02 - m20) / r, (m10 - m01) / r, 0.25f * r)
        } else if (m00 > m11 && m00 > m22) {
            val r = sqrt(1f + m00 - m11 - m22) * 2f
            floatArrayOf(0.25f * r, (m01 + m10) / r, (m02 + m20) / r, (m21 - m12) / r)
        } else if (m11 > m22) {
            val r = sqrt(1f + m11 - m00 - m22) * 2f
            floatArrayOf((m01 + m10) / r, 0.25f * r, (m12 + m21) / r, (m02 - m20) / r)
        } else {
            val r = sqrt(1f + m22 - m00 - m11) * 2f
            floatArrayOf((m02 + m20) / r, (m12 + m21) / r, 0.25f * r, (m10 - m01) / r)
        }
    }

    private fun ease(x: Float): Float { val c = x.coerceIn(0f, 1f); return c * c * (3 - 2 * c) }
    private fun dur(i: Int): Float = character?.instance?.animator?.getAnimationDuration(i) ?: 0f

    private fun play(name: String, now: Float, fade: Float, loop: Boolean) {
        val i = anims[name] ?: return
        if (i == cur) return
        val blending = (prev >= 0 && fadeDur > 0f && now - fadeStart < fadeDur) || (snap != null && now - snapStart < snapDur)
        if (cur >= 0 && blending && joints.isNotEmpty()) {
            //no meio de uma mistura: guarda a pose exata que está na tela e sai dela
            val tm = engine.transformManager
            snap = Array(joints.size) { k -> FloatArray(16).also { tm.getTransform(tm.getInstance(joints[k]), it) } }
            snapStart = now; snapDur = max(fade, 0.35f)
            prev = -1
        } else if (cur >= 0) {
            snap = null
            prev = cur; prevLoop = curLoop; prevTime0 = animTime(cur, now - curStart, curLoop)
        }
        cur = i; curStart = now; curLoop = loop
        fadeStart = now; fadeDur = fade
    }

    private fun animTime(i: Int, local: Float, loop: Boolean): Float {
        val d = max(0.001f, dur(i))
        //o Animator do Filament dá a volta no tempo (fmod): exatamente no fim, a animação pulava pro
        //primeiro quadro, e a mistura com o próximo movimento dava um "corte seco". Para um tiquinho antes.
        return if (loop) local % d else min(local, d - 0.002f).coerceAtLeast(0f)
    }

    private fun curDone(now: Float, early: Float = 0f) = cur < 0 || now - curStart >= dur(cur) - early

    private fun setPhase(p: Phase, now: Float) { phase = p; phaseStart = now }

    private fun update(t: Float, dt: Float) {
        pointRequest.getAndSet(null)?.let { d -> pointAt = t + d }
        //hora de apontar: sai do aceno (ou do gesto de falar) direto pro dedinho apontando
        if (pointAt in 0f..t) {
            pointAt = -1f
            if (anims.containsKey("point") && (phase == Phase.WAVE_LOOP || phase == Phase.WAVE_OUT || phase == Phase.LIVE)) {
                val cn = anims.entries.firstOrNull { it.value == cur }?.key ?: ""
                if (cn != "jump" && cn != "head_pat" && cn != "head_touch") {
                    setPhase(Phase.LIVE, t); play("point", t, 0.4f, false); nextLook = t + 8f
                }
            }
        }
        val ch = character ?: return
        val tm = engine.transformManager

        // ---------- roteiro ----------
        var sofaAlpha = 1f
        when (phase) {
            Phase.SIT -> {
                play("sit_idle", t, 0f, true)
                if (t - phaseStart > 1.6f) { setPhase(Phase.LOOK, t); play("sit_look", t, 0.45f, false) }
            }
            Phase.LOOK -> if (curDone(t)) { setPhase(Phase.STAND, t); play("stand_up", t, 0.08f, false) }
            Phase.STAND -> {
                //o sofá some enquanto ela termina de levantar
                val d = dur(cur)
                sofaAlpha = 1f - ease((t - phaseStart - (d - 0.75f)) / 0.7f)
                //o aceno começa antes do fim do levantar e os dois se misturam: sem parada no meio
                if (curDone(t, 0.38f)) { setPhase(Phase.WAVE_IN, t); play("wave_in", t, 0.55f, false); greet() }
            }
            Phase.WAVE_IN -> {
                sofaAlpha = 0f
                if (curDone(t)) { setPhase(Phase.WAVE_LOOP, t); play("wave_loop", t, 0.12f, true); speechSeen = false; waveOutPending = false }
            }
            Phase.WAVE_LOOP -> {
                sofaAlpha = 0f
                //dois tchauzinhos com o braço todo e abaixa (a fala continua com a animação de falar)
                if (talking) speechSeen = true
                val inLoop = t - phaseStart
                if (!waveOutPending && inLoop > dur(cur) - 0.15f) waveOutPending = true
                //o laço tem dois vai-e-volta: pode sair no fim de qualquer um
                val period = max(0.01f, dur(cur) / 2f)
                val local = (t - curStart) % period
                if (waveOutPending && (local < 0.06f || local > period - 0.04f)) { setPhase(Phase.WAVE_OUT, t); play("wave_out", t, 0.12f, false) }
            }
            Phase.WAVE_OUT -> {
                sofaAlpha = 0f
                if (curDone(t, 0.25f)) { setPhase(Phase.LIVE, t); play(if (talking) pickTalk("") else "idle", t, 0.6f, true); nextLook = t + 6f + Random.nextFloat() * 5f }
            }
            Phase.LIVE -> {
                sofaAlpha = 0f
                val curName = anims.entries.firstOrNull { it.value == cur }?.key ?: ""
                val wantLook = lookRequest.getAndSet(false)
                reactRequest.getAndSet(null)?.let { if (anims.containsKey(it)) reaction = it }
                val tapAt = pendingTap.getAndSet(null)
                val hit = tapAt?.let { hitTest(it[0], it[1]) } ?: 0
                if (hit == 1) poked.set(true)
                when {
                    //reação de uma fala (bravinha, olhar o plano de fundo...)
                    reaction != null && curName != "jump" && curName != "head_touch" -> {
                        val rn = reaction!!; reaction = null
                        play(rn, t, 0.6f, false); nextLook = t + 9f
                        if (rn == "angry") { angerFrom = t + 0.35f; angerUntil = t + dur(anims[rn] ?: 0) - 0.6f }
                    }
                    curName == "angry" || curName == "look_back" -> { poked.set(false); if (curDone(t, 0.6f)) play(if (talking) pickTalk("") else "idle", t, 0.8f, true) }
                    hit == 2 && curName != "head_touch" && curName != "head_pat" && curName != "jump" && anims.containsKey("head_touch") -> {
                        //tocou na cabeça: olha pra cima procurando o que foi
                        play("head_touch", t, 0.45f, false); headSayAt = t + 0.6f
                    }
                    curName == "head_touch" -> if (curDone(t, 0.45f)) play(if (talking) pickTalk("") else "idle", t, 0.7f, true)
                    poked.getAndSet(false) && curName != "jump" && curName != "head_pat" -> {
                        //mistura longa: o pulo começa com um instantinho parado, então vem macio de qualquer movimento (falando, olhando...)
                        play("jump", t, 0.5f, false); happyFrom = t + 0.2f; happyUntil = t + dur(anims["jump"] ?: 0)
                    }
                    curName == "jump" -> if (curDone(t, 0.4f)) play(if (talking) pickTalk("") else "idle", t, 0.65f, true)
                    curName == "point" -> if (curDone(t, 0.45f)) play(if (talking) pickTalk("") else "idle", t, 0.7f, true)
                    //contando nos dedos: a fala "1, 2, 3" é dela mesma, não troca pra animação de falar
                    curName == "count" -> if (curDone(t, 0.6f)) { play(if (talking) pickTalk("") else "idle", t, 0.9f, true); nextLook = t + 7f + Random.nextFloat() * 6f }
                    //falando: troca de gesto no fim de cada laço (nunca o mesmo duas vezes seguidas)
                    talking -> when {
                        !curName.startsWith("talk") -> play(pickTalk(""), t, 0.7f, true)
                        loopEnd(t, 0.06f) -> play(pickTalk(curName), t, 0.9f, true)
                    }
                    curName.startsWith("talk") -> { play("idle", t, 0.8f, true); nextLook = t + 7f + Random.nextFloat() * 5f }
                    curName in IDLE_EXTRAS -> if (curDone(t, 0.6f)) {
                        play("idle", t, 0.9f, true); nextLook = t + 8f + Random.nextFloat() * 6f
                    }
                    wantLook -> play("look_around", t, 0.7f, false)
                    t > nextLook -> {
                        //parada: de tempos em tempos faz um movimento aleatório (nunca o mesmo duas vezes seguidas)
                        val options = IDLE_EXTRAS.filter { anims.containsKey(it) && it != lastExtra }
                        val pick = if (options.isEmpty()) "look_around" else options[Random.nextInt(options.size)]
                        lastExtra = pick
                        play(pick, t, 0.8f, false)
                        if (pick == "count") countSayAt = t + 1.3f
                        nextLook = t + 1000f
                    }
                    else -> play("idle", t, 0.8f, true)
                }
            }
        }
        if (phase != Phase.LIVE) { poked.set(false); pendingTap.set(null) }
        if (countSayAt in 0f..t) {
            countSayAt = -1f
            if (anims.entries.firstOrNull { it.value == cur }?.key == "count") onCount?.let { cb -> android.os.Handler(android.os.Looper.getMainLooper()).post { cb() } }
        }
        if (patSayAt in 0f..t) {
            patSayAt = -1f
            onHeadPat?.let { cb -> android.os.Handler(android.os.Looper.getMainLooper()).post { cb() } }
        }
        if (headSayAt in 0f..t) {
            headSayAt = -1f
            onHeadTouch?.let { cb -> android.os.Handler(android.os.Looper.getMainLooper()).post { cb() } }
        }

        // ---------- corpo inteiro: arrastar gira em volta dela, livre (só de pé) ----------
        val d = pendingDrag.getAndSet(0f) * 0.4f
        if (phase == Phase.LIVE) {
            if (d != 0f) {
                yaw += d
                if (dt > 0f) yawVel += (d / dt - yawVel) * 0.5f
            } else if (!dragging) {
                //soltou: continua girando um pouquinho e para macio
                yaw += yawVel * dt
                yawVel *= exp(-4.5f * dt)
            } else yawVel *= exp(-12f * dt)
        } else {
            //sentada no sofá ou acenando: volta de frente pelo caminho mais curto
            yawVel = 0f
            yaw = ((yaw + 180f) % 360f + 360f) % 360f - 180f
            yaw *= exp(-4f * dt)
        }
        if (yaw > 3600f || yaw < -3600f) yaw %= 360f
        val m = FloatArray(16)
        yawAround(m, yaw, STAND_Z)
        tm.setTransform(tm.getInstance(ch.root), m)

        // ---------- esqueleto ----------
        val a = ch.instance.animator
        if (cur >= 0) {
            a.applyAnimation(cur, animTime(cur, t - curStart, curLoop))
            if (prev >= 0 && fadeDur > 0f && t - fadeStart < fadeDur) {
                a.applyCrossFade(prev, animTime(prev, prevTime0 + (t - fadeStart), prevLoop), ease((t - fadeStart) / fadeDur))
            }
            snap?.let { sp ->
                val u = (t - snapStart) / snapDur
                if (u >= 1f) snap = null else blendFromSnapshot(sp, ease(u))
            }
        }
        updateHair(t, dt, sofaAlpha > 0.02f)
        a.updateBoneMatrices()

        updateFace(t, dt)
        updateSofa(sofaAlpha)
        updateAnger(t)
    }

    private fun updateAnger(t: Float) {
        val a = when {
            t < angerFrom || t > angerUntil + 0.3f -> 0f
            t < angerFrom + 0.15f -> (t - angerFrom) / 0.15f
            t > angerUntil -> 1f - (t - angerUntil) / 0.3f
            else -> 1f
        }
        if (a <= 0f || headEntity == 0) { if (angerMark.value != null) angerMark.value = null; return }
        val tm = engine.transformManager
        val w = FloatArray(16); tm.getWorldTransform(tm.getInstance(headEntity), w)
        val r = rot3(w)
        //testa, do lado direito da tela (lado esquerdo dela), um pouco pra frente
        val ox = 0.062f; val oy = 0.165f; val oz = 0.07f
        val p = doubleArrayOf(
            (w[12] + r[0] * ox + r[3] * oy + r[6] * oz).toDouble(),
            (w[13] + r[1] * ox + r[4] * oy + r[7] * oz).toDouble(),
            (w[14] + r[2] * ox + r[5] * oy + r[8] * oz).toDouble()
        )
        val view = DoubleArray(16).also { camera.getViewMatrix(it) }
        val proj = DoubleArray(16).also { camera.getProjectionMatrix(it) }
        val c = toScreen(p, view, proj) ?: run { angerMark.value = null; return }
        val up = toScreen(doubleArrayOf(p[0], p[1] + 0.045, p[2]), view, proj) ?: return
        //pulsando (o "tique" de raiva de anime) e aparecendo com um pulinho
        val pop = if (t - angerFrom < 0.25f) 0.6f + 0.4f * ((t - angerFrom) / 0.25f) else 1f
        val pulse = 1f + 0.16f * sin((t - angerFrom) * 11f)
        angerMark.value = floatArrayOf(c[0], c[1], kotlin.math.abs(c[1] - up[1]) * pop * pulse, a)
    }

    private fun greet() {
        if (greeted) return
        greeted = true
        onGreeting?.let { cb -> android.os.Handler(android.os.Looper.getMainLooper()).post { cb() } }
    }

    // ---------------------------------------------------------------------------------------------
    // rosto: piscar sempre, boca com a voz, carinha feliz nos pulinhos

    private fun updateFace(t: Float, dt: Float) {
        if (faceEntities.isEmpty()) return
        if (t >= nextBlink) {
            blinkEnd = t + 0.12f
            //às vezes pisca duas vezes seguidas
            nextBlink = if (Random.nextFloat() < 0.18f) t + 0.32f else t + 2.2f + Random.nextFloat() * 3.6f
        }
        val eyesClosed = t < blinkEnd || t in eyesShutFrom..eyesShutUntil
        var target = 0f
        if (talking) {
            //a boca só segue o som de verdade da voz: em silêncio fica fechada
            target = runCatching { mouthLevel() }.getOrDefault(0f).coerceIn(0f, 1f)
        }
        //no sofá: quando ela vira a cabeça pra tela e "te vê", abre e fecha a boquinha uma vez
        if (phase == Phase.LOOK) {
            val u = ((t - phaseStart) - 1.55f) / 0.9f
            if (u in 0f..1f) target = max(target, 0.75f * sin(u * PI.toFloat()))
        }
        mouth += (target - mouth) * (1f - exp(-dt * 22f))
        val key = when {
            t in happyFrom..happyUntil -> "happy"
            else -> "e${if (eyesClosed) 1 else 0}m${when { mouth < 0.16f -> 0; mouth < 0.48f -> 1; else -> 2 }}"
        }
        if (key != faceKey) {
            val next = faceEntities[key] ?: return
            //coloca a expressão nova antes de tirar a velha: nunca fica um quadro sem rosto
            scene.addEntity(next)
            faceEntities[faceKey]?.let { scene.remove(it) }
            faceKey = key
        }
    }

    // ---------------------------------------------------------------------------------------------
    // cabelo: cada mecha é uma "ponta" com inércia e gravidade presa ao osso da cabeça

    private val hw = FloatArray(16)
    private fun updateHair(t: Float, dt: Float, onSofa: Boolean) {
        if (strands.isEmpty()) return
        val tm = engine.transformManager
        val hr = FloatArray(9)
        var parentNow = -1
        for (s in strands) {
            if (s.parent != parentNow) {
                parentNow = s.parent
                tm.getWorldTransform(tm.getInstance(s.parent), hw)
                //rotação do osso pai (sem a escala do armature)
                for (c in 0..2) {
                    val l = sqrt(hw[c * 4] * hw[c * 4] + hw[c * 4 + 1] * hw[c * 4 + 1] + hw[c * 4 + 2] * hw[c * 4 + 2]).coerceAtLeast(1e-6f)
                    hr[c * 3] = hw[c * 4] / l; hr[c * 3 + 1] = hw[c * 4 + 1] / l; hr[c * 3 + 2] = hw[c * 4 + 2] / l
                }
            }
            val damp = exp(-dt * s.damp)
            val pull = 1f - exp(-dt * s.pull)
            val maxAngle = s.maxAngle
            val r = s.rest
            //pivô no mundo
            val px = hw[0] * r[12] + hw[4] * r[13] + hw[8] * r[14] + hw[12]
            val py = hw[1] * r[12] + hw[5] * r[13] + hw[9] * r[14] + hw[13]
            val pz = hw[2] * r[12] + hw[6] * r[13] + hw[10] * r[14] + hw[14]
            //direção da mecha "presa" à cabeça (eixo -Y do osso em repouso)
            val lx = -r[4]; val ly = -r[5]; val lz = -r[6]
            var cx = hr[0] * lx + hr[3] * ly + hr[6] * lz
            var cy = hr[1] * lx + hr[4] * ly + hr[7] * lz
            var cz = hr[2] * lx + hr[5] * ly + hr[8] * lz
            val cl = sqrt(cx * cx + cy * cy + cz * cz).coerceAtLeast(1e-6f); cx /= cl; cy /= cl; cz /= cl
            //alvo: igual ao repouso preso no pai, ou (saia) puxado pelas coxas
            var gx = cx; var gy = cy; var gz = cz
            if (s.legF > 0f && legUpL != 0 && legUpR != 0) {
                val rl = legRot(legUpL); val rr = legRot(legUpR)
                val a1 = s.legDirL; val a2 = s.legDirR
                val lx2 = rl[0] * a1[0] + rl[3] * a1[1] + rl[6] * a1[2]
                val ly2 = rl[1] * a1[0] + rl[4] * a1[1] + rl[7] * a1[2]
                val lz2 = rl[2] * a1[0] + rl[5] * a1[1] + rl[8] * a1[2]
                val rx2 = rr[0] * a2[0] + rr[3] * a2[1] + rr[6] * a2[2]
                val ry2 = rr[1] * a2[0] + rr[4] * a2[1] + rr[7] * a2[2]
                val rz2 = rr[2] * a2[0] + rr[5] * a2[1] + rr[8] * a2[2]
                val f = s.legF; val w = s.legW
                gx = (1 - f) * cx + f * (w * lx2 + (1 - w) * rx2)
                gy = (1 - f) * cy + f * (w * ly2 + (1 - w) * ry2)
                gz = (1 - f) * cz + f * (w * lz2 + (1 - w) * rz2)
                val gl = sqrt(gx * gx + gy * gy + gz * gz).coerceAtLeast(1e-6f); gx /= gl; gy /= gl; gz /= gl
            }
            val L = s.length
            if (!s.init) {
                s.tip[0] = px + gx * L; s.tip[1] = py + gy * L; s.tip[2] = pz + gz * L
                s.tip.copyInto(s.prevTip); s.init = true
            }
            //inércia + gravidade + leve brisa
            val vx = (s.tip[0] - s.prevTip[0]) * damp
            val vy = (s.tip[1] - s.prevTip[1]) * damp
            val vz = (s.tip[2] - s.prevTip[2]) * damp
            s.tip.copyInto(s.prevTip)
            s.tip[0] += vx
            s.tip[1] += vy - 9.8f * dt * dt
            s.tip[2] += vz
            //volta para o formato do penteado, com um balanço leve e contínuo (brisa) no cabelo
            val ph = s.phase
            val sx = s.sway * (sin(t * 1.15f + ph) + 0.35f * sin(t * 2.7f + ph * 1.7f))
            val sz = s.sway * 0.6f * sin(t * 0.85f + ph * 2.3f)
            s.tip[0] += (px + (gx + sx) * L - s.tip[0]) * pull
            s.tip[1] += (py + gy * L - s.tip[1]) * pull
            s.tip[2] += (pz + (gz + sz) * L - s.tip[2]) * pull
            //assento e encosto do sofá: a aba deita em cima em vez de atravessar
            if (s.collide && onSofa) collideSofa(s.tip)
            //saia: não entra nas coxas
            if (s.thighs && legLoL != 0 && legLoR != 0) {
                collideThigh(s.tip, legPos(legUpL), legPos(legLoL), THIGH_R)
                collideThigh(s.tip, legPos(legUpR), legPos(legLoR), THIGH_R)
            }
            //comprimento fixo
            var dx = s.tip[0] - px; var dy = s.tip[1] - py; var dz = s.tip[2] - pz
            val dl = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6f); dx /= dl; dy /= dl; dz /= dl
            //limite do balanço (em volta do alvo)
            val gdot = (gx * dx + gy * dy + gz * dz).coerceIn(-1f, 1f)
            val gang = acos(gdot)
            if (gang > maxAngle) {
                val k = maxAngle / gang
                dx = gx + (dx - gx) * k; dy = gy + (dy - gy) * k; dz = gz + (dz - gz) * k
                val n = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6f); dx /= n; dy /= n; dz /= n
            }
            val dot = (cx * dx + cy * dy + cz * dz).coerceIn(-1f, 1f)
            val ang = acos(dot)
            s.tip[0] = px + dx * L; s.tip[1] = py + dy * L; s.tip[2] = pz + dz * L
            //rotação: eixo (presa x atual) no espaço da cabeça
            var ax = cy * dz - cz * dy; var ay = cz * dx - cx * dz; var az = cx * dy - cy * dx
            val al = sqrt(ax * ax + ay * ay + az * az)
            val local = r.copyOf()
            if (al > 1e-5f && ang > 1e-4f) {
                ax /= al; ay /= al; az /= al
                val hx = hr[0] * ax + hr[1] * ay + hr[2] * az
                val hy = hr[3] * ax + hr[4] * ay + hr[5] * az
                val hz = hr[6] * ax + hr[7] * ay + hr[8] * az
                val rot = axisAngle(hx, hy, hz, ang)
                for (c in 0..2) for (row in 0..2) {
                    local[c * 4 + row] = rot[row] * r[c * 4] + rot[3 + row] * r[c * 4 + 1] + rot[6 + row] * r[c * 4 + 2]
                }
            }
            tm.setTransform(tm.getInstance(s.entity), local)
        }
    }

    private fun collideSofa(p: FloatArray) {
        if (p[0] < -SEAT_HALF_W || p[0] > SEAT_HALF_W || p[2] > 0.22f) return
        if (p[1] < SEAT_Y && p[2] > BACK_Z) p[1] = SEAT_Y
        if (p[2] < BACK_Z && p[1] < 0.86f) p[2] = BACK_Z
    }

    /** Matriz 3x3 (coluna principal) de rotação em volta de um eixo unitário. */
    private fun axisAngle(x: Float, y: Float, z: Float, a: Float): FloatArray {
        val c = cos(a); val s = sin(a); val k = 1 - c
        return floatArrayOf(
            c + x * x * k, y * x * k + z * s, z * x * k - y * s,
            x * y * k - z * s, c + y * y * k, z * y * k + x * s,
            x * z * k + y * s, y * z * k - x * s, c + z * z * k
        )
    }

    /** Giro em Y em volta do ponto (0, 0, z). */
    private fun yawAround(out: FloatArray, yawDeg: Float, z: Float) {
        val r = Math.toRadians(yawDeg.toDouble())
        val c = cos(r).toFloat(); val sn = sin(r).toFloat()
        out.fill(0f)
        out[0] = c; out[2] = -sn
        out[5] = 1f
        out[8] = sn; out[10] = c
        out[12] = -sn * z; out[14] = z - c * z; out[15] = 1f
    }

    private fun updateSofa(alpha: Float) {
        val s = sofa ?: return
        if (alpha <= 0.001f) {
            if (sofaInScene) { scene.removeEntities(s.entities); sofaInScene = false }
            return
        }
        if (!sofaInScene) { scene.addEntities(s.entities); sofaInScene = true }
        s.instance.materialInstances.forEach { mi ->
            mi.setParameter("baseColorFactor", Colors.RgbaType.LINEAR, 1f, 1f, 1f, alpha)
        }
    }

    /** Recomeça a cena de entrada. */
    fun replay() {
        startNanos = 0L; lastNanos = 0L; greeted = false
        phase = Phase.SIT; phaseStart = 0f; cur = -1; prev = -1; happyUntil = -1f; eyesShutUntil = -1f; patSayAt = -1f; headSayAt = -1f;countSayAt = -1f; pointAt = -1f; angerUntil = -1f; reaction = null; angerMark.value = null
        strands.forEach { it.init = false }
    }

    fun destroy() {
        pause()
        uiHelper.detach()
        character?.let { scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
        sofa?.let { if (sofaInScene) scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
        character = null; sofa = null
        faceEntities.clear()
        resourceLoader.destroy()
        assetLoader.destroy()
        materials.destroyMaterials()
        materials.destroy()
        swapChain?.let { engine.destroySwapChain(it) }
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
    }
}
