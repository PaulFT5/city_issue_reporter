// City Issue Reporter web app: map, citizen form, admin proposals, live activity log.
// Reads come from the closest Dashboard region (region.js); writes go to the Report Service (/api).
(() => {
  'use strict';

  const CENTER = [45.7537, 21.2257];
  const ZOOM = 14;
  const POLL_MS = 5000;
  const MAX_PHOTO = 5 * 1024 * 1024;
  const PHOTO_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
  const TYPES = ['ROAD_HAZARD', 'PEDESTRIAN_HAZARD', 'LIGHTING', 'WASTE_CLEANLINESS', 'OTHER'];
  const STATUSES = ['NEW', 'ASSIGNED', 'FIXED', 'MERGED'];
  const CREWS = ['ROADS', 'LIGHTING', 'SANITATION'];

  const $ = (id) => document.getElementById(id);
  const state = {
    lang: new URLSearchParams(location.search).get('lang') || localStorage.getItem('lang') || 'en',
    tab: 'citizen',
    reports: new Map(),
    proposals: [],
    stats: null,
    crews: [],
    // ?show=all or ?show=NEW,FIXED overrides the default status filter (handy for demos)
    show: new Set(((q) => (q === 'all' ? STATUSES : q ? q.toUpperCase().split(',') : ['NEW', 'ASSIGNED']))(new URLSearchParams(location.search).get('show'))),
    draft: null,
    selected: null,
    hover: null,
    edits: {}, // proposal id -> { severity, priority } chosen by the admin
    loaded: false,
    online: true,
    lastSync: null,
  };

  // ---------- helpers ----------
  const t = (key, vars) => {
    const dict = I18N[state.lang] || I18N.en;
    let s = key.split('.').reduce((o, k) => (o ? o[k] : undefined), dict);
    if (s === undefined) s = key.split('.').reduce((o, k) => (o ? o[k] : undefined), I18N.en) ?? key;
    if (vars) for (const [k, v] of Object.entries(vars)) s = s.replace(`{${k}}`, v);
    return s;
  };
  const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const code = (id) => `TM-${String(id).padStart(3, '0')}`;
  const icon = (name, cls = 'ic') => `<svg class="${cls}" aria-hidden="true"><use href="#i-${name}"/></svg>`;
  const locale = () => (state.lang === 'ro' ? 'ro-RO' : 'en-GB');
  const clock = (d) => d.toLocaleTimeString(locale(), { timeZone: 'Europe/Bucharest', hour: '2-digit', minute: '2-digit', second: '2-digit' });
  const when = (iso) => new Date(iso).toLocaleString(locale(), { timeZone: 'Europe/Bucharest', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
  const metres = (a, b) => {
    const R = 6371000, rad = Math.PI / 180;
    const dLat = (b.lat - a.lat) * rad, dLon = (b.lon - a.lon) * rad;
    const h = Math.sin(dLat / 2) ** 2 + Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin(dLon / 2) ** 2;
    return Math.round(2 * R * Math.asin(Math.sqrt(h)));
  };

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
  const map = L.map('map', { zoomControl: true, attributionControl: true }).setView(CENTER, ZOOM);
  L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 19, className: "dark-tiles",
    attribution: "&copy; <a href=\"https://www.openstreetmap.org/copyright\">OpenStreetMap</a> contributors",
  }).addTo(map);
  map.zoomControl.setPosition('topright');
  const zoomClass = () => map.getContainer().classList.toggle('z-street', map.getZoom() >= 16);
  map.on('zoomend', zoomClass); zoomClass();
  const markers = new Map();
  let draftMarker = null;

  const markerIcon = (r, extra = '') => L.divIcon({
    className: '', iconSize: [28, 28], iconAnchor: [14, 14], popupAnchor: [0, -14],
    html: `<span class="mk s-${r.severity} ${r.status} ${extra}" title="${esc(code(r.id))}">${icon(r.issueType)}</span>`,
  });

  function stepper(r) {
    if (r.status === 'MERGED') {
      return lifecycle(0, { mergedInto: r.mergedIntoId });
    }
    return lifecycle({ NEW: 0, ASSIGNED: 1, FIXED: 2 }[r.status]);
  }

  // Main line New → Assigned → Fixed; a merge leaves the line as a branch under New.
  function lifecycle(idx, { mergedInto, assignedLabel } = {}) {
    const main = ['NEW', 'ASSIGNED', 'FIXED'].map((s, i) => {
      const cls = mergedInto ? (i === 0 ? 'done' : 'off') : i < idx ? 'done' : i === idx ? 'cur' : '';
      const label = s === 'ASSIGNED' && assignedLabel ? assignedLabel : t('status.' + s);
      return `<span class="${cls}"><i></i>${esc(label)}</span>`;
    }).join('<b></b>');
    const branch = mergedInto ? `<div class="branch"><span class="cur"><i></i>${esc(t('mergedInto', { code: code(mergedInto) }))}</span></div>` : '';
    return `<div class="life"><div class="steps">${main}</div>${branch}</div>`;
  }

  function popupHtml(r) {
    const photo = r.photoUrl
      ? `<a class="pop-photo" href="${esc(r.photoUrl)}" target="_blank" rel="noopener" title="${esc(t('openPhoto'))}"><img src="${esc(r.photoUrl)}" alt="${esc(t('photo'))} ${esc(code(r.id))}" loading="lazy"></a>` : '';
    const crew = r.crew ? ` · ${t('crew')}: ${t('crewName.' + r.crew)}${r.priority ? `, P${r.priority}` : ''}` : '';
    return `${photo}<div class="pop-body">
      <span class="pop-code">${icon(r.issueType)}${esc(code(r.id))} · ${esc(t('type.' + r.issueType))}</span>
      <span class="pop-desc">${esc(r.description)}</span>
      ${stepper(r)}
      <span class="pop-meta">${t('created')} ${esc(when(r.createdAt))} · ${t('severity')}: ${r.severity ? t('sev.' + r.severity) : t('notAssessed')}${esc(crew)}</span>
    </div>`;
  }

  function renderMarkers() {
    const highlight = new Set(state.tab === 'admin' ? [...selectedProposalIds(), ...hoverIds()] : []);
    for (const r of state.reports.values()) {
      const visible = state.show.has(r.status) || highlight.has(r.id);
      let m = markers.get(r.id);
      if (!visible) { if (m) { m.remove(); markers.delete(r.id); } continue; }
      const extra = highlight.has(r.id) ? 'hl' : '';
      const key = `${r.status}|${r.issueType}|${r.severity}|${extra}|${state.lang}|${r.crew}|${r.priority}`;
      if (!m) {
        m = L.marker([r.lat, r.lon], { icon: markerIcon(r, extra), keyboard: true, title: code(r.id) }).addTo(map);
        m.bindPopup(() => popupHtml(state.reports.get(r.id)));
        markers.set(r.id, m);
      } else if (m._key !== key) {
        m.setIcon(markerIcon(r, extra));
      }
      m._key = key;
      m.setZIndexOffset(extra ? 1000 : r.status === 'MERGED' ? 500 : 0);
    }
    for (const id of [...markers.keys()]) if (!state.reports.has(id)) { markers.get(id).remove(); markers.delete(id); }
  }

  function pulse(id) {
    const el = markers.get(id)?.getElement()?.querySelector('.mk');
    if (!el) return;
    el.classList.remove('pulse'); void el.offsetWidth; el.classList.add('pulse');
  }

  map.on('click', (e) => {
    if (state.tab !== 'citizen') return;
    state.draft = { lat: +e.latlng.lat.toFixed(5), lon: +e.latlng.lng.toFixed(5) };
    if (!draftMarker) draftMarker = L.marker(e.latlng, { icon: L.divIcon({ className: '', html: '<span class="draft"></span>', iconSize: [18, 18], iconAnchor: [9, 9] }), interactive: false }).addTo(map);
    else draftMarker.setLatLng(e.latlng);
    renderPin();
    setMsg('');
  });

  // ---------- filters ----------
  function renderLegend() {
    $('map-legend').innerHTML = `<span class="hd">${t('severity')}</span>`
      + ['HIGH', 'MEDIUM', 'LOW'].map((k) => `<span class="sv s-${k}"><i></i>${t('sev.' + k)}</span>`).join('')
      + `<span class="st"><i></i>${t('status.NEW')} <i class="f"></i>${t('status.ASSIGNED')}</span>`
      + `<span class="st"><i class="x"></i>${t('status.FIXED')} <i class="d"></i>${t('status.MERGED')}</span>`;
  }

  function renderFilters() {
    const counts = Object.fromEntries(STATUSES.map((s) => [s, 0]));
    for (const r of state.reports.values()) counts[r.status]++;
    $('filters').innerHTML = `<legend class="sr">${t('filterLegend')}</legend>` + STATUSES.map((s) =>
      `<label class="chip"><input type="checkbox" value="${s}" ${state.show.has(s) ? 'checked' : ''}><span>${t('status.' + s)}</span><span class="n">${counts[s]}</span></label>`).join('');
  }
  $('filters').addEventListener('change', (e) => {
    if (e.target.checked) state.show.add(e.target.value); else state.show.delete(e.target.value);
    renderMarkers();
  });

  // ---------- stats + crews ----------
  function renderStats() {
    const s = state.stats; if (!s) return;
    const by = s.byStatus || {};
    $('s-open').textContent = (by.NEW || 0) + (by.ASSIGNED || 0);
    $('s-assigned').textContent = by.ASSIGNED || 0;
    $('s-fixed').textContent = by.FIXED || 0;
    $('s-today').textContent = s.createdToday ?? 0;
  }

  function renderCrews() {
    const max = Math.max(1, ...state.crews.map((c) => c.assigned + c.waitingNew));
    $('crews').innerHTML = CREWS.map((name) => {
      const c = state.crews.find((x) => x.crew === name) || { assigned: 0, waitingNew: 0 };
      return `<div class="crew"><span>${t('crewName.' + name)}</span>
        <span class="crew-bar" role="img" aria-label="${c.assigned} ${t('legendAssigned')}, ${c.waitingNew} ${t('legendWaiting')}"><i class="a" style="width:${(c.assigned / max) * 100}%"></i><i class="w" style="width:${(c.waitingNew / max) * 100}%"></i></span>
        <span class="mono">${c.assigned} · ${c.waitingNew}</span></div>`;
    }).join('');
  }

  // ---------- proposals ----------
  const idsOf = (id) => state.proposals.find((x) => x.id === id)?.reportIds || [];
  const selectedProposalIds = () => idsOf(state.selected);
  const hoverIds = () => idsOf(state.hover);

  // Summary line: codes in mono, words in the UI face. Plain text version for the activity log.
  function proposalSummary(p, html = false) {
    const c = (s) => (html ? `<span class="mono">${esc(s)}</span>` : s);
    const ids = p.reportIds.map(code);
    if (p.kind === 'MERGE') return `${c(ids[0])} + ${ids.slice(1).map((x) => c(x.slice(3))).join(' + ')}`;
    return `${c(ids[0])} → ${c('P' + p.priority)} ${html ? esc(t('crewName.' + p.crew)) : t('crewName.' + p.crew)}`;
  }

  // Evidence as key/value rows.
  function proposalFacts(p) {
    const rs = p.reportIds.map((id) => state.reports.get(id)).filter(Boolean);
    const row = (k, v, mono) => `<dt>${esc(k)}</dt><dd${mono ? ' class="mono"' : ''}>${esc(v)}</dd>`;
    if (p.kind === 'MERGE' && rs.length > 1) {
      const far = Math.max(...rs.slice(1).map((r) => metres(rs[0], r)));
      const types = [...new Set(rs.map((r) => t('type.' + r.issueType)))].join(', ');
      return row(t('kKeeps'), code(p.reportIds[0]), true) + row(t('kMerges'), p.reportIds.slice(1).map(code).join(', '), true)
        + row(t('kDistance'), `≤ ${far} m`, true) + row(t('kType'), types);
    }
    const r = rs[0];
    if (!r) return '';
    return row(t('kReport'), code(r.id), true) + row(t('kType'), t('type.' + r.issueType))
      + row(t('kCurrentSev'), r.severity ? t('sev.' + r.severity) : t('notAssessed')) + row(t('kWhat'), r.description);
  }

  function proposalOutcome(p) {
    if (p.kind === 'MERGE') return lifecycle(0, { mergedInto: p.reportIds[0] });
    return lifecycle(1, { assignedLabel: `${t('crewName.' + p.crew)} P${p.priority}` });
  }

  /** The proposal as it would be approved: the AI's values plus the admin's changes. */
  const effective = (p) => ({ ...p, ...(state.edits[p.id] || {}) });

  function adjustControls(p) {
    const e = effective(p);
    const sev = ['HIGH', 'MEDIUM', 'LOW'].map((k) => `<option value="${k}" ${e.severity === k ? 'selected' : ''}>${t('sev.' + k)}</option>`).join('');
    const pri = [1, 2, 3].map((n) => `<option value="${n}" ${+e.priority === n ? 'selected' : ''}>${t('p' + n)}</option>`).join('');
    return `<div class="adjust">
      <label><span class="label">${t('severity')}</span><select data-edit="severity">${e.severity ? '' : `<option value="" selected disabled>${t('choose')}</option>`}${sev}</select></label>
      <label><span class="label">${t('priority')}</span><select data-edit="priority">${pri}</select></label>
      <p class="hint">${t('adjustHint')}</p></div>`;
  }

  function renderProposals() {
    const list = $('proposals');
    const n = state.proposals.length;
    $('pending-count').textContent = n;
    $('pending-count').classList.toggle('on', n > 0);
    if (!n) { list.innerHTML = `<li class="empty">${t('noProposals')}</li>`; return; }
    if (!state.proposals.some((p) => p.id === state.selected)) state.selected = state.proposals[0].id;
    list.innerHTML = state.proposals.map((p) => {
      const sel = p.id === state.selected;
      const rs = p.reportIds.map((id) => state.reports.get(id)).filter(Boolean);
      const crew = p.kind === 'MERGE' ? rs[0]?.suggestedCrew : null; // dispatch names its crew in the summary
      const thumbs = rs.filter((r) => r.photoUrl).map((r) =>
        `<a href="${esc(r.photoUrl)}" target="_blank" rel="noopener"><img src="${esc(r.photoUrl)}" alt="${esc(t('photo'))} ${esc(code(r.id))}" loading="lazy"></a>`).join('');
      return `<li class="prop ${sel ? 'sel' : ''}" data-id="${p.id}" tabindex="0" aria-selected="${sel}">
        <div class="prop-head">
          <span class="prop-kind">${icon(p.kind === 'MERGE' ? 'merge' : 'truck')}${t(p.kind === 'MERGE' ? 'merge' : 'dispatch').toUpperCase()} #${p.id}</span>
          <span class="prop-sum">${proposalSummary(p, true)}</span>
          ${crew ? `<span class="tag">${t('crewName.' + crew)}</span>` : ''}
        </div>
        <div class="prop-detail">
          <p class="prop-reason">${esc(p.reason)}</p>
          <dl class="facts">${proposalFacts(p)}</dl>
          ${p.kind === 'DISPATCH' ? adjustControls(p) : ''}
          <div class="outcome"><span class="label">${t('ifApproved')}</span>${proposalOutcome(effective(p))}</div>
          ${thumbs ? `<div class="thumbs">${thumbs}</div>` : ''}
          <div class="prop-actions">
            <button type="button" class="btn btn-primary" data-act="approve">${icon('check')}${t('approve')}</button>
            <button type="button" class="btn btn-danger" data-act="reject">${icon('x')}${t('reject')}</button>
          </div>
        </div></li>`;
    }).join('');
  }

  function focusProposal(id, pan) {
    if (state.selected === id) return;
    state.selected = id;
    renderProposals(); renderMarkers();
    if (pan) fitSelected();
    $('proposals').querySelector(`[data-id="${id}"]`)?.focus({ preventScroll: true });
  }

  // Admin changes to severity / priority survive the 5 s refresh.
  $('proposals').addEventListener('change', (e) => {
    const sel = e.target.closest('select[data-edit]'); if (!sel) return;
    const id = +sel.closest('.prop').dataset.id;
    state.edits[id] = { ...(state.edits[id] || {}), [sel.dataset.edit]: sel.dataset.edit === 'priority' ? +sel.value : sel.value };
    renderProposals();
  });

  // Hover or keyboard focus on a proposal lights its pins without changing the selection.
  const setHover = (id) => { if (state.hover !== id) { state.hover = id; renderMarkers(); } };
  $('proposals').addEventListener('mouseover', (e) => setHover(+e.target.closest('.prop')?.dataset.id || null));
  $('proposals').addEventListener('mouseleave', () => setHover(null));
  $('proposals').addEventListener('focusin', (e) => setHover(+e.target.closest('.prop')?.dataset.id || null));
  $('proposals').addEventListener('focusout', () => setHover(null));

  function fitSelected() {
    const pts = selectedProposalIds().map((id) => state.reports.get(id)).filter(Boolean).map((r) => [r.lat, r.lon]);
    if (pts.length) map.fitBounds(pts, { maxZoom: 16, padding: [80, 80] });
    return pts.length > 0;
  }

  $('proposals').addEventListener('click', async (e) => {
    const li = e.target.closest('.prop'); if (!li) return;
    const id = +li.dataset.id;
    const btn = e.target.closest('button[data-act]');
    if (!btn) { focusProposal(id, true); return; }
    const act = btn.dataset.act;
    const p = state.proposals.find((x) => x.id === id);
    const eff = p ? effective(p) : {};
    let opts = { method: 'POST' };
    let note = '';
    if (act === 'approve' && p?.kind === 'DISPATCH') {
      if (!eff.severity) { alertInline(li, t('errChooseSev')); return; }
      opts = { method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ severity: eff.severity, priority: +eff.priority }) };
      const changes = [];
      if (eff.severity !== p.severity) changes.push(`${t('severity')} ${p.severity ? t('sev.' + p.severity) : '–'} → ${t('sev.' + eff.severity)}`);
      if (+eff.priority !== p.priority) changes.push(`P${p.priority} → P${eff.priority}`);
      if (changes.length) note = ` (${t('changedBy')}: ${changes.join(', ')})`;
    }
    li.querySelectorAll('button').forEach((b) => (b.disabled = true));
    try {
      await api(`/api/proposals/${id}/${act}`, opts);
      log(act === 'approve' ? 'ProposalApproved' : 'ProposalRejected', `#${id}${note}`, true);
      delete state.edits[id];
      state.selected = null;
      await refresh();
    } catch (err) {
      li.querySelectorAll('button').forEach((b) => (b.disabled = false));
      alertInline(li, `${t('errDecide')} ${err.message}`);
    }
  });
  $('proposals').addEventListener('keydown', (e) => {
    const li = e.target.closest('.prop'); if (!li || e.target !== li) return;
    if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); focusProposal(+li.dataset.id, true); }
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      const sib = e.key === 'ArrowDown' ? li.nextElementSibling : li.previousElementSibling;
      if (sib?.dataset.id) focusProposal(+sib.dataset.id, true);
    }
  });
  function alertInline(li, text) {
    let p = li.querySelector('.form-msg');
    if (!p) { p = document.createElement('p'); p.className = 'form-msg err'; p.setAttribute('role', 'alert'); li.querySelector('.prop-detail').prepend(p); }
    p.textContent = text;
  }

  // ---------- activity log ----------
  const KIND = { ReportCreated: 'k-new', ProposalCreated: 'k-new', CrewAssigned: 'k-assigned', ProposalApproved: 'k-fixed',
    ReportStatusChanged: 'k-fixed', ProposalRejected: 'k-rejected', ReportDeleted: 'k-rejected', TriageStarted: 'k-new', TriageFinished: 'k-fixed', TriageFailed: 'k-rejected', ReportsMerged: 'k-merged', Replay: 'k-merged' };
  const stamp = (d) => d.toLocaleString(locale(), { timeZone: 'Europe/Bucharest', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }).replace(',', '');
  function log(type, text, fresh = false, at = new Date(), append = false) {
    const li = document.createElement('li');
    li.className = `${KIND[type] || ''}${fresh ? ' new' : ''}`;
    li.innerHTML = `<time>${esc(stamp(at))}</time><span><em>${esc(type)}</em> ${esc(text)}</span>`;
    if (append) $('log').append(li); else $('log').prepend(li);
    while ($('log').children.length > 40) $('log').lastChild.remove();
    if (fresh) setTimeout(() => li.classList.remove('new'), 8000);
  }

  function replayHistory(n) {
    const events = [
      ...[...state.reports.values()].map((r) => ({ at: new Date(r.createdAt), type: 'ReportCreated', text: `${code(r.id)} ${t('type.' + r.issueType)}` })),
      ...state.proposals.map((p) => ({ at: new Date(p.createdAt), type: 'ProposalCreated', text: `#${p.id} ${proposalSummary(p)}` })),
    ].sort((a, b) => b.at - a.at).slice(0, 6);
    for (const e of events) log(e.type, e.text, false, e.at, true);
    log('Replay', t('logLoaded', { n }), false, new Date());
  }

  function diff(prevReports, prevProposals) {
    for (const r of state.reports.values()) {
      const old = prevReports.get(r.id);
      if (!old) { log('ReportCreated', `${code(r.id)} ${t('type.' + r.issueType)}`, true); pulse(r.id); continue; }
      if (old.status !== r.status) {
        if (r.status === 'MERGED') log('ReportsMerged', `${code(r.id)} → ${code(r.mergedIntoId)}`, true);
        else if (r.status === 'ASSIGNED' && r.crew) log('CrewAssigned', `${code(r.id)} → ${t('crewName.' + r.crew)} P${r.priority}`, true);
        else log('ReportStatusChanged', `${code(r.id)} ${t('status.' + old.status)} → ${t('status.' + r.status)}`, true);
        pulse(r.id);
      } else if (old.crew !== r.crew || old.priority !== r.priority) {
        log('CrewAssigned', `${code(r.id)} → ${t('crewName.' + r.crew)} P${r.priority}`, true); pulse(r.id);
      }
    }
    for (const id of prevReports.keys()) if (!state.reports.has(id)) log('ReportDeleted', code(id), true);
    const before = new Set(prevProposals.map((p) => p.id));
    for (const p of state.proposals) if (!before.has(p.id)) log('ProposalCreated', `#${p.id} ${proposalSummary(p)}`, true);
  }

  // ---------- polling ----------
  let inFlight = false;
  async function refresh() {
    if (inFlight) return; inFlight = true;
    try {
      const [reports, stats, crews, proposals] = await Promise.all([
        api(Region.url('/api/reports')), api(Region.url('/api/stats')), api(Region.url('/api/crews/load')),
        api('/api/proposals?status=PENDING'),
      ]);
      const prevReports = state.reports, prevProposals = state.proposals;
      state.reports = new Map(reports.map((r) => [r.id, r]));
      state.stats = stats; state.crews = crews;
      state.proposals = proposals.sort((a, b) => a.id - b.id);
      renderMarkers(); renderFilters(); renderStats(); renderCrews(); renderProposals();
      if (state.loaded) diff(prevReports, prevProposals);
      else { replayHistory(reports.length); state.loaded = true; if (state.tab === 'admin') fitSelected(); }
      state.online = true; state.lastSync = new Date();
    } catch (err) {
      state.online = false; Region.failed();
    } finally {
      inFlight = false; renderLive();
    }
  }
  function renderLive() {
    $('live').classList.toggle('off', !state.online);
    $('live-text').textContent = state.online
      ? `${t('live')} · ${state.lastSync ? clock(state.lastSync) : '…'}`
      : t('offline');
  }

  // ---------- citizen form ----------
  function renderTypes() {
    const current = document.querySelector('input[name="type"]:checked')?.value;
    $('types').innerHTML = TYPES.map((k) =>
      `<label class="type"><input type="radio" name="type" value="${k}" ${k === current ? 'checked' : ''}>${icon(k)}<span>${t('type.' + k)}</span></label>`).join('');
  }
  function renderPin() {
    const el = $('pin-status');
    el.classList.toggle('set', !!state.draft);
    $('pin-text').textContent = state.draft
      ? `${t('pinSet')} ${state.draft.lat.toFixed(5)}, ${state.draft.lon.toFixed(5)}` : t('pinNone');
    $('map-hint').hidden = !!state.draft || state.tab !== 'citizen';
  }
  function setMsg(text, kind = '') { const m = $('form-msg'); m.textContent = text; m.className = `form-msg ${kind}`; }

  $('desc').addEventListener('input', () => { $('desc-count').textContent = `${$('desc').value.length} / 1000`; });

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
    $('photo-name').textContent = t('photoHint');
  }
  $('photo-clear').addEventListener('click', clearPhoto);

  $('report-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const type = document.querySelector('input[name="type"]:checked')?.value;
    const desc = $('desc').value.trim();
    if (!state.draft) return setMsg(t('errPin'), 'err');
    if (!type) return setMsg(t('errType'), 'err');
    if (!desc) { $('desc').focus(); return setMsg(t('errDesc'), 'err'); }
    const fd = new FormData();
    fd.append('issueType', type); fd.append('description', desc);
    fd.append('lat', state.draft.lat); fd.append('lon', state.draft.lon);
    if ($('photo').files[0]) fd.append('photo', $('photo').files[0]);
    const btn = $('submit'); btn.disabled = true; btn.textContent = t('sending');
    try {
      const r = await api('/api/reports', { method: 'POST', body: fd });
      setMsg(t('sent', { code: code(r.id) }), 'ok');
      $('report-form').reset(); clearPhoto(); $('desc-count').textContent = '0 / 1000';
      state.draft = null; draftMarker?.remove(); draftMarker = null; renderPin();
      setTimeout(refresh, 800);
    } catch (err) {
      setMsg(err.status ? `${t('errServer')} ${err.message}` : t('errNetwork'), 'err');
    } finally {
      btn.disabled = false; btn.textContent = t('submit');
    }
  });

  // ---------- triage now (agent runs in the background; we poll its latest run) ----------
  let triagePoll = null;
  function triageBusy(on) {
    $('triage').disabled = on;
    $('triage-label').textContent = t(on ? 'triaging' : 'triageNow');
  }
  function triageMsg(text, kind) { const m = $('triage-msg'); m.textContent = text; m.className = `form-msg ${kind}`; }

  async function runTriage() {
    triageBusy(true); triageMsg('', '');
    try {
      await api('/agent/api/run', { method: 'POST' });
      log('TriageStarted', t('triaging'), true);
    } catch (err) {
      if (err.status !== 409) { // 409: a run is already going; just follow it
        triageBusy(false);
        triageMsg(err.status === 503 ? t('triageNoKey') : err.status ? `${t('triageFailed')} ${err.message}` : t('triageOffline'), 'err');
        log('TriageFailed', err.status === 503 ? t('triageNoKey') : err.message, true);
        return;
      }
    }
    followRun();
  }

  function followRun() {
    clearInterval(triagePoll);
    triagePoll = setInterval(async () => {
      let run;
      try { run = await api('/agent/api/runs/latest'); } catch { return; }
      if (!run || run.status === 'RUNNING') return;
      clearInterval(triagePoll); triageBusy(false);
      await refresh();
      if (run.status === 'SUCCEEDED') {
        const n = run.proposalIds.length;
        triageMsg(run.reportsConsidered === 0 ? t('triageNothing') : t('triageDone', { n, s: run.durationSeconds ?? 0 }), 'ok');
        log('TriageFinished', `${run.merges} merge(s), ${run.dispatches} dispatch(es) · ${run.durationSeconds ?? 0} s`, true);
      } else {
        triageMsg(`${t('triageFailed')} ${run.error}`, 'err');
        log('TriageFailed', run.error || '', true);
      }
    }, 2000);
  }
  $('triage').addEventListener('click', runTriage);

  // A run may already be going (page reload, or the morning job): show it.
  (async () => {
    try {
      const run = await api('/agent/api/runs/latest');
      if (run && run.status === 'RUNNING') { triageBusy(true); followRun(); }
    } catch { /* agent not reachable yet; the button reports it when clicked */ }
  })();

  // ---------- tabs + language ----------
  function setTab(tab) {
    state.tab = tab;
    document.querySelectorAll('[role="tab"]').forEach((b) => b.setAttribute('aria-selected', String(b.dataset.tab === tab)));
    $('panel-citizen').hidden = tab !== 'citizen';
    $('panel-admin').hidden = tab !== 'admin';
    if (tab !== 'citizen') { draftMarker?.remove(); draftMarker = null; state.draft = null; }
    $('map').style.cursor = tab === 'citizen' ? 'crosshair' : '';
    renderPin(); renderMarkers();
    if (tab === 'admin') {
      fitSelected();
    }
    if (document.body.dataset.page !== 'admin') history.replaceState(null, '', tab === 'admin' ? '#admin' : '#');
  }
  document.querySelectorAll('[role="tab"]').forEach((b) => b.addEventListener('click', () => setTab(b.dataset.tab)));

  function applyLang() {
    document.documentElement.lang = state.lang;
    $('lang').value = state.lang;
    document.querySelectorAll('[data-i18n]').forEach((el) => {
      if (el.id === 'pin-text' || el.id === 'photo-name') return;
      el.textContent = t(el.dataset.i18n);
    });
    if (!$('photo').files[0]) $('photo-name').textContent = t('photoHint');
    $('desc').placeholder = state.lang === 'ro' ? 'De exemplu: groapă adâncă pe banda din dreapta, lângă stația de tramvai' : 'For example: deep pothole in the right lane, next to the tram stop';
    renderTypes(); renderPin(); renderFilters(); renderLegend(); renderCrews(); renderProposals(); renderLive();
    for (const m of markers.values()) m._key = null;
    renderMarkers();
  }
  $('lang').addEventListener('change', () => { state.lang = $('lang').value; localStorage.setItem('lang', state.lang); applyLang(); });

  // ---------- start ----------
  applyLang();
  setTab(document.body.dataset.page === 'admin' ? 'admin' : (location.hash === '#admin' ? 'admin' : 'citizen'));
  Region.ready.then(refresh);
  addEventListener('region-change', refresh); // switched server: reload from the new one right away
  setInterval(refresh, POLL_MS);
})();
