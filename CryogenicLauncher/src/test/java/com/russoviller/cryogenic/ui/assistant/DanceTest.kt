package com.russoviller.cryogenic.ui.assistant

import com.russoviller.cryogenic.assistant.DanceIntent
import com.russoviller.cryogenic.assistant.DanceIntent.Said
import com.russoviller.cryogenic.ui.screens.content.companion.CompanionErrand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DanceTest {
    private fun all(expected: Said?, asked: Boolean, vararg lines: String) = lines.forEach { assertEquals(it, expected, DanceIntent.understand(it, asked)) }

    @Test
    fun understandsManyWaysOfAsking() = all(Said.ASK, false,
        "dança pra mim", "Dança!", "dança aí", "dança pra gente ver", "você pode dançar pra mim?", "vc sabe dançar?", "quero ver você dançar",
        "queria te ver dançando", "faz uma dancinha", "bora dançar comigo", "Hyoka, dança uma música", "me mostra sua dança", "tem como vc dançar?",
        "faz ela dançar", "eu quero que você dance", "como eu faço pra você dançar?", "vai, rebola aí", "duvido você dançar", "mostra os passinhos",
        "dance for me", "can you dance?", "I want to see you dance", "show me a dance", "please dance", "do a little dance")

    @Test
    fun otherSubjectsAreNotARequest() = all(null, false,
        "como faz o papagaio dançar no minecraft", "tem mod de dança?", "adorei sua dança", "eu gosto de dançar", "não quero que você dance",
        "qual a melhor música de disco", "abre o jogo", "instala o zalith", "oi, tudo bem?", "how do I make a parrot dance", "não dança não", "coloca o emote de dança")

    @Test
    fun afterTheRefusal() {
        all(Said.MAKE, true, "dança logo", "por favor", "vai, só uma vez", "faz ela dançar", "eu insisto", "sim", "não vou desistir", "dança por favorzinho", "please", "do it", "anda logo", "you have to dance", "quero que você dance sim")
        all(Said.DROP, true, "desisto", "deixa pra lá", "tá bom então", "esquece", "não precisa dançar", "não", "ok", "tudo bem", "desistir da ideia", "never mind", "não quero mais", "foi mal", "tá bom.")
        all(null, true, "qual renderizador eu uso no meu celular para jogar com shader sem travar?", "abre a 26.4")
    }

    @Test
    fun walksToTheMiddleDancesToTheMusicAndComesBack() {
        val e = CompanionErrand(); val cues = ArrayList<String>(); val clips = LinkedHashSet<String>()
        e.onCenter = { cues += "center" }; e.onPose = { cues += "pose" }; e.onDanced = { cues += "danced" }; e.onEnd = { cues += "end" }
        val len = mapOf("sulk" to 1.7f, "sulk_hold" to 4f, "angry" to 3.4f, "dance" to 34.96f, "relief" to 3.2f)
        var t = 0f; var song = -1f
        fun run(sec: Float) { val end = t + sec; while (t < end) { t += 1f / 60f; if (song >= 0f) song += 1f / 60f; e.panRoom = 1.09f; e.step(1f / 60f, 1f) { len[it] ?: 1f }; clips += e.clip } }
        e.refuse(0f); run(3f)
        assertTrue(e.eyesClosed); assertEquals("sulk_hold", e.clip); assertFalse(e.wide)
        assertTrue(e.huff()); run(3f); e.toCenter(); assertTrue(e.wide); run(4f)
        assertEquals(listOf("center"), cues); assertEquals(1f, e.pan, 0f); assertEquals(0f, e.yaw, 6f)
        //a música demora 0,3 s para começar a sair: a dança espera por ela
        e.dance { song }; run(0.3f); assertEquals(0f, e.danceTime, 0f)
        song = 0f; run(5f); assertEquals(song, e.danceTime, 0.03f)
        //o som engasgou: ela volta para o tempo dele
        song -= 0.15f; run(2f); assertEquals(song, e.danceTime, 0.03f)
        run(31f); assertEquals(listOf("center", "pose", "danced"), cues); assertTrue(e.wide)
        e.finish(); run(6f)
        assertEquals("end", cues.last()); assertFalse(e.active); assertEquals(0f, e.pan, 0f)
        assertTrue(clips.containsAll(listOf("sulk", "sulk_hold", "angry", "walk", "dance", "idle")))
        //desistiram da ideia
        e.refuse(0f); run(2.5f); e.relief(); assertEquals("relief", e.clip); run(5f); assertFalse(e.active)
    }
}
