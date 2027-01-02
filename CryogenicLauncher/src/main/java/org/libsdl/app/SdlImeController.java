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

import static android.text.InputType.TYPE_CLASS_TEXT;
import static android.text.InputType.TYPE_TEXT_VARIATION_NORMAL;

import android.content.Context;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;

import com.russoviller.cryogenic.game.sdl.SdlBridge;
import com.russoviller.cryogenic.ui.control.input.TouchCharInput;
import com.russoviller.cryogenic.ui.control.input.TypedText;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * O teclado do jogo no caminho do SDL: um campo invisível ({@link SDLDummyEdit}) em cima da tela do jogo, que recebe o que é digitado.
 * Quem decide quando ele abre e fecha é o {@link ImeSession}; aqui fica só a parte do Android. Tudo roda na thread da tela, na ordem em
 * que os pedidos chegaram: o jogo pede de outra thread, e um "abre" que passava na frente de um "fecha" deixava o teclado fechado.
 */
final class SdlImeController {
    enum Source { GAME, LAUNCHER, BACK }

    private static final String TAG = "SDLImeController";
    private static final int HEIGHT_PADDING = 15;

    private static SDLDummyEdit mEdit;

    private SdlImeController() {
    }

    private static final ImeSession session = new ImeSession(new ImeSession.Port() {
        @Override public void attach(ImeSession.Spot spot) { attachEdit(spot); }
        @Override public void raise() { raiseKeyboard(); }
        @Override public void close() { closeKeyboard(); }
        @Override public boolean visible() { return keyboardOnScreen(); }
        @Override public boolean focused() { ViewGroup layout = SDLActivity.mLayout; return layout != null && layout.hasWindowFocus(); }
        @Override public boolean launcherIsTyping() { return SdlImeController.launcherIsTyping(); }
        @Override public boolean channel(boolean open) { return SdlBridge.setNativeTextInputActive(open); }
        @Override public boolean autoShow() { return SdlBridge.getSdlImeAutoShowEnabled(); }
        @Override public boolean attached() { return mEdit != null; }
        @Override public void told(boolean shown) {
            Log.i(TAG, "IME: " + (shown ? "shown" : "hidden"));
            if (shown) SDLActivity.onNativeScreenKeyboardShown(); else SDLActivity.onNativeScreenKeyboardHidden();
        }
        @Override public void later(long ms, Runnable task) { SDLActivity.commandHandler.postDelayed(task, ms); }
        @Override public long now() { return SystemClock.uptimeMillis(); }
    });

    static boolean isTextInputActive() {
        return session.isActive();
    }

    /** 文本输入通道是否可接收输入（含启动器代开的通道） */
    static boolean isInputAccepted() {
        return session.isAccepted();
    }

    static boolean isEditAvailable() {
        return mEdit != null;
    }

    /** O teclado do jogo está na tela, ou abrindo. */
    static boolean isKeyboardOpen() {
        return session.isOpen();
    }

