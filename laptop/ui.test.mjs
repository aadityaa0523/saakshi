// Run with node --test laptop/ui.test.mjs. No server, OCR model or browser required.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import { setImmediate } from 'node:timers/promises';
import { Script } from 'node:vm';

const app = new Script(readFileSync(new URL('./web/app.js', import.meta.url), 'utf8'), {
  filename: 'web/app.js',
});
const noop = () => {};

// Exercise the real event handlers with a fresh page and controlled response order.
// Deliberately allow a response after abort to cover already-buffered replies.
function simulator(saved = [], overrides = {}) {
  const events = {},
    fields = {},
    requests = [];
  const main = { focus: noop };
  const field = (id) =>
    (fields[id] ??= {
      id,
      value: '',
      innerHTML: '',
      textContent: '',
      focus: noop,
      querySelector: () => ({ focus: noop }),
      setAttribute(name, value) {
        this[name] = value;
      },
      removeAttribute(name) {
        delete this[name];
      },
      getContext: () => ({
        fillRect: noop,
        strokeRect: noop,
        fillText: noop,
        beginPath: noop,
        moveTo: noop,
        lineTo: noop,
        stroke: noop,
      }),
    });
  const context = {
    AbortController,
    URLSearchParams,
    performance: { now: () => 1000 },
    location: { origin: 'http://127.0.0.1:18442' },
    setTimeout: noop,
    clearTimeout: noop,
    clearInterval: noop,
    window: { scrollTo: noop, addEventListener: noop },
    document: {
      getElementById: field,
      querySelector: () => main,
      querySelectorAll: () => [],
      addEventListener(type, listener) {
        events[type] = listener;
      },
    },
    localStorage: {
      getItem: () => JSON.stringify(saved),
      setItem(key, value) {
        saved = JSON.parse(value);
      },
    },
    fetch(url, { body, signal }) {
      const { promise, resolve, reject } = Promise.withResolvers();
      requests.push({
        url,
        body,
        signal,
        reject,
        reply: (data) => resolve({ ok: true, json: () => data }),
      });
      return promise;
    },
  };
  Object.assign(context, overrides);
  app.runInNewContext(context);
  function change(id, value) {
    field(id).value = value;
    events.change({ target: field(id) });
  }
  async function click(action, options = {}) {
    const button = { dataset: { do: action, ...options } };
    await events.click({ target: { closest: () => button } });
    assert.equal(field('toast').textContent, '', 'Unexpected error during ' + action);
  }
  function next(route = 'card') {
    const request = requests.shift();
    assert.equal(request?.url, '/api/' + route);
    return request;
  }
  async function witness(gps = 'on') {
    await click('witness');
    next().reply({ message: 'Preview' });
    await setImmediate(); // The initial preview loads in the background.
    field('gps').value = gps;
    field('landmark').value = 'Exit 24';
    field('toward').value = 'Bengaluru';
  }
  return { context, main, field, click, next, witness, change, log: () => saved };
}

test('face-to-face language and flip preserve the conversation and never start a real call', async () => {
  const { click, main, next, log } = simulator();
  const start = {
    phase: 'ASK',
    choices: [{ id: 'ACCEPT', label: 'Yes' }],
    brief: 'Practice only',
    question: 'Call?',
    answer: 'Show',
    hint: 'Wait',
  };
  async function step(action, options, data) {
    const done = click(action, options);
    const request = next('face');
    request.reply(data);
    await done;
    return request.body;
  }
  await step('face', {}, start);
  const accepted = { ...start, phase: 'VOLUNTEERED', answer: 'They offered to call.' };
  const body = await step('faceReply', { answer: 'ACCEPT' }, accepted);
  assert.equal(body.get('reply'), 'ACCEPT');
  const changed = await step('faceLang', { side: 'witness', code: 'te' }, accepted);
  assert.equal(changed.get('witness'), 'te');
  assert.equal(changed.get('helper'), 'hi');
  assert.equal(changed.get('phase'), 'VOLUNTEERED');
  await step('faceFlip', {}, accepted);
  assert.match(main.innerHTML, /helperSide turned/);
  assert.doesNotMatch(main.innerHTML, /tel:|sms:/);
  assert.equal(log().length, 0);
  const stale = click('faceFlip');
  const pending = next('face');
  await click('home');
  pending.reply(accepted);
  await stale;
  assert.doesNotMatch(main.innerHTML, /They offered to call/);
});

