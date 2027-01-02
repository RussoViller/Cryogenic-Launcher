/*
 * Cryogenic Launcher
 * Copyright (C) 2026 RussoViller
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 *
 * Additional terms under Section 7 of the License: see RVCLapk1.2.md, Section 3.
 */

package com.russoviller.cryogenic.assistant

import com.russoviller.cryogenic.assistant.HyokaLines.Remark
import com.russoviller.cryogenic.assistant.HyokaLines.Spot
import com.russoviller.cryogenic.assistant.HyokaLines.Startle

/**
 * As falas que só a Hyoka de Verão tem: o flagra atrás da cortina, as apresentações, os toques e o que ela diz parada na praia. Nada aqui
 * sai da Hyoka de sempre. Cada uma tem a animação feita para ela, e a gravação vem junto com a skin (ver [com.russoviller.cryogenic.assistant.closet.HyokaPack]).
 */
internal object SummerLines {
    fun greetings(name: String, lang: Lang): List<Pair<String?, String>> = lang.of(listOf(
        "sun_hi_a" to "¦Bom, então tá! ¦Eu sou a $name, ¦e esse aqui é o meu cantinho na praia! ¦Aproveita o verão, hein!",
        "sun_hi_b" to "¦Oiii! Eu sou a $name! ¦Olha só a minha roupa de verão! ¦Você gostou? Ai, que vergonha... ¦Mas não se acostuma, hein!",
        "sun_hi_c" to "¦Hunf! Já que você veio até aqui, ¦eu sou a $name, tá? ¦Vem, eu guardei um lugar na sombra pra você! ¦Vai ser o melhor verão de todos!"
    ), listOf(
        "sun_hi_a" to "¦Well, okay then! ¦I'm $name, ¦and this is my little spot on the beach! ¦Enjoy the summer!",
        "sun_hi_b" to "¦Hiii! I'm $name! ¦Check out my summer outfit! ¦Do you like it? Oh, I'm so shy... ¦But don't get used to it, okay?",
        "sun_hi_c" to "¦Hmph! Since you came all this way, ¦I'm $name, okay? ¦Come on, I saved you a spot in the shade! ¦This is going to be the best summer ever!"
    ), listOf(
        "sun_hi_a" to "¦好吧好吧！¦我是$name，¦这里是我的小沙滩！¦好好享受夏天吧！",
        "sun_hi_b" to "¦嗨嗨！我是$name！¦快看我的夏日新衣服！¦你喜欢吗？哎呀，好害羞……¦不过，你可别习惯了哦！",
        "sun_hi_c" to "¦哼！既然你都来了，¦我是$name，知道了吧？¦来吧，我在阴凉处给你留了个位置！¦这一定会是最棒的夏天！"
    ))

