// Checks that every user-facing text exists in both languages: each <string>,
// <plurals> and <string-array> in res/values/strings.xml (pt-BR) must also be in
// res/values-en/strings.xml, and the other way round. Texts marked
// translatable="false" only need the default file. Also checks that a plural
// defines "one" and "other" in both files.
// Run: node scripts/check-strings.mjs   (no dependencies; CI runs it too)
import { readFileSync } from 'node:fs';

const res = new URL('../android/app/src/main/res/', import.meta.url);
const read = (dir) => readFileSync(new URL(`${dir}/strings.xml`, res), 'utf8').replace(/<!--[\s\S]*?-->/g, '');

function entries(xml) {
  const found = new Map();
  for (const m of xml.matchAll(/<(string|plurals|string-array)\s+([^>]*?)\/?>/g)) {
    const name = /\bname="([^"]+)"/.exec(m[2])?.[1];
    if (!name) continue;
    found.set(`${m[1]} ${name}`, { translatable: !/translatable="false"/.test(m[2]) });
  }
  return found;
}
function pluralQuantities(xml) {
  const result = new Map();
  for (const m of xml.matchAll(/<plurals\s+[^>]*name="([^"]+)"[^>]*>([\s\S]*?)<\/plurals>/g)) {
    result.set(m[1], new Set([...m[2].matchAll(/quantity="(\w+)"/g)].map((q) => q[1])));
  }
  return result;
}

const ptXml = read('values');
const enXml = read('values-en');
const pt = entries(ptXml);
const en = entries(enXml);
const problems = [];

for (const [key, { translatable }] of pt) {
  if (translatable && !en.has(key)) problems.push(`${key} is in values/strings.xml (pt-BR) but missing from values-en/strings.xml`);
}
for (const key of en.keys()) {
  if (!pt.has(key)) problems.push(`${key} is in values-en/strings.xml but missing from values/strings.xml (pt-BR)`);
}
for (const [file, xml] of [['values', ptXml], ['values-en', enXml]]) {
  for (const [name, quantities] of pluralQuantities(xml)) {
    for (const q of ['one', 'other']) {
      if (!quantities.has(q)) problems.push(`plurals ${name} in ${file}/strings.xml has no quantity="${q}"`);
    }
  }
}

if (problems.length) {
  console.error(`Texts must exist in pt-BR and English (${problems.length} problem${problems.length > 1 ? 's' : ''}):`);
  for (const p of problems) console.error(`  - ${p}`);
  process.exit(1);
}
console.log(`Strings OK: ${pt.size} entries in pt-BR, ${en.size} in English.`);
