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

package com.russoviller.cryogenic.assistant.closet

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.legal.CryoIntegrity
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Base64
import java.util.Locale

/** Em que parte dela a peça vai. */
enum class WearSlot(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    SKIN(R.string.cryo_closet_skins, R.drawable.ic_cryo_shirt),
    HEAD(R.string.cryo_closet_head, R.drawable.ic_cryo_hat),
    NECK(R.string.cryo_closet_neck, R.drawable.ic_cryo_necklace),
    HANDS(R.string.cryo_closet_hands, R.drawable.ic_cryo_glove),
    LEGS(R.string.cryo_closet_legs, R.drawable.ic_cryo_sock)
}

/** Tudo que a Hyoka pode usar. As que não são [free] vêm de um evento, no pacote dele ([HyokaPacks]). [look] = o jeito dela com esta skin. */
enum class HyokaItem(val id: String, val slot: WearSlot, @param:StringRes val title: Int, @param:DrawableRes val picture: Int?, val look: HyokaLook? = null, val free: Boolean = false) {
    ORIGINAL("original", WearSlot.SKIN, R.string.cryo_closet_original, R.drawable.img_hyoka_skin_original, HyokaLook.ORIGINAL, free = true),
    SUMMER("summer_2027", WearSlot.SKIN, R.string.cryo_closet_summer, R.drawable.img_hyoka_skin_summer, HyokaLook.SUMMER),
    BEACH_HAT("beach_hat_2027", WearSlot.HEAD, R.string.cryo_closet_beach_hat, R.drawable.img_hyoka_beach_hat);

    /** o evento que dá esta peça (null = ela sempre foi da Hyoka) */
    val from: HyokaCode? get() = HyokaCode.entries.firstOrNull { this in it.gives }
    /** já está neste celular, e dá para usar */
    val ready: Boolean get() = free || from?.let { HyokaPacks.state(it) == HyokaPacks.State.Here } == true
}

/**
 * Um código da loja: o que ele dá e até quando pode ser resgatado, pela hora certa ([TrueTime]). O prazo de verdade é o do GitHub
 * ([HyokaEvents]); [until] é o que vale enquanto ele não responde. [proof] = a impressão digital da chave do evento; [pack] = o arquivo com o que ele dá.
 */
enum class HyokaCode(val id: String, val text: String, val gives: List<HyokaItem>, val until: Long, val proof: String, val pack: String) {
    /** dois dias depois do fim do verão (20 de março de 2027): até o fim do dia 22, no horário de Brasília */
    SUMMER_2027("summer_2027", "HYOKASUMMERVIBES2027", listOf(HyokaItem.SUMMER, HyokaItem.BEACH_HAT), 1_805_770_800_000L, "18b5bab62b405b7d52b0c3e33b46ff96c5c71e08b1d273ab5a2b5488836a50f9", "summer_2027_v1.pack");

    companion object {
        /** O que a pessoa escreveu, sem ligar para maiúsculas, espaços e traços. */
        fun clean(typed: String): String = Normalizer.normalize(typed, Normalizer.Form.NFKC).uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        fun find(typed: String): HyokaCode? = clean(typed).let { c -> entries.firstOrNull { it.text == c } }
    }
}

/** No que deu um resgate. */
enum class Redeemed(@param:StringRes val says: Int) {
    WON(R.string.cryo_shop_won),
    MINE(R.string.cryo_shop_mine),
    WRONG(R.string.cryo_shop_wrong),
    LATE(R.string.cryo_shop_over),
    OFFLINE(R.string.cryo_shop_offline),
    SILENT(R.string.cryo_shop_no_answer),
    COPY(R.string.cryo_shop_copy),
    FAILED(R.string.cryo_shop_failed)
}

/** O guarda-roupa da Hyoka: o que a pessoa tem e o que a Hyoka está usando. */
object HyokaCloset {
    private const val TAG = "HyokaCloset"
    private const val KEYS = "keys"
    private var prefs: SharedPreferences? = null

    /** as chaves dos eventos resgatados neste celular: sem a dele, a skin não abre */
    private val keys = java.util.concurrent.ConcurrentHashMap<HyokaCode, ByteArray>()

    /** os códigos já resgatados neste celular, com a chave conferida */
    var redeemed by mutableStateOf<Set<HyokaCode>>(emptySet())
        private set

    private var worn by mutableStateOf<Map<WearSlot, HyokaItem>>(emptyMap())

    /** Lê o que está guardado. O cofre do Android pode demorar: fora da thread da tela. */
    suspend fun load(context: Context) = withContext(Dispatchers.IO) {
        val p = context.applicationContext.getSharedPreferences("hyoka_closet", Context.MODE_PRIVATE).also { prefs = it }
        val valid = p.getString(KEYS, null).orEmpty().lines().mapNotNull { open(it) }.toMap()
        val wearing = WearSlot.entries.mapNotNull { slot -> HyokaItem.entries.firstOrNull { it.slot == slot && it.id == p.getString("wear_${slot.name}", null) }?.let { slot to it } }.toMap()
        keys.clear(); keys.putAll(valid)
        for (code in HyokaCode.entries) HyokaPacks.look(context, code)
        redeemed = valid.keys.toSet(); worn = wearing; loaded = true
        //resgatou e o pacote não está aqui (sem internet naquela hora, ou uma versão nova dele): baixa agora
        for (code in valid.keys) get(context, code)
    }

