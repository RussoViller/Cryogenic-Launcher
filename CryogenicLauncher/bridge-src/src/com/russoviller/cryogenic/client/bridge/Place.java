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

package com.russoviller.cryogenic.client.bridge;

import com.russoviller.cryogenic.client.api.Ref;

/**
 * Where the player is, for the Discord status (config "place=1"): the menu, a world of their own or a server.
 *
 * <p>The Launcher used to guess it from the game log, but most versions write nothing there when someone leaves a server, and the
 * status went on showing it. The game itself always knows.</p>
 */
final class Place {
    static final Place INSTANCE = new Place();
    private static final int EVERY = 10;

    boolean on;
    private int ticks, failures;
    private String sent;

    private Place() {}

    /** The Launcher has just linked: it knows nothing yet. */
    void resend() {
        sent = null;
    }

    void onTick(Object minecraft, Object level) {
        if (!on || Bridge.link == null || !Bridge.link.linked || ++ticks % EVERY != 0) return;
        String now;
        try {
            now = level == null ? Link.line("W", "menu", "") : look(Ref.of(minecraft));
        } catch (Throwable t) {
            //sem isto, o Launcher volta a olhar o log
            if (++failures == 1) Bridge.log("Could not tell the server: " + t);
            if (failures >= 20) {
                on = false;
                Bridge.link.sendPlace(Link.line("W", "unknown", ""));
            }
            return;
        }
        if (now.equals(sent)) return;
        sent = now;
        Bridge.link.sendPlace(now);
    }

    private static String look(Ref minecraft) {
        if (minecraft.call("isLocalServer").asBoolean(false)) return Link.line("W", "single", "");
        Ref server = minecraft.call("getCurrentServer");
        if (!server.exists()) return Link.line("W", "private", "");
        if (server.call("isLan").asBoolean(false)) return Link.line("W", "lan", "");
        if (server.has("isRealm") && server.call("isRealm").asBoolean(false)) return Link.line("W", "private", "");
        String address = server.get("ip").asString();
        return Link.line("W", address == null || address.trim().isEmpty() ? "private" : "server", address);
    }
}
