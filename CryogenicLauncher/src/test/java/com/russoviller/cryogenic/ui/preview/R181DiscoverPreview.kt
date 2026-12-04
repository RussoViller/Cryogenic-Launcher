package com.russoviller.cryogenic.ui.preview

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.game.download.assets.platform.Platform
import com.russoviller.cryogenic.game.download.assets.platform.PlatformSortField
import com.russoviller.cryogenic.ui.components.CryoTab
import com.russoviller.cryogenic.ui.components.CryoTabStrip
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.russoviller.cryogenic.ui.screens.content.download.assets.elements.DiscoverCard
import com.russoviller.cryogenic.ui.screens.content.download.assets.elements.DiscoverCommandBar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w860dp-h400dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R181DiscoverPreview {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun discover() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        app.applicationInfo.nativeLibraryDir = app.filesDir.absolutePath
        com.russoviller.cryogenic.path.PathManager.refreshPaths(app)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Column(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF1B2B44), Color(0xFF0A1220), Color(0xFF3A4B66))))) {
                    val names = listOf("Minecraft", "Otimização", "Mods", "Shaders", "ModPack", "Texturas", "Mundos")
                    val icons = listOf(R.drawable.ic_sports_esports_outlined, R.drawable.ic_bolt, R.drawable.ic_extension_outlined, R.drawable.ic_lightbulb, R.drawable.ic_package_2_outlined, R.drawable.ic_format_paint_outlined, R.drawable.ic_public)
                    CryoTabStrip(tabs = names.mapIndexed { i, n -> CryoTab({ Icon(painterResource(icons[i]), null) }, n, i == 2, {}) })
                    Column(Modifier.weight(1f).padding(start = 12.dp, top = 4.dp, end = 12.dp)) {
                        DiscoverCommandBar(
                            modifier = Modifier.fillMaxWidth(),
                            searchName = "", onSearchNameChange = {}, onSearch = {},
                            enablePlatform = true, platform = Platform.MODRINTH, onPlatformChange = {},
                            sortField = PlatformSortField.entries.first(), onSortFieldChange = {},
                            activeFilters = 2, filtersOpen = false, onToggleFilters = {}
                        )
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            DiscoverCard(Modifier.weight(1f), Platform.MODRINTH, "Fabric API", "Lightweight and modular API providing common hooks and intercompatibility measures utilized by mods using the Fabric toolchain.", null, "modmuss50", 295_000_000, null, null, false, true, {}, {}, bannerUrl = null)
                            DiscoverCard(Modifier.weight(1f), Platform.MODRINTH, "Sodium", "A high-performance rendering engine replacement for Minecraft, which greatly improves frame rates.", null, "jellysquid3", 259_000_000, null, null, true, false, {}, {})
                            DiscoverCard(Modifier.weight(1f), Platform.CURSEFORGE, "Iris Shaders", "A modern shader pack loader for Minecraft intended to be compatible with existing OptiFine shader packs.", null, "coderbot", 120_000_000, null, null, false, false, {}, {})
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        System.getProperty("cryo.previewDir")?.let { File(it).apply { mkdirs() } }?.let { d ->
            val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
            File(d, "discover.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
