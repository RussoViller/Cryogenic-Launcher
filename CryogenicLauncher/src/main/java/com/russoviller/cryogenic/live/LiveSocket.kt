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

package com.russoviller.cryogenic.live

import android.os.ParcelFileDescriptor
import com.pedro.rtmp.rtmp.RtmpClient
import com.russoviller.cryogenic.utils.logging.Logger
import java.net.Socket

/** A conexão por onde a live sai: o ritmo de envio e as medidas dela (ver [LivePace]). Nada daqui derruba a live: sem acesso, só não ajusta. */
internal class LiveSocket(private val rtmp: RtmpClient) {
    private var socket: Socket? = null
    private var copy: ParcelFileDescriptor? = null
    private var pacing = 0
    private val out = LongArray(3)

    /** A conexão de agora (a live refaz ela quando cai). */
    private fun descriptor(): Int {
        val now = runCatching { current() }.getOrNull()
        if (now !== socket) { close(); socket = now; copy = now?.takeIf { it.isConnected && !it.isClosed }?.let { s -> runCatching { ParcelFileDescriptor.fromSocket(s) }.getOrNull() }; if (copy == null) socket = null }
        return copy?.fd ?: -1
    }

    private fun current(): Socket? {
        val a = field(RtmpClient::class.java, "socket").get(rtmp) ?: return null
        val b = field(a.javaClass, "socket").get(a) ?: return null
        var c: Class<*>? = b.javaClass
        while (c != null && c.declaredFields.none { it.type == Socket::class.java }) c = c.superclass
        return c?.declaredFields?.first { it.type == Socket::class.java }?.apply { isAccessible = true }?.get(b) as? Socket
    }

    private fun field(c: Class<*>, name: String) = c.getDeclaredField(name).apply { isAccessible = true }

    @Synchronized fun read(): LiveNet? {
        if (!ready) return null
        val fd = descriptor(); if (fd < 0 || !LiveSocketJni.read(fd, out)) return null
        return LiveNet(out[0], out[1], out[2])
    }

    @Synchronized fun pace(bytesPerSecond: Int) {
        if (!ready) return
        val fd = descriptor(); if (fd < 0 || bytesPerSecond == pacing) return
        if (LiveSocketJni.pace(fd, bytesPerSecond, WAITING)) pacing = bytesPerSecond
    }

    /** Fecha a conexão à força: o envio preso nela falha, e a live conecta de novo. */
    @Synchronized fun cut() { val now = runCatching { current() }.getOrNull(); close(); runCatching { now?.close() } }

    /** A live parou: se a despedida com o servidor não acabar logo (sem internet), fecha mesmo assim. */
    @Synchronized fun cutLater() {
        val now = runCatching { current() }.getOrNull(); close()
        if (now != null) Thread({ runCatching { Thread.sleep(1_500L); now.close() } }, "CryoLiveCut").apply { isDaemon = true }.start()
    }

    @Synchronized fun close() { runCatching { copy?.close() }; copy = null; socket = null; pacing = 0 }

    companion object {
        /** quanto de live pode esperar dentro do sistema: o resto espera no Launcher, onde dá para ver a fila */
        private const val WAITING = 48 * 1024
        private val ready by lazy { runCatching { System.loadLibrary("cryo_live") }.onFailure { Logger.warning("LiveSocket", "No library", it) }.isSuccess }
    }
}

/** jni/live_socket.c */
internal object LiveSocketJni {
    external fun pace(fd: Int, bytesPerSecond: Int, waiting: Int): Boolean
    external fun read(fd: Int, out: LongArray): Boolean
}
