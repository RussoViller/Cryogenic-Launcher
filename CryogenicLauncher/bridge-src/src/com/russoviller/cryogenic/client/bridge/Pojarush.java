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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Who plays with Pojarush, another launcher, for its icon at the left of their nick (see {@link NickIcon}).
 *
 * <p>Pojarush has a server that answers this for anyone who asks: we send the names (and ids) of the players in the server's list,
 * and it says which of them are playing with it now. Nothing about who is asking goes along. Everyone is asked about as soon as
 * they are in the list, so the answer is there before their nick shows. The game never waits for it.</p>
 *
 * <p>That server takes 600 questions an hour from each internet connection. A question holds up to 100 names, and there are at most
 * {@link #BURST} in a row and then one for each {@link #every}; the last ones are kept for the names on the screen.</p>
 */
final class Pojarush {
    static final Pojarush INSTANCE = new Pojarush(
        "https://raw.githubusercontent.com/WandersTest3/Pojarush_Test3/donors/config.json", "https://pojarush-backend.wanderstest3.workers.dev", 12000L);

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{2,16}"), API = Pattern.compile("\"api\"\\s*:\\s*\"(https://[^\"\\s]+)\"");
    /** The most names in one question. */
    private static final int MOST = 100;
    private static final int KEPT = 4000;
    /** Questions in a row, and how many of them only the names on the screen may use. */
    private static final int BURST = 20, KEPT_FOR_SHOWN = 8;
    /** The time to gather names before asking, and between two questions. */
    private static final long GATHER_MS = 150L, GAP_MS = 500L;
    private static final long YES_MS = 4 * 60000L, NO_MS = 60000L, NO_MOST_MS = 5 * 60000L;
    /** Who has Pojarush and is not playing yet may only be entering: its launcher takes a moment to say so. */
    private static final long SOON_MS = 4000L, SOON_MOST_MS = 60000L;
    /** Who comes back to the list is asked about again, but not right after the last answer (servers with a lobby). */
    private static final long AGAIN_MS = 20000L;
    private static final long WAIT_MS = 30000L, WAIT_MOST_MS = 10 * 60000L, IDLE_MS = 60000L;

    /** What is known of a name, and when to ask again. */
    private static final class Known {
        boolean plays, registered;
        long asked, until, no;
    }

    /** Changes with every answer that shows or hides an icon. */
    volatile int changes;

    private final String config;
    /** The server's address: the one in the launcher's own config file or, without it, the one that it has today. */
    private String api;
    private volatile boolean configRead;
    private boolean configReading;
    private final long every;
    private final Map<String, Known> known = new HashMap<String, Known>();
    /** The names to ask about ("name id"): the ones on the screen go first. */
    private final Set<String> shown = new LinkedHashSet<String>(), others = new LinkedHashSet<String>();
    private Thread thread;
    private boolean told;
    private int left = BURST;
    private long leftSince, firstWaiting, last, quietUntil;

    Pojarush(String config, String api, long every) {
        this.config = config;
        this.api = api;
        this.every = every;
    }

    /** Is this player on Pojarush now, as far as we know? Called while the game draws: never waits. */
    boolean plays(String name, String id) {
        if (name == null || !NAME.matcher(name).matches()) return false;
        String key = name + " " + id;
        synchronized (this) {
            Known k = known.get(key);
            if (k == null || System.currentTimeMillis() >= k.until) want(shown, key);
            return k != null && k.plays;
        }
    }

    /** This player is in the server, maybe far away. joined = they have just entered the list. */
    void expect(String name, String id, boolean joined) {
        if (name == null || !NAME.matcher(name).matches()) return;
        String key = name + " " + id;
        long now = System.currentTimeMillis();
        synchronized (this) {
            Known k = known.get(key);
            if (k != null) {
                if (k.plays) return;
                if (joined && now - k.asked >= AGAIN_MS) k.no = 0L;
                else if (!k.registered || now < k.until) return;
            }
            want(others, key);
        }
    }

    private void want(Set<String> where, String key) {
        if (shown.contains(key)) return;
        if (where == shown) others.remove(key);
        else if (others.contains(key)) return;
        if (where.size() >= KEPT) return;
        if (firstWaiting == 0L) firstWaiting = System.currentTimeMillis();
        where.add(key);
        if (thread == null) start(); else notifyAll();
    }

    private void start() {
        thread = daemon("CryoBridge-Pojarush", new Runnable() {
            @Override public void run() { work(); }
        });
    }

    private static Thread daemon(String name, Runnable work) {
        Thread t = new Thread(work, name);
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
        return t;
    }

    private void work() {
        long trouble = WAIT_MS;
        while (true) {
            String to;
            List<String> asked;
            try {
                synchronized (this) {
                    asked = next();
                    to = api;
                    //sem ninguém para perguntar: a próxima dúvida abre outra
                    if (asked == null) { thread = null; return; }
                }
            } catch (InterruptedException e) { synchronized (this) { thread = null; } return; }
            if (!configRead) readConfig();
            try {
                answer(asked, ask(to, asked));
                trouble = WAIT_MS;
            } catch (Throwable t) {
                if (!told) Bridge.log("Pojarush icon: its server did not answer: " + t);
                told = true;
                synchronized (this) {
                    //o endereço pode ter mudado enquanto isso: então vale tentar já
                    if (to.equals(api)) {
                        quietUntil = System.currentTimeMillis() + trouble;
                        trouble = Math.min(trouble * 2, WAIT_MOST_MS);
                    }
                    //quem está na tela volta sozinho para a frente
                    for (String key : asked) want(others, key);
                }
                readConfig();
            }
        }
    }

    /** Waits for the moment of the next question and takes its names; null = nobody to ask about for a while. */
    private List<String> next() throws InterruptedException {
        long idle = System.currentTimeMillis() + IDLE_MS;
        while (true) {
            long now = System.currentTimeMillis(), when;
            if (leftSince == 0L || now < leftSince) leftSince = now;
            while (left < BURST && now - leftSince >= every) { left++; leftSince += every; }
            if (left == BURST) leftSince = now;
            if (shown.isEmpty() && others.isEmpty()) {
                if (now >= idle) return null;
                when = idle;
            } else {
                int missing = (shown.isEmpty() ? KEPT_FOR_SHOWN : 0) + 1 - left;
                when = Math.max(Math.max(firstWaiting + GATHER_MS, last + GAP_MS), Math.max(quietUntil, missing > 0 ? leftSince + missing * every : 0L));
                if (now >= when) break;
            }
            wait(Math.min(Math.max(when - now, 1L), IDLE_MS));
        }
        List<String> asked = new ArrayList<String>();
        for (Set<String> from : java.util.Arrays.asList(shown, others)) {
            for (Iterator<String> i = from.iterator(); i.hasNext() && asked.size() < MOST; i.remove()) asked.add(i.next());
        }
        left--;
        last = System.currentTimeMillis();
        firstWaiting = shown.isEmpty() && others.isEmpty() ? 0L : last;
        return asked;
    }

    private void answer(List<String> asked, String text) {
        Map<String, Boolean> found = read(text);
        long now = System.currentTimeMillis();
        synchronized (this) {
            if (known.size() > KEPT) known.clear();
            boolean changed = false;
            for (String key : asked) {
                Known k = known.get(key);
                if (k == null) known.put(key, k = new Known());
                Boolean plays = found.get(key.substring(0, key.indexOf(' ')));
                changed |= k.plays != Boolean.TRUE.equals(plays);
                if (k.registered != (plays != null)) k.no = 0L;
                k.registered = plays != null;
                k.plays = Boolean.TRUE.equals(plays);
                //quem não joga por ele é perguntado cada vez menos
                k.no = k.plays ? 0L : k.no == 0L ? (k.registered ? SOON_MS : NO_MS) : Math.min(k.no * 2, k.registered ? SOON_MOST_MS : NO_MOST_MS);
                k.asked = now;
                k.until = now + (k.plays ? YES_MS : k.no);
                shown.remove(key);
                others.remove(key);
            }
            if (shown.isEmpty() && others.isEmpty()) firstWaiting = 0L;
            if (changed) changes++;
        }
    }

    /** A line for each name that it knows: name, 1 when playing now, skin, cape and arms, between tabs. */
    static Map<String, Boolean> read(String text) {
        Map<String, Boolean> all = new HashMap<String, Boolean>();
        for (String line : text.split("\n")) {
            String[] part = line.trim().split("\t", -1);
            if (part.length >= 2) all.put(part[0], "1".equals(part[1]));
        }
        return all;
    }

    /** Where the server is now: beside the first question, and again when it does not answer. */
    private void readConfig() {
        synchronized (this) {
            if (configReading) return;
            configRead = configReading = true;
        }
        daemon("CryoBridge-Pojarush-config", new Runnable() {
            @Override public void run() {
                String now = null;
                try {
                    Matcher m = API.matcher(request(config, null));
                    if (m.find()) now = m.group(1);
                } catch (IOException e) { /* o endereço conhecido continua valendo */ }
                synchronized (Pojarush.this) {
                    configReading = false;
                    if (now == null || now.equals(api)) return;
                    api = now;
                    known.clear();
                    quietUntil = 0L;
                    Pojarush.this.notifyAll();
                }
            }
        });
    }

    private static String ask(String api, List<String> keys) throws IOException {
        StringBuilder body = new StringBuilder("{\"text\":true,\"names\":[");
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            int cut = key.indexOf(' ');
            body.append(i == 0 ? "" : ",").append("[\"").append(key, 0, cut).append("\",\"").append(key.substring(cut + 1).replaceAll("[^0-9a-fA-F-]", "")).append("\"]");
        }
        return request(api + "/players", body.append("]}").toString());
    }

    private static String request(String url, String body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "CryogenicLauncher");
        boolean ok = false;
        try {
            if (body != null) {
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                OutputStream out = c.getOutputStream();
                try { out.write(body.getBytes(StandardCharsets.UTF_8)); } finally { out.close(); }
            }
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            InputStream in = c.getInputStream();
            try {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) {
                    data.write(buf, 0, n);
                    if (data.size() > 256 * 1024) throw new IOException("answer too big");
                }
            } finally {
                in.close();
            }
            ok = true;
            return new String(data.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            //lida até o fim, a conexão fica aberta: a próxima resposta chega mais rápido
            if (!ok) c.disconnect();
        }
    }
}
