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
 * gesticula enquanto fala, pisca sempre, mexe a boca com a voz e, ao tocar nela, dá pulinhos sorrindo.
 * A fluidez (molas, inércia, cabelo e roupa) fica no [CompanionMotion].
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
    private var drawn = 0

    /** Chamado uma vez quando ela vai acenar (hora do "oi"). */
    @Volatile var onGreeting: (() -> Unit)? = null
    /** true enquanto a voz está falando. */
    @Volatile var talking = false
    /** Boca vinda da voz: abertura (0..1) e formato (-1 "u/o" .. 1 "i/e"). */
    @Volatile var mouthShape: (FloatArray) -> Unit = { it.fill(0f) }
    /** Segundos de fala que ainda faltam (grande = ainda vem mais). */
    @Volatile var speechLeft: () -> Float = { 0f }
    /** Arrastar com o dedo gira a personagem livremente (360°, com embalo ao soltar). */
    private var yaw = 0f
    private var yawVel = 0f
    /** velocidade do giro que está aparecendo (suavizada), para a cabeça e o tronco atrasarem */
    private var yawShown = 0f
    private var yawStep = 0f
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
    /** duas mãos no peito durante a apresentação ("sou sua assistente pessoal") */
    private val heartRequest = java.util.concurrent.atomic.AtomicReference<Float?>(null)
    fun heartIn(delaySec: Float) { heartRequest.set(delaySec) }
    private var heartAt = -1f
    private var lastExtra = ""
    /** olhos fechados (gostando do carinho), a boca continua seguindo a voz */
    private var eyesShutFrom = 0f
    private var eyesShutUntil = -1f
    private var vpW = 1
    private var vpH = 1
    private val hitBones = HashMap<String, Int>()

    // ---------------- animações ----------------
    private val anims = HashMap<String, Int>()
    private enum class Phase { SIT, LOOK, STAND, WAVE, LIVE }
    private var phase = Phase.SIT
    private var phaseStart = 0f
    private var cur = -1
    private var curStart = 0f
    private var curLoop = false
    /** molas, inércia, troca de animação e física do cabelo/roupa */
    private var motion: CompanionMotion? = null
    private val motionScene = CompanionMotion.Scene()
    private var bones = IntArray(0)
    private var bonesParent = 0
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
    private val voiceMouth = FloatArray(2)
    /** rosto animado em quadros contínuos (pálpebras e boca); se o aparelho não aceitar, fica o de malhas trocadas */
    private val face = CompanionFace(context)
    private var faceLive = false
    private var faceTried = false
    private var winkFrom = -1f
    private var winkUntil = -1f

    // ---------------- cena do botão (buscar, trazer, clicar) ----------------
    internal val errand = CompanionErrand()
    private var prop: FilamentAsset? = null
    private var propInScene = false
    private var propTexture: com.google.android.filament.Texture? = null
    /** próximo texto do botão: aparece no meio da volta que ele dá quando é clicado */
    @Volatile private var propNext: android.graphics.Bitmap? = null
    private val handL = FloatArray(3)
    private val handR = FloatArray(3)
    private val propM = FloatArray(16)
    private var errandClip = ""

    private var headEntity = 0

    companion object {
        /** Onde ela fica em pé (na frente do sofá), em metros. */
        private const val STAND_Z = 0.34f
        /** sacudida de cabeça depois do pulinho de levantar: olhos fechados nesse pedaço */
        private const val SHAKE_FROM = 2.50f
        private const val SHAKE_TO = 3.22f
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
        if (character == null) { face.prepare(); load() }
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
        //o botão da cena de instalar: carregado mas fora da cena até ela trazer
        prop = loadGlb("companion/button.glb")
        prop?.let { scene.removeEntities(it.entities) }
        errand.button.onFlip = { propNext?.let { setPropLabel(it) }; propNext = null }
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
        //o tamanho que o motor calcula para a malha com ossos não acompanha a pose: sem isso o corpo podia sumir
        //perto da borda da tela (quando ela sai andando)
        runCatching {
            val rm = engine.renderableManager
            (ch.entities + (prop?.entities ?: IntArray(0))).forEach { e -> if (rm.hasComponent(e)) rm.setCulling(rm.getInstance(e), false) }
        }.onFailure { Logger.warning(tag, "culling setup failed", it) }
        val skinJoints = runCatching { if (ch.instance.skinCount > 0) ch.instance.getJointsAt(0) else IntArray(0) }.getOrDefault(IntArray(0))
        headEntity = ch.getFirstEntityByName("Head")
        motion = runCatching { buildMotion(ch, skinJoints) }.onFailure { Logger.warning(tag, "motion setup failed", it) }.getOrNull()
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

    /** Junta os ossos da pele e as pontas das cadeias (nomes terminados em _e), do pai para o filho. */
    private fun buildMotion(ch: FilamentAsset, skinJoints: IntArray): CompanionMotion? {
        if (skinJoints.isEmpty()) return null
        val tm = engine.transformManager
        val all = LinkedHashSet<Int>(); skinJoints.forEach { all += it }
        ch.entities.forEach { e -> if (ch.getName(e)?.endsWith("_e") == true && tm.hasComponent(e)) all += e }
        fun parentOf(e: Int): Int = tm.getParent(tm.getInstance(e))
        val order = ArrayList<Int>(); val done = HashSet<Int>()
        fun visit(e: Int) { if (e in done) return; val p = parentOf(e); if (p in all) visit(p); done += e; order += e }
        all.forEach { visit(it) }
        val at = HashMap<Int, Int>(); order.forEachIndexed { i, e -> at[e] = i }
        bones = order.toIntArray()
        bonesParent = parentOf(ch.getFirstEntityByName("Hips"))
        val rest = Array(bones.size) { i -> FloatArray(16).also { tm.getTransform(tm.getInstance(bones[i]), it) } }
        val base = FloatArray(16).also { tm.getWorldTransform(tm.getInstance(bonesParent), it) }
        return CompanionMotion(Array(bones.size) { ch.getName(bones[it]) ?: "" }, IntArray(bones.size) { at[parentOf(bones[it])] ?: -1 }, rest, base)
    }

    private val bm = FloatArray(16)
    private val baseM = FloatArray(16)
    /** Pose da animação → motor de movimento → esqueleto. */
    private fun applyMotion(dt: Float, onSofa: Boolean) {
        val mo = motion ?: return
        val tm = engine.transformManager
        for (i in bones.indices) if (!mo.isChain(i)) { tm.getTransform(tm.getInstance(bones[i]), bm); mo.setLocal(i, bm) }
        tm.getWorldTransform(tm.getInstance(bonesParent), baseM)
        motionScene.yawVel = if (phase == Phase.LIVE && !errand.active) yawShown else 0f
        motionScene.yawStep = yawStep
        motionScene.onSofa = onSofa
        motionScene.life = if (phase == Phase.SIT || phase == Phase.LOOK) 0.35f else 1f
        mo.update(dt, baseM, motionScene)
        tm.openLocalTransformTransaction()
        for (i in bones.indices) { mo.getLocal(i, bm); tm.setTransform(tm.getInstance(bones[i]), bm) }
        tm.commitLocalTransformTransaction()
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
        val options = listOf("talk", "talk_b", "talk_c", "talk_d").filter { it != not && anims.containsKey(it) }
        return if (options.isEmpty()) "talk" else options[Random.nextInt(options.size)]
    }

    /**
     * Fim de um gesto: fala com as mãos só se der tempo de fazer o gesto inteiro; senão os braços descansam.
     * (Um gesto que começava no finalzinho da fala era cortado no meio: o braço subia e já descia, sem sentido.)
     */
    private fun afterGesture(t: Float, not: String = ""): String {
        val left = if (talking) runCatching { speechLeft() }.getOrDefault(0f) else 0f
        val soon = (pointAt >= 0f && pointAt - t < 2.4f) || (heartAt >= 0f && heartAt - t < 2.4f)
        return if (left > 1.7f && !soon) pickTalk(not) else "idle"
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
            //ela já está desenhada: a sala pode clarear (o primeiro quadro ainda leva um tiquinho pra chegar na tela)
            if (drawn < 4 && (face.ready || t > 1.2f) && ++drawn == 4) CompanionRoomFade.roomDrawn = true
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

    private fun ease(x: Float): Float { val c = x.coerceIn(0f, 1f); return c * c * (3 - 2 * c) }
    private fun dur(i: Int): Float = character?.instance?.animator?.getAnimationDuration(i) ?: 0f

    /** Troca de animação: a nova vale na hora e a diferença (com a velocidade) se dissolve em [fade] segundos. */
    private fun play(name: String, now: Float, fade: Float, loop: Boolean) {
        val i = anims[name] ?: return
        if (i == cur) return
        if (cur >= 0 && fade > 0f) motion?.transition(fade.coerceIn(0.16f, 0.55f))
        cur = i; curStart = now; curLoop = loop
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
        heartRequest.getAndSet(null)?.let { d -> heartAt = t + d }
        val now = anims.entries.firstOrNull { it.value == cur }?.key ?: ""
        val busyBody = now == "jump" || now == "head_pat" || now == "head_touch"
        //mãos no peito: sai do alto do aceno (que já deu pelo menos um tchauzinho) direto pro gesto
        if (heartAt in 0f..t && (phase != Phase.WAVE || t - phaseStart > 1.25f)) {
            heartAt = -1f
            if (anims.containsKey("heart") && (phase == Phase.WAVE || phase == Phase.LIVE) && !busyBody && (pointAt < 0f || pointAt - t > 0.8f)) {
                setPhase(Phase.LIVE, t); play("heart", t, 0.5f, false); nextLook = t + 8f
            }
        }
        //hora de apontar: sai do aceno (ou do gesto de falar) direto pro dedinho apontando, com uma piscadela
        if (pointAt >= 0f && t >= pointAt) {
            pointAt = -1f
            if (anims.containsKey("point") && ((phase == Phase.WAVE && t - phaseStart > 1.2f) || phase == Phase.LIVE) && !busyBody) {
                setPhase(Phase.LIVE, t); play("point", t, 0.4f, false); nextLook = t + 8f; winkFrom = t + 0.62f; winkUntil = t + 1.10f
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
                if (curDone(t, 0.38f)) { setPhase(Phase.WAVE, t); play("wave", t, 0.45f, false); greet() }
            }
            Phase.WAVE -> {
                sofaAlpha = 0f
                //um movimento só: sobe, dois tchauzinhos e desce (a fala continua com a animação de falar)
                if (curDone(t, 0.25f)) { setPhase(Phase.LIVE, t); play(afterGesture(t), t, 0.5f, true); nextLook = t + 3f + Random.nextFloat() * 2.5f }
            }
            Phase.LIVE -> if (errand.active) {
                sofaAlpha = 0f
                pointAt = -1f; heartAt = -1f; reaction = null; reactRequest.set(null); lookRequest.set(false); poked.set(false); pendingTap.set(null)
                errand.step(dt, halfWidth()) { n -> anims[n]?.let { dur(it) } ?: 1f }
                if (errand.clip != errandClip) {
                    errandClip = errand.clip
                    //voltou pra tela do outro lado: o cabelo e a roupa recomeçam parados, sem chicotear
                    if (errand.fade <= 0f) { motion?.reset(); cur = -1 }
                    play(errandClip, t, errand.fade, errand.loop)
                }
                if (!errand.active) { errandClip = ""; play(afterGesture(t), t, 0.6f, true); nextLook = t + 3f }
            } else {
                sofaAlpha = 0f
                val curName = anims.entries.firstOrNull { it.value == cur }?.key ?: ""
                if (celebrateSoon) { celebrateSoon = false; poked.set(true) }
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
                    curName == "angry" || curName == "look_back" -> { poked.set(false); if (curDone(t, 0.6f)) play(afterGesture(t), t, 0.8f, true) }
                    hit == 2 && curName != "head_touch" && curName != "head_pat" && curName != "jump" && anims.containsKey("head_touch") -> {
                        //tocou na cabeça: olha pra cima procurando o que foi
                        play("head_touch", t, 0.45f, false); headSayAt = t + 0.6f
                    }
                    curName == "head_touch" -> if (curDone(t, 0.45f)) play(afterGesture(t), t, 0.7f, true)
                    poked.getAndSet(false) && curName != "jump" && curName != "head_pat" -> {
                        //mistura longa: o pulo começa com um instantinho parado, então vem macio de qualquer movimento (falando, olhando...)
                        play("jump", t, 0.5f, false); happyFrom = t + 0.2f; happyUntil = t + dur(anims["jump"] ?: 0)
                    }
                    curName == "jump" -> if (curDone(t, 0.4f)) play(afterGesture(t), t, 0.65f, true)
                    curName == "heart" -> if (curDone(t, 0.45f)) play(afterGesture(t), t, 0.7f, true)
                    curName == "point" -> if (curDone(t, 0.45f)) play(afterGesture(t), t, 0.7f, true)
                    //contando nos dedos: a fala "1, 2, 3" é dela mesma, não troca pra animação de falar
                    curName == "count" -> if (curDone(t, 0.6f)) { play(afterGesture(t), t, 0.9f, true); nextLook = t + 3.5f + Random.nextFloat() * 3f }
                    //falando: troca de gesto no fim de cada laço (nunca o mesmo duas vezes seguidas)
                    curName.startsWith("talk") -> {
                        val local = (t - curStart) % max(0.01f, dur(cur))
                        when {
                            loopEnd(t, 0.06f) -> { play(afterGesture(t, curName), t, 0.9f, true); if (!talking) nextLook = t + 3.5f + Random.nextFloat() * 2.5f }
                            //a fala acabou: o braço que está subindo termina o gesto antes de descer (nunca volta do meio do caminho)
                            !talking && (local < 0.10f || local > 0.95f) -> { play("idle", t, 0.8f, true); nextLook = t + 3.5f + Random.nextFloat() * 2.5f }
                        }
                    }
                    talking && curName == "idle" -> { val g = afterGesture(t); if (g != "idle") play(g, t, 0.7f, true) else nextLook = max(nextLook, t + 2f) }
                    talking -> { val g = afterGesture(t); play(g, t, 0.7f, true); if (g == "idle") nextLook = t + 3f }
                    curName in IDLE_EXTRAS -> if (curDone(t, 0.6f)) {
                        play("idle", t, 0.9f, true); nextLook = t + 3f + Random.nextFloat() * 3f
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
        val yawBefore = yaw
        if (errand.active) {
            yawVel = 0f; yaw = errand.yaw
        } else if (phase == Phase.LIVE) {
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
        val rx = if (errand.active) errand.x else 0f; val rz = if (errand.active) errand.z else 0f
        m[12] += rx; m[14] += rz
        tm.setTransform(tm.getInstance(ch.root), m)

        // ---------- esqueleto ----------
        val a = ch.instance.animator
        if (cur >= 0) {
            //andando: o passo segue a distância que ela percorreu, então o pé não escorrega
            a.applyAnimation(cur, animTime(cur, if (errand.active && errand.walking) errand.stepTime else t - curStart, curLoop))
        }
        if (dt > 0f) yawShown += ((yaw - yawBefore) / dt - yawShown) * (1f - exp(-dt * 14f))
        yawStep = yaw - yawBefore
        if (kotlin.math.abs(yawStep) > 180f) yawStep = 0f
        motionScene.yawX = rx; motionScene.yawZ = STAND_Z + rz
        applyMotion(dt, sofaAlpha > 0.02f)
        a.updateBoneMatrices()
        updateProp(dt)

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
        voiceMouth[0] = 0f; voiceMouth[1] = 0f
        //a boca só segue o som de verdade da voz: em silêncio fica fechada
        if (talking) runCatching { mouthShape(voiceMouth) }
        //no sofá: quando ela vira a cabeça pra tela e "te vê", abre e fecha a boquinha uma vez
        if (phase == Phase.LOOK) {
            val u = ((t - phaseStart) - 1.55f) / 0.9f
            if (u in 0f..1f) { voiceMouth[0] = max(voiceMouth[0], 0.6f * sin(u * PI.toFloat())); voiceMouth[1] = 0.25f }
        }
        val shut = t in eyesShutFrom..eyesShutUntil ||
            (phase == Phase.STAND && t - phaseStart in SHAKE_FROM..SHAKE_TO)
        val glad = t in happyFrom..happyUntil
        if (!faceTried && face.ready) {
            faceTried = true
            faceLive = runCatching {
                val rm = engine.renderableManager
                val e = faceEntities.getValue("e0m0")
                face.bind(engine, rm.getMaterialInstanceAt(rm.getInstance(e), 0))
            }.onFailure { Logger.warning(tag, "animated face unavailable", it) }.getOrDefault(false)
            if (faceLive && faceKey != "e0m0") {
                scene.addEntity(faceEntities.getValue("e0m0")); faceEntities[faceKey]?.let { scene.remove(it) }; faceKey = "e0m0"
            }
        }
        if (faceLive) {
            val smile = if (winkUntil >= 0f && t in winkFrom - 0.2f..winkUntil + 0.8f) 0.9f else if (phase == Phase.LIVE) 0.45f else 0.2f
            face.update(engine, t, dt, voiceMouth[0], voiceMouth[1], glad, shut, t in winkFrom..winkUntil, smile)
            return
        }
        // ---------- reserva: uma malha por expressão ----------
        if (t >= nextBlink) {
            blinkEnd = t + 0.12f
            nextBlink = if (Random.nextFloat() < 0.18f) t + 0.32f else t + 2.2f + Random.nextFloat() * 3.6f
        }
        mouth += (voiceMouth[0] - mouth) * (1f - exp(-dt * 22f))
        val key = when {
            glad -> "happy"
            else -> "e${if (t < blinkEnd || shut) 1 else 0}m${when { mouth < 0.16f -> 0; mouth < 0.48f -> 1; else -> 2 }}"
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
    // o botão que ela traz

    /** Metade da largura que a câmera mostra na distância dela (metros). */
    private fun halfWidth(): Float = 0.249f * 3.86f * vpW / max(1, vpH)

    /** Começa a cena (só se ela já estiver de pé e à toa). */
    fun startErrand(): Boolean {
        if (phase != Phase.LIVE || errand.active || !anims.containsKey("walk") || prop == null) return false
        yaw = ((yaw + 180f) % 360f + 360f) % 360f - 180f
        errandClip = ""; errand.start(yaw)
        return true
    }
    val standing: Boolean get() = phase == Phase.LIVE && !errand.active
    /** Pulinho de comemoração assim que ela estiver no lugar. */
    fun celebrate() { celebrateSoon = true }
    @Volatile private var celebrateSoon = false

    /** Texto do botão agora ([next] = só depois do próximo clique, no meio da volta). */
    fun propLabel(bitmap: android.graphics.Bitmap, next: Boolean) { if (next) propNext = bitmap else setPropLabel(bitmap) }

    private fun setPropLabel(b: android.graphics.Bitmap) {
        val mi = prop?.instance?.materialInstances?.firstOrNull() ?: return
        runCatching {
            if (!mi.material.hasParameter("baseColorMap")) return
            val levels = 5
            val tex = com.google.android.filament.Texture.Builder().width(b.width).height(b.height).levels(levels)
                .sampler(com.google.android.filament.Texture.Sampler.SAMPLER_2D)
                .format(com.google.android.filament.Texture.InternalFormat.SRGB8_A8).build(engine)
            for (l in 0 until levels) {
                val s = if (l == 0) b else android.graphics.Bitmap.createScaledBitmap(b, b.width shr l, b.height shr l, true)
                val buf = ByteBuffer.allocateDirect(s.byteCount).order(ByteOrder.nativeOrder())
                s.copyPixelsToBuffer(buf); buf.rewind()
                tex.setImage(engine, l, com.google.android.filament.Texture.PixelBufferDescriptor(
                    buf, com.google.android.filament.Texture.Format.RGBA, com.google.android.filament.Texture.Type.UBYTE))
            }
            mi.setParameter("baseColorMap", tex, com.google.android.filament.TextureSampler(
                com.google.android.filament.TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR,
                com.google.android.filament.TextureSampler.MagFilter.LINEAR,
                com.google.android.filament.TextureSampler.WrapMode.CLAMP_TO_EDGE).apply { anisotropy = 4f })
            propTexture?.let { engine.destroyTexture(it) }
            propTexture = tex
        }.onFailure { Logger.warning(tag, "button label failed", it) }
    }

    private fun updateProp(dt: Float) {
        val p = prop ?: return
        val show = errand.active && errand.button.visible && run {
            boneWorld("LeftHand")?.let { for (c in 0..2) handL[c] = it[c].toFloat() }
            boneWorld("RightHand")?.let { for (c in 0..2) handR[c] = it[c].toFloat() }
            errand.button.update(dt, handL, handR, propM)
        }
        if (!show) { if (propInScene) { scene.removeEntities(p.entities); propInScene = false }; return }
        val tm = engine.transformManager
        tm.setTransform(tm.getInstance(p.root), propM)
        //clarão do clique: a cor passa um pouquinho do normal e volta
        val g = 1f + 0.35f * errand.button.glow
        p.instance.materialInstances.forEach { it.setParameter("baseColorFactor", Colors.RgbaType.LINEAR, g, g, g, 1f) }
        if (!propInScene) { scene.addEntities(p.entities); propInScene = true }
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
        phase = Phase.SIT; phaseStart = 0f; cur = -1; happyUntil = -1f; eyesShutUntil = -1f; patSayAt = -1f; headSayAt = -1f;countSayAt = -1f; pointAt = -1f; heartAt = -1f; winkFrom = -1f; winkUntil = -1f; errand.cancel(); errandClip = ""; angerUntil = -1f; reaction = null; angerMark.value = null
        motion?.reset(); yawShown = 0f
    }

    fun destroy() {
        pause()
        uiHelper.detach()
        character?.let { scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
        sofa?.let { if (sofaInScene) scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
        prop?.let { if (propInScene) scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
        errand.cancel()
        character = null; sofa = null; prop = null
        face.destroy(engine)
        propTexture?.let { engine.destroyTexture(it) }; propTexture = null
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
