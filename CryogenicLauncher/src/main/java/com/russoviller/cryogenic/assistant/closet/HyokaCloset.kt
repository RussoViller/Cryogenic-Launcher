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
import java.util.Locale

/** Em que parte dela a peça vai. */
enum class WearSlot(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    SKIN(R.string.cryo_closet_skins, R.drawable.ic_cryo_shirt),
    HEAD(R.string.cryo_closet_head, R.drawable.ic_cryo_hat),
    NECK(R.string.cryo_closet_neck, R.drawable.ic_cryo_necklace),
    HANDS(R.string.cryo_closet_hands, R.drawable.ic_cryo_glove),
    LEGS(R.string.cryo_closet_legs, R.drawable.ic_cryo_sock)
}

/**
 * Tudo que a Hyoka pode usar. [model] = o arquivo 3D dela no APK; null = a peça já está na coleção, mas o modelo ainda não veio.
 */
enum class HyokaItem(val id: String, val slot: WearSlot, @param:StringRes val title: Int, @param:DrawableRes val picture: Int?, val model: String?, val free: Boolean = false) {
    ORIGINAL("original", WearSlot.SKIN, R.string.cryo_closet_original, R.drawable.img_hyoka_skin_original, "companion/hyoka.glb", free = true),
    SUMMER("summer_2027", WearSlot.SKIN, R.string.cryo_closet_summer, R.drawable.img_hyoka_skin_summer, null),
    BEACH_HAT("beach_hat_2027", WearSlot.HEAD, R.string.cryo_closet_beach_hat, null, null);

    /** já dá para usar */
    val ready: Boolean get() = model != null
}

/** Um código da loja: o que ele dá e até quando pode ser resgatado, pela hora certa ([TrueTime]). */
enum class HyokaCode(val text: String, val gives: List<HyokaItem>, val until: Long) {
    /** até o fim do dia 1 de fevereiro de 2027, no horário de Brasília */
    SUMMER_2027("HYOKASUMMERVIBES2027", listOf(HyokaItem.SUMMER, HyokaItem.BEACH_HAT), 1_801_537_200_000L);

    companion object {
        /** O código que a pessoa escreveu, sem ligar para maiúsculas, espaços e traços. */
        fun find(typed: String): HyokaCode? {
            val clean = Normalizer.normalize(typed, Normalizer.Form.NFKC).uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }
            return entries.firstOrNull { it.text == clean }
        }
    }
}

/** No que deu um resgate. */
enum class Redeemed(@param:StringRes val says: Int) {
    WON(R.string.cryo_shop_won),
    MINE(R.string.cryo_shop_mine),
    WRONG(R.string.cryo_shop_wrong),
    LATE(R.string.cryo_shop_over),
    OFFLINE(R.string.cryo_shop_offline),
    COPY(R.string.cryo_shop_copy),
    FAILED(R.string.cryo_shop_failed)
}

/** O guarda-roupa da Hyoka: o que a pessoa tem e o que a Hyoka está usando. */
object HyokaCloset {
    private const val TAG = "HyokaCloset"
    private const val CODES = "codes"
    private var prefs: SharedPreferences? = null

    /** os códigos já resgatados neste celular, com o selo conferido */
    var redeemed by mutableStateOf<Set<HyokaCode>>(emptySet())
        private set

    private var worn by mutableStateOf<Map<WearSlot, HyokaItem>>(emptyMap())

    /** Lê o que está guardado. O cofre do Android pode demorar: fora da thread da tela. */
    suspend fun load(context: Context) = withContext(Dispatchers.IO) {
        val p = context.applicationContext.getSharedPreferences("hyoka_closet", Context.MODE_PRIVATE).also { prefs = it }
        val valid = p.getString(CODES, null).orEmpty().lines().mapNotNull { check(it) }.toSet()
        val wearing = WearSlot.entries.mapNotNull { slot -> HyokaItem.entries.firstOrNull { it.slot == slot && it.id == p.getString("wear_${slot.name}", null) }?.let { slot to it } }.toMap()
        redeemed = valid; worn = wearing
    }

    fun has(item: HyokaItem): Boolean = item.free || redeemed.any { item in it.gives }

    /** O que ela está usando em [slot] (uma peça que não é da pessoa, ou que ainda não tem modelo, não conta). */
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

    /** Resgata o código que a pessoa escreveu. Passou do prazo, não tem como: quem diz a hora são os servidores, e não o celular. */
    suspend fun redeem(context: Context, typed: String): Pair<Redeemed, HyokaCode?> {
        val code = HyokaCode.find(typed) ?: return Redeemed.WRONG to null
        if (prefs == null) load(context)
        if (code in redeemed) return Redeemed.MINE to code
        //uma cópia recompilada por outra pessoa não resgata nada
        if (!CryoIntegrity.isOfficial(context)) return Redeemed.COPY to code
        val now = TrueTime.ask() ?: return Redeemed.OFFLINE to code
        if (now >= code.until) return Redeemed.LATE to code
        val kept = withContext(Dispatchers.IO) { runCatching { keep(code, now) }.onFailure { Logger.error(TAG, "Code not saved", it) }.getOrDefault(false) }
        if (!kept) return Redeemed.FAILED to code
        redeemed = redeemed + code
        return Redeemed.WON to code
    }

    private fun receipt(code: HyokaCode, at: Long) = "1|${code.name}|$at"

    private fun keep(code: HyokaCode, at: Long): Boolean {
        val p = prefs ?: return false
        val line = receipt(code, at).let { "$it|${DeviceSeal.of(it)}" }
        val others = p.getString(CODES, null).orEmpty().lines().filter { it.isNotBlank() && it.split('|').getOrNull(1) != code.name }
        return p.edit().putString(CODES, (others + line).joinToString("\n")).commit() && check(line) == code
    }

    /** O código de uma linha guardada, se ela foi feita neste celular e dentro do prazo. */
    private fun check(line: String): HyokaCode? {
        val parts = line.split('|'); if (parts.size != 4) return null
        val code = HyokaCode.entries.firstOrNull { it.name == parts[1] } ?: return null
        val at = parts[2].toLongOrNull() ?: return null
        if (at >= code.until) return null
        return runCatching { code.takeIf { DeviceSeal.of(receipt(code, at)) == parts[3] } }.onFailure { Logger.warning(TAG, "Saved code not checked", it) }.getOrNull()
    }
}
