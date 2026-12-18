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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * 3D da aba da personagem (Filament, fundo transparente sobre o wallpaper).
 *
 * Cena de entrada:
 * - Com modelo riggado (animações "sit"/"stand"/"idle" no GLB): ela fica sentada no sofá,
 *   olha para a pessoa, levanta e o sofá some devagar (fade).
 * - Sem esqueleto (o GLB atual): ela aparece em frente ao sofá virada de lado, vira para a pessoa
 *   e o sofá some devagar. Depois fica "viva": respiração, leve balanço, e mexe ao falar.
 */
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
    private var running = false

    // animações do modelo riggado (-1 = não tem)
    private var animSit = -1
    private var animStand = -1
    private var animIdle = -1
    private var animTalk = -1
    private var animWave = -1

    /** Chamado uma vez quando ela termina de levantar/virar (hora do aceno e do "oi"). */
    @Volatile var onGreeting: (() -> Unit)? = null
    private var greeted = false

    /** Cor do sofá (sRGB 0..1), segue o tema. */
    @Volatile var sofaColor = floatArrayOf(0.62f, 0.70f, 1f)
    /** true enquanto a voz está falando. */
    @Volatile var talking = false
    /** Arrastar com o dedo gira a personagem (volta sozinha). */
    @Volatile var dragYaw = 0f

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
        //o modelo riggado (se existir) tem prioridade; senão o modelo parado
        character = loadGlb("companion/mascote_rig.glb") ?: loadGlb("companion/mascote.glb")
        sofa = loadGlb("companion/sofa.glb")
        sofaInScene = sofa != null
        character?.instance?.animator?.let { a ->
            for (i in 0 until a.animationCount) {
                val n = a.getAnimationName(i).lowercase()
                when {
                    animStand < 0 && ("stand" in n || "levant" in n) -> animStand = i
                    animSit < 0 && ("sit" in n || "sent" in n) -> animSit = i
                    animWave < 0 && ("wave" in n || "acen" in n || "hello" in n) -> animWave = i
                    animTalk < 0 && ("talk" in n || "fal" in n) -> animTalk = i
                    animIdle < 0 && ("idle" in n || "parad" in n) -> animIdle = i
                }
            }
            Logger.info(tag, "Animations: ${a.animationCount} sit=$animSit stand=$animStand idle=$animIdle talk=$animTalk")
        }
        camera.lookAt(0.0, 0.05, 4.6, 0.0, -0.02, 0.0, 0.0, 1.0, 0.0)
    }

    fun start() {
        if (running) return
        running = true
        startNanos = 0L
        choreographer.postFrameCallback(this)
    }

    fun pause() {
        running = false
        choreographer.removeFrameCallback(this)
    }

    private val rigged get() = animSit >= 0 && animStand >= 0

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        choreographer.postFrameCallback(this)
        if (startNanos == 0L) startNanos = frameTimeNanos
        val t = (frameTimeNanos - startNanos) / 1e9f
        runCatching { update(t) }.onFailure { Logger.warning(tag, "update failed", it) }
        val sc = swapChain ?: return
        if (!uiHelper.isReadyToRender) return
        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
    }

    private fun ease(x: Float): Float { val c = x.coerceIn(0f, 1f); return c * c * (3 - 2 * c) }

    private fun update(t: Float) {
        val ch = character ?: return
        val tm = engine.transformManager
        var sofaAlpha: Float
        val m = FloatArray(16)
        if (rigged) {
            //sentada (laço) -> levanta -> parada; o sofá some enquanto ela levanta
            val a = ch.instance.animator
            val sitEnd = 3.2f
            val standDur = a.getAnimationDuration(animStand)
            when {
                t < sitEnd -> a.applyAnimation(animSit, t % max(0.01f, a.getAnimationDuration(animSit)))
                t < sitEnd + standDur -> a.applyAnimation(animStand, t - sitEnd)
                animWave >= 0 && t < sitEnd + standDur + a.getAnimationDuration(animWave) -> {
                    greet()
                    a.applyAnimation(animWave, t - sitEnd - standDur)
                }
                else -> {
                    greet()
                    val idle = if (talking && animTalk >= 0) animTalk else animIdle
                    if (idle >= 0) a.applyAnimation(idle, (t - sitEnd - standDur) % max(0.01f, a.getAnimationDuration(idle)))
                }
            }
            a.updateBoneMatrices()
            sofaAlpha = 1f - ease((t - sitEnd - standDur * 0.35f) / 2.6f)
            yawTranslate(m, dragYaw, 0f, 0f, 0f, 1f, 1f)
        } else {
            //sem esqueleto: entra, vira para a pessoa e o sofá some devagar
            val enter = ease(t / 0.9f)
            val turn = ease((t - 0.9f) / 1.6f)
            sofaAlpha = 1f - ease((t - 2.4f) / 2.6f)
            val baseYaw = -38f * (1 - turn)
            val breathe = sin(t * 2f * PI.toFloat() * 0.24f)
            val sway = sin(t * 2f * PI.toFloat() * 0.11f)
            val talk = if (talking) sin(t * 2f * PI.toFloat() * 3.2f).let { it * it } else 0f
            //"aceno" sem esqueleto: um balancinho alegre logo depois de virar para a pessoa
            val waveT = t - 2.5f
            val wave = if (waveT in 0f..1.6f) sin(waveT * 2f * PI.toFloat() * 1.8f) * (1f - waveT / 1.6f) else 0f
            if (t >= 2.5f) greet()
            val y = -0.06f * (1 - enter) + 0.008f * breathe + 0.014f * talk + 0.01f * kotlin.math.abs(wave)
            val scale = 0.96f + 0.04f * enter
            yawTranslate(m, baseYaw + 3f * sway + 7f * wave + dragYaw, 0f, y, 0.42f, scale, 1f + 0.006f * breathe)
        }
        tm.setTransform(tm.getInstance(ch.root), m)
        //o arrasto volta sozinho
        dragYaw *= exp(-0.06f)
        updateSofa(sofaAlpha)
    }

    private fun greet() {
        if (greeted) return
        greeted = true
        onGreeting?.let { cb -> android.os.Handler(android.os.Looper.getMainLooper()).post { cb() } }
    }

    /** Matriz (coluna principal) com giro em Y, posição e escala (scaleY extra para a respiração). */
    private fun yawTranslate(out: FloatArray, yawDeg: Float, x: Float, y: Float, z: Float, s: Float, sy: Float) {
        val r = Math.toRadians(yawDeg.toDouble())
        val c = cos(r).toFloat(); val sn = sin(r).toFloat()
        out.fill(0f)
        out[0] = c * s; out[2] = -sn * s
        out[5] = s * sy
        out[8] = sn * s; out[10] = c * s
        out[12] = x; out[13] = y; out[14] = z; out[15] = 1f
    }

    private fun srgbToLinear(c: Float) = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

    private fun updateSofa(alpha: Float) {
        val s = sofa ?: return
        if (alpha <= 0.001f) {
            if (sofaInScene) { scene.removeEntities(s.entities); sofaInScene = false }
            return
        }
        if (!sofaInScene) { scene.addEntities(s.entities); sofaInScene = true }
        val col = sofaColor
        s.instance.materialInstances.forEach { mi ->
            mi.setParameter("baseColorFactor", Colors.RgbaType.LINEAR,
                srgbToLinear(col[0]), srgbToLinear(col[1]), srgbToLinear(col[2]), alpha)
        }
        //o sofá fica atrás dela
        val tm = engine.transformManager
        val m = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f; it[14] = -0.1f }
        tm.setTransform(tm.getInstance(s.root), m)
    }

    /** Recomeça a cena de entrada. */
    fun replay() { startNanos = 0L; greeted = false }

    fun destroy() {
        pause()
        uiHelper.detach()
        character?.let { scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
        sofa?.let { if (sofaInScene) scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
        character = null; sofa = null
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
