package com.russoviller.cryogenic.assistant

import java.text.Normalizer

/**
 * O mapa do Cryogenic Launcher que a Hyoka consulta: onde fica cada coisa, com o nome certo de cada botão.
 * Para cada pergunta só os assuntos parecidos vão junto do pedido para a IA (modelos pequenos se perdem com o guia
 * inteiro); sem nenhuma IA pronta, ela responde direto com o texto daqui.
 *
 * Função nova no launcher: basta acrescentar um [Topic].
 */
object LauncherGuide {
    /** [keys]: radicais ou expressões sem acento; os que têm espaço valem mais. */
    class Topic(val id: String, private val keyText: String, val pt: String, val en: String) {
        /** cada chave = começo de palavras seguidas ("apag versao" acha "apago uma versão") */
        val keys: List<List<String>> = keyText.split(',').map { words(it) }.filter { it.isNotEmpty() }
    }

    fun plain(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace(Regex("[^a-z0-9. ]+"), " ").replace(Regex("\\s+"), " ").trim()

    private val small = setOf("o", "a", "os", "as", "um", "uma", "de", "da", "do", "das", "dos", "no", "na", "nos", "nas", "meu", "minha", "meus", "minhas",
        "the", "an", "of", "my", "eu", "e")
    private fun words(s: String): List<String> = plain(s).split(' ').filter { it.isNotEmpty() && it !in small }

    val topics: List<Topic> = listOf(
        // ----- aparência do launcher -----
        Topic("wallpaper", "plano de fundo,papel de parede,wallpaper,wall paper,imagem de fundo,fundo do launcher,fundo principal,video de fundo,gif de fundo,background,troc fundo,mud fundo,foto de fundo",
            "Para trocar o plano de fundo do Launcher: no menu da esquerda você toca em Configs, depois na aba Launcher, abre \"Wallpaper principal e outros\" e toca em \"Plano de fundo do Launcher\". Aí é só escolher um vídeo, GIF ou foto da sua galeria. Nessa mesma janela dá para mudar a opacidade da interface, o desfoque e o volume do vídeo, e o botão Redefinir volta ao fundo padrão.",
            "To change the Launcher background: on the left menu tap Settings, then the Launcher tab, open \"Main wallpaper and more\" and tap \"Launcher Background\". Then pick a video, GIF or photo from your gallery. The same window has interface opacity, blur and video volume, and Reset brings the default background back."),
        Topic("hero", "painel inicial,cartao principal,wallpaper da tela inicial,wallpaper do inicio,fundo do cartao,fundo do painel,home panel,main card",
            "O wallpaper do painel inicial (o cartão grande da tela Início) é separado do fundo do Launcher: na tela Início, toque no ícone de imagem do próprio cartão e use \"Escolher wallpaper\". Ali também tem \"Usar padrão\" e a opacidade.",
            "The home panel wallpaper (the big card on the Home screen) is separate from the Launcher background: on Home, tap the image icon on the card itself and use \"Choose wallpaper\". \"Use default\" and the opacity are there too."),
        Topic("theme", "tema,temas,cor do launcher,cores do launcher,mud cor,troc cor,cor personalizada,degrade,estudio de temas,theme,color,colour,palette",
            "Para mudar as cores do Launcher: Configs, aba Launcher, Estúdio de temas. Lá tem temas prontos como Criogênico, Vulcânico, Marinho, Verde Neon e Lua de Sangue, cor personalizada, e ajustes de saturação, contraste e degradê. Depois é só tocar em Aplicar tema.",
            "To change the Launcher colors: Settings, Launcher tab, Theme studio. It has ready themes like Cryogenic, Volcanic, Marine, Neon Green and Blood Moon, a custom color, and saturation, contrast and gradient adjustments. Then tap Apply theme."),
        Topic("liquid", "liquid glass,vidro liquido,efeito de vidro,vidro,cutscene,onda",
            "O Liquid Glass fica em Configs, aba Launcher, Liquid Glass. Lá você liga e desliga, escolhe a onda de quando liga e desliga e pode pular a cutscene.",
            "Liquid Glass is in Settings, Launcher tab, Liquid Glass. There you turn it on or off, choose the on and off waves, and can skip the cutscene."),
        Topic("glow", "brilho,neon,glow,bordas brilhando",
            "O brilho e o neon animado ficam em Configs, aba Launcher, \"Wallpaper principal e outros\", na parte Brilho: dá para ligar, mudar o nível, a intensidade e a espessura do neon.",
            "Glow and animated neon are in Settings, Launcher tab, \"Main wallpaper and more\", under Glow: turn it on and change the level, intensity and neon thickness."),
        Topic("transitions", "animacao de transicao,animacoes do launcher,transicao,velocidade da animacao,desligar animac,transition,launcher animation",
            "As animações de troca de tela ficam em Configs, aba Launcher, \"Wallpaper principal e outros\", na parte Animações de transição: estilo, intensidade, velocidade e um botão para desligar.",
            "Screen transition animations are in Settings, Launcher tab, \"Main wallpaper and more\", under Transition animations: style, intensity, speed and a switch to turn them off."),
        Topic("rest", "modo descanso,descansar a tela,tela parada,economizar bateria no launcher,rest mode,idle mode,olhinho",
            "O Modo Descanso deixa só o wallpaper na tela. Você entra pelo botão do olho, em cima na tela, e o automático fica em Configs, aba Launcher, Modo Descanso, onde escolhe o tempo.",
            "Rest Mode leaves only the wallpaper on screen. Enter it with the eye button at the top, and the automatic one is in Settings, Launcher tab, Rest Mode, where you choose the time."),
        Topic("presets", "predefinic,preset,salvar tema,salvar visual,arquivo cryo,.cryo",
            "As Predefinições salvam tema e wallpapers juntos: na tela Início, no cartão Funções Extras, toque em Predefinições. Lá você salva o visual atual, aplica com um toque e exporta ou importa em arquivo .cryo.",
            "Presets save the theme and wallpapers together: on Home, in the Extra Functions card, tap Presets. There you save the current look, apply it with one tap and export or import it as a .cryo file."),
        Topic("configs", "salvar configurac,backup das configurac,cryoconf,exportar configurac,importar configurac,save settings,export settings",
            "Para salvar suas configurações (renderizador, driver, memória, HUD): na tela Início, cartão Funções Extras, \"Salvar Configurações\". Dá para ter várias, aplicar com um toque e exportar em .cryoconf.",
            "To save your settings (renderer, driver, memory, HUD): Home, Extra Functions card, \"Save Settings\". You can keep several, apply them with one tap and export as .cryoconf."),
        Topic("language", "idioma,lingua,mudar para ingles,mudar pra ingles,portugues,language",
            "O idioma do Launcher fica em Configs, aba Aparência, na primeira opção, Idioma.",
            "The Launcher language is in Settings, Appearance tab, the first option, Language."),
        Topic("fullscreen", "tela cheia,barra do android,barra de navegacao,notch,fullscreen,full screen",
            "A tela cheia do Launcher fica em Configs, aba Aparência, \"Modo Tela cheia\". A do jogo fica em Configs, aba Gráficos, \"Jogo em Tela cheia\".",
            "Launcher fullscreen is in Settings, Appearance tab, \"Fullscreen Mode\". The game's one is in Settings, Graphics tab, \"Game Fullscreen\"."),
        Topic("discord", "discord,rich presence,atividade no discord",
            "Para mostrar no Discord o que você está jogando: Configs, aba Aparência, Discord, e ligue \"Mostrar atividade no Discord\".",
            "To show what you are playing on Discord: Settings, Appearance tab, Discord, and turn on \"Show activity on Discord\"."),
        Topic("curseforge", "chave da api,api do curseforge,curseforge key,chave do curseforge",
            "A chave da API do CurseForge é opcional e fica em Configs, aba Aparência, no cartão \"Chave da API do CurseForge\".",
            "The CurseForge API key is optional and lives in Settings, Appearance tab, in the \"CurseForge API key\" card."),
        Topic("logs", "log do launcher,logs do launcher,launcher fechou,launcher crash,crash do launcher,launcher fechando,launcher log",
            "Os logs do Launcher ficam na tela Início, cartão Funções Extras, \"Logs do Launcher\": tem os logs normais e os de crash, para visualizar, compartilhar ou baixar.",
            "Launcher logs are on Home, Extra Functions card, \"Launcher Logs\": normal and crash logs, to view, share or download."),
        // ----- jogo -----
        Topic("ram", "memoria,ram,alocar,alocacao,aumentar a ram,memory,allocate",
            "A memória RAM do jogo fica em Configs, aba Jogo, \"Taxa de alocação da memória RAM\". Para mudar só em uma versão: Versões, abra a versão, aba Configuração. Não coloque tudo: deixe uma parte livre para o Android, senão o jogo fecha sozinho.",
            "Game RAM is in Settings, Game tab, \"Memory Allocation\". For a single version: Versions, open the version, Configuration tab. Don't use all of it: leave some free for Android, or the game may close by itself."),
        Topic("renderer", "renderizador,renderer,mobileglues,mobile glues,zink,vulkanmod,opengl,trocar o render,gl4es,ltw,krypton",
            "O renderizador fica em Configs, aba Gráficos, \"Renderizador global\". Para uma versão só: Versões, abra a versão, aba Configuração, Renderizador. Se um shader ou mod não funcionar, trocar o renderizador costuma resolver.",
            "The renderer is in Settings, Graphics tab, \"Global Renderer\". For a single version: Versions, open the version, Configuration tab, Renderer. If a shader or mod does not work, switching the renderer usually helps."),
        Topic("driver", "driver,turnip,driver vulkan,vulkan driver",
            "O driver Vulkan fica em Configs, aba Gráficos, \"Driver Vulkan\". Ele vale para celulares com GPU Adreno (Snapdragon); nos outros use o driver do sistema.",
            "The Vulkan driver is in Settings, Graphics tab, \"Vulkan Driver\". It is for phones with an Adreno GPU (Snapdragon); on others use the system driver."),
        Topic("resolution", "resolucao,escala de resolucao,jogo borrado,resolution,render scale do launcher",
            "A resolução do jogo fica em Configs, aba Gráficos, \"Escala de Resolução do dispositivo\". Baixar um pouco dá mais FPS; 100 por cento fica mais nítido.",
            "Game resolution is in Settings, Graphics tab, \"Resolution Scale\". Lowering it a bit gives more FPS; 100 percent is sharper."),
        Topic("fps", "fps,travando,travamento,lag,lagado,desempenho,mais rapido,melhorar o desempenho,performance,lento,otimizar",
            "Para ganhar FPS: o melhor caminho é instalar o ZALITH OPTIMIZED em Download, aba Otimização (se você pedir, eu mesma instalo). Além disso, em Configs, aba Gráficos, baixe a Escala de Resolução e ligue \"Forçar taxa de atualização máxima\", e no jogo diminua a distância de renderização.",
            "For more FPS: the best path is installing ZALITH OPTIMIZED in Download, Optimization tab (ask me and I install it for you). Also, in Settings, Graphics tab, lower the Resolution Scale and turn on \"Force maximum refresh rate\", and lower the render distance in game."),
        Topic("refresh", "taxa de atualizacao,120hz,144hz,90hz,hertz,refresh rate,hz",
            "Para usar a taxa máxima da tela no jogo: Configs, aba Gráficos, \"Forçar taxa de atualização máxima\".",
            "To use the screen's maximum rate in game: Settings, Graphics tab, \"Force maximum refresh rate\"."),
        Topic("java", "java,jre,runtime,argumentos jvm,jvm,arquivo jar,executar jar",
            "As versões do Java ficam em Configs, aba Java, onde dá para importar e excluir; é ali também que se executa um arquivo .jar. O Launcher escolhe o Java certo sozinho: a opção é \"Seleção automática da Runtime\", em Configs, aba Jogo, junto dos Argumentos JVM.",
            "Java runtimes are in Settings, Java tab, where you import and delete them; you can also run a .jar there. The Launcher picks the right Java by itself: the option is \"Auto-Select Java\", in Settings, Game tab, next to JVM Arguments."),
        Topic("gamelog", "log do jogo,jogo crashou,jogo fechou,minecraft fechou,erro de codigo,codigo 1,crash,nao abre,nao inicia,game log,exit code",
            "Se o jogo fechou: vá em Versões, abra a versão, aba Visão geral, e use \"Compartilhar o último log do jogo\"; ali também tem a Pasta de relatório de falha. Me conta o que aparece no erro que eu te ajudo.",
            "If the game closed: go to Versions, open the version, Overview tab, and use \"Share the latest game log\"; the Crash Report Folder is there too. Tell me what the error says and I'll help."),
        // ----- controles -----
        Topic("hud", "hud,layout de controle,controles na tela,botoes tela,botao tela,bot tela,edit controle,criar controle,control layout,touch controls,on screen",
            "Os botões da tela (HUD) ficam em Configs, aba Layouts de HUD: toque em um HUD para usar, em \"Editar HUD\" para mudar, em Criar para começar um novo, e dá para converter HUD do Zalith 1, Pojav e Mojo.",
            "On-screen buttons (HUD) are in Settings, HUD Layouts tab: tap a HUD to use it, \"Edit Control Layout\" to change it, Create to start a new one, and you can convert HUDs from Zalith 1, Pojav and Mojo."),
        Topic("gamepad", "gamepad,controle bluetooth,controle fisico,joystick,controle de xbox,controle de ps,controller,analogico",
            "O controle físico se configura em Configs, aba Gamepad: tem Geral, Mapeamento dos botões, zona morta, sensibilidade da câmera e uma aba Testar para ver o que cada botão envia.",
            "Set up a physical controller in Settings, Gamepad tab: General, button Mapping, deadzone, camera sensitivity and a Test tab that shows what each button sends."),
        Topic("mouse", "mouse,setinha,seta do mouse,cursor,ponteiro,sensibilidade",
            "O mouse virtual e a setinha ficam em Configs, aba Toque: estilo, tamanho, sensibilidade e imagem personalizada da setinha para cada situação.",
            "The virtual mouse and cursor are in Settings, Touch tab: style, size, sensitivity and a custom cursor image for each situation."),
        Topic("gyro", "giroscopio,gyro,gyroscope,mirar mexendo o celular",
            "O giroscópio fica em Configs, aba Toque, \"Controle do giroscópio\", com sensibilidade, suavização e inversão dos eixos.",
            "The gyroscope is in Settings, Touch tab, \"Gyroscope Control\", with sensitivity, smoothing and axis inversion."),
        Topic("gestures", "gesto,toque longo,quebrar bloco no toque,segurar para quebrar,gesture,long press",
            "Os toques do jogo ficam em Configs, aba Toque, \"Controles por gestos\": o que o toque e o toque longo fazem, e o tempo do toque longo.",
            "In-game touches are in Settings, Touch tab, \"Gesture Controls\": what a tap and a long press do, and the long press delay."),
        // ----- baixar -----
        Topic("version", "baix versao,instal versao,versao do minecraft,instalar o minecraft,baixar minecraft,baixar o minecraft,fabric,forge,neoforge,quilt,optifine,nova versao do jogo,install version,mod loader",
            "Para instalar uma versão do Minecraft: Download, no menu da esquerda, aba Minecraft. Escolha a versão e, se quiser mods, marque o Fabric, Forge, NeoForge ou Quilt antes de tocar em Instalar.",
            "To install a Minecraft version: Download, on the left menu, Minecraft tab. Pick the version and, if you want mods, choose Fabric, Forge, NeoForge or Quilt before tapping Install."),
        Topic("mods", "baix mod,instal mod,coloc mod,bot mod,mods,download mod,install mod,add mod",
            "Para baixar mods: Download, aba Mods; escolha o mod, a versão e em qual versão instalada ele vai. Se o arquivo já está no celular: Versões, abra a versão, aba mods, e importe. A versão precisa ter Fabric, Forge, NeoForge ou Quilt.",
            "To download mods: Download, Mod tab; pick the mod, its version and which installed version gets it. If the file is already on the phone: Versions, open the version, Mods tab, and import it. The version needs Fabric, Forge, NeoForge or Quilt."),
        Topic("shaders", "shader,shaders,iris,sombra realista",
            "Shaders: Download, aba Shaders. As que já estão no celular entram em Versões, abra a versão, aba Shaders. No jogo precisa do Iris ou OptiFine para ligar.",
            "Shaders: Download, Shader Pack tab. Ones already on the phone go in Versions, open the version, Shader Packs tab. In game you need Iris or OptiFine to enable them."),
        Topic("textures", "textura,texturas,resource pack,pacote de textura,texture",
            "Texturas: Download, aba Texturas. As que já estão no celular entram em Versões, abra a versão, aba Texturas, e depois ative no menu Pacotes de recursos do jogo.",
            "Resource packs: Download, Resource Pack tab. Ones already on the phone go in Versions, open the version, Resource Packs tab, then enable them in the game's Resource Packs menu."),
        Topic("modpack", "modpack,mod pack,importar modpack,mrpack,exportar modpack,pacote de mods",
            "Modpacks: Download, aba ModPack. Para um arquivo que você já tem: Versões, \"Importar ModPack\". E para criar um: Versões, abra a versão, Visão geral, \"Exportar Modpack\".",
            "Modpacks: Download, Modpack tab. For a file you already have: Versions, \"Import Modpack\". To make one: Versions, open the version, Overview, \"Export Modpack\"."),
        Topic("zalith", "zalith optimized,zalith,otimizacao,modpack de otimiza,melhor modpack,modpack de fps,optimization,optimized",
            "O ZALITH OPTIMIZED é o melhor modpack de otimização para celular, feito pelo RussoViller: Download, aba Otimização, e escolha a versão. Se preferir, é só me pedir \"instala o Zalith Optimized pra mim na versão tal\" que eu faço tudo.",
            "ZALITH OPTIMIZED is the best optimization modpack for phones, made by RussoViller: Download, Optimization tab, and pick the version. Or just ask me \"install Zalith Optimized for me on version X\" and I do it all."),
        Topic("worlds", "baixar mundo,baixar mapa,mundos,mapa,importar mundo,backup do mundo,world,save,backup",
            "Mundos prontos: Download, aba Mundos. Os seus ficam em Versões, abra a versão, aba Mundos: lá dá para importar, fazer backup, compartilhar e ver a seed.",
            "Ready worlds: Download, Saves tab. Yours are in Versions, open the version, Saves tab: import, back up, share and see the seed."),
        Topic("schem", "schematic,schematica,litematica,construcao pronta",
            "Schematics: Download, aba Schematics. As da versão ficam em Versões, abra a versão, aba Schematics, com Importar.",
            "Schematics: Download, Schematics tab. The version's ones are in Versions, open the version, Schematics tab, with Import."),
        Topic("favorites", "favorito,favoritos,por id,favorite,search by id",
            "Em Download tem a aba Favoritos, com o que você marcou, e a aba Por ID, para achar um projeto pelo código dele.",
            "Download has a Favorites tab, with what you marked, and a Search by ID tab to find a project by its code."),
        // ----- versões e contas -----
        Topic("versions", "minhas versoes,versoes instaladas,troc versao,mud versao,apag versao,exclu versao,delet versao,renom versao,icone da versao,configurar versao,delete version,switch version",
            "Suas versões ficam em Versões, no menu da esquerda. Toque em uma para usar; abrindo ela, a Visão geral tem renomear, ícone, descrição, pastas e Excluir versão, e em Configuração você muda memória, renderizador e controle só dela.",
            "Your versions are in Versions, on the left menu. Tap one to use it; opening it, Overview has rename, icon, description, folders and Delete Version, and Configuration changes memory, renderer and controls just for it."),
        Topic("modify", "modificar versao,adicionar fabric,colocar fabric,atualizar o fabric,trocar o loader,modify version",
            "Para colocar ou trocar o mod loader de uma versão já instalada: Versões, abra a versão, \"Modificar Versão\", escolha o que mudar e toque em Iniciar Modificação.",
            "To add or change the mod loader of an installed version: Versions, open the version, \"Modify Version\", choose the change and tap Start Modify."),
        Topic("accounts", "conta,contas,login,entrar na conta,microsoft,offline,pirata,nome de usuario,nick,account",
            "Contas ficam no botão Contas, no menu da esquerda: \"Adicionar Conta\" tem conta Microsoft (original), conta offline e servidor de autenticação.",
            "Accounts are in the Accounts button on the left menu: \"Add Account\" has a Microsoft account, an offline account and authentication servers."),
        Topic("skin", "skin,skins,capa,aparencia do personagem,cape",
            "As skins ficam na tela Início, no cartão Conta, botão Skins, e também em Contas.",
            "Skins are on Home, Account card, Skins button, and also in Accounts."),
        Topic("servers", "servidor,servidores,entrar no servidor,server",
            "Os servidores de uma versão ficam em Versões, abra a versão, aba Servidores: dá para adicionar, editar e já entrar direto. Também existe \"Servidor de entrada automática\" na aba Configuração.",
            "A version's servers are in Versions, open the version, Servers tab: add, edit and join directly. There is also an \"Auto-Join Server\" in the Configuration tab."),
        Topic("multiplayer", "multiplayer,jogar com amigo,jogar com meus amigos,terracotta,lan,play with friends",
            "Para jogar com amigos no seu mundo: na tela Início, toque no botão redondo de Multiplayer no canto do cartão da versão. Um cria a sala e os outros entram com o código.",
            "To play with friends in your world: on Home, tap the round Multiplayer button at the corner of the version card. One creates the room and the others join with the code."),
        Topic("screenshots", "print,prints,captura,screenshot",
            "As prints do jogo ficam em Versões, abra a versão, aba Prints, e dá para exportar.",
            "Game screenshots are in Versions, open the version, Screenshots tab, and you can export them."),
        Topic("files", "arquivos,gerenciador de arquivos,pasta do jogo,.minecraft,file manager,game folder",
            "O gerenciador de arquivos do Launcher abre pelo botão Arquivos, em cima na tela. As pastas de cada versão também estão em Versões, abra a versão, Visão geral.",
            "The Launcher's file manager opens with the Files button at the top. Each version's folders are also in Versions, open the version, Overview."),
        // ----- extras -----
        Topic("cmod", "mod do launcher,mods do launcher,cryomod,cryomods,cmod,launcher mod",
            "Os Mods do Launcher (arquivos .cmod) ficam em Configs, aba Launcher, Mods do Launcher: importe, ative ou desative. As funções que eles trazem aparecem no botão CryoMods do menu da esquerda.",
            "Launcher Mods (.cmod files) are in Settings, Launcher tab, Launcher Mods: import, enable or disable. The features they bring show up in the CryoMods button on the left menu."),
        Topic("live", "live,transmitir,transmissao,tiktok,stream",
            "Para fazer live: botão Live TikTok, no menu da esquerda. Lá você coloca a URL do servidor e a chave da transmissão que o próprio TikTok te dá. Não mostra essa chave para ninguém, viu?",
            "To go live: the TikTok Live button on the left menu. Enter the server URL and the stream key TikTok gives you. Never show that key to anyone."),
        Topic("chunks", "delchunk,apagar chunk,chunk corrompido,deletar chunk,chunkbase,achar estrutura,encontrar vila,seed,delete chunk",
            "O DelChunk, no menu da esquerda, apaga chunks de um mapa (faça um backup antes). O ChunkBase, logo ali também, acha estruturas e biomas pela seed.",
            "DelChunk, on the left menu, deletes a map's chunks (make a backup first). ChunkBase, right there too, finds structures and biomes from the seed."),
        Topic("web", "pagina web,site,navegador,web page,website",
            "O botão Página Web, no menu da esquerda, abre o site do RussoViller e o navegador dentro do Launcher.",
            "The WebPage button on the left menu opens RussoViller's website and the browser inside the Launcher."),
        Topic("donate", "doacao,doar,apoiar,pix,donate,support the project",
            "Para apoiar o projeto: botão Doação, no menu da esquerda. Muito obrigada de coração!",
            "To support the project: the Donate button on the left menu. Thank you so much!"),
        Topic("update", "atualizar o launcher,atualizacao do launcher,nova versao do launcher,versao do launcher,update the launcher,launcher update,creditos,sobre",
            "A versão do Launcher e a procura por atualização ficam em Configs, aba Sobre, junto dos créditos.",
            "The Launcher version and update check are in Settings, About tab, next to the credits."),
        Topic("shortcuts", "atalho,atalhos,configuracoes rapidas,lapis,shortcut,quick settings",
            "Os atalhos da tela Início ficam no cartão Configurações Rápidas: toque no lápis para escolher quais aparecem.",
            "Home shortcuts are in the Quick Settings card: tap the pencil to choose which ones appear."),
        Topic("hyokavoice", "sua voz,mudar sua voz,voz da hyoka,fish audio,trocar a ia,modelo de ia,inteligencia artificial,your voice,ai model",
            "A minha voz e a IA que eu uso ficam aqui na minha sala, na engrenagem em cima do chat.",
            "My voice and the AI I use are set here in my room, with the gear above the chat."),
    )

    private val ask = listOf("como", "onde", "aonde", "qual", "cade", "da pra", "tem como", "quero", "preciso", "ajuda", "muda", "troca", "coloca", "ativa", "desativa", "liga",
        "how", "where", "what", "which", "can i", "change", "set", "enable", "turn", "help", "want")

    /** Assuntos que combinam com a pergunta, do mais parecido para o menos. */
    fun find(question: String, max: Int = 3): List<Topic> {
        val q = " " + plain(question) + " "
        val w = words(question)
        if (ask.none { (" $it") in q } && '?' !in question) return emptyList()
        val scored = topics.map { t ->
            var s = 0f
            for (k in t.keys) {
                val hit = (0..w.size - k.size).any { at -> k.indices.all { w[at + it].startsWith(k[it]) } }
                if (hit) s += (if (k.size > 1) 2.2f else 1f) + k.sumOf { it.length } * 0.08f
            }
            t to s
        }.filter { it.second > 0f }.sortedByDescending { it.second }
        val best = scored.firstOrNull()?.second ?: return emptyList()
        return scored.filter { it.second >= best * 0.45f }.take(max).map { it.first }
    }

    /** Trecho do guia que vai junto da pergunta para a IA. */
    fun context(question: String, pt: Boolean): String? {
        val t = find(question); if (t.isEmpty()) return null
        val body = t.joinToString("\n") { "- " + if (pt) it.pt else it.en }
        return if (pt) "CAMINHO CERTO NO LAUNCHER PARA ESTA PERGUNTA (o primeiro item é o mais parecido):\n$body\n" +
            "Explique com as suas palavras, passo a passo e na ordem, como quem está falando com um amigo. Use exatamente esses nomes de botão e não invente outros."
        else "THE RIGHT PATH IN THE LAUNCHER FOR THIS QUESTION (the first item is the closest):\n$body\n" +
            "Explain in your own words, step by step and in order, like talking to a friend. Use exactly these button names and never make up others."
    }

    /** Resposta pronta (sem IA): abre de um jeito diferente a cada vez. */
    fun answer(question: String, pt: Boolean): String? {
        val t = find(question, 1).firstOrNull() ?: return null
        val open = if (pt) listOf("Ahh, essa é fácil! ", "Deixa comigo, eu te explico. ", "Claro, meu bem! ", "Olha só, é assim. ")
            else listOf("Ooh, that's easy! ", "Leave it to me. ", "Sure thing! ", "Look, it goes like this. ")
        return open.random() + if (pt) t.pt else t.en
    }
}