    private static InputMethodManager imm() {
        Context context = SDLActivity.getContext();
        return context == null ? null : (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
    }

    static boolean ownsKeyboard() {
        InputMethodManager imm = mEdit == null ? null : imm();
        return imm != null && imm.isActive(mEdit);
    }

    /**
     * Um campo do próprio Launcher está com o teclado. Antes, qualquer teclado que aparecesse depois de o jogador fechar o do jogo
     * era tomado por "voltou sozinho" e fechado na hora: era por isso que ele abria e fechava nas buscas e nos textos do Launcher.
     */
    private static boolean launcherIsTyping() {
        return TypedText.launcherIsTyping(SDLActivity.getContext());
    }

    static void forgetTyped() {
        post(() -> {
            InputMethodManager imm = mEdit == null ? null : imm();
            if (imm != null && imm.isActive(mEdit)) imm.restartInput(mEdit);
        });
    }

    static void reset() {
        post(() -> { removeEdit(); session.reset(); });
    }

    static void requestShow(Source source) {
        requestShow(source, TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_NORMAL, -1, -1, -1, -1);
    }

    static boolean requestShow(Source source, int inputType, int x, int y, int w, int h) {
        Log.i(TAG, "IME: show requested by " + source);
        ImeSession.Spot spot = new ImeSession.Spot(inputType, x, y, w, h);
        return post(() -> { if (source == Source.GAME) session.gameShow(spot); else session.launcherShow(spot); });
    }

    static void requestHide(Source source) {
        Log.i(TAG, "IME: hide requested by " + source);
        post(() -> { if (source == Source.GAME) session.gameHide(); else session.playerHide(); });
    }

    /** A barra de texto do Launcher saiu da tela: o teclado só fecha se era ela que precisava dele. */
    static void release() {
        post(session::release);
    }

    /** O Android avisou que o teclado apareceu ou sumiu. Os avisos chegam de várias Views e nem sempre na ordem: vale o que está na tela. */
    static void notifyVisibilityChanged() {
        if (!SdlBridge.getSdlEnabled()) return;
        post(session::visibility);
    }

    private static boolean post(Runnable task) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            task.run();
            return true;
        }
        return SDLActivity.commandHandler.post(task);
    }

    private static boolean keyboardOnScreen() {
        ViewGroup layout = SDLActivity.mLayout;
        WindowInsetsCompat insets = layout == null ? null : ViewCompat.getRootWindowInsets(layout);
        return insets != null && insets.isVisible(WindowInsetsCompat.Type.ime());
    }

    private static void attachEdit(ImeSession.Spot spot) {
        if (SDLActivity.mLayout == null) {
            Log.w(TAG, "IME: no layout available");
            return;
        }
        TouchCharInput.disableActiveInput();
        boolean there = mEdit != null;
        if (mEdit == null) {
            mEdit = new SDLDummyEdit(SDLActivity.getContext());
            SDLActivity.mLayout.addView(mEdit, makeParams(spot.x, spot.y, spot.w, spot.h));
        } else if (spot.x >= 0 && spot.w > 0) {
            // 仅显式提供区域时更新位置，避免启动器请求覆盖游戏设置的输入框
            mEdit.setLayoutParams(makeParams(spot.x, spot.y, spot.w, spot.h));
        }
        mEdit.setInputType(spot.inputType);
        mEdit.setFocusable(true);
        mEdit.setFocusableInTouchMode(true);
        mEdit.setVisibility(View.VISIBLE);
        if (!mEdit.hasFocus()) mEdit.requestFocus();
        if (there) {
            //outro campo do jogo com o mesmo editor: a palavra do campo anterior não vale aqui
            SDLInputConnection.forgetLastTyped();
            forgetTyped();
        }
        SdlBridge.requestComposeFocus();
    }

    private static void raiseKeyboard() {
        InputMethodManager imm = mEdit == null ? null : imm();
        if (imm == null) return;
        if (!mEdit.hasFocus()) mEdit.requestFocus();
        imm.showSoftInput(mEdit, 0);
    }

    private static FrameLayout.LayoutParams makeParams(int x, int y, int w, int h) {
        if (x < 0 || w <= 0) {
            x = 0;
            y = 0;
            w = 1;
            h = 1;
        }
        if (h + HEIGHT_PADDING <= 0) {
            h = 1 - HEIGHT_PADDING;
        }
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(w, h + HEIGHT_PADDING);
        params.leftMargin = x;
        params.topMargin = y;
        return params;
    }

    private static void removeEdit() {
        if (mEdit == null) return;
        ViewParent parent = mEdit.getParent();
        if (parent instanceof ViewGroup) ((ViewGroup) parent).removeView(mEdit);
        mEdit = null;
    }

    private static void closeKeyboard() {
        if (launcherIsTyping()) {
            //o teclado aberto é de um campo do Launcher: sai só o editor do jogo, sem fechar nem tirar o foco dele
            removeEdit();
            return;
        }
        InputMethodManager imm = imm();
        if (imm != null && mEdit != null && mEdit.getWindowToken() != null) imm.hideSoftInputFromWindow(mEdit.getWindowToken(), 0);
        removeEdit();
        ViewGroup layout = SDLActivity.mLayout;
        //窗口级兜底：顽固 IME 无视移除强行回弹时按回
        if (imm != null && layout != null && layout.getWindowToken() != null) imm.hideSoftInputFromWindow(layout.getWindowToken(), 0);
        SdlBridge.requestComposeFocus();
    }
}
