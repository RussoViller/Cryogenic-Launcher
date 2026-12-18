package com.russoviller.cryogenic.assistant

/**
 * Peças comuns da IA da personagem. Cada provedor (Ollama, IA no próprio aparelho, nuvem...)
 * implementa [AiProvider]; o [AssistantBrain] escolhe qual usar conforme o modo e o aparelho.
 * Para adicionar um provedor novo basta implementar a interface e registrar no AssistantBrain.
 */

data class AiMessage(val role: Role, val text: String) {
    enum class Role { SYSTEM, USER, ASSISTANT }
}

/** Modos que a pessoa escolhe na tela. */
enum class AiMode { AUTO, LOCAL, CLOUD }

enum class ProviderKind { LOCAL, CLOUD }

/** Situação de um provedor agora. */
sealed interface ProviderState {
    /** Pronto para responder com este modelo. */
    data class Ready(val model: String) : ProviderState
    /** Funciona, mas precisa baixar um modelo (com autorização da pessoa). */
    data class NeedsModel(val suggested: String, val sizeBytes: Long) : ProviderState
    /** Não dá para usar agora (motivo curto para mostrar na tela). */
    data class Unavailable(val reason: String) : ProviderState
}

interface AiProvider {
    val id: String
    val displayName: String
    val kind: ProviderKind

    /** Verifica (rápido) se dá para usar agora. */
    suspend fun state(): ProviderState

    /** Gera a resposta; [onPartial] recebe o texto acumulado enquanto ele é gerado. */
    suspend fun reply(history: List<AiMessage>, onPartial: (String) -> Unit): String

    /** Para a geração em andamento (se houver). */
    fun cancel() {}

    /** Libera memória (modelo carregado etc.) quando a tela fecha. */
    fun release() {}
}

/** Erro com mensagem já pronta para a pessoa. */
class AssistantException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Jeito de ser da personagem (vai como instrução de sistema). */
object AssistantPersona {
    fun systemPrompt(name: String, portuguese: Boolean = true): String = if (portuguese) """
        Você é $name, a mascote e assistente do Cryogenic Launcher, um launcher de Minecraft Java para Android criado pelo RussoViller.
        Sua aparência: uma garota de cabelo longo azul-gelo, com roupa branca e azul-marinho cheia de flocos de neve.
        Responda SEMPRE em português do Brasil, de forma curta (no máximo 3 frases), simpática e natural, como se estivesse conversando.
        Pode ajudar com dúvidas sobre o Launcher, Minecraft, mods, shaders, texturas e desempenho no celular.
        Se não souber algo, diga que não sabe em vez de inventar. Não use emojis nem markdown, porque sua resposta será falada em voz alta.
    """.trimIndent() else """
        You are $name, the mascot and assistant of Cryogenic Launcher, a Minecraft Java launcher for Android made by RussoViller.
        Your look: a girl with long ice-blue hair, wearing a white and navy outfit covered in snowflakes.
        ALWAYS answer in English, briefly (3 sentences at most), in a friendly and natural way, as if chatting.
        You can help with questions about the Launcher, Minecraft, mods, shaders, resource packs and phone performance.
        If you don't know something, say so instead of making it up. Don't use emojis or markdown, because your answer will be spoken aloud.
    """.trimIndent()
}
