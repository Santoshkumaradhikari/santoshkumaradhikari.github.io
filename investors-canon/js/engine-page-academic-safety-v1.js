/* Canon Score Engine page: reads the form, calls CanonEngine.scoreCompany(),
   shows the result, saves companies in this browser, and exports/imports files. */
(function () {
  'use strict';
  var page = document.querySelector('.ce-page');
  if (!page || !window.CanonEngine || !window.CanonAcademicGate) { return; }
  var E = window.CanonEngine, G = window.CanonAcademicGate;
  var today = function () { var p = new Intl.DateTimeFormat('en-CA', { year:'numeric', month:'2-digit', day:'2-digit', timeZone:'Asia/Kathmandu' }).formatToParts(new Date()); var a={}; p.forEach(function(x){a[x.type]=x.value;}); return a.year+'-'+a.month+'-'+a.day; };
  var KEY = 'canon-engine-v1.6.1-rc1'; // same key as rc1: only typed inputs are stored, and they are scored again on opening
  var bar = page.querySelector('.ce-bar');
  var nameInput = document.getElementById('ce-company');
  var saved = document.getElementById('ce-saved');
  var summary = page.querySelector('.ce-summary');
  var resultBox = page.querySelector('.ce-result');
  var tbody = page.querySelector('.ce-tbody');
  var sizeBox = page.querySelector('.ce-size');
  var answerBox = page.querySelector('.ce-answer');
  var fields = Array.prototype.slice.call(page.querySelectorAll('[data-k]'));
  var statuses = Array.prototype.slice.call(page.querySelectorAll('[data-status]'));
  bar.hidden = false;

  var header = document.querySelector('.site-header');
  function setTop() { document.documentElement.style.setProperty('--ce-top', Math.round(header ? header.getBoundingClientRect().height : 0) + 'px'); }
  setTop(); window.addEventListener('resize', setTop);

  function esc(s) { return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;'); }
  function rs(v) { return 'Rs ' + Math.floor(v).toLocaleString('en-IN'); }
  function load() { try { return JSON.parse(localStorage.getItem(KEY)) || {}; } catch (e) { return {}; } }
  function store() { try { localStorage.setItem(KEY, JSON.stringify(db)); } catch (e) { /* private mode */ } }
  var rawDb = load();
  var db = {companies:Object.create(null),last:''};
  if (rawDb && rawDb.companies && typeof rawDb.companies === 'object' && !Array.isArray(rawDb.companies)) {
    Object.keys(rawDb.companies).forEach(function(k){db.companies[k]=rawDb.companies[k];});
    db.last = typeof rawDb.last === 'string' ? rawDb.last : '';
  }
  var current = db.last;

  /* ---------- read and write the form ---------- */
  function readForm() {
    var o = { status: {} };
    fields.forEach(function (el) {
      var k = el.getAttribute('data-k'), i = el.getAttribute('data-i');
      var v = el.type === 'checkbox' ? el.checked : el.value;
      if (i !== null) { o[k] = o[k] || []; o[k][+i] = v; } else { o[k] = v; }
    });
    statuses.forEach(function (s) { o.status[s.getAttribute('data-status')] = s.value; });
    return o;
  }
  function isRecord(v) { return v !== null && typeof v === 'object' && !Array.isArray(v); }
  function own(o,k) { return Object.prototype.hasOwnProperty.call(o,k); }
  function formValue(o,el) {
    var k=el.getAttribute('data-k'), i=el.getAttribute('data-i');
    if (!own(o,k) || o[k] === null) return undefined;
    if (i !== null) {
      if (!Array.isArray(o[k])) throw new Error('Invalid series: '+k);
      return own(o[k],+i) ? o[k][+i] : undefined;
    }
    return o[k];
  }
  function checkedInputs(o) {
    if (!isRecord(o)) throw new Error('Inputs must be a record, not null or an array.');
    fields.forEach(function(el){
      var k=el.getAttribute('data-k'), v=formValue(o,el);
      if (v===undefined || v===null) return;
      if (el.type==='checkbox') {
        if (typeof v!=='boolean') throw new Error('Expected true or false for '+k+'; no field was changed.');
      } else if (el.tagName==='SELECT') {
        if (v!=='' && ((typeof v!=='string' && typeof v!=='number') || !Array.from(el.options).some(function(opt){return opt.value===String(v); })))
          throw new Error('Invalid option for '+k+'; no field was changed.');
      } else if (el.type==='number') {
        if (v!=='' && !((typeof v==='number' || typeof v==='string' && v.trim()!=='') && Number.isFinite(Number(v))))
          throw new Error('Invalid number for '+k+'; no field was changed.');
      } else if (typeof v!=='string' && typeof v!=='number') {
        throw new Error('Invalid value for '+k+'; no field was changed.');
      }
    });
    if (own(o,'status') && o.status!==null && !isRecord(o.status)) throw new Error('Invalid evidence labels.');
    statuses.forEach(function(el){
      var k=el.getAttribute('data-status'), v=o.status && own(o.status,k) ? o.status[k] : undefined;
      if (v!==undefined && v!==null && !Array.from(el.options).some(function(opt){return opt.value===v;}))
        throw new Error('Invalid evidence label for '+k+'; no field was changed.');
    });
    return o;
  }
  function writeForm(o) {
    checkedInputs(o);
    fields.forEach(function (el) {
      var k = el.getAttribute('data-k'), i = el.getAttribute('data-i');
      var v = formValue(o,el);
      // A legacy shared count does not establish separate P/E and P/B universes.
      if (el.type === 'checkbox') {
        el.checked = v === undefined || v === null ? el.defaultChecked : v === true;
      } else if (el.tagName === 'SELECT') {
        el.value = v === undefined || v === null || v === '' && !Array.from(el.options).some(function(opt){return opt.value==='';}) ? el.options[0].value : v;
      } else { el.value = v === undefined || v === null ? '' : v; }
    });
    statuses.forEach(function (s) { var k=s.getAttribute('data-status'); s.value = o.status && own(o.status,k) && o.status[k] || 'unverified'; });
  }

  /* ---------- show only the questions that apply to this type of company ---------- */
  function applies(token, sec, inp) {
    var c = E.CLASSES[sec] || {};
    switch (token) {
      case 'lender': return !!c.lender;
      case 'insurer': return !!c.insurer;
      case 'nonfin': return !c.lender && !c.insurer;
      case 'hydro': return !!c.hydro;
      case 'precod': return !!c.precod;
      case 'notprecod': return !c.precod;
      case 'nonlender': return !c.lender;
      case 'cet1': return !!(c.lender && c.cet1);
      case 'conc': return !c.hydro || inp.single_buyer === false;
      default: return true;
    }
  }
  function applyVisibility(inp) {
    Array.prototype.slice.call(page.querySelectorAll('[data-show]')).forEach(function (el) {
      el.hidden = !el.getAttribute('data-show').split(/\s+/).some(function (t) { return applies(t, inp.sector, inp); });
    });
  }

  /* ---------- clean the raw form into engine inputs ---------- */
  function toEngine(f) {
    var o = {};
    Object.keys(f).forEach(function (k) { o[k] = f[k]; });
    var c = E.CLASSES[f.sector] || {};
    /* hidden fields must not leak from another company type */
    if (!c.lender) { ['car', 'tier1', 'cet1', 'writeback_max', 'loan_cagr', 'system_cagr', 'deposit_cagr', 'gross_npl', 'class_npl', 'adj_npl', 'adj_npl_prev', 'restructured'].forEach(function (k) { delete o[k]; }); o.npl_ok = 'yes'; }
    if (!c.insurer) { delete o.solvency; delete o.solvency_wt; delete o.gain_max; }
    if (c.lender || c.insurer) { delete o.cash_conversion; }
    if (!(c.lender && c.cet1)) { delete o.cet1; }
    if (c.hydro) { o.single_buyer = !!f.single_buyer; }
    o.system_verified = !!f.system_verified;
    o.div_cash = (f.div_cash || []).slice(0, 5).map(function (x) { return !!x; });
    while (o.div_cash.length < 5) { o.div_cash.push(false); }
    var anyDiv = (f.div_cash || []).some(Boolean) || (f.div_payout || []).some(function (x) { return x !== '' && x !== undefined; });
    if (f.div_none) { o.div_cash = [false, false, false, false, false]; } else if (!anyDiv) { delete o.div_cash; }
    o.div_payout = f.div_payout || [];
    return o;
  }

  /* ---------- run ---------- */
  var DIMS = { fin: ['Financial Strength', 20], gov: ['Governance', 15], liq: ['Liquidity', 10], val: ['Valuation', 15], dur: ['Durability', 15], gro: ['Growth', 15], div: ['Dividends', 10] };
  function actualPartInputs() {
    var parts=new Set();
    fields.forEach(function(el){
      var container=el.closest('[data-part]');
      if (!container || el.closest('[hidden]') || el.getAttribute('data-k')==='system_verified') return; // verification is not an actual numeric input, including legacy auto-checked records
      var entered = el.type==='checkbox' ? el.checked && !el.defaultChecked :
          el.tagName==='SELECT' ? el.value!=='' && el.value!==el.options[0].value :
          String(el.value).trim()!=='';
      if (entered) parts.add(container.getAttribute('data-part'));
    });
    return parts;
  }
  function hasHardInput(f) { return !!(f.problematic || f.disclaimer || f.fraud || f.restated); }
  function noScore(f) {
    page.querySelectorAll('[data-out], [data-dim]').forEach(function(el){el.textContent='—';});
    resultBox.innerHTML='<p><strong>No score yet.</strong> Enter actual scoring evidence or load the fictional example. No blank worksheet is a scored company.</p>';
    summary.textContent='No score yet · enter actual figures or load the fictional example';
    tbody.innerHTML='';
    sizeBox.textContent='No actionable ceiling: enter company evidence first.';
    answerBox.className='ce-answer a-wait';answerBox.textContent='Wait. No company score and no order authorised.';
    save(f);
  }
  function run() {
    var f = readForm();
    applyVisibility(f);
    var entered=actualPartInputs();
    if (!entered.size && !hasHardInput(f)) { noScore(f); return; }
    var r;
    var inp = toEngine(f);
    try { r = E.scoreCompany(inp); } catch (err) {
      resultBox.innerHTML = '<p>Check the figures: ' + esc(err.message) + '</p>';
      sizeBox.textContent = 'No planning estimate: invalid input.';
      answerBox.className = 'ce-answer a-wait'; answerBox.textContent = 'Wait. No order is authorised.';
      summary.textContent = 'Invalid input'; tbody.innerHTML = '';
      page.querySelectorAll('[data-out], [data-dim]').forEach(function(el) { el.textContent='—'; });
      return;
    }
    var gate = G.evidence(inp, r, today());

    /* per-part outputs beside each question */
    r.parts.forEach(function (p) {
      var out = page.querySelector('[data-out="' + p.key + '"]');
      if (out) { out.textContent = p.status === 'missing' ? '—' : p.pts + ' / ' + p.max; out.className = 'ce-part-score' + (p.status === 'missing' ? ' is-missing' : p.flagged ? ' is-flagged' : ''); }
    });
    Object.keys(DIMS).forEach(function (d) {
      var el = page.querySelector('[data-dim="' + d + '"]');
      var miss = r.parts.some(function (p) { return p.dim === d && p.status === 'missing'; });
      if (el) { el.textContent = (miss ? '… ' : '') + r.dims[d] + ' / ' + DIMS[d][1]; }
    });

    var done = r.parts.filter(function (p) { return p.status !== 'missing'; }).length;
    var html;
    if (r.excluded) {
      html = '<p class="ce-big ce-bad">Candidate indicates exclusion</p><p>A fraud flag was entered. A final finding must be verified independently; no buy decision.</p>';
    } else {
      html = '<p class="ce-big">' + (gate.state === 'screen-only' ? 'Candidate: ' : 'Uncertified candidate: ') + r.total + ' <span>of 100</span> · ' + esc(shortBand(r.band)) + ' · grade ' + r.grade + (r.provisional ? ' · provisional' : '') + '</p>' +
        '<p>Business Quality <strong>' + r.bq + '</strong> of 75 · Share Attractiveness <strong>' + r.sa + '</strong> of 25' +
        (r.total !== r.raw ? ' · before the cap: ' + r.raw + ' (the part-scores add up to this)' : '') + '</p>';
      html += '<div class="ce-bars">' + Object.keys(DIMS).map(function (d) {
        var pct = 100 * r.dims[d] / DIMS[d][1];
        return '<div class="ce-barrow"><span>' + DIMS[d][0] + '</span><span class="ce-track"><span style="width:' + pct + '%"></span></span><span>' + r.dims[d] + '/' + DIMS[d][1] + '</span></div>';
      }).join('') + '</div>';
      var notes = [];
      if (!r.complete) { notes.push(r.missingParts.length + ' of ' + r.parts.length + ' parts still need figures: ' + r.missingParts.join(', ') + '.'); }
      if (r.capReasons.length) { notes.push('Candidate reports a cap condition (not an independent finding): ' + r.capReasons.join('; ') + '.'); }
      notes.push('Points by evidence: ' + ['verified', 'estimated', 'unverified', 'unavailable', 'missing'].filter(function (k) { return r.coverage[k]; }).map(function (k) { return r.coverage[k] + ' ' + k; }).join(', ') + '.');
      notes.push('Evidence: ' + r.flaggedPts + ' points rest on estimated, unverified, unavailable or missing figures (grade ' + r.grade + (r.grade === 'D' ? ', provisional' : '') + ').');
      if (r.restated) { notes.push('Accounts restated: the score is provisional until a full new audited year.'); }
      if (r.ceilingDropped) { notes.push('The position ceiling comes from the band below (' + r.ceiling + '), because ' + (r.provisional ? 'the score is provisional' : 'Business Quality is under 38 or Share Attractiveness under 13') + '.'); }
      if (r.cls.hydro || r.cls.insurer) { notes.push('Compare this score only with other ' + (r.cls.hydro ? 'hydropower' : 'insurance') + ' companies.'); }
      html += '<ul>' + notes.map(function (n) { return '<li>' + esc(n) + '</li>'; }).join('') + '</ul>';
    }
    if (gate.alerts.length || gate.issues.length) { html += '<p><strong>Academic evidence review: '+esc(gate.state)+'</strong></p><ul>'+gate.alerts.concat(gate.issues).map(function(n){return '<li>'+esc(n)+'</li>';}).join('')+'</ul>'; }
    resultBox.innerHTML = html;
    tbody.innerHTML = r.parts.map(function (p) {
      return '<tr class="' + (p.status === 'missing' ? 'is-missing' : '') + '"><td>' + esc(p.name) + '</td><td>' + (p.status === 'missing' ? '—' : p.pts) + ' / ' + p.max + '</td><td>' + esc(p.status) + '</td><td>' + esc(p.why) + '</td></tr>';
    }).join('');

    var size = sizing(r, f, gate);
    summary.innerHTML = (current ? '<strong>' + esc(current) + '</strong> · ' : '') + entered.size + ' of ' + r.parts.length + ' parts have entered inputs · ' +
      (r.excluded ? '<span class="ce-bad">excluded</span>' : 'candidate total ' + r.total + ' · ' + esc(shortBand(r.band)) + ' · '+esc(gate.state));
    if (done === 0 && !r.excluded) { resultBox.innerHTML = '<p>No figures yet. Choose the type of company, then fill in each part from the company\'s reports. The score updates as you type.</p>'; }
    answer(r, size, gate);
    save(f);
  }
  function shortBand(b) { return (b || '').replace(' combined score', '').replace('Weak / Avoid - ', ''); }

  function sizing(r, f, gate) {
    var x = G.sizing(f, r, gate);
    if (x.issues.length) {
      sizeBox.innerHTML = '<p>No actionable ceiling.</p><ul>' + x.issues.map(function(z){return '<li>'+esc(z)+'</li>';}).join('')+'</ul>';
      return null;
    }
    var lines = Object.keys(x.residuals).map(function(k){return k+': '+rs(x.residuals[k]);});
    sizeBox.innerHTML = '<p>Conservative fixed-denominator scenario: '+rs(x.denominator)+'</p><ul>'+lines.map(function(z){return '<li>'+esc(z)+'</li>';}).join('')+'</ul><p class="ce-big2">Illustrative remaining purchase room: '+rs(x.max)+'</p><p>Not an instruction or executable maximum. Recheck actual post-order exposure, price, liquidity and other gates, including costs.</p>';
    return x.max;
  }

  function answer(r, max, gate) {
    var cls, msg;
    if (gate.state === 'blocked') { cls='a-reject'; msg='<strong>Blocked for new money.</strong> A reported hard-limit or score exclusion requires verification. See the evidence review; no order is authorised.'; }
    else if (gate.state !== 'screen-only') { cls='a-ev'; msg='<strong>Wait: unresolved evidence.</strong> The displayed candidate score is not an actionable decision.'; }
    else if (max === null || max <= 0) { cls='a-wait'; msg='<strong>Wait: execution or exposure gate not met.</strong> No purchase is authorised.'; }
    else { cls='a-wait'; msg='<strong>Educational screen only, not a buy decision.</strong> The fixed-denominator scenario leaves '+rs(max)+' of illustrative room. Verify the actual order, all source evidence and applicable policy; finish the <a href="first-purchase-checklist.html">checklist</a> before acting.'; }
    answerBox.className='ce-answer '+cls; answerBox.innerHTML=msg;
  }

  /* ---------- companies ---------- */
  function save(f) {
    db.companies[current || '(unnamed)'] = f; db.last = current; store(); fillSaved();
  }
  function fillSaved() {
    saved.innerHTML = '';
    Object.keys(db.companies).filter(function (k) { return k !== '(unnamed)'; }).sort().forEach(function (k) { var o = document.createElement('option'); o.value = k; saved.appendChild(o); });
  }
  function open(name) {
    var next = own(db.companies,name || '(unnamed)') ? db.companies[name || '(unnamed)'] : {};
    try { writeForm(next); } catch (err) {
      nameInput.value=current;
      answerBox.className='ce-answer a-reject';answerBox.textContent='Saved record could not be opened: '+err.message;
      sizeBox.textContent='No actionable ceiling for the unreadable record.';
      return;
    }
    current=name;nameInput.value=name;run();
  }

  var EXAMPLE = { sector: 'commercial', price: 570, roes: [12, 13, 14], car: 13.4, tier1: 11.2, cet1: 10.5, profits: [50, 55, 60, 58, 66, 72], writeback_max: 10,
    promoter_fall: 0, pledged: 2, audit: 'emphasis', independents: 2, legal_min: 1, tests_met: 'yes', late_filings: 0,
    turnover_avg: 30000000, turnover_median: 26000000, days_traded: 100, free_float: 49, eps_ttm: 30, bvps: 237.5, median_pe: 16, median_pb: 1.6, peers_pe: 20, peers_pb: 20,
    roe_ge_median: 'yes', npl_ok: 'yes', moat: '8', concentration: 25, loan_cagr: 9, system_cagr: 8, deposit_cagr: 9, system_verified: true,
    gross_npl: 3.1, class_npl: 5.71, adj_npl: 3.2, adj_npl_prev: 3.3, restructured: 1, eps_series: [20, 22, 21, 24, 23, 25],
    div_cash: [true, true, true, true, true], div_payout: [45, 45, 45, 45, 45], div_source: 'genuine', money: 200000, active: 100000, adv20: 30000000, sector_now: 40000, holding: 0, status: Object.fromEntries(statuses.map(function(el){return [el.getAttribute('data-status'),'verified'];})) };

  fields.forEach(function (el) { el.addEventListener(el.type === 'checkbox' || el.tagName === 'SELECT' ? 'change' : 'input', run); });
  statuses.forEach(function (s) { s.addEventListener('change', run); });
  nameInput.addEventListener('change', function () {
    var name = nameInput.value.trim();
    if (name && !current && db.companies['(unnamed)'] && !db.companies[name]) { db.companies[name] = db.companies['(unnamed)']; delete db.companies['(unnamed)']; }
    open(name);
  });
  bar.addEventListener('click', function (e) {
    var act = e.target.getAttribute && e.target.getAttribute('data-act');
    if (act === 'new') { open(''); nameInput.focus(); }
    if (act === 'clear') { db.companies[current || '(unnamed)'] = {}; writeForm({}); run(); }
    if (act === 'print') { window.print(); }
    if (act === 'example') { current = 'Example: Ramesh\'s Bank A (made-up)'; nameInput.value = current; writeForm(EXAMPLE); run(); }
    if (act === 'export') {
      var f=readForm(), inp=toEngine(f), result=null, review={state:'review',issues:['Blank worksheet: no company evidence entered.'],alerts:[]};
      if (actualPartInputs().size || hasHardInput(f)) {
        try { result=E.scoreCompany(inp); review=G.evidence(inp,result,today()); } catch(err) { answerBox.textContent='Cannot export invalid inputs: '+err.message; return; }
      }
      var data={tool:'Canon Score Engine',rubric:E.VERSION, company:current,saved_on:new Date().toISOString(),inputs:f,result:result,academic_evidence_review:review};
      var blob = new Blob([JSON.stringify(data, null, 1)], { type: 'application/json' });
      var a = document.createElement('a'); a.href = URL.createObjectURL(blob);
      a.download = 'canon-score-' + (current || 'company').replace(/[^\w-]+/g, '-') + '.json';
      document.body.appendChild(a); a.click(); setTimeout(function () { URL.revokeObjectURL(a.href); a.remove(); }, 500);
    }
  });
  var fileInput = bar.querySelector('input[type="file"]');
  fileInput.addEventListener('change', function () {
    var file = fileInput.files && fileInput.files[0]; if (!file) { return; }
    var reader = new FileReader();
    reader.onload = function () {
      try {
        var data = JSON.parse(reader.result);
        if (!isRecord(data) || data.rubric !== E.VERSION) { throw new Error('Different score version: preserve the original result; manually re-enter dated inputs for a new candidate score.'); }
        if (!isRecord(data) || !isRecord(data.inputs)) { throw new Error('not a Canon Score Engine file'); }
        checkedInputs(data.inputs);
        writeForm(data.inputs);
        current = String(data.company || file.name.replace(/\.json$/, '')).slice(0, 80); nameInput.value = current; run();
      } catch (err) { answerBox.className = 'ce-answer a-reject'; answerBox.textContent = 'That file could not be opened: ' + err.message; sizeBox.textContent='No actionable ceiling from the rejected import.'; }
      fileInput.value = '';
    };
    reader.readAsText(file);
  });

  fillSaved();
  open(current);

  /* ---------- real worked examples: canon-score-engine.html#load=real-ebl ---------- */
  var REAL = { 'real-ebl': 'data/real-example-ebl.json', 'real-chcl': 'data/real-example-chcl.json' };
  function loadFromHash() {
    var m = /^#load=([a-z-]+)$/.exec(location.hash || '');
    if (!m || !REAL[m[1]] || !window.fetch) { return; }
    fetch(REAL[m[1]]).then(function (res) { if (!res.ok) { throw new Error('HTTP ' + res.status); } return res.json(); })
      .then(function (data) {
        if (!isRecord(data) || !isRecord(data.inputs)) { throw new Error('not a Canon Score Engine file'); }
        checkedInputs(data.inputs);
        writeForm(data.inputs);
        current = ('Historical inputs, candidate re-score: ' + String(data.company || m[1])).slice(0, 80); nameInput.value = current; run();
      })
      .catch(function (err) { answerBox.className = 'ce-answer a-reject'; answerBox.textContent = 'The example could not be loaded: ' + err.message; });
  }
  window.addEventListener('hashchange', loadFromHash);
  loadFromHash();
})();

