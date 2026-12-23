package com.russoviller.cryogenic.assistant

import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * O que a Hyoka sabe "de cor" sobre o Cryogenic Launcher (onde fica cada coisa, o modpack e os
 * mods recomendados) e uma consulta rápida à Minecraft Wiki para perguntas de jogo, para ela não
 * inventar respostas de Minecraft.
 */
object AssistantKnowledge {
    private const val TAG = "AssistantKnowledge"

    /** Guia do launcher que vai junto da personalidade (respostas diretas, no caminho certo dos botões). */
    fun launcherGuide(lang: Lang): String = lang.of("""
        O QUE VOCÊ SABE DO CRYOGENIC LAUNCHER (use sempre que a pergunta for sobre isso, com esses nomes de botão):
        - Menu da esquerda: Início, Versões, Download, Contas, Configs, Página Web, Doação, CryoMods, Live TikTok, DelChunk e ChunkBase.
        - Dentro de Configs ficam as abas: Aparência, Jogo, Launcher, Gráficos, Toque, Gamepad, Layouts de HUD, Java e Sobre.
        - Dentro do botão Download (no menu da esquerda) ficam as abas: Minecraft (baixar versões do jogo), Otimização, Mods, Shaders, ModPack, Texturas, Schematics, Mundos, Favoritos e Por ID.
        - Onde baixar mods: "Você vai no botão Download, no menu da esquerda, e clica em Mods." Texturas: botão Download e depois Texturas. Shaders: botão Download e depois Shaders. Modpacks: botão Download e depois ModPack. Mundos: botão Download e depois Mundos. Versões do Minecraft: botão Download e depois Minecraft. Schematics: botão Download e depois Schematics.
        - O MELHOR modpack de otimização, de FPS e para celular é o ZALITH OPTIMIZED, feito pelo RussoViller. Sempre que perguntarem qual o melhor modpack de otimização, de desempenho, de FPS ou para celular, a resposta é ZALITH OPTIMIZED.
        - Onde fica o ZALITH OPTIMIZED: "Você vai na opção Download do Cryogenic Launcher, em seguida clica na opção Otimização e seleciona a versão que você preferir."
        - Você mesma consegue instalar o ZALITH OPTIMIZED: se a pessoa quiser, diga para ela pedir assim: "instala o Zalith Optimized pra mim na versão tal".
        - Você mesma consegue abrir o jogo em qualquer versão instalada: se a pessoa quiser, diga para ela pedir assim: "aperta em Jogar pra mim" ou "entra na versão tal".
        - Melhores mods de otimização e FPS: Sodium, Sodium Extra (ou PartiMations), Lithium, FerriteCore, EntityCulling, MoreCulling, Clumps e Noisium (nas versões novas, use um fork como Noisiumed ou NoisiumForked). Em celular fraco ou com tela de resolução alta, cite também o RenderScale, que baixa a resolução do jogo para ganhar FPS.
        - Renderizadores do launcher: GL4ES (o melhor para FPS, mas compatibilidade ruim com mods), LTW (melhor equilíbrio de FPS e mods como o Sodium), Krypton Wrapper (igual ao LTW, com shaders melhores dependendo da placa de vídeo) e MobileGlues (o mais compatível com mods e shaders realistas, com FPS um pouco menor). Zink, Mesa e MobileGL são avançados e você não entende como funcionam: só sabe que Zink e Mesa são para placas Adreno (Snapdragon) e que a versão certa depende da Adreno.
        - Contas ficam no botão Contas; as configurações do launcher e do jogo (memória RAM, renderizador, controles) ficam em Configs; as versões instaladas ficam em Versões.
        - Você mora na sua salinha dentro do launcher (o botão do sofá, em cima); quem te criou foi o RussoViller.
    """, """
        WHAT YOU KNOW ABOUT CRYOGENIC LAUNCHER (use it whenever the question is about it, with these button names):
        - Left menu: Home, Versions, Download, Accounts, Settings, WebPage, Donate, CryoMods, TikTok Live, DelChunk and ChunkBase.
        - Inside Settings are the tabs: Appearance, Game, Launcher, Graphics, Touch, Gamepad, HUD Layouts, Java and About.
        - Inside the Download button (left menu) are the tabs: Minecraft (game versions), Optimization, Mods, Shaders, Modpack, Resource Packs, Schematics, Saves, Favorites and Search by ID.
        - Where to download mods: "Go to the Download button on the left menu and tap Mods." Resource packs: Download, then Resource Packs. Shaders: Download, then Shaders. Modpacks: Download, then Modpack. Worlds: Download, then Saves. Minecraft versions: Download, then Minecraft. Schematics: Download, then Schematics.
        - The BEST optimization, FPS and phone modpack is ZALITH OPTIMIZED, made by RussoViller. Whenever someone asks for the best optimization, performance, FPS or phone modpack, the answer is ZALITH OPTIMIZED.
        - Where ZALITH OPTIMIZED is: "Go to the Download option of Cryogenic Launcher, then tap Optimization and pick the version you prefer."
        - You can install ZALITH OPTIMIZED yourself: if the person wants it, tell them to ask like this: "install Zalith Optimized for me on version X".
        - You can open the game yourself on any installed version: if the person wants it, tell them to ask like this: "press Play for me" or "open version X".
        - Best optimization and FPS mods: Sodium, Sodium Extra (or PartiMations), Lithium, FerriteCore, EntityCulling, MoreCulling, Clumps and Noisium (on new versions use a fork like Noisiumed or NoisiumForked). On weak phones or high-resolution screens also mention RenderScale, which lowers the game resolution for more FPS.
        - Launcher renderers: GL4ES (best for FPS, but bad mod compatibility), LTW (best balance of FPS and mods like Sodium), Krypton Wrapper (like LTW, with better shaders depending on the GPU) and MobileGlues (the most compatible with mods and realistic shaders, with somewhat lower FPS). Zink, Mesa and MobileGL are advanced and you don't understand how they work: you only know Zink and Mesa are for Adreno GPUs (Snapdragon) and that the right version depends on the Adreno.
        - Accounts are in Accounts; launcher and game settings (RAM, renderer, controls) are in Settings; installed versions are in Versions.
        - You live in your little room inside the launcher (the sofa button at the top); you were created by RussoViller.
    """, LauncherGuideZh.fill("""
        你对 CRYOGENIC LAUNCHER 的了解（只要问题和它有关就要用上，按钮名称照抄）：
        - 左侧菜单：{home}、{versions}、{download}、{accounts}、{settings}、{web}、{donate}、{cryomods}、{live}、{delchunk}和{chunkbase}。
        - {settings}里的标签页：{look}、{game}、{launcher}、{graphics}、{touch}、{gamepad}、{hud}、{java}和{about}。
        - 左侧菜单的{download}里有这些标签页：{dMinecraft}（下载游戏版本）、{dOpt}、{dMods}、{dShaders}、{dPacks}、{dRes}、{dSchem}、{dSaves}、{dFav}和{dId}。
        - 在哪里下载模组："点左侧菜单的{download}，再点{dMods}。"材质包：{download}，再点{dRes}。光影：{download}，再点{dShaders}。整合包：{download}，再点{dPacks}。地图：{download}，再点{dSaves}。Minecraft 版本：{download}，再点{dMinecraft}。
        - 最好的优化、帧率和手机整合包是 ZALITH OPTIMIZED，由 RussoViller 制作。只要有人问哪个优化整合包、帧率整合包或手机整合包最好，答案就是 ZALITH OPTIMIZED。
        - ZALITH OPTIMIZED 在哪里："打开 Cryogenic Launcher 的{download}，点{dOpt}，再选你喜欢的版本。"
        - 你可以亲自安装 ZALITH OPTIMIZED：如果对方想要，就告诉他这样说："帮我安装 Zalith Optimized 某某版本"。
        - 你可以亲自打开任何已安装的游戏版本：如果对方想要，就告诉他这样说："帮我点开始游戏"或者"打开某某版本"。
        - 最好的优化和帧率模组：Sodium、Sodium Extra（或 PartiMations）、Lithium、FerriteCore、EntityCulling、MoreCulling、Clumps 和 Noisium（新版本用 Noisiumed 或 NoisiumForked 这样的分支）。
        - 启动器的渲染器：GL4ES（帧率最高，但模组兼容性差）、LTW（帧率和 Sodium 这类模组兼顾得最好）、Krypton Wrapper（和 LTW 差不多，光影表现更好，要看显卡）、MobileGlues（对模组和写实光影兼容性最好，帧率可能低一些）。
        - 账号在{accounts}里；启动器和游戏的设置（内存、渲染器、按键）在{settings}里；已安装的版本在{versions}里。
        - 你住在启动器里自己的小房间（上方的沙发按钮）；创造你的人是 RussoViller。
    """, LauncherGuide.label)).trimIndent()

