/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.russoviller.cryogenic.ui.base

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.annotation.CallSuper
import androidx.appcompat.app.AppCompatActivity
import com.russoviller.cryogenic.context.GlobalContext

abstract class AbstractAppCompatActivity : AppCompatActivity() {
    private val desktop by lazy(LazyThreadSafetyMode.NONE) { DesktopMode.Window(this) }

    /** Cresce no modo desktop, como o Launcher de PC. As telas do jogo ficam de fora: os botões são medidos por elas. */
    protected open val growsOnDesktop: Boolean get() = true

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        if (growsOnDesktop) desktop.attach(newBase)
    }

    @CallSuper
    override fun onCreate(savedInstanceState: Bundle?) {
        if (growsOnDesktop) desktop.created()
        super.onCreate(savedInstanceState)
        GlobalContext = this
    }

    @CallSuper
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (growsOnDesktop) desktop.configurationChanged()
    }

    @CallSuper
    override fun onDestroy() {
        desktop.destroyed()
        super.onDestroy()
    }
}
