package com.russoviller.cryogenic.assistant

import com.russoviller.cryogenic.assistant.voice.SpokenZh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** A Hyoka em chinês: entender os pedidos (simplificado e tradicional), achar o caminho no Launcher e escrever nos dois. */
class ChineseTest {
    private val names = listOf("ZALITH OPTIMIZED 26.4", "生存整合包", "1.21.1 Forge")
    private val games = listOf(InstalledGame(names[0], "26.4", "Fabric", 900), InstalledGame(names[1], "1.21.11", "Fabric", 500), InstalledGame(names[2], "1.21.1", "Forge", 50))

    @Before fun tables() { ZhScript.source = { File("src/main/assets/companion/zh/$it").inputStream() } }

    private fun open(text: String, topic: PlayIntent.Topic? = null): String? {
        val play = PlayIntent.understand(text, topic, names) ?: return null
        val pick = PlayFinder.choose(games, play, names[0], names[2], topic?.choices.orEmpty(), emptyList(), listOf(names[0]))
        return if (pick is PlayFinder.Pick.One) pick.game.name else pick.javaClass.simpleName
    }

    @Test fun convertsBetweenScripts() {
        assertEquals("我的頭髮很長，發現了一個新版本", ZhScript.traditional("我的头发很长，发现了一个新版本"))
        assertEquals("记忆体在哪里设定", ZhScript.simplified("記憶體在哪裡設定"))
        assertEquals("Minecraft 1.21.4", ZhScript.traditional("Minecraft 1.21.4"))
    }

    @Test fun installsWhenAsked() {
        for (s in listOf("帮我安装 Zalith Optimized 26.4", "幫我安裝 Zalith Optimized 26.4", "装一下zalith 26点4")) assertEquals(s, "26.4", AssistantIntent.understand(s, null)?.version)
        assertEquals(true, AssistantIntent.understand("帮我下载最新的优化整合包", null)?.latest)
        val asked = AssistantIntent.Topic(asked = true, offer = AssistantIntent.InstallZalith("26.3", false))
        assertEquals("26.3", AssistantIntent.understand("好的", asked)?.version)
        assertNull(AssistantIntent.understand("不用了", asked))
        for (s in listOf("怎么安装Zalith Optimized？", "Zalith Optimized 是什么？", "帮我装个光影", "你好")) assertNull(s, AssistantIntent.understand(s, null))
    }

    @Test fun opensTheRightVersion() {
        assertEquals(names[0], open("打开刚才安装的版本")); assertEquals(names[0], open("启动 zalith")); assertEquals(names[1], open("開啟生存整合包")); assertEquals(names[2], open("进入1.21.1"))
        val offered = PlayIntent.Topic(offered = names[0])
        assertEquals(names[0], open("帮我打开", offered)); assertEquals(names[0], open("好的", offered.copy(asked = true)))
        assertEquals(names[1], open("第二个", PlayIntent.Topic(asked = true, choices = names, opening = true)))
        for (s in listOf("打开设置", "怎么打开游戏？", "不要打开", "今天好累", "打开灯")) assertNull(s, open(s, offered))
    }

    @Test fun knowsTheWayInTheLauncher() {
        for ((q, id) in listOf("怎么下载模组" to "mods", "記憶體在哪裡設定" to "ram", "游戏闪退了怎么办" to "gamelog", "怎么跟朋友联机" to "multiplayer", "GL4ES 和 LTW 哪个好" to "gl4es", "光影用哪个渲染器好" to "rendershader"))
            assertEquals(q, id, LauncherGuide.find(q).firstOrNull()?.id)
        assertTrue(LauncherGuide.find("今天天气真好").isEmpty())
        //todo assunto existe em chinês, e todo {botão} tem um nome de verdade
        LauncherGuide.label = { "按钮" }
        for (t in LauncherGuide.topics) assertNotNull(t.id, LauncherGuideZh.entries[t.id])
        for ((id, e) in LauncherGuideZh.entries) assertTrue(id, '{' !in LauncherGuideZh.fill(e.text, LauncherGuide.label))
        assertTrue('{' !in AssistantPersona.systemPrompt("Hyoka", Lang.ZH))
    }

    @Test fun readsVersionsAloud() {
        assertEquals("一点二十一点十一和二十六点四", SpokenZh.of("1.21.11和26.4"))
        assertEquals("我叫希优卡", SpokenZh.of("我叫Hyoka"))
    }
}
