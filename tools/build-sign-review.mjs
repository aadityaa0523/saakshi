import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { strict as assert } from "node:assert";
import { fileURLToPath } from "node:url";

// Rebuild the portable review from the recorded offline run. No inference runs in the browser.
const root = new URL("../", import.meta.url);
const read = (path) => readFileSync(new URL(path, root));
const text = (path) => read(path).toString("utf8").trim().replaceAll("\r", "");
const esc = (s) =>
  s
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
const data = (path, type) =>
  "data:image/" + type + ";base64," + read(path).toString("base64");
const [header, ...lines] = text("docs/validation/small-photos-1.5.csv").split(
  "\n",
);
assert.equal(header, "photo,script,expected,suggestions,outcome,elapsed_ms");
assert.equal(lines.length, 16);
const rows = lines.map((line) => {
  // The instrument writes every field in quotes and doubles any embedded quote.
  assert.match(line, /^"(?:[^"]|"")*"(?:,"(?:[^"]|"")*"){5}$/u);
  const [id, script, target, candidates, outcome, ms] = line
    .slice(1, -1)
    .split('","')
    .map((s) => s.replaceAll('""', '"'));
  assert.match(id, /^[a-z]+$/);
  assert.match(ms, /^\d+$/);
  assert.ok(
    ["FOUND", "MISS", "ABSTAIN", "STRAY", "UNAVAILABLE"].includes(outcome),
  );
  return { id, script, target, candidates, outcome, ms };
});
const [, ...credits] = text(
  "app/src/main/assets/licenses/Indian-signs.txt",
).split("\n\n");
assert.equal(credits.length, 8);
const photos = credits.map((entry, i) => {
  const [names, url, licenseUrl] = entry.split("\n");
  const [file, title, author, license] = names.split(" | ");
  const id = file.replace(/\.jpg$/, "");
  assert.match(id, /^[a-z]+$/);
  assert.ok(url.startsWith("https://commons.wikimedia.org/wiki/File:"));
  assert.ok(licenseUrl.startsWith("https://creativecommons.org/"));
  const readings = rows.filter((row) => row.id === id);
  assert.deepEqual(
    readings.map((r) => r.script),
    ["LATIN", "DEVANAGARI"],
  );
  return {
    no: String(i + 1).padStart(2, "0"),
    file,
    id,
    title,
    author,
    license,
    url,
    licenseUrl,
    readings,
  };
});
assert.equal(new Set(photos.map((p) => p.id)).size, 8);
const positives = rows.filter((r) => r.target);
const found = positives.filter((r) => r.outcome === "FOUND").length;
const controls = rows.filter((r) => !r.target);
const abstained = controls.filter((r) => r.outcome === "ABSTAIN").length;
const label = {
  FOUND: "Target found",
  MISS: "Target missed",
  ABSTAIN: "No suggestion",
  STRAY: "Unexpected suggestion",
  UNAVAILABLE: "Reader unavailable",
};
function result(row) {
  const status = ["FOUND", "ABSTAIN"].includes(row.outcome) ? "ok" : "miss";
  const script = row.script === "LATIN" ? "English" : "हिन्दी";
  return `<section><div class="top"><h3>${script}</h3><span class="${status}">${label[row.outcome]}</span></div>
    <p class="target">${row.target ? "Look for <b>" + esc(row.target) + "</b>" : "Control · No place expected"}</p>
    <small>READER OUTPUT &nbsp; / &nbsp; ${row.ms} ms</small>
    <ol>${
      row.candidates
        ? row.candidates
            .split(" | ")
            .map((s) => "<li>" + esc(s) + "</li>")
            .join("")
        : "<li>None</li>"
    }</ol></section>`;
}
const cards = photos
  .map(
    (p) => `
  <article id="${p.id}">
    <figure>
      <img loading="lazy" src="${data("app/src/main/assets/signs/" + p.file, "jpeg")}" alt="${esc(p.title)}">
      <figcaption><a href="${esc(p.url)}">${esc(p.author)}</a> · <a href="${esc(p.licenseUrl)}">${esc(p.license)}</a> · Wikimedia Commons</figcaption>
    </figure>
    <div class="report"><small>PHOTO &nbsp; ${p.no} / 08</small><h2>${esc(p.title)}</h2>
      ${p.readings.map(result).join("")}
      <a class="up" href="#start">↑ All photos</a>
    </div>
  </article>`,
  )
  .join("");