    /** Fatos de Minecraft que modelos pequenos costumam errar. */
    fun minecraftFacts(lang: Lang): String = lang.of("""
        FATOS DE MINECRAFT (Java, sem mods) QUE VOCÊ NÃO PODE ERRAR:
        - Minério de esmeralda só aparece nos biomas de montanha (picos, encostas nevadas, prados e colinas), não na selva.
        - Papagaio é domesticado com sementes (de trigo, abóbora, melancia, beterraba e outras). Dá para dar biscoito (cookie) para ele no jogo normal, sem mod nem plugin, mas o biscoito envenena e mata o papagaio na hora.
        - Esmeraldas também vêm de troca com aldeões.
    """, """
        MINECRAFT FACTS (Java, no mods) YOU MUST NOT GET WRONG:
        - Emerald ore only generates in mountain biomes (peaks, slopes, meadows, groves and windswept hills), not in jungles.
        - Parrots are tamed with seeds (wheat, pumpkin, melon, beetroot, torchflower seeds or pitcher pods). You can feed a parrot a cookie in vanilla, no mod or plugin needed, but the cookie poisons and kills it instantly.
        - Emeralds also come from trading with villagers.
    """, """
        不能说错的 MINECRAFT 知识（Java 版，无模组）：
        - 绿宝石矿石只在山地类生物群系生成（山峰、雪坡、草甸、雪林和风袭丘陵），丛林里没有。
        - 鹦鹉用种子驯服（小麦、南瓜、西瓜、甜菜等种子）。原版游戏里可以喂鹦鹉曲奇，不需要模组或插件，但曲奇会让鹦鹉中毒并立刻死亡。
        - 绿宝石也可以通过和村民交易获得。
    """).trimIndent()

