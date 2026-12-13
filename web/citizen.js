// Citizen app: browse open reports, report a problem (pin first, then form), follow "My reports".
// Reads from the closest Dashboard region (region.js), writes to the Report Service (/api).
(() => {
  'use strict';

  const CENTER = [45.7537, 21.2257];
  const RADIUS_M = 100; // same radius the Dashboard and the triage agent use for duplicates
  const POLL_MS = 5000;
  const MAX_PHOTO = 5 * 1024 * 1024;
  const PHOTO_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
  const TYPES = ['ROAD_HAZARD', 'PEDESTRIAN_HAZARD', 'LIGHTING', 'WASTE_CLEANLINESS', 'OTHER'];
  const STATUSES = ['NEW', 'ASSIGNED', 'FIXED'];
  const SEVERITIES = ['HIGH', 'MEDIUM', 'LOW', 'NONE'];
  const MINE_KEY = 'cityissues.myReports';

  const $ = (id) => document.getElementById(id);
  const state = {
    lang: new URLSearchParams(location.search).get('lang') || localStorage.getItem('lang') || 'en',
    reports: new Map(),
    mine: JSON.parse(localStorage.getItem(MINE_KEY) || '[]'),
    show: { st: new Set(['NEW', 'ASSIGNED']), sv: new Set(SEVERITIES) },
    detailId: null,
    draft: null,
  };

  // ---------- helpers ----------
  const t = (key, vars) => {
    const pick = (d) => key.split('.').reduce((o, k) => (o ? o[k] : undefined), d);
    let s = pick(I18N[state.lang] || I18N.en) ?? pick(I18N.en) ?? key;
    if (vars) for (const [k, v] of Object.entries(vars)) s = s.replace(`{${k}}`, v);
    return s;
  };
  const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const code = (id) => `TM-${String(id).padStart(3, '0')}`;
  const icon = (name) => `<svg class="ic" aria-hidden="true"><use href="#i-${name}"/></svg>`;
  const when = (iso) => new Date(iso).toLocaleString(state.lang === 'ro' ? 'ro-RO' : 'en-GB',
    { timeZone: 'Europe/Bucharest', day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  const metres = (a, b) => {
    const R = 6371000, r = Math.PI / 180, dLa = (b[0] - a[0]) * r, dLo = (b[1] - a[1]) * r;
    const h = Math.sin(dLa / 2) ** 2 + Math.cos(a[0] * r) * Math.cos(b[0] * r) * Math.sin(dLo / 2) ** 2;
    return 2 * R * Math.asin(Math.sqrt(h));
  };
  const sevKey = (r) => r.severity || 'NONE';
  const sevLabel = (k) => (k === 'NONE' ? t('cNotAssessed') : t('sev.' + k));

  async function api(path, opts) {
    const res = await fetch(path, opts);
    if (!res.ok) {
      let detail = `${res.status} ${res.statusText}`;
      try { const body = await res.json(); detail = body.detail || body.title || detail; } catch { /* not JSON */ }
      if (res.status === 413) detail = t('errPhotoSize');
      const err = new Error(detail); err.status = res.status; throw err;
    }
    return res.status === 204 ? null : res.json();
  }

  // ---------- map ----------
  const map = L.map('map').setView(CENTER, 14);
  L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19, className: 'dark-tiles',
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
  }).addTo(map);
  map.zoomControl.setPosition('topright');
  const zoomClass = () => map.getContainer().classList.toggle('z-street', map.getZoom() >= 16);
  map.on('zoomend', zoomClass); zoomClass();
  const layer = L.layerGroup().addTo(map);

  function renderMarkers() {
    layer.clearLayers();
    for (const r of state.reports.values()) {
      if (r.status === 'MERGED') continue; // a merged report lives on inside the one it was merged into
      if (!state.show.st.has(r.status) || !state.show.sv.has(sevKey(r))) continue;
      const cls = `mk ${r.severity ? 's-' + r.severity : ''} ${r.status} ${state.mine.includes(r.id) ? 'mine' : ''}`;
      L.marker([r.lat, r.lon], {
        icon: L.divIcon({ className: '', iconSize: [28, 28], iconAnchor: [14, 14], html: `<span class="${cls}">${icon(r.issueType)}</span>` }),
        title: `${code(r.id)} · ${t('type.' + r.issueType)}`, keyboard: true,
      }).on('click', (e) => { L.DomEvent.stopPropagation(e); openDetail(r.id); }).addTo(layer);
    }
  }

  // ---------- filters + legend ----------
  function renderFilters() {
    $('f-status').innerHTML = STATUSES.map((s) =>
      `<button type="button" class="chip f-${s}" data-st="${s}" aria-pressed="${state.show.st.has(s)}"><i></i>${t('status.' + s)}</button>`).join('');
    $('f-severity').innerHTML = SEVERITIES.map((s) =>
      `<button type="button" class="chip sv s-${s}" data-sv="${s}" aria-pressed="${state.show.sv.has(s)}"><i></i><span>${esc(sevLabel(s))}</span></button>`).join('');
    $('legend').innerHTML = ['HIGH', 'MEDIUM', 'LOW'].map((k) => `<span class="sv s-${k}"><i></i>${esc(t('sev.' + k))}</span>`).join('')
      + `<span><i></i>${esc(t('cLegendPending'))}</span><span class="area"><i></i>${esc(t('cLegendArea'))}</span>`;
    document.documentElement.style.setProperty('--legend-h', $('legend').offsetHeight + 'px');
  }
  $('column').addEventListener('click', (e) => {
    const ch = e.target.closest('.chip'); if (!ch) return;
    const [set, key] = ch.dataset.st ? [state.show.st, ch.dataset.st] : [state.show.sv, ch.dataset.sv];
    set.has(key) ? set.delete(key) : set.add(key);
    ch.setAttribute('aria-pressed', set.has(key));
    renderMarkers();
  });

  // ---------- my reports (remembered in this browser) ----------
  function renderMine() {
    const mine = state.mine.map((id) => state.reports.get(id)).filter(Boolean).sort((a, b) => b.id - a.id);
    $('mine-n').textContent = mine.length;
    $('mine').innerHTML = mine.length
      ? mine.map((r) => {
          const st = r.status === 'MERGED' ? t('cCombined', { code: code(r.mergedIntoId) }) : t('status.' + r.status);
          return `<button type="button" class="mine-item" role="listitem" data-id="${r.id}">
            <span class="c">${code(r.id)} · ${esc(st)}</span><span class="t">${esc(t('type.' + r.issueType))}</span>${icon('right')}</button>`;
        }).join('')
      : `<p class="empty">${esc(t('cNoMine'))}</p>`;
  }
  function setMineOpen(open) {
    const b = $('mine-btn');
    b.setAttribute('aria-expanded', open);
    b.setAttribute('aria-label', t(open ? 'cHideMine' : 'cShowMine'));
    b.querySelector('use').setAttribute('href', open ? '#i-down' : '#i-right');
    $('mine').hidden = !open;
    $('column').classList.toggle('open', open);
  }
  $('mine-btn').addEventListener('click', () => setMineOpen($('mine-btn').getAttribute('aria-expanded') !== 'true'));
  $('mine').addEventListener('click', (e) => {
    const it = e.target.closest('.mine-item'); if (!it) return;
    let r = state.reports.get(+it.dataset.id);
    if (r?.status === 'MERGED' && state.reports.get(r.mergedIntoId)) r = state.reports.get(r.mergedIntoId);
    if (!r) return;
    map.flyTo([r.lat, r.lon], 16, { duration: .6 });
    openDetail(r.id);
  });

  // ---------- drawers ----------
  const syncDrawers = () => document.body.classList.toggle('drawer-open', !!document.querySelector('.drawer.open'));
  function closeDrawers() { document.querySelectorAll('.drawer').forEach((d) => d.classList.remove('open')); state.detailId = null; $('hint').hidden = true; syncDrawers(); }
  document.addEventListener('click', (e) => { if (e.target.closest('[data-close]')) closeDrawers(); });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeDrawers(); });

  function stepper(status) {
    const i = { NEW: 0, ASSIGNED: 1, FIXED: 2 }[status] ?? 0;
    return `<div class="steps">${STATUSES.map((s, k) =>
      `<span class="${k < i ? 'done' : k === i ? 'cur' : ''}"><i></i>${esc(t('status.' + s))}</span>`).join('<b></b>')}</div>`;
  }

  function openDetail(id) {
    const r = state.reports.get(id); if (!r) return;
    closeDrawers();
    state.detailId = id;
    const d = $('detail-drawer');
    d.innerHTML = `<div class="dhead"><h2>${esc(t('type.' + r.issueType))}</h2>
        <button type="button" class="btn ghost" data-close aria-label="${esc(t('cClose'))}">${icon('x')}</button></div>
      ${r.photoUrl
        ? `<a class="photo" href="${esc(r.photoUrl)}" target="_blank" rel="noopener" title="${esc(t('openPhoto'))}"><img src="${esc(r.photoUrl)}" alt="${esc(t('photo'))} ${code(r.id)}"></a>`
        : `<div class="photo none">${esc(t('cNoPhoto'))}</div>`}
      ${stepper(r.status)}
      <dl class="facts">
        <dt>${esc(t('kReport'))}</dt><dd class="mono">${code(r.id)}</dd>
        <dt>${esc(t('kType'))}</dt><dd>${esc(t('type.' + r.issueType))}</dd>
        <dt>${esc(t('cReported'))}</dt><dd>${esc(when(r.createdAt))}</dd>
        <dt>${esc(t('severity'))}</dt><dd>${esc(r.severity ? t('sev.' + r.severity) : t('cNotAssessedYet'))}</dd>
        <dt>${esc(t('kWhat'))}</dt><dd>${esc(r.description)}</dd>
      </dl>`;
    d.classList.add('open'); syncDrawers();
    map.panTo([r.lat, r.lon]);
  }

  // ---------- pin first, then report ----------
  let pinMarker = null, pinArea = null, picking = false;
  const nearCount = (ll) => [...state.reports.values()]
    .filter((r) => r.status === 'NEW' || r.status === 'ASSIGNED')
    .filter((r) => metres([ll.lat, ll.lng], [r.lat, r.lon]) <= RADIUS_M).length;

  function setPin(ll) {
    state.draft = { lat: +ll.lat.toFixed(5), lon: +ll.lng.toFixed(5) };
    if (!pinMarker) {
      pinMarker = L.marker(ll, {
        draggable: true, keyboard: false,
        icon: L.divIcon({ className: '', iconSize: [22, 30], iconAnchor: [11, 30], popupAnchor: [0, -30],
          html: '<span class="draftpin"><svg viewBox="0 0 24 24"><path d="M12 22s-8-7.5-8-13a8 8 0 0 1 16 0c0 5.5-8 13-8 13z"/><circle cx="12" cy="9" r="3" fill="#111213"/></svg></span>' }),
      }).addTo(map);
      pinMarker.on('dragend', () => { setPin(pinMarker.getLatLng()); });
      pinArea = L.circle(ll, { radius: RADIUS_M, color: '#c6f432', weight: 1.5, dashArray: '5 5', fillColor: '#c6f432', fillOpacity: .08, interactive: false }).addTo(map);
    }
    pinMarker.setLatLng(ll); pinArea.setLatLng(ll);
    renderPinText();
    return nearCount(ll);
  }
  function clearPin() {
    pinMarker?.remove(); pinArea?.remove(); pinMarker = pinArea = null; state.draft = null; renderPinText();
  }
  function renderPinText() {
    const el = $('pin-status'), area = $('area');
    el.classList.toggle('set', !!state.draft);
    $('pin-text').textContent = state.draft ? t('cPinned', { lat: state.draft.lat.toFixed(5), lon: state.draft.lon.toFixed(5) }) : t('cTapMap');
    area.hidden = !state.draft;
    if (state.draft) {
      const n = nearCount({ lat: state.draft.lat, lng: state.draft.lon });
      area.textContent = n ? t('cNear', { n }) : t('cNearNone');
    }
  }

  map.on('click', (e) => {
    const n = setPin(e.latlng);
    $('hint').hidden = true;
    if (map.getZoom() < 16) map.setView(e.latlng, 16);
    if (picking || $('form-drawer').classList.contains('open')) { openForm(); return; }
    pinMarker.bindPopup(`<div class="pinpop"><p>${esc(n ? t('cNearShort', { n }) : t('cNearNone'))}</p>
      <button type="button" class="btn primary" data-report-here>${icon('plus')}${esc(t('cReportHere'))}</button></div>`, { closeButton: false }).openPopup();
  });
  document.addEventListener('click', (e) => { if (e.target.closest('[data-report-here]')) openForm(); });
  $('fab').addEventListener('click', openForm);

  function openForm() {
    closeDrawers(); map.closePopup();
    $('form-drawer').classList.add('open'); syncDrawers();
    picking = !state.draft;
    $('hint').hidden = !picking;
    renderPinText();
  }

  // ---------- report form ----------
  function renderTypes() {
    const current = document.querySelector('input[name="type"]:checked')?.value;
    $('types').innerHTML = TYPES.map((k) =>
      `<label class="type"><input type="radio" name="type" value="${k}" ${k === current ? 'checked' : ''}>${icon(k)}<span>${esc(t('type.' + k))}</span></label>`).join('');
  }
  const setMsg = (text, kind = '') => { const m = $('form-msg'); m.textContent = text; m.className = `msg ${kind}`; };

  $('photo').addEventListener('change', () => {
    const f = $('photo').files[0];
    if (!f) return clearPhoto();
    if (!PHOTO_TYPES.includes(f.type)) { clearPhoto(); return setMsg(t('errPhotoType'), 'err'); }
    if (f.size > MAX_PHOTO) { clearPhoto(); return setMsg(t('errPhotoSize'), 'err'); }
    const prev = $('photo-preview');
    if (prev.dataset.url) URL.revokeObjectURL(prev.dataset.url);
    prev.dataset.url = URL.createObjectURL(f);
    prev.style.backgroundImage = `url("${prev.dataset.url}")`;
    prev.hidden = false; $('photo-clear').hidden = false;
    $('photo-name').textContent = `${f.name} · ${(f.size / 1048576).toFixed(1)} MB`;
    setMsg('');
  });
  function clearPhoto() {
    $('photo').value = '';
    const prev = $('photo-preview');
    if (prev.dataset.url) URL.revokeObjectURL(prev.dataset.url);
    delete prev.dataset.url; prev.hidden = true; prev.style.backgroundImage = '';
    $('photo-clear').hidden = true;
    $('photo-name').textContent = `${t('cOptional')} · ${t('photoHint')}`;
  }
  $('photo-clear').addEventListener('click', clearPhoto);

  $('report-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const type = document.querySelector('input[name="type"]:checked')?.value;
    const desc = $('desc').value.trim();
    if (!state.draft) { picking = true; $('hint').hidden = false; return setMsg(t('errPin'), 'err'); }
    if (!type) return setMsg(t('errType'), 'err');
    if (!desc) { $('desc').focus(); return setMsg(t('errDesc'), 'err'); }
    const fd = new FormData();
    fd.append('issueType', type); fd.append('description', desc);
    fd.append('lat', state.draft.lat); fd.append('lon', state.draft.lon);
    if ($('photo').files[0]) fd.append('photo', $('photo').files[0]);
    const btn = $('send'); btn.disabled = true; btn.textContent = t('sending');
    try {
      const r = await api('/api/reports', { method: 'POST', body: fd });
      state.mine = [...new Set([...state.mine, r.id])];
      localStorage.setItem(MINE_KEY, JSON.stringify(state.mine));
      setMsg(t('cSent', { code: code(r.id) }), 'ok');
      $('report-form').reset(); clearPhoto(); clearPin(); picking = false;
      setTimeout(refresh, 800);
    } catch (err) {
      setMsg(err.status ? `${t('errServer')} ${err.message}` : t('errNetwork'), 'err');
    } finally {
      btn.disabled = false; btn.textContent = t('cSend');
    }
  });

  // ---------- data ----------
  let inFlight = false;
  async function refresh() {
    if (inFlight) return; inFlight = true;
    try {
      const reports = await api(Region.url('/api/reports'));
      state.reports = new Map(reports.map((r) => [r.id, r]));
      // forget ids that no longer exist (e.g. deleted test reports)
      state.mine = state.mine.filter((id) => state.reports.has(id));
      localStorage.setItem(MINE_KEY, JSON.stringify(state.mine));
      renderMarkers(); renderMine();
      if (state.detailId && $('detail-drawer').classList.contains('open')) openDetail(state.detailId);
      if (state.draft) renderPinText();
    } catch { Region.failed(); /* keep the last data; the next poll retries */ } finally { inFlight = false; }
  }

  // ---------- language ----------
  function applyLang() {
    document.documentElement.lang = state.lang;
    $('lang').value = state.lang;
    document.querySelectorAll('[data-i18n]').forEach((el) => { el.textContent = t(el.dataset.i18n); });
    document.querySelectorAll('[data-i18n-title]').forEach((el) => { el.title = t(el.dataset.i18nTitle); });
    $('desc').placeholder = state.lang === 'ro' ? 'De exemplu: groapă adâncă pe banda din dreapta, lângă stația de tramvai' : 'For example: deep pothole in the right lane, next to the tram stop';
    renderTypes(); renderFilters(); renderMine(); renderMarkers(); renderPinText();
    if (!$('photo').files[0]) $('photo-name').textContent = `${t('cOptional')} · ${t('photoHint')}`;
    setMineOpen($('mine-btn').getAttribute('aria-expanded') === 'true');
    if (state.detailId) openDetail(state.detailId);
  }
  $('lang').addEventListener('change', () => { state.lang = $('lang').value; localStorage.setItem('lang', state.lang); applyLang(); });
  addEventListener('resize', () => document.documentElement.style.setProperty('--legend-h', $('legend').offsetHeight + 'px'));

  applyLang();
  Region.ready.then(refresh);
  addEventListener('region-change', refresh); // switched server: reload from the new one right away
  setInterval(refresh, POLL_MS);
})();
