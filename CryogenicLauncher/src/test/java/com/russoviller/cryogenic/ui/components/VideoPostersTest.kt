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

package com.russoviller.cryogenic.ui.components

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.russoviller.cryogenic.ui.components.VideoPlayer
import com.russoviller.cryogenic.ui.components.VideoPosters
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** O último quadro dos wallpapers em vídeo: cobre o cartão até o player mostrar o primeiro quadro, e o vídeo continua dali. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h300dp-land-xhdpi")
class VideoPostersTest {
    @get:Rule val rule = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private val app: Application = ApplicationProvider.getApplicationContext()
    private fun picture(w: Int, h: Int, color: Int = Color.MAGENTA) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    @Test fun theFrameIsKeptForTheNextTimeTheLauncherOpens() {
        val dir = tmp.newFolder(); VideoPosters.write(dir, "a", picture(64, 36), 4_200L); VideoPosters.write(dir, "a", picture(64, 36), 9_100L); VideoPosters.write(dir, "b", picture(36, 64), 10L)
        val a = VideoPosters.read(dir, "a")!!; assertEquals(9_100L, a.position); assertEquals(64, a.image.width); assertEquals(10L, VideoPosters.read(dir, "b")!!.position); assertNull(VideoPosters.read(dir, "c"))
        //um quadro por wallpaper, e só os dos últimos
        assertEquals(2, dir.listFiles()!!.size); repeat(12) { VideoPosters.write(dir, "w$it", picture(8, 8), 0L) }; assertTrue("${dir.listFiles()!!.size}", dir.listFiles()!!.size <= 8)
    }

    @Test fun anotherVideoWithTheSameNameIsAnotherWallpaper() {
        val f = File(tmp.root, "hero.file").apply { writeText("um") }; val one = VideoPosters.key(android.net.Uri.fromFile(f)); f.writeText("outro vídeo"); assertNotEquals(one, VideoPosters.key(android.net.Uri.fromFile(f)))
    }

    @Test fun anEmptyFrameIsNotAPoster() { VideoPosters.keep(app, "vazio", picture(10, 10, Color.TRANSPARENT), 0L, store = false); assertNull(VideoPosters["vazio"]); VideoPosters.keep(app, "cheio", picture(10, 10), 7L, store = false); assertNotNull(VideoPosters["cheio"]); assertEquals(7L, runBlocking { VideoPosters.load(app, "cheio") }!!.position) }

    /** sem nenhum quadro do vídeo ainda (o simulador nunca decodifica), o cartão mostra o quadro guardado, e não preto */
    @Test fun theCardIsNotBlackWhileTheVideoOpens() {
        val f = File(tmp.root, "hero.file").apply { writeText("um vídeo") }; val uri = android.net.Uri.fromFile(f)
        VideoPosters.keep(app, VideoPosters.key(uri), picture(640, 360), 3_000L, store = false); rule.mainClock.autoAdvance = false
        rule.setContent { Box(Modifier.size(300.dp, 150.dp).background(androidx.compose.ui.graphics.Color.Blue)) { VideoPlayer(uri, Modifier, resumeKey = "hero") } }
        rule.mainClock.advanceTimeBy(600); val shot = rule.onRoot().captureToImage().asAndroidBitmap(); assertEquals(Color.MAGENTA, shot.getPixel(300, 150)); assertEquals(Color.MAGENTA, shot.getPixel(20, 20))
    }

    /** ...e sem quadro guardado aparece o vidro do cartão */
    @Test fun withoutAPosterTheGlassShows() {
        val f = File(tmp.root, "novo.file").apply { writeText("novo") }; rule.mainClock.autoAdvance = false
        rule.setContent { Box(Modifier.size(300.dp, 150.dp).background(androidx.compose.ui.graphics.Color.Blue)) { VideoPlayer(android.net.Uri.fromFile(f), Modifier) } }
        rule.mainClock.advanceTimeBy(300); assertEquals(Color.BLUE, rule.onRoot().captureToImage().asAndroidBitmap().getPixel(300, 150))
    }
}