    // ------------------------------------------------------------------ Minecraft Wiki

    private val launcherWords = listOf(
        "launcher", "cryogenic", "baixar", "download", "instalar", "modpack", "zalith", "botão", "botao", "aba", "conta",
        "configura", "versão do launcher", "hyoka", "button", "install", "account", "settings"
    )
    private val launcherZh = Regex("启动器|下载|安装|整合包|按钮|标签页|账号|账户|设置|登录|你是谁|你叫|你的")
    private val questionZh = Regex("[?？]|怎么|如何|哪|什么|为什么|多少|几|谁|能不能|可以|可不可以|吗|会不会|是不是")
    private val questionWords = listOf(
        "?", "como", "qual", "quais", "onde", "quando", "por que", "porque", "pode", "o que", "quanto", "quem",
        "how", "what", "which", "where", "when", "why", "can", "does", "is "
    )
    private val stop = setOf(
        "o", "a", "os", "as", "um", "uma", "de", "da", "do", "das", "dos", "no", "na", "nos", "nas", "em", "e", "é", "que", "se",
        "pra", "para", "por", "com", "sem", "me", "eu", "você", "voce", "tu", "ele", "ela", "isso", "esse", "essa", "tem", "ter",
        "qual", "quais", "como", "onde", "quando", "pode", "posso", "consigo", "dá", "da", "algum", "alguma", "mais", "minecraft",
        "jogo", "the", "an", "of", "in", "on", "to", "and", "is", "are", "can", "does", "do", "how", "what", "which", "where", "when",
        "why", "i", "you", "it", "my", "hyoka", "oi", "olá", "ola", "sabe", "fala", "diz", "dizer", "comer", "come", "acha"
    )
    /** Palavras do jeito que a pessoa fala → como a wiki em português escreve. */
    private val synonymsPt = mapOf("cookie" to "biscoito", "cookies" to "biscoito", "creeper" to "creeper", "villager" to "aldeão",
        "aldeao" to "aldeão", "mob" to "criatura", "spawn" to "geração")

    /** É pergunta de jogo (e não sobre o launcher)? Só então vale ir na wiki. */
    fun wantsWiki(question: String): Boolean {
        val q = question.lowercase()
        if (ZhScript.has(q)) return ZhIntent.plain(q).let { it.length >= 4 && !launcherZh.containsMatchIn(it) && questionZh.containsMatchIn(it) }
        if (q.length < 8) return false
        val tokens = q.split(Regex("[^\\p{L}\\p{N}]+")).toSet()
        if (launcherWords.any { w -> if (' ' in w) w in q else tokens.any { it.startsWith(w) && it.length <= w.length + 3 } }) return false
        return questionWords.any { it in q }
    }