const html = `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src data:; base-uri 'none'; form-action 'none'">
<meta name="referrer" content="no-referrer"><title>Saakshi · Can you trust the sign?</title>
<style>
*{box-sizing:border-box}html{background:#0b0c0f;color:#f4f5f7;font:16px/1.45 system-ui,sans-serif}
body{max-width:1120px;margin:auto;padding:clamp(14px,4vw,46px)}a{color:#ffcb05;text-underline-offset:4px}
header,article,footer{padding:clamp(17px,3vw,34px);border-radius:18px;background:#181a1f;border:1px solid #30333b;margin-bottom:21px}
header{background:#181a1f;color:#f4f5f7;border-top:3px solid #ffcb05}header a{color:#ffcb05}small{font-size:.76rem;font-weight:800;letter-spacing:.07em;color:#b4b6bf}
h1,h2,h3,p,figure{margin:0}h1{font-size:clamp(2rem,5.6vw,4.3rem);line-height:1.07;letter-spacing:-.05em;margin:.25em 0}
p{max-width:72ch}h2{font-size:clamp(1.3rem,2.8vw,2rem);line-height:1.15;margin:6px 0 24px}h3{font-size:1.2rem}
nav,.top{display:flex;flex-wrap:wrap;align-items:center;gap:8px}.top{justify-content:space-between}
nav{margin:22px 0 12px}nav a,.up{display:inline-grid;place-items:center;min-width:47px;min-height:47px}
nav a{border:1px solid #444752;border-radius:12px;text-decoration:none;font-weight:750}
nav a:hover,nav a:focus-visible{background:#252830;color:white}
article{display:grid;grid-template-columns:1.2fr 1fr;gap:clamp(20px,3vw,35px);align-items:center;scroll-margin-top:10px}
article:target{border-color:#ffcb05}img{display:block;width:100%;height:auto;max-height:70vh;object-fit:contain;border-radius:12px}
figcaption{font-size:.83rem;color:#b4b6bf;margin-top:9px}section{padding:16px 0;border-top:1px solid #30333b}
section small,.target,footer{color:#b4b6bf}.target{margin:5px 0 10px}.target b{color:#fff}
.ok,.miss{padding:4px 11px;border-radius:100px;font-size:.82rem;font-weight:700}.ok{color:#88e6cc;background:#1e443f}.miss{color:#ffe1b5;background:#5e3820}
ol{padding-left:1.4rem;margin:6px 0;overflow-wrap:anywhere}li+li{margin-top:5px}.report>small{color:#ffcb05}
footer p+p{margin-top:12px}.report{min-width:0}
@media(max-width:720px){article{grid-template-columns:1fr}img{max-height:48vh}nav{gap:6px}}
</style></head><body>
<header id="start"><small>SAAKSHI 1.5 &nbsp; / &nbsp; OFFLINE ANDROID TEST</small>
<h1>Can you trust the sign?</h1>
<p><strong>${found} of ${positives.length} target lines found.</strong> Each photo went through both readers. On control photos, ${abstained} of ${controls.length} checks returned no suggestion. This is a recorded Android 14 emulator run in airplane mode.</p>
<nav aria-label="Jump to photo">${photos.map((p) => '<a href="#' + p.id + '" aria-label="' + esc(p.title) + '">' + p.no + "</a>").join("")}</nav>
<p><a href="#station"><b>Start with the mistake on photo 03 →</b></a></p>
</header>
${cards}
<footer><p>Compare each target with the full list of suggestions. A hit means the expected line appeared among up to four options after normalizing case, Unicode spelling and decimal digits. The two readers run separately. A line can match even if other suggestions are wrong.</p>
<p>All eight photos were selected for this drill. The filter includes the warning “GO SLOW”. Six bilingual signs and two controls cannot establish field accuracy. A road destination cannot locate a crash. Check any draft against the sign before sharing it.</p>
<p>SaakshiLab · 600 × 1126 · Android 14 with arm64 translation · 20 December 2026. Timing includes reader setup and processing. No camera or person was tested. The images are unaltered 960 px Wikimedia renditions. Attribution and license links open external sites.</p></footer>
</body></html>`;
const dir = new URL("build/phone-first-1.6/", root);
mkdirSync(dir, { recursive: true });
const file = new URL("Saakshi-signs.html", dir);
writeFileSync(file, html);
console.log(
  "Wrote",
  fileURLToPath(file),
  "with",
  photos.length,
  "photos and",
  rows.length,
  "readings.",
);
