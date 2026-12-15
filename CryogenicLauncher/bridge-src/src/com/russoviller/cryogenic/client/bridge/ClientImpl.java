package com.russoviller.cryogenic.client.bridge;

import com.russoviller.cryogenic.client.api.At;
import com.russoviller.cryogenic.client.api.CryoCamera;
import com.russoviller.cryogenic.client.api.CryoCanvas;
import com.russoviller.cryogenic.client.api.CryoClient;
import com.russoviller.cryogenic.client.api.CryoClientMessageListener;
import com.russoviller.cryogenic.client.api.CryoClientMod;
import com.russoviller.cryogenic.client.api.CryoClientPrefs;
import com.russoviller.cryogenic.client.api.CryoFrameListener;
import com.russoviller.cryogenic.client.api.CryoHook;
import com.russoviller.cryogenic.client.api.CryoHookCallback;
import com.russoviller.cryogenic.client.api.Ref;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** {@link CryoClient} of one mod. */
final class ClientImpl implements CryoClient {
    static final int API_VERSION = 4;

    final Config.ModEntry entry;
    final CryoClientMod mod;
    private final PrefsImpl prefs;
    private final List<Runnable> ticks = new CopyOnWriteArrayList<Runnable>();
    private final List<CryoFrameListener> frames = new CopyOnWriteArrayList<CryoFrameListener>();
    private final List<Runnable> joins = new CopyOnWriteArrayList<Runnable>();
    private final List<Runnable> leaves = new CopyOnWriteArrayList<Runnable>();
    private final Map<String, List<CryoClientMessageListener>> listeners = new ConcurrentHashMap<String, List<CryoClientMessageListener>>();
    private final Map<String, CanvasImpl> canvases = new ConcurrentHashMap<String, CanvasImpl>();
    private int errors;

    ClientImpl(Config.ModEntry entry, CryoClientMod mod) {
        this.entry = entry;
        this.mod = mod;
        this.prefs = new PrefsImpl(new File(entry.dataDir, ".cryomod_prefs.properties"));
    }

    private void guard(String what, Throwable t) {
        int n = ++errors;
        if (n <= 20) log(what + " failed: " + t);
    }

    void gameReady() {
        try {
            mod.onGameReady(this);
        } catch (Throwable t) {
            guard("onGameReady", t);
        }
    }

    void fireTick() {
        for (Runnable r : ticks) {
            try { r.run(); } catch (Throwable t) { guard("onTick", t); }
        }
    }

    void fireFrame(CryoCamera cam) {
        for (CryoFrameListener l : frames) {
            try { l.onFrame(cam); } catch (Throwable t) { guard("onFrame", t); }
        }
    }

    void fireWorldJoin() {
        for (Runnable r : joins) {
            try { r.run(); } catch (Throwable t) { guard("onWorldJoin", t); }
        }
    }

    void fireWorldLeave() {
        for (Runnable r : leaves) {
            try { r.run(); } catch (Throwable t) { guard("onWorldLeave", t); }
        }
    }

    void deliver(String channel, String message) {
        List<CryoClientMessageListener> list = listeners.get(channel);
        if (list == null) list = listeners.get("*");
        if (list == null) return;
        for (CryoClientMessageListener l : list) {
            try { l.onMessage(channel, message); } catch (Throwable t) { guard("message listener", t); }
        }
    }

    @Override public int getApiVersion() { return API_VERSION; }
    @Override public String getModId() { return entry.id; }
    @Override public File getDataDirectory() { return new File(entry.dataDir); }
    @Override public File getModDirectory() { return new File(entry.modDir); }
    @Override public File getGameDirectory() { return new File(Bridge.config.gameDir); }
    @Override public String getMinecraftVersion() { return Bridge.config.mc; }
    @Override public String getLoader() { return Bridge.config.loader; }
    @Override public String getNamespace() { return Bridge.namespace(); }
    @Override public CryoClientPrefs getPreferences() { return prefs; }
    @Override public void log(String message) { Bridge.logFor(entry.id, message); }

    @Override public void send(String channel, String message) {
        if (Bridge.link != null) Bridge.link.sendMessage(entry.id, channel, message);
    }

    @Override public void addMessageListener(String channel, CryoClientMessageListener listener) {
        List<CryoClientMessageListener> list = listeners.get(channel);
        if (list == null) {
            list = new CopyOnWriteArrayList<CryoClientMessageListener>();
            listeners.put(channel, list);
        }
        list.add(listener);
    }

    @Override public void removeMessageListener(String channel, CryoClientMessageListener listener) {
        List<CryoClientMessageListener> list = listeners.get(channel);
        if (list != null) list.remove(listener);
    }

    @Override public boolean isLinked() { return Bridge.link != null && Bridge.link.linked; }

    @Override public boolean isGameReady() { return Bridge.gameReady; }

    @Override public Ref minecraft() {
        if (Bridge.minecraftClass == null) return RefImpl.EMPTY;
        try {
            return RefImpl.ofType(Bridge.minecraftClass).call("getInstance");
        } catch (Throwable t) {
            return RefImpl.EMPTY;
        }
    }

    @Override public Ref player() { return minecraft().exists() ? minecraft().get("player") : RefImpl.EMPTY; }
    @Override public Ref level() { return minecraft().exists() ? minecraft().get("level") : RefImpl.EMPTY; }
    @Override public Ref options() { return minecraft().exists() ? minecraft().get("options") : RefImpl.EMPTY; }
    @Override public Ref type(String mojangClassName) { return RuntimeImpl.INSTANCE.type(mojangClassName); }
    @Override public Ref wrap(Object object) { return RefImpl.wrap(object); }
    @Override public Class<?> findClass(String mojangClassName) { return RuntimeImpl.INSTANCE.findClass(mojangClassName); }
    @Override public String runtimeClassName(String mojangClassName) { return RuntimeImpl.INSTANCE.runtimeName(mojangClassName); }

    @Override public void runOnGameThread(Runnable action) {
        if (Bridge.onGameThread()) {
            try { action.run(); } catch (Throwable t) { guard("game thread task", t); }
        } else {
            Bridge.gameQueue.add(action);
        }
    }

    @Override public void onTick(Runnable listener) { ticks.add(listener); }
    @Override public void onFrame(CryoFrameListener listener) { frames.add(listener); }
    @Override public void onWorldJoin(Runnable listener) { joins.add(listener); }
    @Override public void onWorldLeave(Runnable listener) { leaves.add(listener); }

    @Override
    public CryoHook hook(String mojangClass, String method, String descriptor, At at, CryoHookCallback callback) {
        return Bridge.addHook(entry.id, mojangClass, method, descriptor, at, callback);
    }

    @Override public CryoCamera camera() { return Bridge.camera; }

    @Override public CryoCanvas canvas(String layer) {
        String key = layer == null ? "main" : layer;
        CanvasImpl c = canvases.get(key);
        if (c == null) {
            c = new CanvasImpl(entry.id, key);
            canvases.put(key, c);
        }
        return c;
    }
}
