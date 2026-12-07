// Checks that every user-facing text exists in both languages: in every module that
// has texts (core/ui holds most of them, core/designsystem those of its components),
// each <string>, <plurals> and <string-array> in res/values/strings.xml (pt-BR) must
// also be in res/values-en/strings.xml, and the other way round. A name used in two
// modules is reported too, since one would hide the other. Texts marked
// translatable="false" only need the default file. Also checks that a plural
// defines "one" and "other" in both files.
// Run: node scripts/check-strings.mjs   (no dependencies; CI runs it too)
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { join, relative, resolve } from 'node:path';

const repo = resolve(new URL('..', import.meta.url).pathname);
const android = join(repo, 'android');
/** Every src/main/res folder with a values/strings.xml, in all modules. */
function resFolders(dir, depth = 0) {
  const found = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    if (!entry.isDirectory() || entry.name === 'build' || entry.name.startsWith('.')) continue;
    const path = join(dir, entry.name);
    if (entry.name === 'res' && existsSync(join(path, 'values/strings.xml'))) found.push(path);
    else if (depth < 6) found.push(...resFolders(path, depth + 1));
  }
  return found;
}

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

const problems = [];
const owner = new Map();
let total = 0;
const folders = resFolders(android);
for (const res of folders) {
  const where = relative(repo, res);
  const read = (dir) => readFileSync(join(res, dir, 'strings.xml'), 'utf8').replace(/<!--[\s\S]*?-->/g, '');
  if (!existsSync(join(res, 'values-en/strings.xml'))) {
    problems.push(`${where}/values-en/strings.xml is missing`);
    continue;
  }
  const ptXml = read('values');
  const enXml = read('values-en');
  const pt = entries(ptXml);
  const en = entries(enXml);
  total += pt.size;
  for (const key of pt.keys()) {
    if (owner.has(key)) problems.push(`${key} is in both ${owner.get(key)} and ${where}`);
    owner.set(key, where);
  }
  for (const [key, { translatable }] of pt) {
    if (translatable && !en.has(key)) problems.push(`${key} is in ${where}/values/strings.xml (pt-BR) but missing from values-en/strings.xml`);
  }
  for (const key of en.keys()) {
    if (!pt.has(key)) problems.push(`${key} is in ${where}/values-en/strings.xml but missing from values/strings.xml (pt-BR)`);
  }
  for (const [file, xml] of [['values', ptXml], ['values-en', enXml]]) {
    for (const [name, quantities] of pluralQuantities(xml)) {
      for (const q of ['one', 'other']) {
        if (!quantities.has(q)) problems.push(`plurals ${name} in ${where}/${file}/strings.xml has no quantity="${q}"`);
      }
    }
  }
}

if (problems.length) {
  console.error(`Texts must exist in pt-BR and English (${problems.length} problem${problems.length > 1 ? 's' : ''}):`);
  for (const p of problems) console.error(`  - ${p}`);
  process.exit(1);
}
console.log(`Strings OK: ${total} texts in ${folders.length} modules (${folders.map((f) => relative(android, f).replace(/\/src\/main\/res$/, '')).join(', ')}), each in pt-BR and English.`);
