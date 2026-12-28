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

import com.russoviller.cryogenic.client.api.At;
import com.russoviller.cryogenic.client.api.CryoCallback;
import com.russoviller.cryogenic.client.api.CryoHookCallback;
import com.russoviller.cryogenic.client.api.Ref;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The launcher icon at the left of the nick of everyone who plays with Cryogenic Launcher (config "nick=1"), above the head and in
 * the list of players (Tab).
 *
 * <p>There is no server of ours: the game already tells the server which parts of the skin to show (one byte, 7 bits in use) and
 * the server repeats that byte to every player nearby. The free bit says "Cryogenic". The game itself ignores it, so nobody else
 * sees anything different.</p>
 *
 * <p>White icon = phone, blue icon = PC (config "device=pc"). Three signs tell them apart: the end of the chat session id;
 * "cryoDevice" in the skin of who hosts the room; and the cape bit of that same byte, which means nothing for who has no cape: off
 * on the PC, on on the phone.</p>
 *
 * <p>The server only repeats the byte of who is near. In the list, who was near once keeps the icon until leaving the server, and
 * who has a chat session (a Microsoft account, on a server that keeps them) has it from the start.</p>
 *
 * <p>Who has no mark of ours may be playing with Pojarush: then the icon is the one of that launcher (see {@link Pojarush}).</p>
 *
 * <p>The icon is a letter of a small font of ours, added to the game as one more resource pack in memory. So the game draws it with
 * the nick: same distance, same walls in front, same shaders.</p>
 */
final class NickIcon {
    static final NickIcon INSTANCE = new NickIcon();

    /** The bit of the skin parts that the game does not use. */
    static final int MARK = 0x80;
    /** The cape bit of the same byte. */
    static final int CAPE = 0x01;
    private static final int NONE = 0, PHONE = 1, PC = 2, POJARUSH = 3;
    private static final String[] LETTERS = {null, "\ue0c7", "\ue0c8", "\ue0c9"};
    /** The same icons with the height of a line of the list. */
    private static final String[] LIST_LETTERS = {null, "\ue0ca", "\ue0cb", "\ue0cc"};
    private static final String FONT = "cryogenic:icon";
    private static final String[] FILES = {"assets/cryogenic/font/icon.json", "assets/cryogenic/textures/font/icon.png", "assets/cryogenic/textures/font/icon_pc.png",
        "assets/cryogenic/textures/font/icon_pojarush.png"};
    private static final long REMEMBER_MS = 1000L;
    /** The end of the chat session id of who plays on the PC (16 bits) and on the phone (32). */
    private static final long SESSION_PC = 0xC0DEL, SESSION_PC_BITS = 0xFFFFL, SESSION_PHONE = 0xC7E0C0DFL, SESSION_PHONE_BITS = 0xFFFFFFFFL;
    private static final String SKIN_CAPE = "\"CAPE\"", SKIN_PC = "\"cryoDevice\":\"pc\"";
    /** When to look for the player's own cape after entering a world, in ticks, and how many times. */
    private static final int CAPE_FIRST = 100, CAPE_EVERY = 100, CAPE_LOOKS = 6;
    /** How often to go through the list of players, in ticks. */
    private static final int LIST_EVERY = 10;

    /** Someone in the list. The game makes another entry when they come back, so nothing here outlives the visit. */
    private static final class Listed {
        UUID uuid;
        String name;
        /** The device that the byte told when they were near. */
        int marked;
        boolean skinRead, skinPc, expected;
        int device, changes;
        long looked;
    }

    /** Also show the player's own nick in third person. */
    boolean own;
    /** This is the PC version. */
    boolean pc;
    /** The player's cape comes from the Launcher and only exists on this device: for the others there is no cape. */
    boolean localCape;
    /** The account may have a cape of its own. */
    boolean capePossible = true;
    File dir;
    /** The font is in the game: without it the letter would be an empty box. */
    private volatile boolean fontReady;
    //o tamanho é uma constante: este objeto nasce antes de LETTERS existir
    private final Object[] icons = new Object[POJARUSH + 1], listIcons = new Object[POJARUSH + 1];
    private Object last;
    /** null = not known yet */
    private volatile Boolean hasCape;
    /** The parts the player chose to show, before our bits. */
    private volatile int chosen = 0x7F;
    private int worldTicks;
    private final Map<Object, long[]> known = new WeakHashMap<Object, long[]>();
    private final Map<Object, Listed> list = new WeakHashMap<Object, Listed>();
    private boolean listTrouble;

    private NickIcon() {}

