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

    /**
     * Uma apresentação: a fala e a animação feita só para ela ([scene]; null = o aceno com as mãos no peito e o dedinho apontando).
     * [marks] = onde começam, na fala, as palavras em que cada gesto da animação cai.
     */
    class Greeting(val text: String, val scene: String?, val marks: IntArray, val weight: Int)

    /** Apresentações: uma diferente a cada visita (nunca repete a da visita anterior). O ¦ marca a palavra de cada gesto. */
    fun greetings(name: String, lang: Lang): List<Greeting> = lang.of(listOf(
        "hi_curtsy" to "¦Olá querido, ¦bem vindo ao Cryogenic, ¦meu nome é $name e eu serei ¦sua assistente pessoal.",
        "hi_sweet" to "¦Olá meu bem, ¦eu me chamo $name, ¦no que posso te ajudar?",
        "hi_bro" to "¦Eai manooo!! ¦Eu me chamo $name, e tô aqui ¦pra te ajudar ¦no que você precisar.",
        "hi_shake" to "¦Olá querido, ¦eu sou a $name, ¦prazer em te conhecer.",
        "hi_room" to "¦Ohh, ¦bem vindo a minha sala meu bem, ¦eu sou a $name, ¦tô aqui pra te ajudar!",
        null to "Oiiieee, eu me chamo $name, sou sua assistente pessoal e sou todinha sua!",
        "hi_angel" to "¦Oiiii meu anjinho! ¦Eu me chamo $name, tá bom? ¦E eu tô aqui pra te ajudar ¦no que você precisar!",
        "hi_hug" to "¦Oii, meu amorzinho! ¦Vem cá me dar um abraço! ¦Eu sou a $name, ¦e vou cuidar direitinho de você!",
        "hi_happy" to "¦Que bom que você chegou! ¦Eu sou a $name, ¦e tava aqui te esperando!"
    ), listOf(
        "hi_curtsy" to "¦Hello dear, ¦welcome to Cryogenic, ¦my name is $name and I will be ¦your personal assistant.",
        "hi_sweet" to "¦Hi sweetie, ¦my name is $name, ¦how can I help you?",
        "hi_bro" to "¦Heyyy buddy!! ¦I'm $name, and I'm here ¦to help you ¦with whatever you need.",
        "hi_shake" to "¦Hello dear, ¦I'm $name, ¦nice to meet you.",
        "hi_room" to "¦Ohh, ¦welcome to my room sweetie, ¦I'm $name, ¦I'm here to help!",
        null to "Hiiiii, my name is $name, I'm your personal assistant and I'm all yours!",
        "hi_angel" to "¦Hiiii my little angel! ¦My name is $name, okay? ¦And I'm here to help you ¦with anything you need!",
        "hi_hug" to "¦Hiii, sweetheart! ¦Come here and give me a hug! ¦I'm $name, ¦and I'll take good care of you!",
        "hi_happy" to "¦Yay, I'm so glad you're here! ¦I'm $name, ¦and I was waiting for you!"
    ), listOf(
        "hi_curtsy" to "¦你好呀，亲爱的，¦欢迎来到 Cryogenic！¦我叫$name，以后我就是¦你的私人助手啦。",
        "hi_sweet" to "¦你好呀，亲爱的，¦我叫$name，¦有什么可以帮你的吗？",
        "hi_bro" to "¦嗨嗨！¦我叫$name，¦不管你需要什么，¦我都会来帮你的！",
        "hi_shake" to "¦你好，¦我是$name，¦很高兴认识你。",
        "hi_room" to "¦哦，¦欢迎来到我的小房间，亲爱的！¦我是$name，¦我来帮你啦！",
        null to "嗨——我叫$name，是你的私人助手，我全都是你的哦！",
        "hi_angel" to "¦嗨呀，我的小天使！¦我叫$name，好不好？¦我会一直在这里，¦你需要什么我都帮你！",
        "hi_hug" to "¦嗨，我的小宝贝！¦快过来，让我抱一下！¦我是$name，¦我会好好照顾你的！",
        "hi_happy" to "¦太好了，你终于来啦！¦我是$name，¦我一直在等你呢！"
    )).map { (scene, line) ->
        val marks = ArrayList<Int>(); val text = StringBuilder()
        for (c in line) if (c == '¦') marks += text.length else text.append(c)
        //a do "Oiiieee" é a preferida: sai em mais ou menos 1 de cada 3 visitas, e as outras dividem o resto por igual
        Greeting(text.toString(), scene, marks.toIntArray(), if (scene == null) FAVORITE else 10)
    }
    private const val FAVORITE = 90

    /** Um susto: a palavra e a animação que combina com ela. */
    class Startle(val text: String, val scene: String)
    /**
     * Distraída no sofá, ela leva um sustinho, e cada vez de um jeito. Tem que ser uma palavra de verdade, com uma consoante no meio:
     * um "hum" sai na voz como um gemido.
     */
    fun startles(lang: Lang): List<Startle> = lang.of(listOf(
        "stand_up" to "Eita!", "startle_b" to "Ai, que susto!", "startle_c" to "Caramba!", "startle_d" to "Vixe!", "stand_up" to "Nossa!",
        "startle_b" to "Ai, meu coração!", "startle_c" to "Minha nossa!", "startle_d" to "Que isso?!", "stand_up" to "Oxente!", "startle_d" to "Socorro!"
    ), listOf(
        "stand_up" to "Oh my!", "startle_b" to "You scared me!", "startle_c" to "Goodness!", "startle_d" to "Yikes!", "stand_up" to "Whoa!",
        "startle_b" to "Oh, my heart!", "startle_c" to "No way!", "startle_d" to "What was that?!", "stand_up" to "Oh dear!", "startle_d" to "Help!"
    ), listOf(
        "stand_up" to "哎呀！", "startle_b" to "吓我一跳！", "startle_c" to "我的天！", "startle_d" to "妈呀！", "stand_up" to "哇塞！",
        "startle_b" to "吓死我了！", "startle_c" to "天哪！", "startle_d" to "谁呀？！", "stand_up" to "哎哟！", "startle_d" to "救命呀！"
    )).map { (scene, line) -> Startle(line, scene) }
    fun startled(lang: Lang): List<String> = startles(lang).map { it.text }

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
        (startled(lang) + seen(lang) + greetings(name, lang).map { it.text } + head(lang) + pat(lang) + remarks(lang).map { it.text } + PlayErrand.lines(lang) + ZalithErrand.lines(lang))
            .filter { '%' !in it }.distinct()
}
