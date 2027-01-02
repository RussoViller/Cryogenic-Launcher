/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package org.libsdl.app;

/**
 * Decide quando o teclado do jogo abre e quando fecha (Minecraft 26.3+, que usa o SDL). Aqui não tem nada do Android: quem mexe no
 * teclado de verdade é o {@link Port} ({@link SdlImeController}).
 *
 * O jogo fecha e abre de novo o campo de texto várias vezes no mesmo instante (ao abrir o chat, ao trocar para a busca do inventário), e o
 * Android avisa a visibilidade do teclado por vários caminhos, alguns atrasados. Por isso:
 * - um "fecha" do jogo só vale se ele não abrir outro campo logo em seguida;
 * - o que conta é se o teclado está mesmo na tela ({@link Port#visible}), e não o aviso que chegou;
 * - pedir o teclado uma vez nem sempre basta (o campo ainda está entrando na tela): pede de novo até ele aparecer;
 * - só é "o jogador fechou" quando ele já tinha aparecido e continua fechado um instante depois.
 */
final class ImeSession {
    /** Onde o jogo quer o campo de texto. */
    static final class Spot {
        final int inputType, x, y, w, h;
        Spot(int inputType, int x, int y, int w, int h) { this.inputType = inputType; this.x = x; this.y = y; this.w = w; this.h = h; }
    }

    interface Port {
        /** põe o campo na tela, com o foco (ou só atualiza ele, se já estiver lá) */
        void attach(Spot spot);
        /** pede o teclado para o campo */
        void raise();
        /** tira o campo e esconde o teclado */
        void close();
        /** o teclado está na tela agora */
        boolean visible();
        /** a janela do jogo está com o foco (sem ele, o teclado some sozinho e volta sozinho) */
        boolean focused();
        /** quem está digitando é um campo do próprio Launcher */
        boolean launcherIsTyping();
        /** abre ou fecha o canal de texto do jogo quando quem pediu o teclado foi o Launcher */
        boolean channel(boolean open);
        /** o teclado pode abrir sozinho quando o jogo abre um campo */
        boolean autoShow();
        boolean attached();
        /** conta para o SDL */
        void told(boolean shown);
        void later(long ms, Runnable task);
        long now();
    }

    /** o jogo fecha um campo e abre outro dentro disto: é a mesma coisa, o teclado nem pisca */
    static final long SWAP_MS = 140;
    /** o jogador fechou o teclado, e o jogo reabriu o campo dentro disto: ainda é a mesma vez, o teclado não volta */
    static final long SAME_TIME_MS = 700;
    /** quanto o teclado tem que ficar fechado para ter sido o jogador */
    static final long SURE_MS = 220;
    private static final long[] RETRY_MS = {70, 130, 250, 450, 700};
    /** pedido há menos que isto, ainda está abrindo */
    static final long OPENING_MS = 900;

    private final Port port;
    /** o jogo está com um campo de texto aberto */
    private volatile boolean active;
    /** o canal de texto foi aberto pelo Launcher */
    private volatile boolean forced;
    private boolean wanted;
    private boolean seen;
    private boolean dismissed;
    private boolean told;
    private boolean last;
    private long openedAt = -OPENING_MS;
    private long gameHideAt = -SAME_TIME_MS;
    private int opening;
    /** um "fecha" do jogo esperando para valer (0 = nenhum) */
    private int closing;
    private int closings;

    ImeSession(Port port) { this.port = port; }

    boolean isActive() { return active; }
    boolean isAccepted() { return active || forced; }
    /** O teclado está aberto, ou abrindo: é isto que o botão do teclado inverte. */
    boolean isOpen() { return port.visible() ? isAccepted() || wanted : wanted && !seen && port.now() - openedAt < OPENING_MS; }

    void reset() { active = false; forced = false; wanted = false; seen = false; dismissed = false; told = false; last = false; opening++; closing = 0; }

    /** O jogo abriu um campo. */
    void gameShow(Spot spot) {
        //com o campo já aberto, é o SDL "restaurando" o teclado porque a tela mudou de tamanho
        if (active) return;
        active = true;
        boolean swap = closing != 0; closing = 0;
        if (swap && wanted) { port.attach(spot); return; }
        if (dismissed && (swap || port.now() - gameHideAt < SAME_TIME_MS)) return;
        dismissed = false; forced = false;
        if (port.launcherIsTyping()) return;
        if (!port.autoShow()) { if (port.attached()) port.attach(spot); return; }
        open(spot);
    }

    /** O jogo fechou o campo. */
    void gameHide() {
        active = false; forced = false; gameHideAt = port.now();
        int mine = closing = ++closings;
        port.later(SWAP_MS, () -> { if (closing == mine) { closing = 0; if (!isAccepted()) closeNow(); } });
    }

    /** O botão do teclado (ou outro pedido do Launcher). */
    void launcherShow(Spot spot) {
        dismissed = false;
        if (isAccepted() && isOpen()) return;
        if (!isAccepted()) {
            if (!port.channel(true)) return;
            forced = true;
        }
        closing = 0;
        open(spot);
    }

    /** O jogador fechou, pelo botão ou pelo voltar: com o campo ainda aberto no jogo, ele só volta se pedirem. */
    void playerHide() {
        if (active) dismissed = true;
        letGo(); closing = 0;
        closeNow();
    }

    /** O Launcher não precisa mais do teclado. Se o campo é do jogo, quem decide é o jogo. */
    void release() { if (!active && forced) playerHide(); }

    private void letGo() { if (forced) { forced = false; port.channel(false); } }

    private void open(Spot spot) {
        wanted = true; seen = false; openedAt = port.now(); int mine = ++opening;
        port.attach(spot);
        if (port.visible()) { visibility(); return; }
        raise(mine, 0);
    }

    private void raise(int mine, int step) {
        if (mine != opening || !wanted) return;
        if (port.visible()) { visibility(); return; }
        if (!port.focused() && step > 0 && step < RETRY_MS.length) { port.later(RETRY_MS[step], () -> raise(mine, step + 1)); return; }
        port.raise();
        if (step < RETRY_MS.length) port.later(RETRY_MS[step], () -> raise(mine, step + 1));
    }

    private void closeNow() {
        wanted = false; seen = false; opening++; int mine = opening;
        port.close(); tell(false);
        //alguns teclados voltam sozinhos logo depois de escondidos
        port.later(300, () -> { if (mine == opening && !wanted && port.visible() && !port.launcherIsTyping()) port.close(); });
    }

    private void tell(boolean shown) { if (told != shown) { told = shown; port.told(shown); } }

    /** Chegou um aviso de que o teclado apareceu ou sumiu: confere o que é verdade. */
    void visibility() {
        boolean now = port.visible();
        if (port.launcherIsTyping()) { last = now; if (!now) tell(false); return; }
        boolean before = last; last = now;
        if (now) {
            if (closing != 0) return;
            //apareceu sem ninguém pedir, ou voltou depois que o jogador fechou
            if (!isAccepted() || (dismissed && !forced)) { if (port.attached()) port.later(0, () -> { if (!isAccepted() || (dismissed && !forced)) port.close(); }); return; }
            wanted = true; seen = true; tell(true);
        } else if (before || seen) {
            if (!wanted) { tell(false); return; }
            //ainda nem tinha aparecido: é o anterior indo embora
            if (!seen) return;
            int mine = opening;
            port.later(SURE_MS, () -> {
                if (mine != opening || !wanted || port.visible() || !port.focused() || closing != 0) return;
                if (active) dismissed = true;
                letGo(); closeNow();
            });
        }
    }
}