    /** A cortina abriu e ela ainda estava se arrumando: o susto e, em seguida, a tsundere de sempre ([Startle.then]). */
    fun startles(lang: Lang): List<Startle> = lang.of(listOf(
        Startle("Ai! Já abriu?!", "sun_caught_a", "Não, não, não! Ainda não! Hunf... Não é como se eu tivesse me arrumado pra você, tá?"),
        Startle("Eita! Calma!", "sun_caught_a", "Espera, espera, espera! Eu não terminei! E nem foi pra você que eu me arrumei, seu bobo!"),
        Startle("Ai, que vergonha!", "sun_caught_b", "Ei, você! Não sabe bater antes de entrar, não? Seu bobo!"),
        Startle("Ai, meu Deus do céu!", "sun_caught_b", "Você podia ter avisado que tava aí, sabia? Eu tava me arrumando!"),
        Startle("Ué, já tem gente?!", "sun_caught_c", "Claro que eu sabia que você tava aí. Eu nem me assustei, tá?")
    ), listOf(
        Startle("Ah! It's open?!", "sun_caught_a", "No, no, no! Not yet! Hmph... It's not like I dressed up for you, okay?"),
        Startle("Whoa! Wait!", "sun_caught_a", "Wait, wait, wait! I wasn't done yet! And I didn't dress up for you, silly!"),
        Startle("Oh, this is so embarrassing!", "sun_caught_b", "Hey, you! Don't you know how to knock? You dummy!"),
        Startle("Oh my goodness!", "sun_caught_b", "You could have told me you were there, you know? I was getting ready!"),
        Startle("Huh, someone's here?!", "sun_caught_c", "Of course I knew you were there. I wasn't even scared, okay?")
    ), listOf(
        Startle("哎呀！已经开了？！", "sun_caught_a", "不行不行不行！还没好呢！哼……我才不是为了你才打扮的，知道吗？"),
        Startle("哇！等等！", "sun_caught_a", "等一下，等一下！我还没弄好呢！我可不是为了你打扮的，笨蛋！"),
        Startle("哎呀，好丢人！", "sun_caught_b", "喂，说你呢！进来之前不会先敲门吗？笨蛋！"),
        Startle("我的天哪！", "sun_caught_b", "你在这里也不说一声！我还在打扮呢！"),
        Startle("咦，已经有人了？！", "sun_caught_c", "我当然知道你在这里啦。我才没有被吓到呢，知道吗？")
    ))

    /** null = o lugar responde igual ao da Hyoka de sempre */
    fun touches(spot: Spot, lang: Lang): List<Pair<String, String>>? = when (spot) {
        Spot.BELLY -> lang.of(
            listOf(
                "sun_belly_laugh" to "Ai, para, para! Isso faz cosquinha! Seu bobo!",
                "sun_belly_nono" to "Opa! Nada de cosquinha, hein! Eu acabei de tomar água de coco!",
                "sun_belly_laugh" to "Não, não! Cosquinha não vale! Eu vou cair na areia desse jeito!",
                "sun_belly_nono" to "Ei! Cutucar a barriga dos outros é golpe baixo, sabia?"
            ), listOf(
                "sun_belly_laugh" to "Ah, stop, stop! That tickles! You silly!",
                "sun_belly_nono" to "Hey! No tickling, okay? I just drank a whole coconut!",
                "sun_belly_laugh" to "No, no! Tickling is cheating! I'm going to fall on the sand!",
                "sun_belly_nono" to "Hey! Poking someone's tummy is a low blow, you know?"
            ), listOf(
                "sun_belly_laugh" to "哎呀，别闹，别闹！好痒呀！你这个笨蛋！",
                "sun_belly_nono" to "喂！不许挠痒痒！我刚刚才喝完椰子水！",
                "sun_belly_laugh" to "不行不行！挠痒痒是犯规的！我会摔到沙子上的！",
                "sun_belly_nono" to "喂！偷袭别人的肚子可是犯规的，知道吗？"
            )
        )
        Spot.LEFT_FOOT, Spot.RIGHT_FOOT -> (if (spot == Spot.LEFT_FOOT) "sun_foot_shake_l" else "sun_foot_shake_r").let { shake ->
            lang.of(
                listOf(
                    "sun_foot_hot" to "Ai, ai, ai, ai! Que areia quente! Ufa... passou.",
                    shake to "Poxa, agora meu pé ficou cheio de areia! E a culpa é toda sua, viu?",
                    shake to "Sai, areia, sai! Hunf... E eu não tô brava com você, tá?"
                ), listOf(
                    "sun_foot_hot" to "Ow, ow, ow, ow! The sand is so hot! Phew... all better.",
                    shake to "Come on, now my foot is full of sand! And it's all your fault!",
                    shake to "Shoo, sand, shoo! Hmph... And I'm not mad at you, okay?"
                ), listOf(
                    "sun_foot_hot" to "哎哟哎哟！沙子好烫呀！呼……总算好了。",
                    shake to "真是的，现在我的脚上全是沙子！这都怪你，知道吗？",
                    shake to "走开，沙子，快走开！哼……我可没有生你的气哦！"
                )
            )
        }
        Spot.HEEL -> lang.of(
            listOf(
                "sun_heel_crab" to "Ai! Um siri beliscou o meu pé?! Cadê ele? Ah... era só uma conchinha.",
                "sun_heel_cold" to "Ui, que água gelada! Na próxima onda, vê se me avisa, tá bom?",
                "sun_heel_crab" to "Opa! O que foi isso no meu pé?! Ufa... não era nenhum siri.",
                "sun_heel_cold" to "Brrr, que frio! Foi você que jogou água no meu pé, não foi?"
            ), listOf(
                "sun_heel_crab" to "Ouch! Did a crab pinch my foot?! Where is it? Oh... it was just a seashell.",
                "sun_heel_cold" to "Ooh, the water is freezing! Next wave, please warn me, okay?",
                "sun_heel_crab" to "Whoa! What was that on my foot?! Phew... it wasn't a crab.",
                "sun_heel_cold" to "Brrr, so cold! You splashed my foot, didn't you?"
            ), listOf(
                "sun_heel_crab" to "哎呀！有螃蟹夹我的脚吗？！它在哪儿？啊……原来只是个小贝壳。",
                "sun_heel_cold" to "哇，海水好冰呀！下次浪来了，要先告诉我哦！",
                "sun_heel_crab" to "哇！我脚上刚才是什么东西？！呼……还好不是螃蟹。",
                "sun_heel_cold" to "好冷好冷！是你往我脚上泼水的，对不对？"
            )
        )
        else -> null
    }

