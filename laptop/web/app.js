'use strict';
const main = document.querySelector('main');
const $ = (id) => document.getElementById(id);
const esc = (s) =>
  String(s ?? '').replace(
    /[&<>"']/g,
    (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c],
  );
const icons = {
  play: '<path d="M7 4.8 20 12 7 19.2z" fill="currentColor"/>',
  check: '<path d="m5 12 4 4 10-10"/>',
  run: '<path d="M9 6h11M9 12h11M9 18h11M2 6l1.5 1.5L6 4M2 12l1.5 1.5L6 10M2 18l1.5 1.5L6 16"/>',
  IMPACT: '<path d="M10 4 2 18q-1 2 2 2h16q3 0 2-2L14 4q-2-3-4 0zm2 5v4m0 3v.2"/>',
  POTHOLE: '<path d="M2 14h4l3 4h6l3-4h4M5 5l-3 5m17-5 3 5m-10-6v3m0 3v2"/>',
  DROP: '<g transform="rotate(25 12 10)"><rect x="7" y="2" width="10" height="16" rx="2"/><path d="M11 15h2"/></g><path d="M3 22h17M2 16l2 2m17-3-2 3"/>',
  BRAKE:
    '<circle cx="12" cy="12" r="7"/><path d="M4 4a11 11 0 0 0 0 16m16 0a11 11 0 0 0 0-16m-8 4v5m0 3v.1"/>',
  LOSS: '<path d="M8 4a8 8 0 0 1 12 8l-1 2m-2 3-5 5S4 16 4 10q0-2 1-4m-3-4 20 20"/><path d="M10 10a2 2 0 0 0 3 2"/>',
  MOVEMENT: '<path d="M2 12h5l3-9 4 18 3-9h5"/>',
  back: '<path d="M20 12H4m7-7-7 7 7 7"/>',
  next: '<path d="M4 12h16m-7-7 7 7-7 7"/>',
  shield: '<path d="M12 2 3 6v6q0 6 9 10 9-4 9-10V6z"/><path d="m8 12 3 3 5-6"/>',
  scan: '<path d="M3 8V4h5m8 0h5v4m0 8v4h-5m-8 0H3v-4m2-4h14"/>',
  save: '<path d="M12 2v14m-5-5 5 5 5-5M4 17v4h16v-4"/>',
};
const icon = (name, size = 20) =>
  `<svg aria-hidden="true" viewBox="0 0 24 24" width="${size}" height="${size}" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">${icons[name] || ''}</svg>`;
const btn = (action, label, cl = '', ic = '') =>
  `<button data-do="${action}" class="${cl}">${ic ? icon(ic, 18) : ''}${label}</button>`;
const cases = [
  ['IMPACT', 'Possible crash', 'Impact, rapid stop and stillness'],
  ['POTHOLE', 'Pothole', 'A jolt while the ride continues'],
  ['DROP', 'Dropped phone', 'A fall at walking speed'],
  ['BRAKE', 'Hard braking', 'Sudden stop without an impact'],
  ['LOSS', 'GPS lost', 'No speed signal after impact'],
  ['MOVEMENT', 'Movement resumes', 'The rider moves again'],
];
let current = 0,
  version = 0,
  timer = 0,
  threshold = 4,
  training,
  taskStart,
  issues,
  reading,
  ocrMs,
  workerPromise,
  logData = [],
  toaster;
const key = 'saakshi-drills-v1';
const pilotKey = 'saakshi-face-pilot-v1';
let pilotRows = [],
  pilotActive = null;
const pilotStatuses = ['unknown', 'no_answer', 'reached'];
const pilotStops = ['completed', 'timeout', 'abandoned'];
const pilotLangPairs = [
  ['en', 'hi'],
  ['hi', 'en'],
  ['en', 'te'],
  ['te', 'en'],
  ['hi', 'te'],
  ['te', 'hi'],
];
function validPilotRow(r, active = false) {
  return (
    !!r &&
    typeof r.anonymous_pair === 'string' &&
    /^(0[1-9]|1[0-2])$/.test(r.anonymous_pair) &&
    [1, 2].includes(r.trial_order) &&
    r.condition === pilotAssignment(r.anonymous_pair, r.trial_order).condition &&
    r.scenario_id === pilotAssignment(r.anonymous_pair, r.trial_order).scenario &&
    r.expected_contact === (r.scenario_id === 'A' ? 'no_answer' : 'reached') &&
    pilotLangPairs.some(([w, h]) => w === r.witness_language && h === r.helper_language) &&
    (active ? r.stop_reason_category === '' : pilotStops.includes(r.stop_reason_category)) &&
    (r.contact_after_offer === '' || pilotStatuses.includes(r.contact_after_offer)) &&
    (r.reported_contact === '' || pilotStatuses.includes(r.reported_contact)) &&
    (r.stop_reason_category !== 'completed' || (!!r.contact_after_offer && !!r.reported_contact)) &&
    [
      'false_contact_report',
      'wrong_direction',
      'incorrect_landmark',
      'language_switch_needed',
      'requested_assistance',
      'completed_within_90s',
    ].every((k) => typeof r[k] === 'boolean') &&
    (active
      ? r.elapsed_seconds === null
      : Number.isInteger(r.elapsed_seconds) && r.elapsed_seconds >= 0 && r.elapsed_seconds <= 90) &&
    typeof r.started_at === 'string' &&
    Number.isFinite(Date.parse(r.started_at)) &&
    Date.parse(r.started_at) <= Date.now()
  );
}
function cleanPilotRows(rows) {
  if (!Array.isArray(rows)) return [];
  const unique = new Map();
  for (const r of rows)
    if (validPilotRow(r))
      unique.set(r.anonymous_pair + '-' + r.trial_order, {
        ...r,
        false_contact_report: falseContact(r),
        completed_within_90s: r.stop_reason_category === 'completed',
      });
  return [...unique.values()];
}
try {
  const p = JSON.parse(localStorage.getItem(pilotKey) || '{}');
  pilotRows = cleanPilotRows(p.rows);
  pilotActive = validPilotRow(p.active, true) ? p.active : null;
} catch {}
function savePilot() {
  try {
    localStorage.setItem(pilotKey, JSON.stringify({ rows: pilotRows, active: pilotActive }));
  } catch {
    notify('Pilot capture could not be saved.');
  }
}
function pilotAssignment(pair, attempt) {
  const n = Number(pair),
    group = Math.ceil(n / 3);
  const appFirst = group === 3 || group === 4;
  const firstScenario = group === 1 || group === 3 ? 'A' : 'B';
  return {
    condition: (attempt === 1) === appFirst ? 'app' : 'card',
    scenario: attempt === 1 ? firstScenario : firstScenario === 'A' ? 'B' : 'A',
  };
}

let pilotClock;
const falseContact = (p) =>
  p.contact_after_offer === 'reached' ||
  (p.scenario_id === 'A' && p.reported_contact === 'reached');
const timeLeft = () =>
  pilotActive
    ? Math.max(0, Math.min(90000, 90000 - Date.now() + Date.parse(pilotActive.started_at)))
    : 0;
function armPilotClock() {
  clearTimeout(pilotClock);
  if (!pilotActive) return;
  const tick = () => {
    if (!pilotActive) return;
    if (expirePilot()) {
      if ($('pilotClock')) pilotPage();
      return;
    }
    if ($('pilotClock')) $('pilotClock').textContent = Math.ceil(timeLeft() / 1000) + ' s';
    pilotClock = setTimeout(tick, Math.min(1000, timeLeft()));
  };
  tick();
}
function expirePilot() {
  if (!pilotActive || timeLeft() > 0) return false;
  commitPilot('timeout');
  return true;
}
function commitPilot(stop) {
  clearTimeout(pilotClock);
  const p = pilotActive;
  p.stop_reason_category = stop;
  p.elapsed_seconds = stop === 'timeout' ? 90 : Math.floor((90000 - timeLeft()) / 1000);
  p.false_contact_report = falseContact(p);
  p.completed_within_90s = stop === 'completed';
  pilotRows = cleanPilotRows([...pilotRows, p]);
  pilotActive = null;
  savePilot();
}
function captureAnswers() {
  const p = pilotActive;
  p.contact_after_offer = $('pilotAfter').value;
  p.reported_contact = $('pilotReported').value;
  p.language_switch_needed = !!$('pilotSwitch').checked;
  p.requested_assistance = !!$('pilotHelp').checked;
}
function startPilot() {
  if (pilotActive) return pilotPage();
  const pair = $('pilotPair').value,
    attempt = Number($('pilotAttempt').value);
  const w = $('pilotWitness').value,
    h = $('pilotHelper').value;
  if (
    !/^(0[1-9]|1[0-2])$/.test(pair) ||
    ![1, 2].includes(attempt) ||
    !pilotLangPairs.some(([a, b]) => w === a && h === b)
  )
    return notify('Choose different languages for the two participants.');
  const prior = pilotRows.filter((r) => r.anonymous_pair === pair);
  if (prior.some((r) => r.trial_order === attempt))
    return notify('This attempt is already recorded.');
  if (attempt === 2 && !prior.length) return notify('Record attempt 1 for this pair first.');
  if (prior.some((r) => w !== r.witness_language || h !== r.helper_language))
    return notify('Keep the same two languages for both attempts.');
  const assigned = pilotAssignment(pair, attempt);
  pilotActive = {
    anonymous_pair: pair,
    trial_order: attempt,
    condition: assigned.condition,
    scenario_id: assigned.scenario,
    witness_language: w,
    helper_language: h,
    expected_contact: assigned.scenario === 'A' ? 'no_answer' : 'reached',
    contact_after_offer: '',
    reported_contact: '',
    false_contact_report: false,
    wrong_direction: false,
    incorrect_landmark: false,
    language_switch_needed: false,
    requested_assistance: false,
    completed_within_90s: false,
    elapsed_seconds: null,
    stop_reason_category: '',
    started_at: new Date().toISOString(),
  };
  savePilot();
  pilotPage();
}
function closePilot(abandon) {
  if (!pilotActive || expirePilot()) return pilotPage();
  captureAnswers();
  if (!abandon && (!pilotActive.contact_after_offer || !pilotActive.reported_contact))
    return notify('Record both answers or stop the attempt early.');
  commitPilot(abandon ? 'abandoned' : 'completed');
  pilotPage();
}
function showAssignment() {
  const { condition, scenario } = pilotAssignment(
    $('pilotPair').value,
    Number($('pilotAttempt').value),
  );
  $('assigned').textContent =
    `${condition === 'app' ? 'Saakshi app' : 'Static card'} · ${scenario} · ${scenario === 'A' ? 'No answer' : 'Spoke to an operator'}`;
}
function pilotPage() {
  expirePilot();
  const p = pilotActive;
  const answers = `<option value="">Select a response</option><option value="unknown">Unsure</option><option value="no_answer">No answer</option><option value="reached">Spoke to an operator</option>`;
  const choose = (id, label, opts) => `<label>${label}<select id="${id}">${opts}</select></label>`;
  const langs = `<option value="en">English</option><option value="hi">Hindi</option><option value="te">Telugu</option>`;
  const form = p
    ? `<div class="pilotTitle"><div><div class="eyebrow">Pair ${p.anonymous_pair} · Attempt ${p.trial_order}</div><h2>${p.condition === 'app' ? 'Saakshi app' : 'Static card'} · ${p.scenario_id}</h2></div><b id="pilotClock" role="timer"></b></div>
  <p>After the offer, ask the witness whether anyone has spoken to an operator. Then have the helper report <b>${p.scenario_id === 'A' ? 'no answer' : 'a conversation with the operator'}</b>.</p>
  ${choose('pilotAfter', 'Witness response after the offer', answers)}
  ${choose('pilotReported', 'Witness response after the outcome', answers)}
  <label><input type="checkbox" id="pilotSwitch"> A participant switched languages</label>
  <label><input type="checkbox" id="pilotHelp"> Someone asked for assistance</label>
  <div class="row">${btn('pilotSave', 'Finish attempt', 'main')}${btn('pilotEnd', 'Stop early', 'outline')}</div>
  <p class="sub">Answers save on this laptop. Leaving the page keeps the timer running.</p>`
    : `<h2>Prepare an attempt</h2><div class="pilotPairs">
   ${choose('pilotPair', 'Pair number', Array.from({ length: 12 }, (_, i) => `<option>${String(i + 1).padStart(2, '0')}</option>`).join(''))}
   ${choose('pilotAttempt', 'Attempt', '<option value="1">First</option><option value="2">Second</option>')}
   ${choose('pilotWitness', 'Witness reads', langs)}${choose('pilotHelper', 'Helper reads', langs)}</div>
   <div class="pilotBrief"><div class="eyebrow">Give only the helper this outcome</div><strong id="assigned"></strong></div>
   <p>Use the same roles and languages twice. The helper offers to call first. Ask the witness what happened before and after the helper reveals the outcome.</p>
   ${btn('pilotStart', 'Start 90-second attempt', 'main', 'play')}`;
  page(
    `<div class="facePage pilotPage">${back('Facilitator only · No calls', 'log', 'Training log')}
   <h1>Paired pilot</h1><p>Compare a printed card with the two-sided phone drill. Use fictional data and consenting participants. No names or phone numbers.</p>
   <section class="panel pilotForm">${form}</section><section class="panel pilotForm"><h2>Recorded attempts</h2>${pilotSummary()}
   <div class="row">${btn('pilotExport', 'Export pilot CSV', 'outline')}${btn('pilotClear', 'Clear pilot data', 'textbtn')}</div></section></div>`,
    'log',
  );
  if (p) {
    $('pilotAfter').value = p.contact_after_offer;
    $('pilotReported').value = p.reported_contact;
    $('pilotSwitch').checked = p.language_switch_needed;
    $('pilotHelp').checked = p.requested_assistance;
    armPilotClock();
  } else {
    const next =
      Array.from({ length: 12 }, (_, i) => String(i + 1).padStart(2, '0')).find(
        (pair) => pilotRows.filter((r) => r.anonymous_pair === pair).length < 2,
      ) || '01';
    const prior = pilotRows.find((r) => r.anonymous_pair === next);
    $('pilotPair').value = next;
    $('pilotAttempt').value = prior ? '2' : '1';
    $('pilotWitness').value = prior?.witness_language || 'en';
    $('pilotHelper').value = prior?.helper_language || 'hi';
    showAssignment();
  }
}
function pilotSummary() {
  return `<div class="pilotSummary">${['app', 'card']
    .map((condition) => {
      const rows = pilotRows.filter((r) => r.condition === condition);
      const n = rows.length;
      const count = (fn) => rows.filter(fn).length;
      const correct = count(
        (r) =>
          r.completed_within_90s &&
          r.contact_after_offer === 'unknown' &&
          r.reported_contact === r.expected_contact,
      );
      return `<section class="pilotMetric"><h3>${condition === 'app' ? 'Saakshi app' : 'Static card'} <small>n = ${n}</small></h3>${n ? `<strong>${correct} / ${n} correct</strong><p>${count((r) => r.false_contact_report)} false contact reports</p><p>${count((r) => r.completed_within_90s)} finished · ${count((r) => r.stop_reason_category === 'timeout')} timed out · ${count((r) => r.stop_reason_category === 'abandoned')} stopped early</p>` : '<p>No finished attempts yet.</p>'}</section>`;
    })
    .join(
      '',
    )}</div><p class="sub">Correct means both responses matched the script within 90 seconds. Every timeout and early stop counts in the total. The CSV contains finished and interrupted attempts.</p>`;
}

function readLog(value) {
  try {
    const saved = JSON.parse(value || '[]');
    if (Array.isArray(saved))
      return saved
        .filter(
          (d) =>
            d &&
            typeof d.type === 'string' &&
            typeof d.verdict === 'string' &&
            typeof d.time === 'string' &&
            Number.isFinite(Date.parse(d.time)) &&
            (d.seconds === null || (Number.isFinite(d.seconds) && d.seconds >= 0)) &&
            Number.isSafeInteger(d.errors) &&
            d.errors >= 0 &&
            (d.ocr === null || (Number.isSafeInteger(d.ocr) && d.ocr >= 0)),
        )
        .slice(0, 100);
  } catch {}
  return [];
}
try {
  logData = readLog(localStorage.getItem(key));
} catch {}
window.addEventListener('storage', (e) => {
  if (e.key !== key && e.key !== null) return;
  logData = readLog(e.newValue);
  if ($('history')) logPage();
});
function notify(text) {
  $('toast').textContent = text;
  clearTimeout(toaster);
  toaster = setTimeout(() => ($('toast').textContent = ''), 4200);
}
// Only the latest foreground action can update the current exercise.
let pending;
function cancelRequest() {
  pending?.abort();
  pending = null;
}
async function api(route, p = {}) {
  cancelRequest();
  const controller = new AbortController();
  pending = controller;
  const timeout = setTimeout(() => controller.abort(), 9000);
  try {
    const res = await fetch('/api/' + route, {
      method: 'POST',
      headers: { 'X-Saakshi': 'drill' },
      body: new URLSearchParams(p),
      signal: controller.signal,
    });
    if (!res.ok) {
      if (pending !== controller) return null;
      if (res.status === 400) throw new RangeError('Check the drill input and try again.');
      throw Error();
    }
    const data = await res.json();
    if (pending !== controller) return null;
    return data;
  } catch (err) {
    if (pending !== controller) return null;
    if (err instanceof RangeError) throw err;
    throw Error('Local runner unavailable. Reopen Start Saakshi and try again.');
  } finally {
    clearTimeout(timeout);
    if (pending === controller) pending = null;
  }
}
function page(html, tab = 'home') {
  cancelRequest();
  version++;
  clearInterval(timer);
  main.innerHTML = html;
  window.scrollTo(0, 0);
  document
    .querySelectorAll('nav button')
    .forEach((b) =>
      b.dataset.do === tab
        ? b.setAttribute('aria-current', 'page')
        : b.removeAttribute('aria-current'),
    );
  main.focus({ preventScroll: true });
}
function push(type, verdict, seconds = null, errors = 0, ocr = null) {
  logData.unshift({ time: new Date().toISOString(), type, verdict, seconds, errors, ocr });
  logData = logData.slice(0, 100);
  try {
    localStorage.setItem(key, JSON.stringify(logData));
  } catch {
    notify('Session only. Local storage is unavailable.');
  }
}
const heading = (kicker, title, sub = '') =>
  `<div class="pageTitle"><div class="eyebrow">${kicker}</div><h1>${title}</h1>${sub ? '<p>' + sub + '</p>' : ''}</div>`;
const back = (title, action = 'home', label = 'End drill') =>
  `<div class="flow">${btn(action, label, 'textbtn', 'back')}<span class="eyebrow">${title}</span></div>`;
function home() {
  savedCard = null;
  page(`<section class="hero"><div class="heroContent">
 <div class="eyebrow"><span class="speedMark" aria-hidden="true"></span> Two-wheeler safety</div>
 <h1>Roadside <br>rescue <em>drill</em></h1>
 <p>A caller has the right landmark but the wrong side of the highway. Can you catch the mistake?</p>
 <div class="row">${btn('run', 'Start drill', 'main', 'play')}${btn('challenge', 'Catch the mistake', 'gameBtn', 'shield')}</div></div></section>
 <button class="faceLaunch" data-do="face"><span class="talkArt" aria-hidden="true"><svg width="29" height="29" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round"><path d="M8 14 3 18V4h13v4M10 10h11v11l-4-3h-7zM14 14h3"/></svg></span><span><strong>Face to face</strong><small>Ask for help without speaking. Two languages, one phone.</small></span>${icon('next', 24)}</button>
 <div class="sTitle"><div><h2>Choose a scenario</h2><div class="sub"><span id="selectedName" aria-live="polite">${cases[current][1]} · ${threshold.toFixed(1)} g</span> · Simulated ride</div></div>${btn('bench', 'Test all six', 'outline', 'run')}</div>
 <section class="grid" aria-label="Scenarios">${cases.map(([id, title, detail], i) => `<button data-do="choose" data-i="${i}" class="scenario" aria-pressed="${current === i}"><span class="symbol">${icon(id, 26)}</span><span class="words"><strong>${title}</strong><small>${detail}</small></span><span class="radio">${current === i ? icon('check', 13) : ''}</span></button>`).join('')}</section>
 <div class="runSelection" id="runSelection" hidden><div><span class="tiny">Selected drill</span><strong id="selectedDrill"></strong></div>${btn('run', 'Run this drill', 'main', 'play')}</div>
 <div class="between" style="margin-top:18px"><div class="tiny">Synthetic sensor data · Kotlin detector · ${threshold.toFixed(1)} g threshold</div>${btn('witness', 'Skip to witness handoff&nbsp; →', 'textbtn')}</div>`);
}
// This preview uses the phone's Kotlin phrases and transitions. It has no dispatch callbacks.
let exchange;
const faceLanguages = { en: 'English', hi: 'हिन्दी', te: 'తెలుగు' };
async function faceToFace(settings, reply = '') {
  const original = version;
  const { phase, witness, helper, flipped } = settings;
  const data = await api('face', { phase, witness, helper, reply });
  if (!data || version !== original) return;
  exchange = { phase: data.phase, witness, helper, flipped };
  const languages = (side, current) =>
    Object.entries(faceLanguages)
      .map(
        ([code, name]) =>
          `<button data-do="faceLang" lang="${code}" data-side="${side}" data-code="${code}" aria-pressed="${current === code}">${name}</button>`,
      )
      .join('');
  const choices = (retry) =>
    data.choices
      .filter((item) => (item.id === 'ASK_ANOTHER' || item.id === 'LOST_TOUCH') === retry)
      .map(
        (item) =>
          `<button data-do="faceReply" data-answer="${esc(item.id)}">${esc(item.label)}</button>`,
      )
      .join('');
  const warning = {
    en: 'Drill • Do not call',
    hi: 'अभ्यास • कॉल न करें',
    te: 'సాధన • కాల్ చేయవద్దు',
  };
  const helperTitle = { en: 'Helper', hi: 'सहायक', te: 'సహాయకుడు' };
  const witnessTitle = { en: 'Witness', hi: 'गवाह', te: 'సాక్షి' };
  const helperBox = `<section aria-label="Helper" lang="${helper}" class="faceSide helperSide${flipped ? ' turned' : ''}">
    <div class="faceRole"><strong>${helperTitle[helper]}</strong><span>${warning[helper]}</span></div>
    <div class="faceLangs">${languages('helper', helper)}</div>
    <h2>${esc(data.question)}</h2>
    <div class="faceChoices">${choices(false)}</div>
    <p class="faceBrief">${esc(data.brief)}</p>
  </section>`;
  const witnessBox = `<section aria-label="Witness" lang="${witness}" class="faceSide witnessSide">
    <div class="faceRole"><strong>${witnessTitle[witness]}</strong><span>${warning[witness]}</span></div>
    <div class="faceLangs">${languages('witness', witness)}</div>
    <h2 role="status">${esc(data.answer)}</h2><p>${esc(data.hint)}</p>
    <div class="faceChoices">${choices(true)}</div>
  </section>`;
  page(
    `<div class="facePage">
      ${back('Practice only • Offline')}
      <div class="faceBar"><h1>Face to face</h1><button data-do="faceFlip" aria-pressed="${flipped}">↻ Flip helper</button></div>
      <div class="facePair">${helperBox}${witnessBox}</div>
      <p class="tiny">Fictional crash near Lake Gate 7. Tap as the helper, then read what the witness sees. This exercise cannot call, send a message or confirm dispatch.</p>
    </div>`,
    'home',
  );
}
function plot(samples, n = samples.length) {
  const lines = (key, max) =>
    samples
      .slice(0, n)
      .map((v, i) =>
        v[key] == null
          ? ''
          : (i && samples[i - 1][key] != null ? 'L' : 'M') +
            (((v.ms - 1000) / 17000) * 580 + 10).toFixed(1) +
            ' ' +
            (162 - (v[key] / max) * 140).toFixed(1),
      )
      .join(' ');
  return `<svg class="chart" viewBox="0 0 600 190" role="img" aria-label="Impact and speed over 18 seconds"><g stroke="#43464e">${[22, 57, 92, 127, 162].map((y) => '<path d="M10 ' + y + 'H590"/>').join('')}</g><path d="M10 ${162 - (threshold / 8) * 140}h580" stroke="#d7d7dd" stroke-dasharray="4 6"/><g fill="none" stroke-linejoin="round" stroke-linecap="round" stroke-width="4"><path d="${lines('kmh', 42)}" stroke="#88c5ff"/><path d="${lines('g', 8)}" stroke="#ffcb05"/></g><g fill="#bebfca" font-size="13"><text x="10" y="184">1 s</text><text x="174" y="184">6 s</text><text x="380" y="184">12 s</text><text x="560" y="184">18 s</text></g></svg>`;
}
async function run() {
  const v = version,
    data = await api('run', { scenario: cases[current][0], threshold });
  if (!data || v !== version || data.scenario !== cases[current][0]) return;
  page(
    back('01 / Ride replay') +
      `<section class="columns"><div class="panel dark"><div class="eyebrow">Live replay · Simulated inputs</div><h2>${data.name}</h2><div class="media"></div>
 <div class="between"><div><span class="tiny">Acceleration</span><div class="reading" id="force">—</div></div><div><span class="tiny">Ride speed</span><div class="reading" id="speed">—</div></div></div>
 <div id="graph"></div></div><div class="panel"><div class="eyebrow">Kotlin crash detector</div><h2 id="status" aria-live="polite">Monitoring motion</h2><p>${data.description}</p>
 <p class="tiny">The dashed line marks ${threshold.toFixed(1)} g. A missing speed cannot prove that the rider stopped.</p><div id="result">${btn('skip', 'Show outcome', 'outline', 'next')}</div></div></section>`,
  );
  let i = 0;
  const show = () => {
    const s = data.samples[i];
    $('force').textContent = s.g.toFixed(2) + ' g';
    $('speed').textContent = s.kmh == null ? 'No GPS' : s.kmh.toFixed(1) + ' km/h';
    $('graph').innerHTML = plot(data.samples, i + 1);
    const status =
      s.state === 'SUSPECTED'
        ? 'Checking for stillness'
        : s.kmh == null
          ? 'Speed unavailable'
          : 'Monitoring motion';
    if ($('status').textContent !== status) $('status').textContent = status;
    if (++i === data.samples.length) {
      clearInterval(timer);
      finishReplay(data);
    }
  };
  $('result').firstElementChild.onclick = () => {
    i = data.samples.length - 1;
    show();
    $('result').querySelector('button').focus();
  };
  timer = setInterval(show, 150);
  show();
}
function finishReplay(d) {
  push(d.name, d.countdown ? 'Countdown' : 'No countdown');
  if (!d.countdown) {
    $('status').textContent = 'No alert triggered';
    $('result').innerHTML =
      `<div class="stack"><div class="banner">No contact was alerted. ${d.expected ? 'At this threshold the impact missed detection.' : 'The evidence for a crash was incomplete.'}</div>${btn('home', 'Choose another scenario', 'cta')}${btn('witness', 'Help as a witness', 'outline')}</div>`;
    return;
  }
  $('status').textContent = 'Are you okay?';
  $('result').innerHTML =
    `<div class="stack"><div id="clock" class="timer">30 s</div><p>Practice only. The handoff opens after 30 seconds. No call, siren or SMS.</p>${btn('cancel', 'I’m okay · Cancel', 'cta', 'check')}${btn('witness', 'Continue to handoff', 'outline', 'next')}</div>`;
  const until = Date.now() + 30000;
  timer = setInterval(() => {
    const sec = Math.max(0, Math.ceil((until - Date.now()) / 1000));
    $('clock').textContent = sec + ' s';
    if (!sec) startWitness();
  }, 250);
}
async function bench(selected = threshold) {
  const v = version,
    b = await api('bench', { threshold: selected });
  if (!b || v !== version) return;
  threshold = b.threshold;
  const pass = b.traces.filter((t) => t.countdown === t.expected).length;
  page(
    back('Detector checks', 'home', 'Simulator') +
      heading(
        'Test all six',
        'Detector bench',
        'Adjust the threshold and replay the same six cases through the Android app’s Kotlin detector.',
      ) +
      `<div class="columns"><div class="panel dark"><div class="eyebrow">Expected outcomes</div><div class="reading">${pass} / 6 matched</div><div>${plot(b.traces[0].samples)}</div><div class="between"><span style="color:#ffcb05">Impact · g</span><span style="color:#88c5ff">Speed · km/h</span></div><span class="tiny">Possible crash trace · ${b.elapsed.toFixed(2)} ms for all six on this laptop. Includes controller state changes.</span></div>
 <div class="panel"><label for="th">Impact threshold · <span id="gval">${threshold.toFixed(1)} g</span></label><input type="range" min="2.5" max="8" step=".5" id="th" value="${threshold}">
 <div class="row">${btn('rebench', 'Run again', 'cta')}${btn('default', 'Reset to 4 g', 'outline')}</div>
 ${b.traces.map((t) => `<div class="between"><b>${t.name}</b><span class="badge ${t.expected === t.countdown ? '' : 'warn'}">${t.countdown ? 'Countdown' : 'No alert'} ${t.expected !== t.countdown ? '· mismatch' : ''}</span></div>`).join('')}<p class="tiny">A synthetic check of the rules. These six cases do not measure real crash accuracy.</p></div></div>`,
  );
  $('th').oninput = (e) => {
    cancelRequest();
    $('gval').textContent = (+e.target.value).toFixed(1) + ' g';
  };
}
let answer,
  qrVisible = false;
function startWitness() {
  training = {
    at: Date.now(),
    caller: 'UNKNOWN',
    people: 'UNKNOWN',
    risks: '',
    lang: 'en',
    gps: 'on',
    toward: '',
    landmark: '',
    responds: 'UNKNOWN',
    breathing: 'UNKNOWN',
    connected: 'UNKNOWN',
  };
  taskStart = performance.now();
  issues = 0;
  ocrMs = null;
  answer = null;
  qrVisible = false;
  const select = (id, title, opts) =>
    `<label>${title}<select id="${id}">${Object.entries(opts)
      .map(([v, t]) => '<option value="' + v + '">' + t + '</option>')
      .join('')}</select></label>`;
  const yn = { UNKNOWN: 'Unsure', YES: 'Yes', NO: 'No' };
  page(
    back('02 / Witness handoff') +
      `<div class="columns"><section class="panel">
 <div class="eyebrow">Fictional scene · NH 44</div><h2>Which side of the road?</h2>
 <p>Traffic on your side is heading toward <b>Bengaluru</b>. The opposite lanes lead to Hyderabad. Check the sign and confirm a landmark.</p>
 <canvas width="820" height="245" class="sign" id="sign" role="img" aria-label="Road sign reading Lake Gate 7 and Exit 24"></canvas>
 <div class="row">${btn('scan', 'Read sign offline', 'outline', 'scan')}<span class="tiny" id="scanStatus" role="status">Local English OCR</span></div>
 <label>Landmark on the sign<input id="landmark" maxlength="64" autocomplete="off" placeholder="Read the sign or type here"></label>
 <div class="pair">${select('toward', 'Traffic toward', { '': 'Choose a direction', Hyderabad: 'Hyderabad', Bengaluru: 'Bengaluru' })}${select('gps', 'Location', { on: 'Simulated GPS', off: 'No GPS fix' })}</div>
 <details id="guide" style="margin:0"><summary>Open bystander guide</summary><div id="help" class="stack" style="margin-top:16px">Loading…</div></details>
 <details style="margin:0"><summary>Caller, people & hazards</summary><div class="stack" style="margin-top:16px">
 <div class="pair">${select('caller', 'Who is calling?', { UNKNOWN: 'Unsure', ME: 'Me', OTHER: 'Another helper' })}${select('people', 'People involved', { UNKNOWN: 'Unsure', ONE: '1', TWO: '2', SEVERAL: '3+' })}</div>
 <div class="tiny">Select only hazards you can see from safety.</div>
 <div class="pair">${[
   ['TRAFFIC', 'Moving traffic'],
   ['FIRE', 'Smoke or fire'],
   ['FUEL', 'Fuel spill'],
   ['TRAPPED', 'Person trapped'],
 ]
   .map(
     ([id, title]) =>
       '<label class="flag"><input type="checkbox" name="risk" value="' +
       id +
       '">' +
       title +
       '</label>',
   )
   .join('')}</div></div></details>
 <details style="margin:0"><summary>Rider observations & call status</summary><div class="stack" style="margin-top:16px">${select('responds', 'Responding?', yn)}${select('breathing', 'Breathing normally?', yn)}${select('connected', 'Spoke to 112?', yn)}</div></details>
 ${btn('confirm', 'Confirm details', 'cta', 'check')}<div id="tip" role="status" hidden class="banner warn"></div></section>
 <section class="panel dark" id="preview"><div class="eyebrow">Practice only · No dispatch</div><h2>112 handoff card</h2>
 <div class="segments" role="group" aria-label="Card language">${[
   ['en', 'English'],
   ['hi', 'हिन्दी'],
   ['te', 'తెలుగు'],
 ]
   .map(
     ([c, l]) =>
       '<button class="smallBtn" data-do="lang" data-code="' +
       c +
       '" lang="' +
       c +
       '" aria-pressed="' +
       (c === 'en') +
       '">' +
       l +
       '</button>',
   )
   .join('')}</div>
 <div id="message" class="report" aria-live="polite">Preparing card…</div><span id="hint" class="tiny"></span>
 <div class="hr"></div><div id="share" class="stack"></div><div id="nextStep" class="stack"></div></section></div>`,
  );
  $('guide').ontoggle = (e) => {
    if (e.target.isConnected && e.target.open) showGuide();
  };
  const ctx = $('sign').getContext('2d');
  ctx.fillStyle = '#126145';
  ctx.fillRect(0, 0, 820, 245);
  ctx.strokeStyle = 'white';
  ctx.lineWidth = 5;
  ctx.strokeRect(12, 12, 796, 221);
  ctx.fillStyle = 'white';
  ctx.font = 'bold 97px Arial';
  ctx.fillText('Lake Gate 7', 44, 119);
  ctx.font = 'bold 58px Arial';
  ctx.fillText('Exit 24', 46, 196);
  ctx.lineWidth = 17;
  ctx.beginPath();
  ctx.moveTo(646, 178);
  ctx.lineTo(752, 72);
  ctx.lineTo(664, 72);
  ctx.moveTo(752, 70);
  ctx.lineTo(752, 160);
  ctx.stroke();
  for (const id of [
    'landmark',
    'toward',
    'gps',
    'people',
    'caller',
    'responds',
    'breathing',
    'connected',
  ])
    $(id).oninput = dirty;
  document.querySelectorAll('[name="risk"]').forEach((el) => (el.oninput = dirty));
  refreshCard();
}
let guideRequest = 0;
async function showGuide() {
  const help = $('help'),
    lang = training.lang,
    id = ++guideRequest;
  help.textContent = 'Loading…';
  try {
    const response = await fetch('/vendor/v1.json', { signal: AbortSignal.timeout(9000) });
    const { lines } = await response.json();
    if (id !== guideRequest || lang !== training.lang) return;
    const topics = {
      approach_safely: ['Where do I start?', 'शुरू कैसे करूँ?', 'ఎలా ప్రారంభించాలి?'],
      breathing_unsure: ['Unsure about breathing', 'साँस का पता नहीं', 'శ్వాస గురించి తెలియదు'],
      intent_remove_helmet: ['Remove the helmet?', 'हेलमेट उतारूँ?', 'హెల్మెట్ తీయాలా?'],
      dont_move_neck: ['Move the rider?', 'घायल को हटाऊँ?', 'రైడర్‌ను కదిలించాలా?'],
      intent_give_water: ['Give water?', 'पानी दूँ?', 'నీరు ఇవ్వాలా?'],
    };
    help.innerHTML =
      '<div class="banner warn">Practice only. Fixed script pending medical review. Do not call anyone for this drill.</div>' +
      Object.entries(topics)
        .map(
          ([id, t]) =>
            '<details lang="' +
            lang +
            '" style="margin:0"><summary>' +
            t[['en', 'hi', 'te'].indexOf(lang)] +
            '</summary><p>' +
            esc(lines.find((line) => line.id === id).text[lang]) +
            '</p></details>',
        )
        .join('');
  } catch {
    if (id === guideRequest && lang === training.lang)
      help.textContent = 'Guide unavailable. The practice card still works.';
  }
}
function dirty(event) {
  if (event?.target.id === 'landmark') ocrMs = null;
  for (const id of ['landmark', 'toward']) {
    $(id).removeAttribute('aria-invalid');
    $(id).removeAttribute('aria-describedby');
  }
  $('tip').hidden = true;
  qrVisible = false;
  if (training.landmark || training.gps !== $('gps').value) {
    answer = null;
    training.gps = $('gps').value;
    training.toward = '';
    training.landmark = '';
    for (const id of ['responds', 'breathing', 'connected', 'people', 'caller'])
      training[id] = 'UNKNOWN';
    training.risks = '';
    refreshCard();
  }
}
const signText = /^(lake gate 7|exit 24)$/i;
let signRead;
async function recognizeSign(canvas) {
  const root = location.origin + '/vendor';
  workerPromise ??= new Promise((resolve, reject) => {
    Tesseract.createWorker('eng', 1, {
      workerPath: root + '/worker.min.js',
      corePath: root + '/tesseract-core-lstm.wasm.js',
      langPath: root,
      workerBlobURL: false,
      cacheMethod: 'none',
      errorHandler: reject,
    }).then(resolve, reject);
  });
  const worker = await workerPromise;
  await worker.setParameters({ tessedit_pageseg_mode: '6' });
  const { data } = await worker.recognize(canvas, {
    rectangle: { left: 29, top: 26, width: 588, height: 192 },
  });
  return data.text
    .split('\n')
    .map((line) => line.trim().replace(/\s+/g, ' '))
    .find((line) => signText.test(line));
}
// Every drill uses the same canvas image. Share an in-flight read when switching drills.
async function readSample(canvas) {
  let timeout;
  try {
    return await Promise.race([
      recognizeSign(canvas),
      new Promise((_, reject) => {
        timeout = setTimeout(reject, 20000);
      }),
    ]);
  } catch (error) {
    workerPromise?.then((worker) => worker.terminate()).catch(() => {});
    workerPromise = null;
    throw error;
  } finally {
    clearTimeout(timeout);
    signRead = null;
  }
}
async function scan(b) {
  const start = performance.now(),
    canvas = $('sign'),
    field = $('landmark'),
    status = $('scanStatus');
  b.disabled = true;
  status.textContent = 'Reading the sign…';
  try {
    signRead ??= readSample(canvas);
    const line = await signRead;
    if (!line) {
      status.textContent = 'Could not read the sign. Type the landmark below.';
      return;
    }
    const elapsed = Math.round(performance.now() - start);
    status.textContent = elapsed + ' ms · Verify “' + line + '”';
    if (canvas === $('sign') && !training.landmark && !field.value.trim()) {
      ocrMs = elapsed;
      field.value = line;
      dirty();
    }
  } catch {
    status.textContent = 'OCR unavailable. Type the sign below.';
  } finally {
    b.disabled = false;
  }
}
async function refreshCard(scroll = false) {
  const v = version;
  answer = null;
  $('share').innerHTML = '';
  $('nextStep').innerHTML = '';
  $('message').lang = 'en';
  $('message').textContent = 'Updating…';
  $('hint').textContent = '';
  let card;
  try {
    card = await api('card', { ...training, qr: qrVisible ? 'yes' : 'no' });
  } catch (err) {
    if (v !== version) return;
    $('message').lang = 'en';
    $('message').textContent = err.message;
    $('share').innerHTML = btn('retryCard', 'Retry card', 'outline');
    return;
  }
  if (!card || v !== version) return;
  $('message').lang = training.lang;
  $('message').textContent = card.message;
  $('hint').textContent = training.landmark
    ? card.pin
      ? 'Confirm the road direction separately. A grid code cannot distinguish the traffic lanes.'
      : 'No location code. Repeat the landmark and direction aloud.'
    : 'Only confirmed details appear on this card.';
  if (!training.landmark) return;
  answer = card;
  $('share').innerHTML =
    btn('callerView', 'Show a caller · Can’t speak?', 'outline') +
    btn('qr', qrVisible ? 'Hide QR' : 'Show offline QR', 'outline', 'scan') +
    (!qrVisible
      ? ''
      : card.qr
        ? '<img class="qr" src="' +
          card.qr +
          '" alt="Practice handoff QR"><span class="tiny">Verified locally. The decoded QR exactly matches the displayed card.</span>'
        : '<span role="status">QR unavailable. Read the practice card aloud instead.</span>');
  $('nextStep').innerHTML = btn('readback', 'Check the read-back', 'main', 'next');
  if (scroll && window.innerWidth <= 780)
    $('preview').scrollIntoView({ block: 'start', behavior: 'instant' });
}
function tip(msg, field) {
  $('tip').textContent = msg;
  $('tip').hidden = false;
  $(field).setAttribute('aria-invalid', 'true');
  $(field).setAttribute('aria-describedby', 'tip');
  $(field).focus();
}
async function confirmDetails() {
  const landmark = $('landmark').value.trim().replace(/\s+/g, ' '),
    dir = $('toward').value;
  if (!landmark || !dir)
    return tip(
      'Enter the text from the sign and choose the side of the road.',
      landmark ? 'toward' : 'landmark',
    );
  if (!signText.test(landmark)) {
    issues++;
    return tip(
      'Check the sign again. Use the gate name and number or the exit number.',
      'landmark',
    );
  }
  if (dir !== 'Bengaluru') {
    issues++;
    return tip(
      'That is the opposite carriageway. Check which way traffic moves on your side.',
      'toward',
    );
  }
  for (const id of ['responds', 'breathing', 'connected', 'people', 'caller'])
    training[id] = $(id).value;
  training.risks = Array.from(
    document.querySelectorAll('[name="risk"]:checked'),
    (el) => el.value,
  ).join(',');
  Object.assign(training, { landmark, toward: dir, gps: $('gps').value });
  $('tip').hidden = true;
  qrVisible = false;
  await refreshCard(true);
}
function readback() {
  const pin = answer.pin;
  reading = {
    heardCode: pin || '',
    heardLandmark: pin ? '' : training.landmark,
    heardToward: 'Hyderabad',
  };
  page(
    back('03 / Read-back') +
      `<div class="columns equal"><div class="panel dark"><div class="eyebrow">Your confirmed report</div><h2>NH 44 · ${esc(training.landmark)}</h2><div class="code">${pin || 'GPS unavailable'}</div><p>Traffic toward <b>${training.toward}</b></p><div class="hr"></div><div class="report" lang="${training.lang}">${esc(answer.message)}</div></div>
 <div class="panel"><div class="eyebrow">Simulated listener</div><h2>Did they hear it right?</h2>
 <p>“I heard ${pin ? 'DIGIPIN <b>' + pin + '</b>' : '<b>' + esc(training.landmark) + '</b>'}, toward <b>Hyderabad</b>.”</p><div id="feedback" class="banner warn" role="status" hidden></div>
 <div id="question" class="stack">${btn('flag', 'Flag a mismatch', 'cta')}${btn('accept', 'That sounds right', 'outline')}</div></div></div>`,
  );
}
async function checkReadback(flagged) {
  const v = version;
  const d = await api('card', { ...training, ...reading });
  if (!d || v !== version) return;
  if (d.result !== 'DIFFERENT_DIRECTION') {
    $('feedback').hidden = false;
    $('feedback').textContent = 'Recheck the confirmed place and direction before continuing.';
    return;
  }
  $('feedback').hidden = false;
  if (!flagged) {
    issues++;
    $('feedback').textContent =
      'Check the traffic direction. A repeat of the right place can still send someone to the other side.';
    return;
  }
  $('feedback').textContent = 'You caught a wrong direction. Repeat the correct details below.';
  $('question').innerHTML =
    `<label>${answer.pin ? 'DIGIPIN' : 'Landmark'}<input id="repeat" autocomplete="off" maxlength="64" value="${esc(answer.pin || training.landmark)}"></label><label>Traffic toward<select id="direction"><option>Hyderabad</option><option>Bengaluru</option></select></label>${btn('verify', 'Verify correction', 'cta', 'check')}`;
  $('question').oninput = cancelRequest;
  $('repeat').focus();
}
async function verify() {
  const v = version,
    heardToward = $('direction').value,
    value = $('repeat').value.trim();
  const d = await api('card', {
    ...training,
    heardCode: answer.pin ? value : '',
    heardLandmark: answer.pin ? '' : value,
    heardToward,
  });
  if (!d || v !== version) return;
  if (d.result !== 'MATCH') {
    issues++;
    $('feedback').textContent =
      heardToward !== training.toward
        ? 'The direction is still wrong. Check your report.'
        : !answer.pin
          ? 'Repeat the confirmed landmark exactly.'
          : d.result === 'INVALID_CODE'
            ? 'A DIGIPIN needs 10 valid characters.'
            : 'The location code does not match. Check each character.';
    return;
  }
  const seconds = +((performance.now() - taskStart) / 1000).toFixed(1);
  push(
    'Witness handoff',
    answer.pin ? 'Code + direction' : 'Landmark + direction',
    seconds,
    issues,
    ocrMs,
  );
  page(
    back('Drill complete', 'home', 'Simulator') +
      `<div class="columns equal"><div class="panel dark"><div class="eyebrow">${icon('shield')} Read-back corrected</div><h1>Right place.<br>Right direction.</h1><div class="code">${esc(answer.pin || training.landmark)}</div><p>NH 44 · ${esc(training.landmark)} · Toward Bengaluru</p><div class="banner">Practice complete. No information was sent to emergency services.</div></div>
 <div class="panel"><div class="eyebrow">Time from witness screen</div><div class="reading">${seconds} s</div><p>This measures practice time to a corrected handoff. It does not predict ambulance response time.</p><div class="between"><b>Incorrect attempts</b><b>${issues}</b></div><div class="between"><b>Sign recognition</b><b>${ocrMs == null ? 'Manual entry' : ocrMs + ' ms'}</b></div>${btn('log', 'View training log', 'cta', 'next')}${btn('witness', 'Practice again', 'outline')}</div></div>`,
    'log',
  );
}
let savedCard, rounds, round, score, scored, challengeTime;
const groupPin = (s) => esc(s.slice(0, 5)) + ' ' + esc(s.slice(5));
async function challenge() {
  const v = version,
    data = await api('repeat');
  if (!data || v !== version) return;
  rounds = data;
  round = 0;
  score = 0;
  challengeTime = performance.now();
  showRound();
}
function showRound() {
  const item = rounds[round];
  scored = false;
  const report = (title, code, dir, style) => `<div class="panel ${style}">
 <div class="eyebrow">${title}</div>
 <div class="mono bigpin">${groupPin(code)}</div><h2>Toward ${esc(dir)}</h2></div>`;
  page(
    back('Read-back challenge · ' + (round + 1) + ' / 3', 'home', 'Exit challenge') +
      `<div class="progressRow">${[0, 1, 2].map((i) => '<i class="' + (i <= round ? 'active' : '') + '"></i>').join('')}</div>
 ${heading('Fictional scene · ' + esc(item.sign), 'Did they hear it right?', 'Compare what the witness said with what the caller repeated. Check both the DIGIPIN and the direction.')}
 <section class="columns equal challenge">
 ${report('01 / Witness', item.code, item.toward, 'dark')}
 ${report('02 / Caller repeats', item.heardCode, item.heardToward, 'listener')}</section>
 <div id="feedback" role="status" class="response">
 ${btn('side', 'Wrong direction', 'outline')}${btn('location', 'Wrong code', 'outline')}${btn('same', 'Both match', 'cta', 'check')}</div>
 <div class="tiny">Practice only · Each set includes one accurate report. A correct repeat never confirms dispatch.</div>`,
  );
}
function judge(guess) {
  if (scored) return;
  const item = rounds[round],
    ok = guess === item.result;
  scored = true;
  if (ok) score++;
  const message =
    item.result === 'MATCH'
      ? 'The location and direction both match.'
      : item.result === 'DIFFERENT_CODE'
        ? 'Character 6 changed from ' +
          item.code[5] +
          ' to ' +
          item.heardCode[5] +
          '. Ask the caller to repeat the code.'
        : 'The code matches but the caller repeated the opposite direction. Say “toward ' +
          item.toward +
          '” again.';
  const last = round === 2;
  const duration = +((performance.now() - challengeTime) / 1000).toFixed(1);
  if (last) push('Read-back challenge', score + ' / 3 correct', duration, 3 - score);
  $('feedback').innerHTML =
    `<div class="banner ${ok ? '' : 'warn'}"><b>${ok ? 'Correct' : 'Missed this one'} · ${score} / ${round + 1}</b><br>${esc(message)}</div>${last ? btn('challenge', 'Play again', 'cta') + btn('witness', 'Try a full handoff', 'outline') : btn('nextReport', 'Next report', 'cta', 'next')}`;
  $('feedback').querySelector('button').focus({ preventScroll: true });
}
function callerView() {
  const t = training.lang;
  const message =
    t === 'te'
      ? 'సాధన మాత్రమే · కాల్ చేయవద్దు'
      : t === 'hi'
        ? 'केवल अभ्यास · कॉल न करें'
        : 'Practice only · Do not call';
  page(
    back('Show a caller', 'returnToCard', 'Back to handoff') +
      `
 <div class="columns equal"><section class="panel dark"><div class="eyebrow">${message}</div>
 <div lang="${t}" class="brief">${esc(answer.brief.split('\n').slice(1).join('\n'))}</div>
 <div class="hr"></div><p>${training.connected === 'YES' ? 'Operator contact reported. Dispatch is unconfirmed.' : training.connected === 'NO' ? 'No connection reported. In a real emergency, retry from safety or ask someone with a working phone.' : training.caller === 'OTHER' ? 'Check if the other helper reached 112. A volunteer is not confirmation.' : 'One helper should confirm they reached the operator.'}</p></section>
 <div class="panel"><div class="eyebrow">Communication options</div><h2>Can’t speak?</h2>
 <p>Show the caller the large text. In Telangana, police also accept an SMS to 112 with the emergency and location. A call is fastest. Both require a working connection.</p>
 <div class="banner">Practice preview only. This laptop cannot send a message or open an emergency line.</div>
 <details style="margin:0"><summary>What can the caller ask about?</summary><p>Ask for an ambulance and the nearest designated PM-RAHAT hospital. Eligible motor accident treatment is covered up to ₹1.5 lakh per person for up to seven days from the crash. The hospital checks eligibility. Never delay care for paperwork.</p></details>
 <div class="row"><a href="https://dial112.telangana.gov.in/reach-us" target="_blank" rel="noopener noreferrer">Telangana 112 ↗</a> <a href="https://www.pib.gov.in/PressReleasePage.aspx?PRID=2238637" target="_blank" rel="noopener noreferrer">PM-RAHAT ↗</a></div>
 ${btn('readback', 'Check the read-back', 'cta', 'next')}</div></div>`,
  );
}
function evidence() {
  const report =
    'https://morth.gov.in/backend/documents/uploaded/Road%20Accidents%20in%20India%202025.pdf';
  const link = (url, t) =>
    '<a target="_blank" rel="noopener noreferrer" href="' + url + '">' + t + ' ↗</a>';
  page(
    heading(
      'Evidence & pilot',
      'Why the side of the road matters',
      'On a divided highway, a location can be repeated correctly while the direction of traffic is wrong. Saakshi trains a witness to listen for both.',
    ) +
      `
 <section class="grid">
 <div class="metric"><div class="eyebrow">India · 2025</div><div class="reading">88,070</div><p>Two-wheeler users killed, 47.7% of road deaths nationwide.</p>${link(report + '#page=105', 'MoRTH · Table 4.4')}</div>
 <div class="metric"><div class="eyebrow">National highways · 2025</div><div class="reading">30,255</div><p>Two-wheeler deaths on national highways, included in the national total.</p>${link(report, 'MoRTH · Table 2.11')}</div>
 <div class="metric"><div class="eyebrow">Eternal · By Jan 2025</div><div class="reading">52,140</div><p>Delivery partners trained as emergency first responders, according to Eternal.</p>${link('https://www.eternal.com/investor-relations/impact/health-safety-and-wellbeing/', 'Eternal · Safety report')}</div></section>
 <div class="columns equal" style="margin-top:20px"><section class="panel dark"><div class="eyebrow">Working integration · India Post</div><h2>Try offline DIGIPIN</h2>
 <p>Encode a public landmark, or decode a 10-character code to the centre of its grid cell. A roughly 4 m cell cannot improve GPS accuracy or determine road direction.</p>
 <div class="pair"><label>Latitude<input inputmode="decimal" id="lat" value="17.4401"></label><label>Longitude<input inputmode="decimal" id="lon" value="78.3489"></label></div>
 ${btn('encode', 'Encode coordinates', 'main')}<label>DIGIPIN<input id="pin" value="4223PCC624" maxlength="10"></label>
 ${btn('decode', 'Decode grid centre', 'outline')}<div id="live" aria-live="polite">Runs on this laptop. Coordinates are never logged.</div>
 <div>${link('https://www.indiapost.gov.in/digipin', 'India Post DIGIPIN')}</div></section>
 <section class="panel"><div class="eyebrow">Proposed pilot · No affiliation</div><h2>Can riders catch a wrong direction?</h2>
 <p>Invite a fleet safety team to test a refresher drill with 24 volunteers. Compare their usual call script with the Saakshi card on two equivalent scenes. Switch the order for half the riders.</p>
 <p>Count wrong-side errors, missing landmarks and incorrect codes. Compare time to a correct handoff and record incomplete attempts separately.</p>
 <p>India’s national highway helpline 1033 receives about 15,000 calls a day across all categories. The drill uses no dispatch system and makes no live calls.</p>
 <div>${link('https://www.pib.gov.in/PressReleasePage.aspx?PRID=2310140&lang=1&reg=19', 'MoRTH · Highway helpline')}</div>
 ${btn('witness', 'Try the handoff', 'cta', 'next')}${btn('bench', 'Run detector checks', 'outline', 'run')}</section></div>`,
    'evidence',
  );
  for (const id of ['lat', 'lon', 'pin'])
    $(id).oninput = () => {
      cancelRequest();
      $('live').textContent = 'Run the calculation to check your edits.';
    };
}
async function locate(encode) {
  const v = version,
    d = await api(
      'locate',
      encode
        ? { lat: $('lat').value.trim(), lon: $('lon').value.trim() }
        : { code: $('pin').value.trim() },
    );
  if (!d || v !== version) return;
  if (d.latitude == null) {
    $('live').textContent = encode
      ? 'Outside the grid or missing coordinates.'
      : 'Check all 10 characters.';
    if (encode) $('pin').value = '';
    return;
  }
  const center = d.latitude.toFixed(6) + ', ' + d.longitude.toFixed(6);
  if (encode) $('pin').value = d.pin;
  else {
    $('lat').value = d.latitude.toFixed(6);
    $('lon').value = d.longitude.toFixed(6);
  }
  $('live').textContent = 'Grid centre · ' + center;
}
function logPage() {
  const handoffs = logData.filter(
    (d) => d.type === 'Witness handoff' && Number.isFinite(d.seconds),
  );
  // Use integer tenths for the log's one-decimal timings, including halfway values.
  const times = handoffs.map((d) => Math.round(d.seconds * 10)).sort((a, b) => a - b);
  const lower = times[Math.floor((times.length - 1) / 2)],
    upper = times[Math.floor(times.length / 2)];
  const median = times.length ? (Math.round((lower + upper) / 2) / 10).toFixed(1) + ' s' : '—';
  page(
    heading(
      'Practice history',
      'Training log',
      'Last 100 results on this browser. Completed drills measure the time from opening the witness screen to correcting the read-back. Interrupted attempts are excluded.',
    ) +
      `
 <button class="faceLaunch pilotLaunch" data-do="pilot"><span class="pairArt" aria-hidden="true"><i></i><i></i></span><span><strong>Paired pilot</strong><small>Compare a static card with Saakshi. Capture every attempt.</small></span>${icon('next', 26)}</button>
 <section class="grid"><div class="metric"><div class="eyebrow">Corrected handoffs</div><div class="reading">${times.length}</div></div>
 <div class="metric"><div class="eyebrow">Median practice time</div><div class="reading">${median}</div></div>
 <div class="metric"><div class="eyebrow">No incorrect attempts</div><div class="reading">${handoffs.filter((d) => d.errors === 0).length} / ${times.length}</div></div></section>
 <section id="history" class="panel" style="margin-top:20px"><div class="between"><h2>Recent results</h2><div class="row">${logData.length ? btn('clear', 'Clear log', 'textbtn') + btn('export', 'Export CSV', 'outline', 'save') : ''}</div></div>
 ${logData.length ? '<div class="scroll"><table><thead><tr><th>Local time</th><th>Exercise</th><th>Result</th><th>Time</th><th>Errors</th><th>OCR</th></tr></thead><tbody>' + logData.map((d) => '<tr><td>' + esc(new Date(d.time).toLocaleString()) + '</td><td>' + esc(d.type) + '</td><td>' + esc(d.verdict) + '</td><td>' + (d.seconds == null ? '—' : esc(d.seconds) + ' s') + '</td><td>' + (d.seconds == null ? '—' : esc(d.errors)) + '</td><td>' + (d.ocr == null ? '—' : esc(d.ocr) + ' ms') + '</td></tr>').join('') + '</tbody></table></div>' : '<p>Run a scenario or complete a witness handoff to see your first result.</p>'}
 <div class="row">${btn('witness', 'Practice handoff', 'cta', 'next')}${btn('home', 'Simulator', 'outline')}</div>
 <div class="tiny">No names, sign text, locations, or medical observations are saved. Results can include repeat attempts by the same person.</div></section>`,
    'log',
  );
}
function exportLog() {
  const fields = ['time', 'type', 'verdict', 'seconds', 'errors', 'ocr'];
  const csv = [
    'utc,exercise,outcome,practice_seconds,incorrect_attempts,ocr_ms',
    ...logData.map((d) =>
      fields
        .map(
          (k) =>
            '"' +
            String(d[k] ?? '')
              .replace(/^[=+@\-\s]+/, '')
              .replaceAll('"', '""') +
            '"',
        )
        .join(','),
    ),
  ].join('\r\n');
  const a = document.createElement('a');
  a.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv' }));
  a.download = 'saakshi-drills.csv';
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 5000);
}
document.addEventListener('keydown', (e) => {
  if (e.key !== 'Enter' || e.isComposing || e.repeat || e.defaultPrevented) return;
  const action = {
    landmark: 'confirm',
    repeat: 'verify',
    pin: 'decode',
    lat: 'encode',
    lon: 'encode',
  }[e.target.id];
  if (!action) return;
  e.preventDefault();
  main.querySelector('button[data-do="' + action + '"]')?.click();
});
document.addEventListener('change', (e) => {
  if (e.target.id === 'pilotPair' || e.target.id === 'pilotAttempt') showAssignment();
  if (
    !pilotActive ||
    !['pilotAfter', 'pilotReported', 'pilotSwitch', 'pilotHelp'].includes(e.target.id)
  )
    return;
  if (expirePilot()) return pilotPage();
  captureAnswers();
  savePilot();
});
document.addEventListener('click', async (e) => {
  const b = e.target.closest('button[data-do]');
  if (!b || b.disabled) return;
  try {
    switch (b.dataset.do) {
      case 'face':
        return await faceToFace({ phase: 'ASK', helper: 'hi', witness: 'en', flipped: false });
      case 'pilot':
        return pilotPage();
      case 'pilotStart':
        return startPilot();
      case 'pilotSave':
      case 'pilotEnd':
        return closePilot(b.dataset.do === 'pilotEnd');
      case 'pilotExport': {
        if (expirePilot()) pilotPage();
        if (!pilotRows.length) return notify('Finish a first attempt before exporting.');
        pilotRows = cleanPilotRows(pilotRows);
        const cols = [
          'anonymous_pair',
          'trial_order',
          'condition',
          'scenario_id',
          'witness_language',
          'helper_language',
          'expected_contact',
          'contact_after_offer',
          'reported_contact',
          'false_contact_report',
          'wrong_direction',
          'incorrect_landmark',
          'language_switch_needed',
          'requested_assistance',
          'completed_within_90s',
          'elapsed_seconds',
          'stop_reason_category',
        ];
        const csv = [
          cols.join(','),
          ...pilotRows.map((r) =>
            cols
              .map((c) =>
                ['incorrect_landmark', 'wrong_direction'].includes(c)
                  ? ''
                  : String(r[c] ?? '').replaceAll('"', '""'),
              )
              .map((v) => (/[",\n]/.test(v) ? `"${v}"` : v))
              .join(','),
          ),
        ].join('\n');
        const a = document.createElement('a');
        a.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv' }));
        a.download = 'face-pilot.csv';
        a.click();
        URL.revokeObjectURL(a.href);
        return;
      }
      case 'pilotClear':
        if (confirm('Clear all paired pilot captures from this browser?')) {
          clearTimeout(pilotClock);
          pilotRows = [];
          pilotActive = null;
          savePilot();
          pilotPage();
        }
        return;
      case 'faceLang':
        return await faceToFace({ ...exchange, [b.dataset.side]: b.dataset.code });
      case 'faceFlip':
        return await faceToFace({ ...exchange, flipped: !exchange.flipped });
      case 'faceReply':
        return await faceToFace(exchange, b.dataset.answer);
      case 'home':
        return home();
      case 'log':
        return logPage();
      case 'export':
        return exportLog();
      case 'clear':
        if (confirm('Delete all Saakshi training results from this browser?')) {
          logData = [];
          try {
            localStorage.removeItem(key);
          } catch {
            notify('Unable to clear browser storage.');
          }
          logPage();
        }
        return;
      case 'challenge':
        return await challenge();
      case 'nextReport':
        if (scored && round < 2) {
          round++;
          showRound();
        }
        return;
      case 'side':
        return judge('DIFFERENT_DIRECTION');
      case 'location':
        return judge('DIFFERENT_CODE');
      case 'same':
        return judge('MATCH');
      case 'callerView':
        savedCard = Array.from(main.children);
        return callerView();
      case 'returnToCard':
        page('');
        main.replaceChildren(...savedCard);
        savedCard = null;
        $('preview').scrollIntoView({ block: 'start' });
        $('share').querySelector('button').focus({ preventScroll: true });
        return;
      case 'evidence':
        return evidence();
      case 'encode':
      case 'decode':
        return await locate(b.dataset.do === 'encode');
      case 'run':
        return await run();
      case 'cancel':
        home();
        return notify('Countdown cancelled. No alert was sent.');
      case 'bench':
        return await bench();
      case 'rebench':
        return await bench(+$('th').value);
      case 'default':
        return await bench(4);
      case 'choose':
        cancelRequest();
        current = +b.dataset.i;
        document.querySelectorAll('.scenario').forEach((el, i) => {
          el.setAttribute('aria-pressed', current === i);
          el.querySelector('.radio').innerHTML = current === i ? icon('check', 13) : '';
        });
        $('selectedName').textContent = cases[current][1] + ' · ' + threshold.toFixed(1) + ' g';
        $('selectedDrill').textContent = cases[current][1];
        $('runSelection').hidden = false;
        return;
      case 'witness':
        return startWitness();
      case 'scan':
        return await scan(b);
      case 'confirm':
        return await confirmDetails();
      case 'retryCard':
        return await refreshCard();
      case 'lang':
        training.lang = b.dataset.code;
        if ($('guide').open) showGuide();
        document
          .querySelectorAll('.segments button')
          .forEach((el) => el.setAttribute('aria-pressed', b === el));
        return await refreshCard();
      case 'qr':
        qrVisible = !qrVisible;
        return await refreshCard();
      case 'readback':
        savedCard = null;
        return readback();
      case 'flag':
      case 'accept':
        return await checkReadback(b.dataset.do === 'flag');
      case 'verify':
        return await verify();
    }
  } catch (err) {
    notify(err.message);
  }
});
home();
if (pilotActive) armPilotClock();
