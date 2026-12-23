package com.russoviller.cryogenic.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechPacerTest {
    private val perChar = 0.07f
    private fun sound(sec: Float): Clip = FloatArray((sec * 1000).toInt()) to 1000

    @Test fun neverALooseWord() {
        assertEquals(0, SpeechText.cut("Claro", true))
        assertEquals(0, SpeechText.cut("Claro que eu te ajudo com", true))
        assertEquals("Claro que eu te ajudo com isso!".length, SpeechText.cut("Claro que eu te ajudo com isso! Pri", true))
        //número de versão no meio do texto não é fim de frase
        assertEquals(0, SpeechText.cut("Você pode usar a versão 1.21", false))
        val long = "Primeiro você abre a aba de configurações do Launcher, depois toca em Gráficos e escolhe o LTW"
        assertEquals("Primeiro você abre a aba de configurações do Launcher,".length, SpeechText.cut(long, true))
    }

    @Test fun chineseHasNoSpacesBetweenSentences() {
        assertEquals(0, SpeechText.cut("好的", true))
        assertEquals("好的，我来帮你打开这个版本。".length, SpeechText.cut("好的，我来帮你打开这个版本。然后", true))
        val t = "你好！我来帮你安装 Zalith Optimized。安装好以后，你只要点开始游戏就可以了。"
        val p = SpeechText.pieces(t, 140)
        assertEquals(t, p.joinToString("")); assertTrue(p.none { SpeechText.weight(it) < 12 })
        assertTrue(SpeechText.pieces("安装".repeat(100), 140).let { l -> l.all { SpeechText.weight(it) <= 140 } && l.joinToString("").length == 200 })
    }

    @Test fun piecesKeepEveryWordAndJoinTheShortOnes() {
        val t = "Oi! Tudo bem? Eu instalei o Zalith Optimized pra você. É só apertar Jogar."
        val p = SpeechText.pieces(t, 140)
        assertEquals(t, p.joinToString(" ")); assertTrue(p.none { it.length < 12 })
        assertEquals(listOf("1!", "2!", "e 3!"), SpeechText.pieces("1! 2! e 3!", 140, join = false))
        val long = "a".repeat(60) + ", " + "b".repeat(60) + ", " + "c".repeat(60)
        assertTrue(SpeechText.pieces(long, 140).all { it.length <= 140 })
    }

    @Test fun waitsWhenTheNextPieceWouldBeLate() {
        val take = SpeechTake(); val a = take.add("x".repeat(30)); val b = take.add("y".repeat(60)); take.closed = true
        val slow = SynthSpeed(0.2f, 1.2f); val fast = SynthSpeed(0.2f, 0.2f)
        assertFalse(SpeechPacer.safe(take, 0, 0, fast, 1, perChar))
        a.audio = sound(2.5f); b.since = 1_000
        assertTrue(SpeechPacer.safe(take, 0, 1_000, fast, 1, perChar))
        assertFalse(SpeechPacer.safe(take, 0, 1_000, slow, 1, perChar))
        //quase pronta: já dá
        assertTrue(SpeechPacer.safe(take, 0, 6_000, slow, 1, perChar))
        b.audio = sound(4f)
        assertTrue(take.complete && SpeechPacer.safe(take, 0, 6_000, slow, 1, perChar))
    }

    @Test fun countsTheSentenceStillBeingWritten() {
        val take = SpeechTake(); take.add("x".repeat(40)).audio = sound(2.8f); take.textAt = 0
        val v = SynthSpeed(0.2f, 0.2f)
        take.textRate = 5f; assertFalse(SpeechPacer.safe(take, 0, 0, v, 1, perChar))
        take.textRate = 200f; assertTrue(SpeechPacer.safe(take, 0, 0, v, 1, perChar))
    }

    @Test fun learnsFasterWhenThingsGetWorse() {
        val v = SynthSpeed(0f, 0.5f); val before = v.guess(4f)
        repeat(3) { v.learn(4f, 8f) }
        assertTrue(v.guess(4f) > 6.5f && before < 3f)
    }
}
