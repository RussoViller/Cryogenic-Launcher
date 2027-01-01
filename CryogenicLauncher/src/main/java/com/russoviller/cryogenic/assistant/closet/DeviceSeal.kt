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

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.Key
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.Mac

/**
 * O selo do que foi resgatado: uma conta feita dentro do cofre do Android, com uma chave que nasce nele e nunca sai. Mudar o arquivo à mão,
 * ou copiar o de outro celular, dá um selo que não bate.
 */
internal object DeviceSeal {
    private const val STORE = "AndroidKeyStore"
    private const val NAME = "hyoka_closet"

    /** trocado só nos testes, onde não existe o cofre */
    @Volatile var maker: (String) -> String = ::inVault

    fun of(text: String): String = maker(text)

    private fun inVault(text: String): String =
        Base64.encodeToString(Mac.getInstance("HmacSHA256").apply { init(key()) }.doFinal(text.toByteArray()), Base64.NO_WRAP)

    @Synchronized
    private fun key(): Key {
        KeyStore.getInstance(STORE).apply { load(null) }.getKey(NAME, null)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, STORE)
            .apply { init(KeyGenParameterSpec.Builder(NAME, KeyProperties.PURPOSE_SIGN).build()) }
            .generateKey()
    }
}
