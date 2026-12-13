// Closest regional server. The Dashboard (read model) runs in 3 simulated regions; this script pings
// each one through nginx (/region/<name>/api/ping), measures the round trip and sends every read to the
// fastest. It re-checks every few seconds and right after a failed read, so a stopped region is skipped.
// Writes always go to the single Report Service (/api), whatever region is chosen.
window.Region = (() => {
  'use strict';

  const REGIONS = [
    { id: 'eu', name: 'EU', place: 'Frankfurt' },
    { id: 'us', name: 'US', place: 'Virginia' },
    { id: 'asia', name: 'Asia', place: 'Singapore' },
  ];
  const PROBE_MS = 10000;
  const TIMEOUT_MS = 3000;
  const TXT = {
    en: { server: 'Server', down: 'down', reports: 'reports', none: 'no server', title: 'Regional servers', auto: 'Auto', manual: 'manual',
      noteAuto: 'Auto: pinged every 10 s, reads go to the fastest', noteManual: 'Manual: reads stay on the chosen server while it is up', fallback: '{r} down' },
    ro: { server: 'Server', down: 'oprit', reports: 'sesizări', none: 'niciun server', title: 'Servere regionale', auto: 'Auto', manual: 'manual',
      noteAuto: 'Auto: verificat la 10 s, citirile merg la cel mai rapid', noteManual: 'Manual: citirile rămân pe serverul ales cât timp merge', fallback: '{r} oprit' },
  };
  const tx = (k) => (TXT[document.documentElement.lang] || TXT.en)[k];
  const PIN_KEY = 'cityissues.region';

  let current = null; // region id, or null until the first probe answers
  let pinned = REGIONS.some((r) => r.id === localStorage.getItem(PIN_KEY)) ? localStorage.getItem(PIN_KEY) : null; // chosen by hand, or null = auto (fastest)
  let results = [];
  let probing = null;

  // Manual choice wins while that region answers; otherwise the fastest live region (failover).
  function choose() {
    const pin = results.find((r) => r.id === pinned && r.ok);
    const best = results.filter((r) => r.ok).sort((a, b) => a.ms - b.ms)[0];
    const next = (pin || best)?.id ?? null;
    if (next !== current) {
      console.info(`[region] ${current ?? '–'} → ${next ?? 'none'}${pin ? ' (manual)' : ''}`,
        results.map((r) => `${r.id}:${r.ok ? r.ms + 'ms' : 'down'}`).join(' '));
      const changed = current !== null;
      current = next;
      if (changed) dispatchEvent(new Event('region-change'));
    }
    render();
  }

  function pin(id) {
    pinned = id;
    if (id) localStorage.setItem(PIN_KEY, id); else localStorage.removeItem(PIN_KEY);
    choose();
  }

  async function ping(r) {
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), TIMEOUT_MS);
    const start = performance.now();
    try {
      const res = await fetch(`/region/${r.id}/api/ping`, { cache: 'no-store', signal: ctrl.signal });
      if (!res.ok) throw new Error(res.status);
      const body = await res.json();
      return { ...r, ok: true, ms: Math.round(performance.now() - start), reports: body.reports, servedBy: res.headers.get('X-Served-By') };
    } catch {
      return { ...r, ok: false };
    } finally {
      clearTimeout(timer);
    }
  }

  function probe() {
    probing ??= Promise.all(REGIONS.map(ping)).then((res) => {
      results = res;
      choose();
    }).finally(() => { probing = null; });
    return probing;
  }

  // ---------- badge in the page header ----------
  const style = document.createElement('style');
  style.textContent = `
    .region { position: relative; }
    .region-btn { display: flex; align-items: center; gap: 6px; height: 32px; padding: 0 10px; border-radius: 6px;
      background: var(--el, #222326); border: 1px solid var(--seam, #2c2d31); color: var(--text, #ececec);
      font: 12px var(--mono, ui-monospace, monospace); cursor: pointer; white-space: nowrap; }
    .region-btn:hover { border-color: var(--muted, #9a9ca0); }
    .region-btn i { width: 8px; height: 8px; border-radius: 50%; background: var(--lime, #c6f432); }
    .region-btn.off i { background: var(--danger, #ff5c5c); }
    .region-btn .k { color: var(--muted, #9a9ca0); }
    .region-pop { position: absolute; right: 0; top: calc(100% + 6px); z-index: 2000; min-width: 260px; padding: 12px;
      background: var(--panel, #1a1b1d); border: 1px solid var(--seam, #2c2d31); border-radius: 6px;
      color: var(--text, #ececec); font: 12px var(--sans, system-ui, sans-serif); box-shadow: 0 8px 24px #0008; }
    .region-pop h3 { margin: 0 0 8px; font-size: 13px; font-weight: 600; }
    .region-pop table { width: 100%; border-collapse: collapse; font-family: var(--mono, ui-monospace, monospace); }
    .region-pop td { padding: 4px 0; } .region-pop td + td { text-align: right; padding-left: 12px; }
    .region-pop tr.on td { color: var(--lime, #c6f432); }
    .region-pop tr.down td { color: var(--danger, #ff5c5c); }
    .region-pop .place { color: var(--muted, #9a9ca0); }
    .region-pop p { margin: 8px 0 0; color: var(--muted, #9a9ca0); }
    .region-pick { display: flex; gap: 4px; margin: 0 0 10px; }
    .region-pick button { flex: 1; height: 28px; border-radius: 6px; cursor: pointer;
      background: var(--el, #222326); border: 1px solid var(--seam, #2c2d31); color: var(--text, #ececec);
      font: 12px var(--mono, ui-monospace, monospace); }
    .region-pick button:hover { border-color: var(--muted, #9a9ca0); }
    .region-pick button[aria-pressed="true"] { background: var(--lime, #c6f432); border-color: var(--lime, #c6f432); color: var(--on-lime, #111213); }
  `;
  document.head.append(style);

  const wrap = document.createElement('div');
  wrap.className = 'region';
  wrap.innerHTML = `<button type="button" class="region-btn" aria-expanded="false" aria-controls="region-pop">
      <i></i><span class="k"></span><span class="v" aria-live="polite">…</span></button>
    <div class="region-pop" id="region-pop" hidden><h3></h3>
      <div class="region-pick" role="group">${['', ...REGIONS.map((r) => r.id)].map((id) =>
        `<button type="button" data-pin="${id}">${id ? REGIONS.find((r) => r.id === id).name : ''}</button>`).join('')}</div>
      <table><tbody></tbody></table><p></p></div>`;
  const btn = wrap.querySelector('.region-btn');
  const pop = wrap.querySelector('.region-pop');
  wrap.querySelector('.region-pick').addEventListener('click', (e) => {
    const b = e.target.closest('button[data-pin]');
    if (b) pin(b.dataset.pin || null);
  });
  btn.addEventListener('click', () => {
    const open = pop.hidden;
    pop.hidden = !open;
    btn.setAttribute('aria-expanded', String(open));
  });
  document.addEventListener('click', (e) => {
    if (!wrap.contains(e.target)) { pop.hidden = true; btn.setAttribute('aria-expanded', 'false'); }
  });

  function render() {
    const cur = results.find((r) => r.id === current);
    btn.classList.toggle('off', !cur);
    btn.querySelector('.k').textContent = tx('server');
    const pinnedName = REGIONS.find((r) => r.id === pinned)?.name;
    const suffix = !pinned ? '' : current === pinned ? ` · ${tx('manual')}` : ` · ${tx('fallback').replace('{r}', pinnedName)}`;
    btn.querySelector('.v').textContent = cur ? `${cur.name} · ${cur.ms} ms${suffix}` : tx('none');
    pop.querySelector('h3').textContent = tx('title');
    pop.querySelector('p').textContent = tx(pinned ? 'noteManual' : 'noteAuto');
    pop.querySelectorAll('.region-pick button').forEach((b) => {
      if (!b.dataset.pin) b.textContent = tx('auto');
      b.setAttribute('aria-pressed', String((b.dataset.pin || null) === pinned));
    });
    pop.querySelector('tbody').innerHTML = (results.length ? results : REGIONS).map((r) => {
      const cls = r.id === current ? 'on' : r.ok === false ? 'down' : '';
      const ms = r.ok ? `${r.ms} ms` : r.ok === false ? tx('down') : '…';
      const n = r.ok ? `${r.reports} ${tx('reports')}` : '';
      return `<tr class="${cls}"><td>${r.id === current ? '▸ ' : ''}${r.name} <span class="place">${r.place}</span></td><td>${ms}</td><td>${n}</td></tr>`;
    }).join('');
  }

  function mount() {
    const host = document.querySelector('.topbar .right, .bar-right');
    if (host) host.prepend(wrap);
    render();
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', mount); else mount();
  new MutationObserver(render).observe(document.documentElement, { attributes: true, attributeFilter: ['lang'] });

  const ready = probe();
  setInterval(probe, PROBE_MS);

  return {
    ready,
    /** URL of a Dashboard API path (e.g. '/api/reports') on the closest region. */
    url: (path) => (current ? `/region/${current}${path}` : `/dashboard${path}`),
    /** Call when a read failed: re-check right away so the next read goes to a live region. */
    failed: () => probe(),
  };
})();
