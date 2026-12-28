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
package com.russoviller.cryogenic.streamer

/**
 * Mantém as metas em dia.
 *
 * A meta do LivePix lê o valor uma vez só, quando a página abre. Daí em diante ela depende do aviso de cada doação, que chega por uma
 * conexão em tempo real: se a conexão cai bem nessa hora (rede do celular, troca de Wi-Fi, o envio da live ocupando a rede), o aviso se
 * perde, e a página se conecta de novo sem perguntar o que mudou. Os alertas dela perguntam; a meta, a última doação e o ranking, não.
 *
 * Este código roda dentro da página, antes do dela:
 * - LivePix: de tempos em tempos, e logo depois de cada queda, lê o mesmo endereço que o widget lê ao abrir. Se o valor de verdade é outro
 *   e o aviso não chegou, abre a página de novo.
 * - Metas de outros sites: se a conexão delas caiu e voltou, abre a página de novo quando ela estiver sossegada.
 *
 * Alertas nunca são reabertos. As reaberturas se espaçam sozinhas se não adiantarem.
 */
internal const val FRESH_SCRIPT = """
(function(){
  if (window.__cryoFresh || window.top !== window || location.protocol.indexOf('http') !== 0) return;
  window.__cryoFresh = true;
  var KEY = '__cryoFresh', EVERY = 20000, DOUBT = 4000, SPACE = 120000;
  function memory(){ try { return JSON.parse(sessionStorage.getItem(KEY)) || {}; } catch (e) { return {}; } }
  function remember(m){ try { sessionStorage.setItem(KEY, JSON.stringify(m)); return true; } catch (e) { return false; } }
  function reopen(){
    var m = memory();
    m.at = Date.now(); m.times = (m.times || 0) + 1;
    if (remember(m)) location.reload();
  }

  // ---- LivePix
  var ASKS = { goal: 1, last_transaction: 1, ranking: 1 }, REOPENS = { marathon: 1, poll: 1 };
  var id = location.hostname === 'widget.livepix.gg' ? location.pathname.split('/').filter(Boolean)[1] : null;
  var kind = null, shown = null, look = null, doubt = false, asking = false, calm = 0, timer = 0;
  function flat(v){
    if (v === null || typeof v !== 'object') return String(JSON.stringify(v));
    if (Array.isArray(v)) return '[' + v.map(flat).join(',') + ']';
    return '{' + Object.keys(v).sort().map(function(k){ return k + ':' + flat(v[k]); }).join(',') + '}';
  }
  function sign(d){ return kind === 'goal' && d.current ? flat([d.current.value, d.activeMilestoneId, d.completed]) : flat(d); }
  function ask(){
    clearTimeout(timer);
    if (!id || asking) return;
    asking = true;
    var next = EVERY, stop = window.AbortController ? new AbortController() : null;
    var late = setTimeout(function(){ if (stop) stop.abort(); }, 12000);
    fetch('https://webservice.livepix.gg/widgets/' + id, { cache: 'no-store', signal: stop ? stop.signal : undefined })
      .then(function(r){ return r.ok ? r.json() : null; })
      .then(function(w){
        if (!w || !w.type) return;
        kind = w.type;
        if (!ASKS[kind]) { next = 0; return; }
        var now = sign(w.data || {}), dress = flat([w.templateId, w.versionNumber, w.buildNumber, w.config, w.parameters]);
        if (shown === null) shown = now;
        if (look === null) look = dress;
        if (now === shown && dress === look) {
          doubt = false;
          if (++calm === 2) { var ok = memory(); ok.times = 0; remember(ok); }
          return;
        }
        // o aviso pode estar chegando agora: confere outra vez antes de abrir de novo
        if (!doubt) { doubt = true; next = DOUBT; return; }
        var m = memory(), wait = [0, 60, 300, 900][Math.min(m.times || 0, 3)] * 1000;
        if (Date.now() - (m.at || 0) >= wait) reopen();
      })
      .catch(function(){})
      .then(function(){ clearTimeout(late); asking = false; if (next) timer = setTimeout(ask, next); });
  }
  function heard(data){
    if (!id || !ASKS[kind]) return;
    try {
      var m = JSON.parse(typeof data === 'string' ? data : new TextDecoder().decode(data)).message;
      // a página acabou de mudar sozinha: o que vale agora é isto
      if (m && m.type === 2 && /:update$/.test(m.event) && m.payload && m.payload.data) { shown = sign(m.payload.data); look = null; doubt = false; }
    } catch (e) {}
  }

  // ---- a conexão caiu e voltou
  var where = location.hostname + location.pathname + location.search, waiting = false, sounds = [];
  var goal = /goal/i.test(where) || /(^|[^a-z])metas?([^a-z]|$)/i.test(where);
  var play = HTMLMediaElement.prototype.play;
  HTMLMediaElement.prototype.play = function(){
    if (sounds.indexOf(this) < 0) { sounds.push(this); if (sounds.length > 12) sounds.shift(); }
    return play.apply(this, arguments);
  };
  function settle(){
    if (waiting) return;
    waiting = true;
    var from = Math.max(Date.now() + 1500, (memory().at || 0) + SPACE), limit = from + 60000, moved = Date.now();
    new MutationObserver(function(){ moved = Date.now(); }).observe(document, { subtree: true, childList: true, characterData: true });
    (function check(){
      var now = Date.now(), loud = sounds.some(function(s){ return !s.paused && !s.ended && !s.muted && !s.loop; });
      if (now >= from && !loud && (now - moved > 5000 || now > limit)) reopen(); else setTimeout(check, 1000);
    })();
  }
  function back(){
    if (id) { if (ASKS[kind]) { clearTimeout(timer); timer = setTimeout(ask, 1500); } else if (REOPENS[kind]) settle(); }
    else if (goal) settle();
  }
  var lost = {}, Real = window.WebSocket;
  if (Real && window.Proxy && window.Reflect) {
    window.WebSocket = new Proxy(Real, { construct: function(T, args, N){
      var s = Reflect.construct(T, args, N), h = '', was = false, over = false, close = s.close;
      try { h = new URL(args[0], location.href).host; } catch (e) {}
      function drop(){ if (was && !over) { over = true; lost[h] = true; } }
      s.addEventListener('open', function(){ was = true; if (lost[h]) { lost[h] = false; back(); } });
      s.addEventListener('close', drop);
      s.addEventListener('message', function(e){ heard(e.data); });
      s.close = function(){ drop(); return close.apply(s, arguments); };
      return s;
    } });
  }
  if (id) {
    window.addEventListener('online', ask);
    document.addEventListener('visibilitychange', function(){ if (document.visibilityState === 'visible') ask(); });
    ask();
  }
})();
"""
