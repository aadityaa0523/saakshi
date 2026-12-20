/**
 * Export a disconnected practice file from the exact Kotlin used by the Android app.
 * Run after ./gradlew -p checks laptop. The output itself needs only a browser.
 */
import { startRunner } from '../laptop/test-server.mjs';
import { readFile, writeFile } from 'node:fs/promises';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { join } from 'node:path';

function verifySavedCards(html, reports) {
  const cards = Object.values(reports).flatMap(lang =>
    Object.values(lang).flatMap(group => Object.values(group)));
  const images = [...html.matchAll(/data:image\/png;base64,([A-Za-z0-9+/=]+)/g)];
  assert.equal(cards.length, 60);
  assert.equal(images.length, cards.length);
  const input = cards.map(({text}, i) =>
    Buffer.from(text, 'utf8').toString('base64') + '\t' + images[i][1] + '\n').join('');
  const java = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', 'java') : 'java';
  execFileSync(java, ['-Xmx160m', '-Djava.awt.headless=true', '-cp', 'laptop/.runtime/lib/*',
    'tools/VerifyPracticeCards.java'], {
    cwd: new URL('../', import.meta.url), input, timeout: 60000, windowsHide: true,
  });
}

const runner = await startRunner();
const languages = ['en','hi','te'];
const graph = {}, data = {}, reports = {}, levels = {};
const api = async (route, params) => {
  const res = await fetch(runner.base + 'api/' + route, {
    method:'POST',body:new URLSearchParams(params),headers:{'X-Saakshi':'drill'},
    signal:AbortSignal.timeout(15000),redirect:'error'
  });
  assert.equal(res.status,200);
  return res.json();
};
try {
  const queue = new Set(['ASK']);
  let checked = 0;
  for (const phase of queue) {
    const links = graph[phase] = {};
    const pack = data[phase] = {};
    for (const lang of languages) {
      pack[lang] = await api('face',{phase,witness:lang,helper:lang});
      for(const {id} of pack[lang].choices) {
        const next = await api('face',{phase,reply:id,witness:lang,helper:lang});
        if (links[id]) assert.equal(links[id],next.phase);
        links[id]=next.phase; queue.add(next.phase);
      }
    }
    // Check all nine language combinations, including who gets each choice.
    for (const witness of languages) for (const helper of languages) {
      const row=await api('face',{phase,helper,witness});
      assert.equal(row.question,pack[helper].question);
      assert.equal(row.answer,pack[witness].answer);
      assert.equal(row.hint,pack[witness].hint);
      assert.equal(row.connected,phase==='REACHED'?'YES':phase==='FAILED'?'NO':'UNKNOWN');
      for (const {id,label} of row.choices) {
        const side=['ASK_ANOTHER','LOST_TOUCH'].includes(id)?witness:helper;
        assert.equal(label,pack[side].choices.find(c=>c.id===id).label);
      }
      checked++;
    }
  }
  assert.equal(checked,63);
  const examples = new Map();
  for (const firstLevel of ['', 'ON','BELOW','UNSURE']) {
    for (const secondLevel of ['', 'ON','BELOW','UNSURE']) {
      const {level}=await api('card',{lang:'en',firstLevel,secondLevel});
      levels[firstLevel+'|'+secondLevel]=level;
      examples.set(level,{firstLevel,secondLevel});
      if (level==='ON'||level==='BELOW') assert.ok(firstLevel===level && secondLevel===level);
    }
  }
  assert.equal(examples.size,5);
  for (const lang of languages) {
    reports[lang]={};
    for(const [key,connected,caller] of [
      ['none','UNKNOWN','UNKNOWN'],['offer','UNKNOWN','OTHER'],
      ['failed','NO','OTHER'],['reached','YES','OTHER']]) {
      reports[lang][key]={};
      for (const [level,choices] of examples) {
      const c=await api('card',{lang,connected,caller,...choices,gps:'off',landmark:'Lake Gate 7',toward:'Bengaluru',
        at:String(Date.parse('2026-12-20T12:53:00Z')),qr:'yes'});
      assert.equal(c.gps,null);
      assert.match(c.message,/^(PRACTICE|अभ्यास|సాధన)/);
      assert.match(c.message,/Lake Gate 7/);
      assert.match(c.qr,/^data:image\/png;base64,/);
      assert.equal(c.level,level);
      if (c.levelLine) assert.ok(c.message.includes(c.levelLine) && c.brief.includes(c.levelLine));
      reports[lang][key][level]={text:c.message, image:c.qr, line:c.levelLine};
      }
    }
  }
  const page=await readFile(new URL('pocket-template.html',import.meta.url),'utf8');
  const payload=JSON.stringify({graph,data,reports,levels}).replaceAll('<','\\u003c');
  const result=page.replace('/*KOTLIN_DATA*/null',()=>payload);
  assert.ok(result.includes(payload));
  const target=new URL('../docs/Saakshi-offline.html',import.meta.url);
  const checking = process.argv.includes('--check');
  if (!checking) await writeFile(target,result);
  const saved = await readFile(target,'utf8');
  if (checking) {
    // PNG compression varies by platform. Compare the page, then decode every saved QR.
    const normalized = x => x.replaceAll('\r\n','\n').replace(/data:image\/png;base64,[A-Za-z0-9+/=]+/g,'QR');
    assert.ok(normalized(saved)===normalized(result),'Rebuild docs/Saakshi-offline.html');
  }
  verifySavedCards(saved, reports);
  console.log('63 bilingual screens, 16 road-level pairs and 60 practice QR reports verified. File bytes:',Buffer.byteLength(result));
} finally {await runner.stop()}
