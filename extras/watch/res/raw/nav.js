/* «المشاهدة»: moving between links with the remote's arrows. Defined once per page as window.__nav. */
(function () {
  if (window.__nav) return;
  var N = { cur: null, box: null };
  var SEL = 'a[href],button,input:not([type=hidden]),select,textarea,iframe,video,summary,' +
            '[role=button],[role=link],[role=tab],[role=menuitem],[role=option],[onclick],[tabindex]:not([tabindex="-1"])';

  function shown(e) {
    var r = e.getBoundingClientRect();
    if (r.width < 6 || r.height < 6) return null;
    var s = getComputedStyle(e);
    if (s.visibility === 'hidden' || s.display === 'none' || parseFloat(s.opacity) === 0) return null;
    return r;
  }

  var NATIVE = /^(A|BUTTON|INPUT|SELECT|TEXTAREA|IFRAME|VIDEO|SUMMARY)$/;
  var cache = null, cacheAt = 0;

  // things the site made clickable with script only: they show the hand pointer (only the outermost one of each)
  function pointerOnes(H, list) {
    var q = document.querySelectorAll('div,span,li,img,svg,label,h1,h2,h3,h4,h5,p,figure,article,section');
    for (var i = 0; i < q.length; i++) {
      var e = q[i], r = e.getBoundingClientRect();
      if (r.bottom < -2 * H || r.top > 3 * H || r.width < 6 || r.height < 6) continue;   // far away: not worth the look
      if (getComputedStyle(e).cursor !== 'pointer') continue;
      var p = e.parentElement;
      if (p && getComputedStyle(p).cursor === 'pointer') continue;
      list.push(e);
    }
  }

  N.cands = function () {
    var now = Date.now();
    if (cache && now - cacheAt < 700) {   // a held arrow: same things, but the page may have scrolled
      cache.forEach(function (o) { o.r = o.e.getBoundingClientRect(); });
      return cache;
    }
    var H = innerHeight, list = Array.prototype.slice.call(document.querySelectorAll(SEL));
    pointerOnes(H, list);
    var set = new Set(list), out = [];
    for (var i = 0; i < list.length; i++) {
      var e = list[i];
      if (e.disabled) continue;
      var p = e.parentElement, skip = false;
      while (p) {   // inside a link or a button: that one is the thing to press
        if (set.has(p) && NATIVE.test(p.tagName)) { skip = true; break; }
        p = p.parentElement;
      }
      if (skip) continue;
      if (!NATIVE.test(e.tagName) && e.querySelector(SEL)) continue;   // a box around real links: go to the links inside it
      if (!NATIVE.test(e.tagName)) {   // a box inside another clickable box: keep the outer one
        p = e.parentElement;
        while (p) { if (set.has(p) && !p.querySelector(SEL)) { skip = true; break; } p = p.parentElement; }
        if (skip) continue;
      }
      var r = shown(e);
      if (r) out.push({ e: e, r: r });
    }
    cache = out; cacheAt = now;
    return out;
  };

  N.place = function () {
    if (!N.box) return;
    if (!N.cur || !document.contains(N.cur)) { N.box.style.left = '-9999px'; return; }
    var r = N.cur.getBoundingClientRect();
    N.box.style.left = (r.left - 6) + 'px';
    N.box.style.top = (r.top - 6) + 'px';
    N.box.style.width = (r.width + 12) + 'px';
    N.box.style.height = (r.height + 12) + 'px';
  };

  N.show = function () {
    if (!N.box || !document.contains(N.box)) {
      N.box = document.createElement('div');
      N.box.style.cssText = 'position:fixed;box-sizing:border-box;pointer-events:none;z-index:2147483647;' +
        'border:4px solid #3d8bff;border-radius:10px;box-shadow:0 0 0 3px rgba(0,0,0,.55),0 0 22px rgba(61,139,255,.9);' +
        'transition:left .12s,top .12s,width .12s,height .12s';
      document.documentElement.appendChild(N.box);
      window.addEventListener('scroll', N.place, true);
      window.addEventListener('resize', N.place);
    }
    N.place();
  };

  N.reveal = function () {
    var r = N.cur.getBoundingClientRect(), H = innerHeight;
    if (r.top < H * 0.08 || r.bottom > H * 0.92) N.cur.scrollIntoView({ block: 'center', inline: 'nearest' });
    N.show();
    setTimeout(N.place, 80);
    setTimeout(N.place, 350);
  };

  // scrolls whatever can scroll in the middle of the screen (a box in the page, else the page)
  N.scroll = function (dy) {
    var e = document.elementFromPoint(innerWidth / 2, innerHeight / 2);
    while (e && e !== document.body && e !== document.documentElement) {
      var s = getComputedStyle(e);
      if (e.scrollHeight > e.clientHeight + 2 && /(auto|scroll)/.test(s.overflowY)) { e.scrollBy(0, dy); break; }
      e = e.parentElement;
    }
    if (!e || e === document.body || e === document.documentElement) window.scrollBy(0, dy);
    N.cur = null;
    N.place();
    return 'scroll';
  };

  N.move = function (d) {
    var W = innerWidth, H = innerHeight, c = N.cands(), best = null, bs = 1e18;
    var vert = d === 'up' || d === 'down', step = H * 0.6;
    var cur = N.cur && document.contains(N.cur) ? N.cur : null, cr = cur ? cur.getBoundingClientRect() : null;
    if (cr && (cr.bottom < 0 || cr.top > H || cr.width === 0)) cur = null;   // scrolled away: start again from what is on screen

    if (!cur) {   // nothing chosen: the first thing on screen (from the top right, the page is Arabic) or, going up, from the bottom
      c.forEach(function (o) {
        var r = o.r;
        if (r.bottom <= 0 || r.top >= H || r.right <= 0 || r.left >= W) return;
        var s = (d === 'up' ? H - r.bottom : r.top) * W + (W - r.right);
        if (s < bs) { bs = s; best = o.e; }
      });
      if (!best) return vert ? N.scroll(d === 'down' ? step : -step) : 'none';
      N.cur = best; N.reveal(); return 'ok';
    }

    var cx = (cr.left + cr.right) / 2, cy = (cr.top + cr.bottom) / 2;
    c.forEach(function (o) {
      if (o.e === cur) return;
      var r = o.r, x = (r.left + r.right) / 2, y = (r.top + r.bottom) / 2, pd, sd;
      if (d === 'down')  { if (y <= cy + 2) return; pd = r.top - cr.bottom; }
      if (d === 'up')    { if (y >= cy - 2) return; pd = cr.top - r.bottom; }
      if (d === 'right') { if (x <= cx + 2) return; pd = r.left - cr.right; }
      if (d === 'left')  { if (x >= cx - 2) return; pd = cr.left - r.right; }
      if (pd < 0) pd = 0;
      if (vert) sd = Math.max(0, r.left - cr.right, cr.left - r.right);
      else      sd = Math.max(0, r.top - cr.bottom, cr.top - r.bottom);
      var s = pd + sd * 3 + (vert ? Math.abs(x - cx) : Math.abs(y - cy)) * 0.05;
      if (s < bs) { bs = s; best = o.e; }
    });
    if (best) {
      var br = best.getBoundingClientRect();
      // the next link is far away (a long text in between): scroll to read it first
      if (vert && ((d === 'down' && br.top > H * 1.25) || (d === 'up' && br.bottom < -H * 0.25))) {
        return N.scroll(d === 'down' ? step : -step);
      }
      N.cur = best; N.reveal(); return 'ok';
    }
    return vert ? N.scroll(d === 'down' ? step : -step) : 'none';
  };

  // the middle of the chosen thing, in page pixels, for a tap
  N.center = function () {
    var e = N.cur;
    if (!e || !document.contains(e)) return '';
    var r = e.getBoundingClientRect();
    if (r.bottom < 0 || r.top > innerHeight) return '';
    return (r.left + r.width / 2) + ',' + (r.top + r.height / 2);
  };

  window.__nav = N;
})();
