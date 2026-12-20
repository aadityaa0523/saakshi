// Local runner smoke tests. No GPS, personal inputs, camera, network service or dispatch.
import assert from 'node:assert/strict';
import { startRunner } from './test-server.mjs';
const runner = process.argv.includes('--isolated') ? await startRunner() : null;
const base = runner?.base ?? 'http://127.0.0.1:18442/';
try {
  await verify();
} finally {
  await runner?.stop();
}

async function verify() {
  let checks = 0;
  function eq(actual, expected) {
    assert.deepEqual(actual, expected);
    checks++;
  }
  async function api(route, params = {}, status = 200, extraHeaders = {}) {
    const res = await fetch(base + 'api/' + route, {
      method: 'POST',
      body: new URLSearchParams(params),
      headers: { 'X-Saakshi': 'drill', ...extraHeaders },
      redirect: 'error',
      signal: AbortSignal.timeout(15000),
    });
    eq(res.status, status);
    if (res.ok) return res.json();
  }
  const root = await fetch(base, { redirect: 'error', signal: AbortSignal.timeout(5000) });
  eq(root.status, 200);
  eq(root.headers.get('cache-control'), 'no-store');
  eq(root.headers.get('x-content-type-options'), 'nosniff');
  eq(root.headers.get('content-security-policy').includes("frame-ancestors 'none'"), true);
  eq((await root.text()).includes('Saakshi'), true);
  eq(root.headers.get('content-security-policy').includes("connect-src 'self' blob:"), true);
  const script = await (await fetch(base + 'vendor/v1.json')).json();
  for (const id of [
    'approach_safely',
    'breathing_unsure',
    'intent_remove_helmet',
    'dont_move_neck',
    'intent_give_water',
  ]) {
    const line = script.lines.find((line) => line.id === id);
    for (const locale of ['en', 'hi', 'te']) eq(Boolean(line?.text[locale]), true);
  }
  for (const path of [
    'app.js',
    'style.css',
    'vendor/saakshi_night.png',
    'mark.svg',
    'vendor/eng.traineddata.gz',
    'vendor/worker.min.js',
    'vendor/tesseract-core-lstm.wasm.js',
    'vendor/tesseract.min.js',
    'vendor/manrope-latin-wght-normal.woff2',
  ]) {
    const res = await fetch(base + path, { redirect: 'error', signal: AbortSignal.timeout(5000) });
    eq(res.status, 200);
    eq(Number(res.headers.get('content-length')) > 0, true);
    await res.body.cancel();
  }
  await api('bench', {}, 200, { Origin: base.slice(0, -1) });
  await api('card', { landmark: 'x'.repeat(4097) }, 400);
  await api('card', { landmark: 'Gate 98765,43210' }, 400);
  await api('card', { toward: 'site2.in' }, 400);
  await api('missing', {}, 400);
  await api('face', { phase: 'NOT_A_STATE' }, 400);
  await api('face', { phase: 'ASK', reply: 'CONFIRM_CONTACT' }, 400);
  await api('face', { phase: 'VOLUNTEERED', reply: 'ACCEPT' }, 400);
  const questions = {
    en: 'Can you call 112?',
    hi: 'क्या आप 112 मिला सकते हैं?',
    te: 'మీరు 112కి కాల్ చేయగలరా?',
  };
  const offers = {
    en: 'They offered to call.',
    hi: 'वे कॉल करने को तैयार हैं।',
    te: 'వారు కాల్ చేస్తామన్నారు.',
  };
  for (const helper of Object.keys(questions)) {
    for (const witness of Object.keys(offers)) {
      const start = await api('face', { helper, witness });
      eq(start.question, questions[helper]);
      eq(start.connected, 'UNKNOWN');
      eq(start.brief.includes('Lake Gate 7'), true);
      const offer = await api('face', { helper, witness, phase: start.phase, reply: 'ACCEPT' });
      eq(offer.answer, offers[witness]);
      eq(offer.connected, 'UNKNOWN');
    }
  }
  for (const [phase, reply, expected, contact] of [
    ['ASK', 'DECLINE', 'DECLINED', 'UNKNOWN'],
    ['DECLINED', 'ASK_ANOTHER', 'ASK', 'UNKNOWN'],
    ['VOLUNTEERED', 'NO_ANSWER', 'FAILED', 'NO'],
    ['FAILED', 'ASK_ANOTHER', 'ASK', 'UNKNOWN'],
    ['VOLUNTEERED', 'LOST_TOUCH', 'UNREACHABLE', 'UNKNOWN'],
    ['CONFIRM', 'LOST_TOUCH', 'UNREACHABLE', 'UNKNOWN'],
    ['UNREACHABLE', 'ASK_ANOTHER', 'ASK', 'UNKNOWN'],
    ['VOLUNTEERED', 'CLAIM_CONTACT', 'CONFIRM', 'UNKNOWN'],
    ['CONFIRM', 'CONFIRM_CONTACT', 'REACHED', 'YES'],
    ['REACHED', 'CORRECT', 'VOLUNTEERED', 'UNKNOWN'],
  ]) {
    const next = await api('face', { phase, reply, helper: 'hi', witness: 'te' });
    eq(next.phase, expected);
    eq(next.connected, contact);
  }
  await api('face', { phase: 'UNREACHABLE', reply: 'CONFIRM_CONTACT' }, 400);
  await api('face', { phase: 'REACHED', reply: 'LOST_TOUCH' }, 400);
  let batch = await api('bench');
  eq(
    batch.traces.map((t) => t.countdown),
    [true, false, false, false, false, false],
  );
  eq(batch.traces.find((t) => t.scenario === 'LOSS').samples.at(-1).kmh, null);
  eq((await api('run', { scenario: 'IMPACT', threshold: 8 })).countdown, false);
  await api('run', { scenario: 'bogus' }, 400);
  await api('bench', {}, 400, { Origin: 'https://example.org' });
  await api('bench', {}, 400, { 'X-Saakshi': '' });
  await api('card', { toward: 'a'.repeat(4100) }, 400);
  await api('card', { landmark: 'https://example.org' }, 400);
  await api('card', { landmark: 'Gate 123456789' }, 400);
  const drill = {
    landmark: 'Lake Gate 7',
    toward: 'Bengaluru',
    heardCode: '4223PCC624',
    heardToward: 'Bengaluru',
  };
  for (const [heardLandmark, heardToward, expected] of [
    ['Lake Gate 7', 'Bengaluru', 'MATCH'],
    ['Lake Gate 7', 'Hyderabad', 'DIFFERENT_DIRECTION'],
    ['Lake Gate 1', 'Bengaluru', 'DIFFERENT_LANDMARK'],
    ['', 'Bengaluru', 'INCOMPLETE'],
  ]) {
    const card = await api('card', { ...drill, gps: 'off', heardLandmark, heardToward });
    eq(card.result, expected);
    eq(card.gps, null);
    eq(card.message.includes(drill.heardCode), false);
  }
  for (const [lang, warning] of [
    ['en', 'PRACTICE'],
    ['hi', 'अभ्यास'],
    ['te', 'సాధన'],
  ]) {
    for (const gps of ['on', 'off']) {
      const card = await api('card', { ...drill, lang, gps, qr: 'yes' });
      eq(card.message.startsWith(warning), true);
      eq(card.message.includes('Lake Gate 7'), true);
      eq(card.message.includes('DIGIPIN'), gps === 'on');
      eq(card.pin, gps === 'on' ? '4223PCC624' : null);
      eq(card.result, gps === 'on' ? 'MATCH' : 'INCOMPLETE');
      eq(card.qr.startsWith('data:image/png;base64,iVBOR'), true);
    }
  }
  for (const [params, result] of [
    [{ heardCode: '4223PCC62T' }, 'DIFFERENT_CODE'],
    [{ heardCode: 'Z' }, 'INVALID_CODE'],
    [{ heardToward: 'Hyderabad' }, 'DIFFERENT_DIRECTION'],
    [{ heardToward: '' }, 'INCOMPLETE'],
    [{ heardToward: 'bengaluru' }, 'MATCH'],
  ]) {
    eq((await api('card', { ...drill, ...params })).result, result);
  }
  eq((await api('locate', { lat: '13.11179621', lon: '80.20264269' })).pin, '4T396F42L7');
  eq((await api('locate', { code: '4P3JK852C9' })).latitude.toFixed(6), '12.971601');
  eq((await api('locate', { lat: 'NaN', lon: 78 })).pin, null);
  eq((await api('locate', { lat: 45, lon: 78 })).pin, null);
  eq((await api('locate', { code: '1234567890' })).latitude, null);
  const shuffled = await api('repeat');
  eq(shuffled.map((r) => r.result).sort(), ['DIFFERENT_CODE', 'DIFFERENT_DIRECTION', 'MATCH']);
  for (const r of shuffled) {
    eq(r.code.length, 10);
    eq(r.heardCode.length, 10);
    eq(
      r.result,
      r.code !== r.heardCode
        ? 'DIFFERENT_CODE'
        : r.toward !== r.heardToward
          ? 'DIFFERENT_DIRECTION'
          : 'MATCH',
    );
  }
  const scene = await api('card', {
    ...drill,
    people: 'SEVERAL',
    caller: 'OTHER',
    risks: 'FIRE,FUEL',
    responds: 'NO',
    qr: 'yes',
  });
  for (const text of [scene.brief, scene.message]) {
    eq(text.includes('3+'), true);
    eq(text.includes('Fuel spill'), true);
    eq(text.includes('Smoke or fire'), true);
    eq(text.includes('Person trapped'), false);
    eq(text.includes('Lake Gate 7'), true);
  }
  eq(scene.message.includes('Another helper'), true);
  eq(scene.brief.startsWith('Practice only'), true);
  eq(scene.brief.includes('Rider responding? No'), true);
  eq(scene.qr.startsWith('data:image/png;base64,'), true);
  const untouched = await api('card', { people: 'unknown', caller: 'not a role', risks: 'script' });
  eq(untouched.message.includes('script'), false);
  eq(untouched.message.includes('3+'), false);
  console.log('Laptop API and asset assertions passed:', checks);
  console.log('6/6 synthetic detector outcomes at 4 g. Impact correctly missed at 8 g.');
  console.log(
    '6/6 multilingual practice cards with and without GPS encoded and decoded exactly by ZXing.',
  );
}