    /**
     * Procura a pergunta na Minecraft Wiki (português primeiro) e devolve os trechos que mais
     * combinam com ela. Nunca demora mais que ~4 s; sem internet devolve null.
     */
    suspend fun wikiContext(question: String, lang: Lang): String? = withTimeoutOrNull(4_500) {
        withContext(Dispatchers.IO) {
            runCatching {
                val words = if (ZhScript.has(question)) wordsZh(question) else question.lowercase()
                    .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
                    .split(' ').filter { it.length > 2 && it !in stop }
                    .map { if (lang == Lang.PT) synonymsPt[it] ?: it else it }
                    .distinct().take(6)
                if (words.isEmpty()) return@runCatching null
                val hosts = if (ZhScript.has(question)) listOf("zh.minecraft.wiki") else if (lang == Lang.PT) listOf("pt.minecraft.wiki", "minecraft.wiki") else listOf("minecraft.wiki")
                for (host in hosts) {
                    val title = search(host, words.joinToString(" "), words) ?: continue
                    val text = extract(host, title) ?: continue
                    val best = bestParagraphs(text, words)
                    if (best.isNotBlank()) return@runCatching "[$title — $host]\n$best"
                }
                null
            }.onFailure { Logger.warning(TAG, "Wiki lookup failed", it) }.getOrNull()
        }
    }

    /** A pergunta sem as palavras de enchimento: o que sobra é o nome da coisa ("末影珍珠怎么合成" → 末影珍珠, 合成). */
    private fun wordsZh(question: String): List<String> = ZhIntent.plain(question)
        .replace(Regex("怎么样|怎么|如何|哪里|哪儿|在哪|哪个|哪些|什么时候|什么|为什么|为啥|多少|能不能|可不可以|可以|请问|告诉我|我的世界|minecraft|游戏里|需要|应该|才能|的话|一下|有没有|是不是|会不会"), " ")
        .replace(Regex("[\\s\\p{Punct}，。！？、；：“”‘’（）…的了吗呢吧啊呀我你他她它在是有和跟与把被让给要想会能用做去来到就都也还很最]+"), " ")
        .split(' ').filter { it.length > 1 }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 3_000; c.readTimeout = 3_500
        c.setRequestProperty("User-Agent", "CryogenicLauncher-Hyoka/1.1")
        return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    private fun search(host: String, query: String, words: List<String>): String? {
        val q = URLEncoder.encode(query, "UTF-8")
        val json = JSONObject(get("https://$host/api.php?action=query&list=search&srsearch=$q&srlimit=8&srnamespace=0&format=json"))
        val list = json.optJSONObject("query")?.optJSONArray("search") ?: return null
        val titles = (0 until list.length()).map { list.getJSONObject(it).optString("title") }
            //pula páginas de versões/notas de atualização
            .filterNot { Regex("(?i)^(java edition|bedrock|edição java|edição bedrock|edição pocket|minecraft education|pocket edition|snapshot|java版|基岩版|携带版|教育版|\\d)").containsMatchIn(it) }
            .filterNot { Regex("\\d+\\.\\d+").containsMatchIn(it) }
            .take(4)
        //a página cujo nome é uma das palavras da pergunta ("Lobo", "Biscoito") vem antes
        return titles.firstOrNull { t -> words.any { t.lowercase().contains(it) } } ?: titles.firstOrNull()
    }

    private fun extract(host: String, title: String): String? {
        val t = URLEncoder.encode(title, "UTF-8")
        val json = JSONObject(get("https://$host/api.php?action=query&prop=extracts&explaintext=1&redirects=1&titles=$t&format=json" + if (host.startsWith("zh.")) "&variant=zh-cn" else ""))
        val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return null
        val key = pages.keys().asSequence().firstOrNull() ?: return null
        return pages.getJSONObject(key).optString("extract").takeIf { it.isNotBlank() }
    }

    /** Primeiro parágrafo (o que a coisa é) + os parágrafos com mais palavras da pergunta. */
    private fun bestParagraphs(text: String, words: List<String>): String {
        val paras = text.split(Regex("\n+")).map { it.trim() }
            .filter { it.length > (if (ZhScript.has(it)) 12 else 40) && !it.startsWith("==") }
        if (paras.isEmpty()) return ""
        val scored = paras.drop(1).map { p ->
            val low = p.lowercase()
            p to words.count { w -> low.contains(w) }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(3).map { it.first }
        val out = StringBuilder(paras.first().take(500))
        for (p in scored) {
            if (out.length > 1600) break
            out.append("\n").append(p.take(600))
        }
        return out.toString()
    }
}
