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

package com.russoviller.cryogenic.ui.base

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.russoviller.cryogenic.utils.logging.Logger
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * O celular ligado num monitor: Samsung DeX, Ready For, modo desktop do Android e parecidos.
 *
 * Nesse modo a tela tem a densidade de um monitor (um DeX de 1920x1080 tem 1920x1080 dp), e o desenho do celular ficava minúsculo no
 * canto. Aqui o Launcher usa a mesma conta do Launcher de PC: tudo cresce junto com a janela, e a tela inicial e as barras são as dele.
 */
object DesktopMode {
    private const val TAG = "DesktopMode"
    /** a janela para a qual o Launcher de PC foi desenhado */
    private const val BASE_WIDTH = 1180f
    private const val BASE_HEIGHT = 660f
    private const val MAX_SCALE = 2.2f
    /** janela solta menor que isto: continua com o desenho do celular */
    private const val MIN_WIDTH_DP = 840
    private const val MIN_HEIGHT_DP = 420
    private const val RESIZE_SETTLE_MS = 450L

    /** O Launcher está com o desenho do PC. */
    var active by mutableStateOf(false)
        internal set

    fun scaleFor(widthDp: Int, heightDp: Int): Float = min(widthDp / BASE_WIDTH, heightDp / BASE_HEIGHT).coerceIn(1f, MAX_SCALE)

    fun fits(widthDp: Int, heightDp: Int): Boolean = widthDp >= MIN_WIDTH_DP && heightDp >= MIN_HEIGHT_DP && widthDp > heightDp

    /** O quanto a janela de [base] deve crescer, ou null fora do modo desktop. */
    fun scaleOf(base: Context): Float? {
        val config = base.resources.configuration
        if (!isDesktop(base, config) || !fits(config.screenWidthDp, config.screenHeightDp)) return null
        return scaleFor(config.screenWidthDp, config.screenHeightDp)
    }

    fun isDesktop(context: Context, config: Configuration): Boolean =
        (config.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_DESK || samsungDex(config) || onOtherDisplay(context) ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PC)

    /** O jeito que a Samsung documenta para saber se o DeX está ligado. */
    private fun samsungDex(config: Configuration): Boolean = runCatching {
        val type = config.javaClass
        type.getField("SEM_DESKTOP_MODE_ENABLED").getInt(type) == type.getField("semDesktopModeEnabled").getInt(config)
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun onOtherDisplay(context: Context): Boolean = runCatching {
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) context.display else (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
        display != null && display.displayId != Display.DEFAULT_DISPLAY
    }.getOrDefault(false)

    /**
     * Cuida do tamanho de uma tela do Launcher. O crescimento entra nos recursos da própria tela: assim os menus e diálogos, que são
     * outras janelas, crescem igual.
     */
    class Window(private val activity: Activity) {
        private var base: Context? = null
        private var scale: Float? = null
        private val handler = Handler(Looper.getMainLooper())
        private val rebuild = Runnable {
            val now = base?.let(::scaleOf); val before = scale
            val changed = if (now == null || before == null) now != before else abs(now / before - 1f) > 0.03f
            if (!changed || activity.isFinishing || activity.isDestroyed) return@Runnable
            Logger.info(TAG, "Window changed, scale $before -> $now")
            activity.recreate()
        }

        /** Chamar logo depois do super.attachBaseContext, antes de qualquer leitura dos recursos. */
        fun attach(newBase: Context) {
            base = newBase
            val wanted = runCatching { scaleOf(newBase) }.getOrNull() ?: return
            runCatching {
                activity.applyOverrideConfiguration(Configuration().apply { fontScale = 0f; densityDpi = (newBase.resources.configuration.densityDpi * wanted).roundToInt() })
            }.onSuccess { scale = wanted }.onFailure { Logger.warning(TAG, "Could not resize the interface for desktop mode", it) }
        }

        fun created() { active = scale != null }

        /** A janela do modo desktop mudou de tamanho (ou o modo ligou/desligou): refaz a tela quando ela parar de mudar. */
        fun configurationChanged() { handler.removeCallbacks(rebuild); handler.postDelayed(rebuild, RESIZE_SETTLE_MS) }

        fun destroyed() = handler.removeCallbacks(rebuild)
    }
}
