package com.russoviller.cryogenic.ui.screens.content.companion

/**
 * O rosto e a voz de cada reação ao toque, em segundos da animação (os tempos são os do moods.py): quando a fala entra, os olhos
 * fechados, a cara de brava ([mad], com bico), os olhos arregalados ([wide]) e o símbolo de raiva na testa ([mark]).
 */
internal class CompanionTouch(
    val voiceAt: Float,
    private val shut: List<ClosedFloatingPointRange<Float>> = emptyList(),
    private val mad: List<ClosedFloatingPointRange<Float>> = emptyList(),
    private val wide: ClosedFloatingPointRange<Float>? = null,
    val mark: ClosedFloatingPointRange<Float>? = null
) {
    fun eyesShut(t: Float) = shut.any { t in it }
    fun mad(t: Float) = mad.any { t in it }
    fun wide(t: Float) = wide != null && t in wide

    companion object {
        /** nome da animação no hyoka.glb */
        val SCENES = mapOf(
            "head_who" to CompanionTouch(0.42f, wide = 0.06f..0.62f),
            "head_stop" to CompanionTouch(0.46f, shut = listOf(0.05f..0.44f), mad = listOf(0.44f..3.55f), mark = 0.62f..3.30f),
            "head_hide" to CompanionTouch(0.40f, shut = listOf(0.10f..1.86f), mad = listOf(1.80f..4.15f), mark = 2.05f..3.90f),
            "foot_left" to CompanionTouch(0.45f, shut = listOf(2.62f..3.72f), mad = listOf(0.35f..4.60f), wide = 0.05f..0.35f, mark = 0.80f..2.50f),
            "foot_right" to CompanionTouch(0.12f, mad = listOf(0.95f..3.90f), wide = 0.02f..0.90f, mark = 1.30f..3.60f),
            //"Pergunta algo logo seu besta!": a fala é do AssistantBrain
            "angry" to CompanionTouch(-1f, shut = listOf(0.12f..0.40f, 2.30f..3.02f), mad = listOf(0.40f..3.95f), mark = 0.45f..3.40f)
        )
    }
}