    /** na praia, à toa; a última é a mais rara */
    fun remarks(lang: Lang): List<Remark> = lang.of(listOf(
        Remark("Nossa, que calor! Você bem que podia me abanar um pouquinho, né?", 300, "sun_fan"),
        Remark("Será que dá pra ver um navio pirata daqui? Hmm... só tô vendo você mesmo.", 300, "sun_look"),
        Remark("Olha, eu desenhei um creeper na areia! Ficou bonito, né?", 300, "sun_sand"),
        Remark("Ai, que preguiça gostosa... Praia dá um soninho, né?", 300, "sun_stretch"),
        Remark("Você passou protetor solar? Não que eu me preocupe com você, tá?", 300, null),
        Remark("Água de coco ou picolé? Eu escolho os dois!", 300, null),
        Remark("Se aparecer um siri, você me protege, né?", 300, null),
        Remark("Ei! Para de só olhar e vem construir um castelo de areia comigo!", 109, "angry"),
        Remark("Sabia que o Cryogenic funciona até na praia? É o melhor Launcher do verão!", 109, null),
        Remark("Chega mais perto... Eu enterrei um tesouro por aqui, mas não conta pra ninguém, hein!", 42, "secret")
    ), listOf(
        Remark("Wow, it's so hot! You could fan me a little, you know?", 300, "sun_fan"),
        Remark("Can I see a pirate ship from here? Hmm... I only see you.", 300, "sun_look"),
        Remark("Look, I drew a creeper in the sand! It's pretty, right?", 300, "sun_sand"),
        Remark("Ah, so nice and lazy... The beach makes me sleepy.", 300, "sun_stretch"),
        Remark("Did you put on sunscreen? Not that I worry about you, okay?", 300, null),
        Remark("Coconut water or a popsicle? I choose both!", 300, null),
        Remark("If a crab shows up, you'll protect me, right?", 300, null),
        Remark("Hey! Stop just looking and come build a sandcastle with me!", 109, "angry"),
        Remark("Did you know Cryogenic works even at the beach? It's the best launcher of the summer!", 109, null),
        Remark("Come closer... I buried a treasure around here, but don't tell anyone, okay?", 42, "secret")
    ), listOf(
        Remark("哇，好热呀！你就不能帮我扇扇风吗？", 300, "sun_fan"),
        Remark("从这里能看到海盗船吗？嗯……我只看到了你。", 300, "sun_look"),
        Remark("你看，我在沙子上画了一个苦力怕！好看吧？", 300, "sun_sand"),
        Remark("啊，好舒服，好想偷懒……在海边总是会犯困呢。", 300, "sun_stretch"),
        Remark("你涂防晒霜了吗？我可不是在担心你哦！", 300, null),
        Remark("椰子水还是冰棍？我两个都要！", 300, null),
        Remark("要是有螃蟹来了，你会保护我的，对吧？", 300, null),
        Remark("喂！别光看着，快来和我一起堆沙堡呀！", 109, "angry"),
        Remark("你知道吗？Cryogenic 在沙滩上也能用哦！它是夏天最棒的启动器！", 109, null),
        Remark("靠近一点……我在这附近埋了宝藏，不过别告诉别人哦！", 42, "secret")
    ))