    /** já leu o que estava guardado */
    var loaded by mutableStateOf(false)
        private set

    /** Baixa o que o evento deu, se ainda não está neste celular. */
    fun get(context: Context, code: HyokaCode) { keys[code]?.let { HyokaPacks.fetch(context, code, it) } }

    /** O jeito dela agora, e se ela está de chapéu. */
    val look: HyokaLook get() = wearing(WearSlot.SKIN)?.look ?: HyokaLook.ORIGINAL
    val hat: Boolean get() = wearing(WearSlot.HEAD) == HyokaItem.BEACH_HAT

    /** O pacote aberto de que ela precisa para o que está usando agora (null = não precisa de nenhum, ou ele não abriu). */
    suspend fun openPack(context: Context): HyokaPack? {
        val code = listOfNotNull(wearing(WearSlot.SKIN), wearing(WearSlot.HEAD)).firstNotNullOfOrNull { it.from } ?: return null
        return HyokaPacks.open(context.applicationContext, code, keys[code] ?: return null)
    }

    fun has(item: HyokaItem): Boolean = item.free || redeemed.any { item in it.gives }

    /** O que ela está usando em [slot] (uma peça que não é da pessoa, ou que ainda não foi baixada, não conta). */
    fun wearing(slot: WearSlot): HyokaItem? = worn[slot]?.takeIf { it.ready && has(it) } ?: HyokaItem.ORIGINAL.takeIf { slot == WearSlot.SKIN }

    fun wear(item: HyokaItem) {
        if (!item.ready || !has(item)) return
        worn = worn + (item.slot to item)
        prefs?.edit()?.putString("wear_${item.slot.name}", item.id)?.apply()
    }

    fun takeOff(slot: WearSlot) {
        worn = worn - slot
        prefs?.edit()?.remove("wear_${slot.name}")?.apply()
    }

    /**
     * Resgata o código que a pessoa escreveu. Passou do prazo, não tem como: quem diz a hora são os servidores, e não o celular; e a chave
     * que abre a skin já não está mais no GitHub.
     */
    suspend fun redeem(context: Context, typed: String): Pair<Redeemed, HyokaCode?> {
        val code = HyokaCode.find(typed) ?: return Redeemed.WRONG to null
        if (prefs == null) load(context)
        if (code in redeemed) return Redeemed.MINE to code
        //uma cópia recompilada por outra pessoa não resgata nada
        if (!CryoIntegrity.isOfficial(context)) return Redeemed.COPY to code
        val now = TrueTime.ask() ?: return Redeemed.OFFLINE to code
        HyokaEvents.refresh()
        if (now >= HyokaEvents.ends(code) || HyokaEvents.closed(code)) return Redeemed.LATE to code
        val key = when (val ticket = HyokaEvents.ticket(code, HyokaCode.clean(typed))) {
            is HyokaEvents.Ticket.Key -> ticket.key
            HyokaEvents.Ticket.Erased -> return Redeemed.LATE to code
            HyokaEvents.Ticket.Wrong -> return Redeemed.WRONG to code
            HyokaEvents.Ticket.NoAnswer -> return Redeemed.SILENT to code
        }
        val kept = withContext(Dispatchers.IO) { runCatching { keep(code, key) }.onFailure { Logger.error(TAG, "Code not saved", it) }.getOrDefault(false) }
        if (!kept) return Redeemed.FAILED to code
        keys[code] = key
        redeemed = redeemed + code
        get(context, code)
        return Redeemed.WON to code
    }

    private fun keep(code: HyokaCode, key: ByteArray): Boolean {
        val p = prefs ?: return false
        val line = code.id + "|" + Base64.getEncoder().encodeToString(DeviceSeal.vault.close(key, code.id))
        val others = p.getString(KEYS, null).orEmpty().lines().filter { it.isNotBlank() && it.substringBefore('|') != code.id }
        return p.edit().putString(KEYS, (others + line).joinToString("\n")).commit() && open(line)?.first == code
    }

    /** O código e a chave de uma linha guardada, se ela foi feita neste celular. */
    private fun open(line: String): Pair<HyokaCode, ByteArray>? {
        val code = HyokaCode.entries.firstOrNull { it.id == line.substringBefore('|') } ?: return null
        return runCatching { DeviceSeal.vault.open(Base64.getDecoder().decode(line.substringAfter('|')), code.id) }
            .onFailure { Logger.warning(TAG, "Saved key not opened", it) }.getOrNull()?.takeIf { HyokaEvents.genuine(code, it) }?.let { code to it }
    }
}