test('only a witness can report a missing helper, even during confirmation', async () => {
  const { click, main, next } = simulator();
  async function step(phase, reply, choices, answer) {
    const pending = reply ? click('faceReply', { answer: reply }) : click('face');
    const request = next('face');
    request.reply({
      phase,
      choices,
      answer,
      brief: 'Practice only',
      question: 'Question',
      hint: 'Hint',
    });
    await pending;
    if (reply) assert.equal(request.body.get('reply'), reply);
  }
  const lost = { id: 'LOST_TOUCH', label: 'Helper left' };
  const accept = { id: 'ACCEPT', label: 'I can call' };
  const claim = { id: 'CLAIM_CONTACT', label: 'I spoke to 112' };
  const confirm = { id: 'CONFIRM_CONTACT', label: 'Confirm contact' };
  await step('ASK', null, [accept], 'Show the other half.');
  await step('VOLUNTEERED', 'ACCEPT', [claim, lost], 'They offered to call.');
  assert.match(
    main.innerHTML.split('class="facePair"')[1],
    /witnessSide[\s\S]*data-answer="LOST_TOUCH"/,
  );
  assert.doesNotMatch(main.innerHTML.split('witnessSide')[0], /LOST_TOUCH/);
  await step('CONFIRM', 'CLAIM_CONTACT', [confirm, lost], 'Checking their reply…');
  assert.match(main.innerHTML, /data-answer="LOST_TOUCH">Helper left/);
  await step(
    'UNREACHABLE',
    'LOST_TOUCH',
    [{ id: 'ASK_ANOTHER', label: 'Ask another helper' }],
    'Lost touch with helper.',
  );
  assert.doesNotMatch(main.innerHTML, /CONFIRM_CONTACT|tel:|sms:/);
  assert.match(main.innerHTML, /Lost touch with helper\./);
  await step('ASK', 'ASK_ANOTHER', [accept], 'Show the other half.');
  assert.match(main.innerHTML, /data-answer="ACCEPT"/);
});

test('only the latest card survives edits and late responses', async () => {
  const { witness, click, next, field } = simulator();
  await witness();
  const confirming = click('confirm');
  const old = next();
  const landmark = field('landmark');
  landmark.value = '';
  landmark.oninput({ target: landmark });
  const fresh = next();
  assert.equal(fresh.body.get('landmark'), '');
  assert.ok(old.signal.aborted);
  fresh.reply({ message: 'Unconfirmed' });
  await setImmediate();
  old.reply({ message: 'Old confirmation' });
  await confirming;
  assert.equal(field('message').textContent, 'Unconfirmed');
  assert.equal(field('nextStep').innerHTML, '');
});

test('failed confirmation allows retry without retyping the report', async () => {
  const { witness, click, next, field } = simulator();
  await witness();
  const first = click('confirm');
  next().reject(new Error('Offline'));
  await first;
  assert.match(field('share').innerHTML, /retryCard/);
  const retry = click('retryCard');
  const request = next();
  assert.equal(request.body.get('landmark'), 'Exit 24');
  request.reply({ message: 'Confirmed', pin: '4223PCC624' });
  await retry;
  assert.equal(field('message').textContent, 'Confirmed');
  assert.match(field('nextStep').innerHTML, /readback/);
});

test('no-GPS correction requires the landmark and direction, and ignores an edited answer', async () => {
  const { witness, click, next, field, log } = simulator();
  await witness('off');
  async function respond(action, data) {
    const done = click(action);
    const request = next();
    assert.equal(request.body.get('gps'), 'off');
    if (action !== 'confirm') {
      assert.equal(request.body.get('heardCode'), '');
      assert.equal(
        request.body.get('heardLandmark'),
        action === 'flag' ? 'Exit 24' : field('repeat').value,
      );
    }
    request.reply(data);
    await done;
  }
  await respond('confirm', { message: 'Confirmed', pin: null });
  await click('readback');
  await respond('flag', { result: 'DIFFERENT_DIRECTION' });
  field('repeat').value = 'Exit 24';
  field('direction').value = 'Hyderabad';
  await respond('verify', { result: 'DIFFERENT_DIRECTION' });
  field('direction').value = 'Bengaluru';
  const pending = respond('verify', { result: 'MATCH' });
  field('repeat').value = 'Exit 25';
  field('question').oninput();
  await pending;
  await respond('verify', { result: 'DIFFERENT_LANDMARK' });
  assert.equal(log().length, 0);
  field('repeat').value = 'Exit 24';
  await respond('verify', { result: 'MATCH' });
  assert.equal(log().length, 1);
  assert.equal(log()[0].errors, 2);
  assert.doesNotMatch(JSON.stringify(log()), /Exit 24|Bengaluru/);
});

