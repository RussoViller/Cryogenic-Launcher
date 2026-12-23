package com.russoviller.cryogenic.assistant

/**
 * As falas prontas dela fora das cenas: a entrada na sala, as reações e o que ela solta quando está à toa.
 *
 * Todas as falas fixas ([fixed]) já vêm gravadas na voz do aparelho em assets/companion/voice, e por isso saem na hora. Mudou um
 * texto? Sem o áudio novo ela continua falando, só que a voz é gerada no aparelho na primeira vez.
 */
internal object HyokaLines {
    /** Fala solta + a animação que vai junto (null = só olha em volta antes). Peso maior = mais comum. */
    class Remark(val text: String, val weight: Int, val anim: String?)

    /** Apresentações: uma diferente a cada visita (nunca repete a da visita anterior). */
    fun greetings(name: String, lang: Lang): List<String> = lang.of(listOf(
        "Olá querido, bem vindo ao Cryogenic, meu nome é $name e eu serei sua assistente pessoal.",
        "Olá meu bem, eu me chamo $name, no que posso te ajudar?",
        "Eai manooo!! Eu me chamo $name, e tô aqui pra te ajudar no que você precisar.",
        "Olá querido, eu sou a $name, prazer em te conhecer.",
        "Ohh, bem vindo a minha sala meu bem, eu sou a $name, tô aqui pra te ajudar!",
        "Oiiieee, eu me chamo $name, sou sua assistente pessoal e sou todinha sua!"
    ), listOf(
        "Hello dear, welcome to Cryogenic, my name is $name and I will be your personal assistant.",
        "Hi sweetie, my name is $name, how can I help you?",
        "Heyyy buddy!! I'm $name, and I'm here to help you with whatever you need.",
        "Hello dear, I'm $name, nice to meet you.",
        "Ohh, welcome to my room sweetie, I'm $name, I'm here to help!",
        "Hiiiii, my name is $name, I'm your personal assistant and I'm all yours!"
    ), listOf(
        "你好呀，亲爱的，欢迎来到 Cryogenic！我叫$name，以后我就是你的私人助手啦。",
        "你好呀，亲爱的，我叫$name，有什么可以帮你的吗？",
        "嗨嗨！我叫$name，不管你需要什么，我都会来帮你的！",
        "你好，我是$name，很高兴认识你。",
        "哦，欢迎来到我的小房间，亲爱的！我是$name，我来帮你啦！",
        "嗨——我叫$name，是你的私人助手，我全都是你的哦！"
    ))

    /**
     * Distraída no sofá, ela leva um sustinho. Tem que ser uma palavra de verdade, com uma consoante no meio: um "hum" sai na voz
     * como um gemido.
     */
    fun startled(lang: Lang): String = lang.of("Eita!", "Oh my!", "哎呀！")

    /** ...e, quando vê quem é, pede um instante para se levantar */
    fun seen(lang: Lang): List<String> = lang.of(listOf("Calmaê!", "Ah, é você! Calmaê!", "Opa! Calmaê!"), listOf("Hang on!", "Oh, it's you! Hang on!", "Whoops! One second!"), listOf("等等！", "啊，是你呀！等一下！", "有人来啦！等一下！"))

    /** tocaram na cabeça dela */
    fun head(lang: Lang): String = lang.of("Ham? Quem tá aí?", "Huh? Who's there?", "咦？谁在那儿？")

    /** carinho na cabeça por trás: ela alisa o próprio cabelo */
    fun pat(lang: Lang): String = lang.of("Aahh... Isso é tão bom...", "Aahh... That feels so nice...", "啊……好舒服呀……")

    /** contando nos dedos quando está à toa */
    fun count(lang: Lang): String = lang.of("1, 2, e 3!", "1, 2, and 3!", "一，二，三！")

    /** Falas soltas quando ela fica parada esperando (só voz). A última é bem rara. */
    fun remarks(lang: Lang): List<Remark> = lang.of(listOf(
        Remark("Humm, eu gostei do seu plano de fundo, ele é bem bonito.", 300, "look_back"),
        Remark("Você vai perguntar algo ou vai ficar no mundo da lua?", 300, null),
        Remark("Vai perguntar ou vai ficar me admirando?", 300, null),
        Remark("Pergunta algo logo seu besta!", 103, "angry"),
        Remark("Meu bem, você sabia que o Cryogenic é o melhor Launcher de Minecraft Java para celular?", 300, null),
        //a mais rara de todas (1 a cada 42 falas; a bravinha é 1 a cada 11)
        Remark("Humm, querido, sabia que eu odeio quem tenta copiar o nosso Launcher?", 25, null)
    ), listOf(
        Remark("Hmm, I like your wallpaper, it's really pretty.", 300, "look_back"),
        Remark("Are you going to ask something or keep daydreaming?", 300, null),
        Remark("Gonna ask or just keep admiring me?", 300, null),
        Remark("Just ask something already, silly!", 103, "angry"),
        Remark("Sweetie, did you know Cryogenic is the best Minecraft Java launcher for phones?", 300, null),
        Remark("Hmm, sweetie, did you know I hate people who try to copy our Launcher?", 25, null)
    ), listOf(
        Remark("唔，我喜欢你的壁纸，真好看。", 300, "look_back"),
        Remark("你是要问点什么，还是打算一直发呆呀？", 300, null),
        Remark("要问问题吗？还是想一直盯着我看呀？", 300, null),
        Remark("快点问我点什么嘛，笨蛋！", 103, "angry"),
        Remark("亲爱的，你知道吗？Cryogenic 是手机上最好的 Minecraft Java 启动器哦。", 300, null),
        Remark("唔，亲爱的，你知道吗？我最讨厌那些想抄袭我们启动器的人了。", 25, null)
    ))

    /** Todas as falas fixas dela (as que levam um nome de versão no meio ficam de fora). */
    fun fixed(name: String, lang: Lang): List<String> =
        (listOf(startled(lang)) + seen(lang) + greetings(name, lang) + head(lang) + pat(lang) + remarks(lang).map { it.text } + PlayErrand.lines(lang) + ZalithErrand.lines(lang))
            .filter { '%' !in it }.distinct()
}