    void install() {
        hook("net.minecraft.server.packs.repository.PackRepository", "openAllSelected", At.RETURN, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) { addFont(ci); }
        });
        //quem usa o Launcher avisa: ClientInformation (1.20.2+) ou direto no pacote (antes)
        hook("net.minecraft.client.Options", "buildPlayerInformation", At.RETURN, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                Object marked = marked(ci.getReturnValue());
                if (marked != null) ci.setReturnValue(marked);
            }
        });
        hook("net.minecraft.network.protocol.game.ServerboundClientInformationPacket", "<init>", At.HEAD, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                if (ci.args().length >= 6 && ci.arg(0) instanceof String && ci.arg(4) instanceof Integer) ci.setArg(4, mark((Integer) ci.arg(4)));
            }
        });
        hook("net.minecraft.network.chat.LocalChatSession", "create", At.RETURN, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                Object marked = markedSession(ci.getReturnValue());
                if (marked != null) ci.setReturnValue(marked);
            }
        });
        //o nick em cima da cabeça: 1.21.2+ pergunta o texto antes; até a 1.21.1 ele vem pronto para desenhar
        hook("net.minecraft.client.renderer.entity.EntityRenderer", "getNameTag", At.RETURN, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                Object name = decorated(ci.arg(0), ci.getReturnValue());
                if (name != null) ci.setReturnValue(name);
            }
        });
        hook("net.minecraft.client.renderer.entity.player.PlayerRenderer", "renderNameTag", At.HEAD, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                Object name = decorated(ci.arg(0), ci.arg(1));
                if (name == null) return;
                try { ci.setArg(1, name); } catch (IllegalArgumentException otherMod) { /* um texto próprio de outro mod: fica como ele quis */ }
            }
        });
        //a lista de jogadores (Tab)
        hook("net.minecraft.client.gui.components.PlayerTabOverlay", "getNameForDisplay", At.RETURN, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                Object name = inList(ci.arg(0), ci.getReturnValue());
                if (name != null) ci.setReturnValue(name);
            }
        });
        if (own) hook("net.minecraft.client.renderer.entity.LivingEntityRenderer", "shouldShowName", At.RETURN, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                if (!Boolean.TRUE.equals(ci.getReturnValue()) && ownNickVisible(ci.arg(0))) ci.setReturnValue(Boolean.TRUE);
            }
        });
    }

    private static void hook(String type, String method, At at, CryoHookCallback cb) {
        Bridge.addHook("bridge", type, method, null, at, cb);
    }

    private static Ref type(String name) {
        return RuntimeImpl.INSTANCE.type(name);
    }

    private static boolean has(String name) {
        return RuntimeImpl.INSTANCE.findClass(name) != null;
    }

    private static Ref minecraft() {
        return RefImpl.ofType(Bridge.minecraftClass != null ? Bridge.minecraftClass : RuntimeImpl.INSTANCE.findClass("net.minecraft.client.Minecraft")).call("getInstance");
    }

    // ------------------------------------------------------------------ a fonte com o ícone

    private void addFont(CryoCallback ci) {
        Object now = ci.getReturnValue();
        if (!(now instanceof List)) return;
        try {
            unpack();
            List<Object> packs = new ArrayList<Object>((List<?>) now);
            packs.add(pack());
            ci.setReturnValue(packs);
            Arrays.fill(icons, null);
            Arrays.fill(listIcons, null);
            fontReady = true;
        } catch (Throwable t) {
            fontReady = false;
            Bridge.log("Nick icon not available on this version: " + t);
        }
    }

    private Object pack() {
        if (has("net.minecraft.server.packs.PackLocationInfo")) {
            Ref info = type("net.minecraft.server.packs.PackLocationInfo").create("cryogenic_nick", text("Cryogenic Launcher").raw(),
                type("net.minecraft.server.packs.repository.PackSource").get("BUILT_IN").raw(), Optional.empty());
            return type("net.minecraft.server.packs.PathPackResources").create(info, dir.toPath()).raw();
        }
        if (has("net.minecraft.server.packs.PathPackResources")) return type("net.minecraft.server.packs.PathPackResources").create("cryogenic_nick", dir.toPath(), true).raw();
        return type("net.minecraft.server.packs.FolderPackResources").create(dir).raw();
    }

    private void unpack() throws Exception {
        for (String name : FILES) {
            InputStream in = NickIcon.class.getResourceAsStream("/cryogenic-nick/" + name);
            if (in == null) throw new IllegalStateException(name + " missing");
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            try {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) data.write(buf, 0, n);
            } finally {
                in.close();
            }
            File f = new File(dir, name);
            if (f.length() == data.size() && f.lastModified() > 0L && f.lastModified() >= jarTime()) continue;
            f.getParentFile().mkdirs();
            FileOutputStream out = new FileOutputStream(f);
            try { data.writeTo(out); } finally { out.close(); }
        }
    }

    private static long jarTime() {
        try {
            return new File(NickIcon.class.getProtectionDomain().getCodeSource().getLocation().toURI()).lastModified();
        } catch (Throwable t) {
            return Long.MAX_VALUE;
        }
    }

    // ------------------------------------------------------------------ o texto

    private static Ref text(String s) {
        if (has("net.minecraft.network.chat.TextComponent")) return type("net.minecraft.network.chat.TextComponent").create(s);
        return type("net.minecraft.network.chat.Component").call("literal", s);
    }

    private Object icon(int device, boolean inList) {
        Object[] ready = inList ? listIcons : icons;
        if (ready[device] == null) {
            boolean identifier = has("net.minecraft.resources.Identifier");
            Ref id = type(identifier ? "net.minecraft.resources.Identifier" : "net.minecraft.resources.ResourceLocation").call("tryParse", FONT);
            Ref font = has("net.minecraft.network.chat.FontDescription$Resource") ? type("net.minecraft.network.chat.FontDescription$Resource").create(id) : id;
            Ref style = type("net.minecraft.network.chat.Style").get("EMPTY").call("withFont", font);
            //a lista desenha com sombra, que suja o ícone (dá para tirar da 1.21.4 em diante)
            if (inList && style.has("withShadowColor")) style = style.call("withShadowColor", 0);
            ready[device] = text((inList ? LIST_LETTERS : LETTERS)[device]).call("setStyle", style).raw();
        }
        return ready[device];
    }

    /** The nick with the icon in front, or null to leave it as it is. */
    private Object decorated(Object entity, Object name) {
        //o jogo tem duas entradas para o mesmo desenho (a de tipo genérico chama a outra)
        if (!fontReady || entity == null || name == null || name == last) return null;
        int device = device(entity);
        if (device == NONE) return null;
        last = text("").call("append", icon(device, false)).call("append", name).raw();
        return last;
    }

    /** The same for a name in the list of players. */
    private Object inList(Object info, Object name) {
        if (!fontReady || info == null || name == null) return null;
        int device = NONE;
        try { device = device(info, listed(info)); } catch (Throwable t) { listTrouble(t); }
        return device == NONE ? null : text("").call("append", icon(device, true)).call("append", name).raw();
    }

    private void listTrouble(Throwable t) {
        if (!listTrouble) Bridge.log("Nick icon: could not read the list of players: " + t);
        listTrouble = true;
    }

    // ------------------------------------------------------------------ quem usa o Launcher

    /** {@link #NONE}, {@link #PHONE}, {@link #PC} or {@link #POJARUSH}. */
    private int device(Object entity) {
        long now = System.currentTimeMillis();
        int changes = Pojarush.INSTANCE.changes;
        synchronized (known) {
            long[] k = known.get(entity);
            if (k != null && now - k[0] < REMEMBER_MS && k[2] == changes) return (int) k[1];
        }
        int device = NONE;
        try { device = look(entity); } catch (Throwable t) { if (known.isEmpty()) Bridge.log("Nick icon: could not read a player: " + t); }
        synchronized (known) { known.put(entity, new long[]{now, device, changes}); }
        return device;
    }

    private int look(Object entity) {
        Ref e = Ref.of(entity);
        if (!e.is("net.minecraft.world.entity.player.Player")) return NONE;
        Ref minecraft = minecraft();
        if (entity == minecraft.get("player").raw()) return pc ? PC : PHONE;
        int parts = e.call("getEntityData").call("get", e.get("DATA_PLAYER_MODE_CUSTOMISATION").raw()).asInt(0);
        //os NPCs dos servidores costumam vir com todos os bits ligados: eles não são jogadores da lista
        Object uuid = e.call("getUUID").raw();
        if (npc(uuid)) return NONE;
        Ref info = minecraft.call("getConnection").call("getPlayerInfo", uuid);
        if (!info.exists()) return NONE;
        Listed l = listed(info.raw());
        if ((parts & MARK) != 0) {
            int told = session(info);
            String skin = told == NONE ? skin(info) : "";
            l.marked = told != NONE ? told : skin.contains(SKIN_PC) ? PC : deviceOf(parts, skin.contains(SKIN_CAPE));
        }
        return device(info.raw(), l);
    }

    private static boolean npc(Object uuid) {
        return uuid instanceof UUID && ((UUID) uuid).version() == 2;
    }

    private Listed listed(Object info) {
        synchronized (list) {
            Listed l = list.get(info);
            if (l != null) return l;
            l = new Listed();
            Ref profile = Ref.of(info).call("getProfile");
            l.name = profile.call(profile.has("getName") ? "getName" : "name").asString();
            Object id = profile.call(profile.has("getId") ? "getId" : "id").raw();
            l.uuid = id instanceof UUID ? (UUID) id : null;
            list.put(info, l);
            return l;
        }
    }

    /** The device of someone in the list, near or far. */
    private int device(Object info, Listed l) {
        if (l.marked != NONE) return l.marked;
        long now = System.currentTimeMillis();
        int changes = Pojarush.INSTANCE.changes;
        if (now - l.looked < REMEMBER_MS && l.changes == changes) return l.device;
        l.device = lookInList(Ref.of(info), l);
        l.changes = changes;
        l.looked = now;
        return l.device;
    }

    private int lookInList(Ref info, Listed l) {
        if (l.uuid == null || npc(l.uuid)) return NONE;
        if (l.uuid.equals(minecraft().get("player").call("getUUID").raw())) return pc ? PC : PHONE;
        int told = session(info);
        if (told != NONE) return told;
        if (!l.skinRead) {
            l.skinPc = skin(info).contains(SKIN_PC);
            l.skinRead = true;
        }
        if (l.skinPc) return PC;
        return Pojarush.INSTANCE.plays(l.name, l.uuid.toString()) ? POJARUSH : NONE;
    }

    /**
     * Goes through everyone in the server: keeps the device of who is near, for the list, and has the others looked up on Pojarush
     * before their nick shows.
     */
    private void lookAround() {
        try {
            Ref minecraft = minecraft();
            Object near = minecraft.get("level").call("players").raw(), all = minecraft.call("getConnection").call("getOnlinePlayers").raw();
            if (near instanceof Iterable) for (Object player : (Iterable<?>) near) device(player);
            if (!(all instanceof Iterable)) return;
            Object me = minecraft.get("player").call("getUUID").raw();
            for (Object info : (Iterable<?>) all) {
                Listed l = listed(info);
                if (l.marked != NONE || l.uuid == null || npc(l.uuid) || l.uuid.equals(me) || session(Ref.of(info)) != NONE) continue;
                Pojarush.INSTANCE.expect(l.name, l.uuid.toString(), !l.expected);
                l.expected = true;
            }
        } catch (Throwable t) {
            listTrouble(t);
        }
    }

    /** What the byte alone says. Who has a cape may simply have turned it off, so there it says nothing about the device. */
    static int deviceOf(int parts, boolean cape) {
        if ((parts & MARK) == 0) return NONE;
        return (parts & CAPE) == 0 && !cape ? PC : PHONE;
    }

    /** The parts to send: with our bit and, for who has no cape, with the cape bit saying where the game is running. */
    private int mark(int parts) {
        chosen = parts;
        Boolean cape = hasCape;
        return marked(parts, cape != null ? cape : capePossible, pc);
    }

    static int marked(int parts, boolean cape, boolean pc) {
        if (!cape) parts = pc ? parts & ~CAPE : parts | CAPE;
        return parts | MARK;
    }

    /** What the chat session of someone in the list says. */
    private static int session(Ref info) {
        try {
            if (!info.has("getChatSession")) return NONE;
            Ref session = info.call("getChatSession");
            Object id = session.exists() ? session.call("sessionId").raw() : null;
            return id instanceof UUID ? deviceOf((UUID) id) : NONE;
        } catch (Throwable t) {
            return NONE;
        }
    }

    static int deviceOf(UUID session) {
        long end = session.getLeastSignificantBits();
        return (end & SESSION_PC_BITS) == SESSION_PC ? PC : (end & SESSION_PHONE_BITS) == SESSION_PHONE ? PHONE : NONE;
    }

    static UUID marked(UUID session, boolean pc) {
        long end = session.getLeastSignificantBits();
        return new UUID(session.getMostSignificantBits(), pc ? end & ~SESSION_PC_BITS | SESSION_PC : end & ~SESSION_PHONE_BITS | SESSION_PHONE);
    }

    /** LocalChatSession is a record (id, keys): the same keys, with an id that ends in our mark. */
    private Object markedSession(Object session) {
        if (session == null) return null;
        try {
            Ref r = Ref.of(session);
            Object id = r.call("sessionId").raw();
            if (!(id instanceof UUID)) return null;
            return RefImpl.ofType(session.getClass()).create(marked((UUID) id, pc), r.call("keyPair").raw()).raw();
        } catch (Throwable t) {
            Bridge.log("Nick icon: chat session left as it is: " + t);
            return null;
        }
    }

    /**
     * A few looks after entering a world: does the account have a cape that the others can see? The answer changes what the cape bit
     * may say, so the parts are sent again when it does.
     */
    void onTick(Object player) {
        if (player == null) {
            worldTicks = 0;
            return;
        }
        if (worldTicks % LIST_EVERY == 0) lookAround();
        int t = ++worldTicks - CAPE_FIRST;
        if (t < 0 || t % CAPE_EVERY != 0 || t / CAPE_EVERY >= CAPE_LOOKS) return;
        try {
            Ref minecraft = minecraft();
            Ref info = minecraft.call("getConnection").call("getPlayerInfo", Ref.of(player).call("getUUID").raw());
            boolean cape = info.exists() && skin(info).contains(SKIN_CAPE) || !localCape && drawnCape(Ref.of(player));
            //a textura pode demorar a chegar: "não tem capa" só vale depois de olhar mais de uma vez
            boolean sure = cape || hasCape == null && !capePossible || t / CAPE_EVERY >= (hasCape == null ? 2 : 5);
            if (!sure || hasCape != null && hasCape == cape) return;
            int before = mark(chosen);
            hasCape = cape;
            if (mark(chosen) != before) minecraft.get("options").call("broadcastOptions");
        } catch (Throwable e) {
            worldTicks = Integer.MAX_VALUE / 2;
            Bridge.log("Nick icon: could not look for the cape: " + e);
        }
    }

    /** The skin data of a player in the list, as text ("" = none). */
    private static String skin(Ref info) {
        Ref profile = info.call("getProfile");
        Object all = profile.call(profile.has("getProperties") ? "getProperties" : "properties").call("get", "textures").raw();
        if (!(all instanceof Iterable)) return "";
        for (Object one : (Iterable<?>) all) {
            Ref property = Ref.of(one);
            String value = property.call(property.has("getValue") ? "getValue" : "value").asString();
            if (value != null) return new String(Base64.getMimeDecoder().decode(value), StandardCharsets.UTF_8);
        }
        return "";
    }

    private static boolean drawnCape(Ref player) {
        if (player.has("getCloakTextureLocation")) return player.call("getCloakTextureLocation").exists();
        if (!player.has("getSkin")) return false;
        Ref skin = player.call("getSkin");
        return skin.call(skin.has("capeTexture") ? "capeTexture" : "cape").exists();
    }

    /** ClientInformation is a record: the same values, with our bit. */
    private Object marked(Object info) {
        if (info == null) return null;
        Ref r = Ref.of(info);
        int parts = r.get("modelCustomisation").asInt(-1);
        if (parts < 0 || (parts & MARK) != 0) return null;
        List<Object> values = new ArrayList<Object>(9);
        for (String f : new String[]{"language", "viewDistance", "chatVisibility", "chatColors", "modelCustomisation", "mainHand", "textFilteringEnabled", "allowsListing", "particleStatus"}) {
            if (f.equals("particleStatus") && !r.has(f)) continue;
            values.add(f.equals("modelCustomisation") ? (Object) mark(parts) : r.get(f).raw());
        }
        return RefImpl.ofType(info.getClass()).create(values.toArray()).raw();
    }

    // ------------------------------------------------------------------ o próprio nick

    /** Third person, HUD on, and not the little doll of the inventory. */
    private boolean ownNickVisible(Object entity) {
        if (Bridge.minecraftClass == null) return false;
        Ref minecraft = minecraft();
        if (entity == null || entity != minecraft.get("player").raw()) return false;
        Object camera = minecraft.get("options").call("getCameraType").raw();
        if (!(camera instanceof Enum) || "FIRST_PERSON".equals(((Enum<?>) camera).name())) return false;
        if (Ref.of(entity).call("isInvisible").asBoolean(false)) return false;
        boolean modern = !minecraft.has("screen");
        Ref gui = minecraft.get("gui");
        if (modern ? gui.get("hud").call("isHidden").asBoolean(false) : minecraft.get("options").get("hideGui").asBoolean(false)) return false;
        Ref screen = modern ? gui.call("screen") : minecraft.get("screen");
        return !screen.is("net.minecraft.client.gui.screens.inventory.AbstractContainerScreen");
    }
}