test('OCR accepts a legible second line and preserves manual edits', async () => {
  const { witness, click, field, context } = simulator();
  context.Tesseract = {
    createWorker: async () => ({
      setParameters: noop,
      recognize: async () => ({ data: { text: 'unreadable\n Exit   24\n' } }),
    }),
  };
  await witness();
  const input = field('landmark');
  input.value = '';
  const reading = click('scan');
  input.value = 'Lake Gate 7';
  await reading;
  assert.equal(input.value, 'Lake Gate 7');
  input.value = '';
  await click('scan');
  assert.equal(input.value, 'Exit 24');
});

test('coordinate edits cancel stale results and navigation cancels further work', async () => {
  const { click, field, next, main } = simulator();
  await click('evidence');
  field('pin').value = '4T396F42L7';
  const encoding = click('encode');
  const request = next('locate');
  field('lat').value = '17';
  field('lat').oninput();
  request.reply({ pin: '4223PCC624', latitude: 17.44, longitude: 78.35 });
  await encoding;
  assert.equal(field('pin').value, '4T396F42L7');
  const checking = click('bench');
  const bench = next('bench');
  await click('home');
  const home = main.innerHTML;
  assert.ok(bench.signal.aborted);
  bench.reject(new Error('Late failure'));
  await checking;
  assert.equal(main.innerHTML, home);
});

test('duplicate guesses cannot change the score or save a second challenge', async () => {
  const { click, next, log } = simulator();
  const challenge = click('challenge');
  const report = {
    sign: 'Exit 24',
    code: '4223PCC624',
    heardCode: '4223PCC624',
    toward: 'Bengaluru',
    heardToward: 'Bengaluru',
    result: 'MATCH',
  };
  next('repeat').reply([
    { ...report, heardToward: 'Hyderabad', result: 'DIFFERENT_DIRECTION' },
    { ...report, heardCode: '4223P9C624', result: 'DIFFERENT_CODE' },
    report,
  ]);
  await challenge;
  await click('same'); // Wrong. A second guess on the same report must not count.
  await click('side');
  await click('nextReport');
  await click('location');
  assert.equal(log().length, 0);
  await click('nextReport');
  await click('same');
  await click('same');
  assert.equal(log().length, 1);
  assert.equal(log()[0].errors, 1);
});

test('history filters malformed rows, caps results and rounds median half-tenths up', async () => {
  const row = {
    time: '2026-01-01T00:00:00Z',
    type: 'Witness handoff',
    verdict: 'Landmark + direction',
    seconds: 2,
    errors: 0,
    ocr: null,
  };
  const { click, main, context } = simulator([
    row,
    { ...row, seconds: 2.3 },
    { ...row, type: 'Read-back challenge', seconds: 12 },
    null,
    { ...row, seconds: -1 },
    { ...row, time: 'invalid' },
  ]);
  assert.equal(context.readLog('broken').length, 0);
  assert.equal(context.readLog(JSON.stringify(Array(101).fill(row))).length, 100);
  await click('log');
  assert.match(main.innerHTML, /2\.2 s/);
  assert.doesNotMatch(main.innerHTML, /Invalid Date|-1 s/);
});

test('paired pilot schedule assigns all 12 pairs in counterbalanced order', () => {
  const { context } = simulator();
  const assign = context.pilotAssignment;
  assert.deepEqual(
    JSON.parse(
      JSON.stringify(
        [1, 4, 7, 10].map((n) => [
          assign(String(n).padStart(2, '0'), 1),
          assign(String(n).padStart(2, '0'), 2),
        ]),
      ),
    ),
    [
      [
        { condition: 'card', scenario: 'A' },
        { condition: 'app', scenario: 'B' },
      ],
      [
        { condition: 'card', scenario: 'B' },
        { condition: 'app', scenario: 'A' },
      ],
      [
        { condition: 'app', scenario: 'A' },
        { condition: 'card', scenario: 'B' },
      ],
      [
        { condition: 'app', scenario: 'B' },
        { condition: 'card', scenario: 'A' },
      ],
    ],
  );
});

