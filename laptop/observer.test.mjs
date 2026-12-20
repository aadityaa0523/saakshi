import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import vm from 'node:vm';
import { webcrypto } from 'node:crypto';

const html = readFileSync(new URL('../tools/field-drill.html', import.meta.url), 'utf8');
const source = html.split('<script>')[1].split('</script>')[0];

function scorecard() {
  let now = 0,
    timer,
    saved;
  const controls = {};
  const element = () => ({
    classList: { add() {}, remove() {}, toggle() {} },
    add() {},
    click() {},
    replaceChildren() {},
    append(child) {
      if (child.id) controls[child.id] = child;
    },
  });
  for (const [, id] of html.matchAll(/ id="([^"]+)"/g)) controls[id] = element();
  vm.runInNewContext(source, {
    crypto: webcrypto,
    performance: { now: () => now },
    document: { getElementById: (id) => controls[id], createElement: element },
    window: { scrollTo() {}, addEventListener() {} },
    Option: class {},
    Blob,
    URL: {
      createObjectURL(blob) {
        saved = blob;
        return 'test';
      },
      revokeObjectURL() {},
    },
    setTimeout(fn) {
      fn();
    },
    setInterval(fn) {
      timer = fn;
      return 1;
    },
    clearInterval() {
      timer = null;
    },
  });
  function begin(pair) {
    controls.pair.value = String(pair);
    controls.consent.checked = true;
    controls.consent.onchange();
    controls.begin.onclick();
  }
  function attempt(ms, early = 'unknown', left = 'unknown') {
    controls.start.onclick();
    now += ms;
    timer();
    if (timer) controls.stopClock.onclick();
    controls.offer.value = early;
    controls.left.value = left;
    controls.replaced.value = 'yes';
    controls.final.value = 'reached';
    controls.save.onclick();
  }
  return {
    controls,
    reviewFile(id) {
      saved = undefined;
      controls[id].onclick();
      return saved?.text();
    },
    begin,
    attempt,
    download() {
      controls.export.onclick();
      return saved?.text();
    },
  };
}

test('trainer never exports before consent, from a partial pair or after withdrawal', () => {
  const s = scorecard();
  s.controls.begin.onclick();
  assert.equal(s.download(), undefined);
  s.begin(1);
  s.controls.start.onclick();
  s.controls.stopClock.onclick();
  s.controls.save.onclick();
  assert.match(s.controls.notice.textContent, /Select all/);
  s.controls.stop.onclick();
  assert.equal(s.controls.consent.checked, false);
  assert.equal(s.download(), undefined);
  s.begin(1);
  s.attempt(1000);
  assert.equal(s.download(), undefined);
  s.controls.stop.onclick();
  assert.equal(s.download(), undefined);
});

test('12 simulated pairs balance method and interruption in both rounds', async () => {
  const counts = new Map();
  for (let i = 1; i <= 12; i++) {
    const s = scorecard();
    s.begin(i);
    s.attempt(18000);
    s.attempt(90000, 'reached', 'missing');
    const [header, first, second] = (await s.download()).trim().split('\r\n');
    assert.match(header, /elapsed_ms,timeout,premature,complete$/);
    assert.match(first, /,18000,false,no,true$/);
    assert.match(second, /,90000,true,yes,false$/);
    for (const row of [first, second]) {
      const key = row.split(',').slice(1, 4).join('/');
      counts.set(key, (counts.get(key) || 0) + 1);
    }
  }
  assert.equal(counts.size, 8);
  assert.deepEqual([...counts.values()], Array(8).fill(3));
});

test('missing outcomes and a false report before reassignment stay visible after correction', async () => {
  const s = scorecard();
  s.begin(2);
  s.attempt(8000, 'missing', 'unclear');
  s.attempt(30000, 'unknown', 'reached');
  const result = await s.download();
  assert.match(result, /,8000,false,unobserved,false/);
  assert.match(result, /,30000,false,yes,false/);
});

async function roundTrip(pair, ms1, ms2, early = 'unknown') {
  const session = scorecard();
  session.begin(pair);
  session.attempt(ms1, early);
  session.attempt(ms2);
  return session.download();
}