    /** Todas as falas fixas que só ela tem, com o chapéu incluído. */
    fun fixed(name: String, lang: Lang): List<String> = (startles(lang).flatMap { listOfNotNull(it.text, it.then) } + greetings(name, lang).map { it.second.replace("¦", "") } +
        Spot.entries.flatMap { s -> touches(s, lang).orEmpty().map { it.second } } + remarks(lang).map { it.text } + HatLines.fixed(lang)).distinct()
}

/** Mexeram no chapéu dela: vale para qualquer skin, desde que ela esteja com ele. */
internal object HatLines {
    fun touches(spot: Spot, lang: Lang): List<Pair<String, String>> = when (spot) {
        Spot.HAT -> lang.of(
            listOf(
                "hat_shy" to "Ei, não puxa o meu chapéu! Eu me escondo aqui embaixo, hein!",
                "hat_tip" to "Gostou do meu chapéu? Às suas ordens, meu bem!",
                "hat_shy" to "Para de olhar assim! Eu fico com vergonha... Pronto, já passou.",
                "hat_tip" to "Um chapéu chique pede um cumprimento chique! Como vai você?"
            ), listOf(
                "hat_shy" to "Hey, don't pull my hat! I'll hide under here!",
                "hat_tip" to "Do you like my hat? At your service, sweetie!",
                "hat_shy" to "Stop looking at me like that! You're making me shy... There, I'm fine.",
                "hat_tip" to "A fancy hat deserves a fancy greeting! How do you do?"
            ), listOf(
                "hat_shy" to "喂，别拉我的帽子！我要躲到下面去了！",
                "hat_tip" to "喜欢我的帽子吗？随时为你效劳，亲爱的！",
                "hat_shy" to "别那样看着我！我会害羞的……好啦，没事了。",
                "hat_tip" to "优雅的帽子，当然要配优雅的问候！你好吗？"
            )
        )
        Spot.HAT_BACK -> lang.of(
            listOf(
                "hat_hold" to "Ei, cuidado aí atrás! Quase que o vento leva o meu chapéu!",
                "hat_hold" to "Tira a mão daí! Esse chapéu é novinho, tá?",
                "hat_hold" to "Foi o vento ou foi você? Hunf... Eu tô de olho, viu?"
            ), listOf(
                "hat_hold" to "Hey, careful back there! The wind almost took my hat!",
                "hat_hold" to "Hands off! This hat is brand new, okay?",
                "hat_hold" to "Was that the wind or was it you? Hmph... I'm watching you!"
            ), listOf(
                "hat_hold" to "喂，后面的小心点！我的帽子差点被风吹走了！",
                "hat_hold" to "把手拿开！这顶帽子可是全新的，知道吗？",
                "hat_hold" to "刚才是风，还是你呀？哼……我可盯着你呢！"
            )
        )
        else -> emptyList()
    }
    fun fixed(lang: Lang): List<String> = listOf(Spot.HAT, Spot.HAT_BACK).flatMap { s -> touches(s, lang).map { it.second } }
}