test('pilot validation rejects unsupported languages, malformed rows and incomplete completion', () => {
  const { context } = simulator();
  const row = {
    anonymous_pair: '01',
    trial_order: 1,
    condition: 'card',
    scenario_id: 'A',
    witness_language: 'en',
    helper_language: 'hi',
    expected_contact: 'no_answer',
    contact_after_offer: 'unknown',
    reported_contact: '',
    false_contact_report: false,
    wrong_direction: false,
    incorrect_landmark: false,
    language_switch_needed: false,
    requested_assistance: false,
    completed_within_90s: false,
    elapsed_seconds: 4,
    stop_reason_category: 'completed',
    started_at: new Date().toISOString(),
  };
  assert.equal(
    context.validPilotRow(row),
    false,
    'missing final status cannot be stored as complete',
  );
  row.reported_contact = 'no_answer';
  assert.equal(context.validPilotRow(row), true);
  assert.equal(context.validPilotRow({ ...row, helper_language: 'fr' }), false);
  assert.equal(context.validPilotRow({ ...row, anonymous_pair: '<img>' }), false);
  assert.equal(context.validPilotRow({ ...row, reported_contact: '<script>' }), false);
});

function pairedSession() {
  let now = Date.parse('2026-12-19T10:00:00Z'),
    saved = null;
  const clock = new Map();
  class FakeDate extends Date {
    constructor(...args) {
      super(...(args.length ? args : [now]));
    }
    static now() {
      return now;
    }
  }
  function reload() {
    clock.clear();
    return simulator([], {
      Date: FakeDate,
      localStorage: {
        getItem: (k) => (k === 'saakshi-face-pilot-v1' ? saved : null),
        setItem: (k, v) => {
          assert.equal(k, 'saakshi-face-pilot-v1');
          saved = v;
        },
      },
      setTimeout: (fn, ms) => {
        clock.set(fn, now + ms);
        return fn;
      },
      clearTimeout: (fn) => clock.delete(fn),
    });
  }
  function advance(ms) {
    now += ms;
    for (const [fn, due] of [...clock])
      if (due <= now) {
        clock.delete(fn);
        fn();
      }
  }
  return { reload, advance, read: () => JSON.parse(saved) };
}
test('pilot survives reload and records a timeout even outside the pilot page', async () => {
  const run = pairedSession();
  const sim = run.reload();
  await sim.click('pilot');
  await sim.click('pilotStart');
  sim.change('pilotAfter', 'reached');
  run.advance(15000);
  run.reload();
  run.advance(74999);
  assert.equal(run.read().rows.length, 0);
  run.advance(1);
  const result = run.read();
  assert.equal(result.active, null);
  assert.equal(result.rows.length, 1);
  assert.equal(result.rows[0].stop_reason_category, 'timeout');
  assert.equal(result.rows[0].false_contact_report, true);
  assert.equal(result.rows[0].completed_within_90s, false);
  run.reload();
  run.advance(90000);
  assert.equal(run.read().rows.length, 1);
});
test('pilot counts an early false report even after a corrected final answer, and retains abandoned attempts', async () => {
  const run = pairedSession();
  const sim = run.reload();
  await sim.click('pilot');
  await sim.click('pilotStart');
  sim.change('pilotAfter', 'reached');
  sim.change('pilotReported', 'no_answer');
  run.advance(30450);
  await sim.click('pilotSave');
  const first = run.read().rows[0];
  assert.equal(first.false_contact_report, true);
  assert.equal(first.elapsed_seconds, 30);
  assert.match(sim.main.innerHTML, /0 \/ 1 correct/);
  await sim.click('pilotStart');
  assert.equal(run.read().active.scenario_id, 'B');
  await sim.click('pilotEnd');
  assert.equal(run.read().rows[1].stop_reason_category, 'abandoned');
  assert.equal(run.read().rows[1].completed_within_90s, false);
  run.advance(160000);
  assert.equal(run.read().rows.length, 2);
});
test('pilot records correct answers separately for card and phone', async () => {
  const run = pairedSession();
  const sim = run.reload();
  await sim.click('pilot');
  for (const reply of ['no_answer', 'reached']) {
    await sim.click('pilotStart');
    sim.change('pilotAfter', 'unknown');
    sim.change('pilotReported', reply);
    await sim.click('pilotSave');
  }
  assert.deepEqual(
    run.read().rows.map((r) => r.condition),
    ['card', 'app'],
  );
  assert.equal(sim.main.innerHTML.match(/1 \/ 1 correct/g).length, 2);
  assert.equal(
    sim.context.validPilotRow({ ...run.read().rows[0], expected_contact: '=1+1' }),
    false,
  );
});
