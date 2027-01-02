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
import java.security.Key
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/**
 * Guarda o que foi resgatado dentro de uma caixa que só este celular abre: a chave dela nasce no cofre do Android e nunca sai dele.
 * Mudar o arquivo à mão, ou copiar o de outro celular, dá uma caixa que não abre.
 */
internal object DeviceSeal {
    interface Vault {
        fun close(what: ByteArray, about: String): ByteArray
        /** dá erro se a caixa não foi feita neste celular, ou não é de [about] */
        fun open(box: ByteArray, about: String): ByteArray
    }

    /** trocado só nos testes, onde não existe o cofre */
    @Volatile var vault: Vault = Android

    private object Android : Vault {
        private const val STORE = "AndroidKeyStore"
        private const val NAME = "hyoka_closet_2"
        private const val IV = 12

        override fun close(what: ByteArray, about: String): ByteArray {
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()); updateAAD(about.toByteArray()) }
            return c.iv + c.doFinal(what)
        }

        override fun open(box: ByteArray, about: String): ByteArray =
            Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, box, 0, IV)); updateAAD(about.toByteArray()) }.doFinal(box, IV, box.size - IV)

        @Synchronized
        private fun key(): Key {
            KeyStore.getInstance(STORE).apply { load(null) }.getKey(NAME, null)?.let { return it }
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply {
                init(
                    KeyGenParameterSpec.Builder(NAME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build()
                )
            }.generateKey()
        }
    }
}