async function review(items) {
  const { controls } = scorecard();
  controls.batch.files = items.map((text) => new Blob([text]));
  await controls.batch.onchange();
  return controls.report.textContent;
}

test('blinded exports hide assignments and computed verdicts, with a stable separate key', async () => {
  const s = scorecard();
  const items = [await roundTrip(1, 30, 75), await roundTrip(2, 810, 90000, 'reached')];
  const load = async (items) => {
    s.controls.batch.files = items.map((text) => new Blob([text]));
    await s.controls.batch.onchange();
  };
  await load(items);
  const anonymous = await s.reviewFile('blindRows');
  const key = await s.reviewFile('methodKey');
  assert.equal(anonymous, await s.reviewFile('blindRows'));
  assert.doesNotMatch(anonymous, /pair|method|round|card|app|scenario|complete|premature|timeout/);
  assert.match(key, /,app,/);
  assert.match(key, /,card,/);
  const ids = (s) =>
    s
      .trim()
      .split('\r\n')
      .slice(1)
      .map((r) => r.split(',')[0]);
  assert.equal(new Set(ids(anonymous)).size, 4);
  assert.deepEqual(ids(anonymous), ids(key));
  s.controls.eraseBatch.onclick();
  assert.equal(s.reviewFile('methodKey'), undefined);
  await load(items);
  assert.notEqual(await s.reviewFile('blindRows'), anonymous);
  await load([items[0], items[0]]);
  assert.equal(s.reviewFile('blindRows'), undefined);
  await load(['invalid']);
  assert.equal(s.reviewFile('methodKey'), undefined);
});

test('observer compares only paired correct times and keeps timeout and missing counts', async () => {
  const report = await review([
    await roundTrip(1, 30000, 22000),
    await roundTrip(2, 24000, 30000),
    await roundTrip(3, 90000, 1000, 'missing'),
    await roundTrip(4, 100, 46000, 'reached'),
  ]);
  assert.match(report, /4 of 12 pairs supplied/);
  assert.match(report, /Correct with both methods  2\/4/);
  assert.match(report, /app minus card\)  -7\.00 s/);
  assert.match(report, /Premature contact  1\/4/);
  assert.match(report, /Early status unclear or missing  1\/4/);
  assert.match(report, /Timed out  1\/4/);
  assert.match(await review([await roundTrip(3, 90000, 0)]), /No paired time comparison/);
  assert.match(
    await review([await roundTrip(1, 89999.9, 10000)]),
    /Correct with both methods  1\/1/,
  );
});

test('observer rejects duplicates, partial or contradictory results and wrong assignments', async () => {
  const pair = await roundTrip(1, 1234, 24000);
  assert.match(await review([pair, pair]), /Duplicate pair/);
  for (const invalid of [
    pair.split('\r\n').slice(0, 2).join('\n'),
    pair.replace('1234', '90000'),
    pair.replace('unknown', 'reached'),
    pair.replace('card', 'app'),
    pair.replace('unknown', '=1234'),
    pair.replace('1,2,', '2,2,'),
    pair.replace('false,no,true', 'false,no,false'),
  ]) {
    assert.match(await review([await roundTrip(2, 10000, 10000), invalid]), /No partial results/);
  }
  assert.match(await review([pair.repeat(20)]), /up to 12/);
});

test('a late file read cannot repopulate results after clearing the observer', async () => {
  const pair = await roundTrip(1, 5000, 7000);
  const { controls } = scorecard();
  let resolveRead;
  const text = () =>
    new Promise((resolve) => {
      resolveRead = resolve;
    });
  controls.batch.files = [{ size: pair.length, text }];
  const pending = controls.batch.onchange();
  controls.eraseBatch.onclick();
  resolveRead(pair);
  await pending;
  assert.equal(controls.report.textContent, '');
  controls.batch.files = [new Blob([pair])];
  await controls.batch.onchange();
  assert.match(controls.report.textContent, /app minus card\)  2\.00 s/);
  controls.pair.value = '2';
  controls.consent.checked = true;
  controls.begin.onclick();
  assert.equal(controls.report.textContent, '');
});
