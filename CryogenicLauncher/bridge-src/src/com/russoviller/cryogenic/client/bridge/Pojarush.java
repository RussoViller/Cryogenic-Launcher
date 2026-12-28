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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Who plays with Pojarush, another launcher, for its icon at the left of their nick (see {@link NickIcon}).
 *
 * <p>Pojarush has a server that answers this for anyone who asks: we send the names (and ids) of the players whose nick is on the
 * screen, and it says which of them are playing with it now. Nothing about who is asking goes along. The game never waits for the
 * answer: until it comes, there is no icon.</p>
 */
final class Pojarush {
    static final Pojarush INSTANCE = new Pojarush(
        "https://raw.githubusercontent.com/WandersTest3/Pojarush_Test3/donors/config.json", "https://pojarush-backend.wanderstest3.workers.dev", 1500L, 10000L);

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{2,16}"), API = Pattern.compile("\"api\"\\s*:\\s*\"(https://[^\"\\s]+)\"");
    /** The most names in one question. */
    private static final int MOST = 100;
    private static final int KEPT = 2000;
    private static final long YES_MS = 4 * 60000L, NO_MS = 60000L, NO_MOST_MS = 5 * 60000L;
    private static final long WAIT_MS = 30000L, WAIT_MOST_MS = 10 * 60000L;

    /** What is known of a name, and when to ask again. */
    private static final class Known {
        boolean plays;
        long until, no = NO_MS;
    }

    private final String config;
    /** The server's address: the one in the launcher's own config file or, without it, the one that it has today. */
    private String api;
    private boolean configRead;
    private final long first, every;
    private final Map<String, Known> known = new HashMap<String, Known>();
    /** The names to ask about: name -> id. */
    private final Map<String, String> waiting = new LinkedHashMap<String, String>();
    private Thread thread;
    private boolean told;

    Pojarush(String config, String api, long first, long every) {
        this.config = config;
        this.api = api;
        this.first = first;
        this.every = every;
    }

    /** Is this player on Pojarush now, as far as we know? Called while the game draws: never waits. */
    boolean plays(String name, String id) {
        if (name == null || !NAME.matcher(name).matches()) return false;
        long now = System.currentTimeMillis();
        String key = name + " " + id;
        synchronized (this) {
            Known k = known.get(key);
            if (k == null || now >= k.until) {
                if (waiting.size() < KEPT) waiting.put(key, id);
                if (thread == null) start();
            }
            return k != null && k.plays;
        }
    }

    private void start() {
        thread = new Thread(new Runnable() {
            @Override public void run() { work(); }
        }, "CryoBridge-Pojarush");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private void work() {
        long wait = first, trouble = WAIT_MS;
        while (true) {
            try { Thread.sleep(wait); } catch (InterruptedException e) { return; }
            List<String> asked = new ArrayList<String>();
            synchronized (this) {
                for (String key : waiting.keySet()) if (asked.size() < MOST) asked.add(key);
                if (asked.isEmpty()) {
                    //sem ninguém para perguntar: a próxima dúvida abre outra
                    thread = null;
                    return;
                }
            }
            try {
                answer(asked, ask(asked));
                wait = every;
                trouble = WAIT_MS;
            } catch (Throwable t) {
                if (!told) Bridge.log("Pojarush icon: its server did not answer: " + t);
                told = true;
                wait = trouble;
                trouble = Math.min(trouble * 2, WAIT_MOST_MS);
            }
        }
    }

    private void answer(List<String> asked, String text) {
        Map<String, Boolean> found = read(text);
        long now = System.currentTimeMillis();
        synchronized (this) {
            if (known.size() > KEPT) known.clear();
            for (String key : asked) {
                waiting.remove(key);
                Known k = known.get(key);
                if (k == null) known.put(key, k = new Known());
                k.plays = Boolean.TRUE.equals(found.get(key.substring(0, key.indexOf(' '))));
                //quem não joga por ele é perguntado cada vez menos
                k.until = now + (k.plays ? YES_MS : k.no);
                k.no = k.plays ? NO_MS : Math.min(k.no * 2, NO_MOST_MS);
            }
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

    private String ask(List<String> keys) throws IOException {
        if (!configRead) {
            try {
                Matcher m = API.matcher(request(config, null));
                if (m.find()) api = m.group(1);
                configRead = true;
            } catch (IOException e) { /* o endereço conhecido continua valendo */ }
        }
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
            return new String(data.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }
}
