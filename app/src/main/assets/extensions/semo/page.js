(function () {
  if (window.top !== window) return;
  var last = { c: null, i: null, b: null };
  var MIN_GAP = 2000;
  var MAX_RUNS = 6;
  var runs = 0;
  var timer = 0;

  function send(o) {
    try {
      browser.runtime.sendMessage({ page: o }).catch(function () {});
    } catch (e) {}
  }

  var cvs = null;
  // Convert any CSS color syntax to rgb() through a canvas; return the input when conversion fails
  function norm(c) {
    try {
      if (!c || /^(#|rgb)/i.test(c)) return c;
      if (!cvs) cvs = document.createElement("canvas");
      cvs.width = cvs.height = 1;
      var x = cvs.getContext("2d", { willReadFrequently: true });
      x.clearRect(0, 0, 1, 1);
      x.fillStyle = "#010203";
      x.fillStyle = c;
      x.fillRect(0, 0, 1, 1);
      var d = x.getImageData(0, 0, 1, 1).data;
      if (d[3] < 128) return c;
      return "rgb(" + d[0] + ", " + d[1] + ", " + d[2] + ")";
    } catch (e) {}
    return c;
  }

  function rgba(c) {
    var m = /rgba?\(\s*([\d.]+)[,\s]+([\d.]+)[,\s]+([\d.]+)(?:\s*[,/]\s*([\d.]+)(%?))?/i.exec(c || "");
    if (!m) return null;
    var a = m[4] === undefined ? 1 : parseFloat(m[4]) / (m[5] ? 100 : 1);
    return [parseFloat(m[1]), parseFloat(m[2]), parseFloat(m[3]), a];
  }

  function lum(r, g, b) {
    function f(v) {
      v /= 255;
      return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }
    return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b);
  }

  function cl(v) {
    return Math.max(0, Math.min(255, Math.round(v)));
  }

  function forced() {
    return document.documentElement && document.documentElement.hasAttribute("data-semo-dark");
  }

  function canvasBase() {
    try {
      var cs = (getComputedStyle(document.documentElement).colorScheme || "").toLowerCase();
      if (cs.indexOf("dark") >= 0 && window.matchMedia("(prefers-color-scheme: dark)").matches) return [18, 18, 18];
    } catch (e) {}
    return [255, 255, 255];
  }

  // Composite the translucent background layers from the element up to the root over the canvas color
  function effBg(el) {
    var layers = [];
    var acc = 0;
    while (el && el.nodeType === 1) {
      var p = rgba(getComputedStyle(el).backgroundColor);
      if (p && p[3] > 0.01) {
        layers.push(p);
        acc = acc + (1 - acc) * p[3];
        if (acc >= 0.99) break;
      }
      el = el.parentElement;
    }
    var out = canvasBase();
    for (var i = layers.length - 1; i >= 0; i--) {
      var l = layers[i];
      out = [out[0] * (1 - l[3]) + l[0] * l[3], out[1] * (1 - l[3]) + l[1] * l[3], out[2] * (1 - l[3]) + l[2] * l[3]];
    }
    return out;
  }

  // What the user actually sees when the page is inverted by the force-dark filter
  function seen(rgb, el) {
    if (!rgb || !forced()) return rgb;
    try { if (el && el.closest && el.closest("[data-semo-keep]")) return rgb; } catch (e) {}
    var r = 255 - rgb[0], g = 255 - rgb[1], b = 255 - rgb[2];
    return [
      cl(-0.574 * r + 1.43 * g + 0.144 * b),
      cl(0.426 * r + 0.43 * g + 0.144 * b),
      cl(0.426 * r + 1.43 * g - 0.856 * b)
    ];
  }

  function str(rgb) {
    return rgb ? "rgb(" + cl(rgb[0]) + ", " + cl(rgb[1]) + ", " + cl(rgb[2]) + ")" : null;
  }

  // First meta theme-color that matches the current media (dark/light variant), then any meta without media
  function themeColor() {
    try {
      var ms = document.querySelectorAll("meta[name=theme-color]");
      var plain = null;
      for (var i = 0; i < ms.length; i++) {
        var md = ms[i].getAttribute("media");
        var v = ms[i].content;
        if (!v) continue;
        if (!md) { if (!plain) plain = v; continue; }
        if (window.matchMedia(md).matches) return v;
      }
      return plain;
    } catch (e) {}
    return null;
  }

  function topBg() {
    try {
      var el = document.elementFromPoint(Math.max(1, window.innerWidth / 2), 1) || document.body || document.documentElement;
      return seen(effBg(el), el);
    } catch (e) {}
    return null;
  }

  function botBg() {
    try {
      var h = Math.max(1, window.innerHeight - 3);
      var xs = [0.1, 0.3, 0.5, 0.7, 0.9];
      var cnt = {};
      var val = {};
      for (var i = 0; i < xs.length; i++) {
        var el = document.elementFromPoint(Math.max(1, window.innerWidth * xs[i]), h);
        while (el && el.nodeType === 1) {
          var tg = el.tagName;
          if (tg !== "IMG" && tg !== "VIDEO" && tg !== "CANVAS" && tg !== "svg" && tg !== "SVG") break;
          el = el.parentElement;
        }
        if (!el) continue;
        var c = seen(effBg(el), el);
        var k = str(c);
        cnt[k] = (cnt[k] || 0) + 1;
        val[k] = k;
      }
      var best = null;
      var bn = 0;
      for (var key in cnt) if (cnt[key] > bn) { bn = cnt[key]; best = key; }
      return best;
    } catch (e) {}
    return null;
  }

  function tint() {
    try {
      var c = forced() ? null : themeColor();
      if (!c) c = str(topBg()) || "#ffffff";
      c = norm(c);
      if (c !== last.c) {
        last.c = c;
        send({ t: "tint", c: c });
      }
      var bb = botBg() || c;
      if (bb !== last.b) {
        last.b = bb;
        send({ t: "bgb", c: bb });
      }
    } catch (e) {}
  }

  function icon() {
    try {
      var best = null;
      var bs = -1;
      var l = document.querySelectorAll('link[rel~="icon"],link[rel="apple-touch-icon"],link[rel="apple-touch-icon-precomposed"]');
      for (var i = 0; i < l.length; i++) {
        var s = 0;
        var sz = l[i].getAttribute("sizes");
        if (sz) {
          var p = /(\d+)x/.exec(sz);
          if (p) s = parseInt(p[1], 10);
        }
        if ((l[i].getAttribute("rel") || "").indexOf("apple") >= 0) s += 1;
        if (s > bs) {
          bs = s;
          best = l[i];
        }
      }
      var u = best && best.href ? best.href : location.origin + "/favicon.ico";
      if (u !== last.i) {
        last.i = u;
        send({ t: "icon", u: u });
      }
    } catch (e) {}
  }

  function run() {
    tint();
    icon();
  }

  var lastRun = 0;
  var retryTimer = 0;
  function gated() {
    if (runs >= MAX_RUNS) return;
    var now = Date.now();
    var gap = now - lastRun;
    clearTimeout(retryTimer);
    if (gap < MIN_GAP) {
      retryTimer = setTimeout(gated, MIN_GAP - gap);
      return;
    }
    lastRun = now;
    runs++;
    run();
  }

  function soon() {
    clearTimeout(timer);
    timer = setTimeout(gated, 300);
  }

  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", gated, { once: true });
  else gated();
  window.addEventListener("load", soon, { once: true });
  setTimeout(gated, 1200);
  setTimeout(gated, 3000);
  // مواقع كثيرة تبدّل الداكن/الفاتح عبر class أو data-theme على html/body (لا يظهر في <head>)
  try {
    var themeAttrs = ["class", "data-theme", "data-mode", "data-color-mode", "data-bs-theme", "data-semo-dark"];
    var watchEl = function (el) {
      if (el) new MutationObserver(soon).observe(el, { attributes: true, attributeFilter: themeAttrs });
    };
    watchEl(document.documentElement);
    if (document.body) watchEl(document.body);
    else document.addEventListener("DOMContentLoaded", function () { watchEl(document.body); }, { once: true });
  } catch (e) {}
  try {
    var mq = window.matchMedia("(prefers-color-scheme: dark)");
    if (mq.addEventListener) mq.addEventListener("change", soon);
  } catch (e) {}
  document.addEventListener("semo-tint", soon);
  function isThemeMeta(n) {
    return !!n && n.nodeName === "META" && n.getAttribute("name") === "theme-color";
  }
  try {
    new MutationObserver(function (list) {
      for (var i = 0; i < list.length; i++) {
        var m = list[i];
        var hit = m.type === "attributes" && isThemeMeta(m.target);
        for (var a = 0; !hit && a < m.addedNodes.length; a++) hit = isThemeMeta(m.addedNodes[a]);
        for (var r = 0; !hit && r < m.removedNodes.length; r++) hit = isThemeMeta(m.removedNodes[r]);
        if (hit) {
          soon();
          return;
        }
      }
    }).observe(document.head || document.documentElement, {
      childList: true,
      subtree: true,
      attributes: true,
      attributeFilter: ["content", "media", "name"]
    });
  } catch (e) {}
})();
