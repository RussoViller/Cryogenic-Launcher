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

package com.russoviller.cryogenic.game.launch

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.ComponentName
import androidx.test.core.app.ApplicationProvider
import com.russoviller.cryogenic.ui.activities.MainActivity
import com.russoviller.cryogenic.ui.activities.VMActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAppTask

/** O Launcher guardado embaixo do jogo só pode seguir em frente quando a tela do jogo não está mais lá (no DeX ele é criado na hora). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class GameReturnTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private fun onTop(type: Class<*>) {
        val task = ShadowAppTask.newInstance(); shadowOf(task).setTaskInfo(ActivityManager.RecentTaskInfo().apply { topActivity = ComponentName(app, type) })
        shadowOf(app.getSystemService(ActivityManager::class.java)).setAppTasks(listOf(task))
    }

    @Test
    fun waitsWhileTheGameIsOnTop() {
        val kept = Robolectric.buildActivity(Activity::class.java, GameReturn.launcherIntent(app)).get()
        onTop(VMActivity::class.java); assertTrue(GameReturn.gameOnTop(kept))
        onTop(MainActivity::class.java); assertFalse("o jogo fechou", GameReturn.gameOnTop(kept))
        //aberto pelo ícone, nunca espera
        onTop(VMActivity::class.java); assertFalse(GameReturn.gameOnTop(Robolectric.buildActivity(Activity::class.java).get()))
    }
}
