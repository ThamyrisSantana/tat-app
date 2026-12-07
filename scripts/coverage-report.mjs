// Sums up the Kover unit test coverage after CI's unit tests. It reads the Kover XML
// reports (JaCoCo format) of the "full" variant (whole app, every module) and the "core" variant
// (domain/ and data/ without the Supabase and Room adapters), then:
//   - prints line coverage per area, so the job log shows it;
//   - writes the same table to the job summary page;
//   - writes a Shields endpoint file (coverage-badge.json) for the README badge.
// Run by CI: node scripts/coverage-report.mjs [badge-output-path]
import { appendFileSync, existsSync, readFileSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';

const repo = resolve(new URL('..', import.meta.url).pathname);
const reports = join(repo, 'android/app/build/reports/kover');
const badgePath = process.argv[2] ?? join(repo, 'coverage-badge.json');

/** Line counters of every package in a Kover XML report, keyed by package name (with dots). */
function packages(file) {
  const xml = readFileSync(file, 'utf8');
  const result = new Map();
  for (const m of xml.matchAll(/<package name="([^"]*)">([\s\S]*?)<\/package>/g)) {
    // The package's own LINE counter is the last one before </package>.
    const counters = [...m[2].matchAll(/<counter type="LINE" missed="(\d+)" covered="(\d+)"\/>/g)];
    const last = counters.at(-1);
    if (last) result.set(m[1].replaceAll('/', '.'), { missed: +last[1], covered: +last[2] });
  }
  return result;
}

const percent = ({ missed, covered }) => (missed + covered === 0 ? 0 : (100 * covered) / (missed + covered));
const sum = (list) => list.reduce((a, b) => ({ missed: a.missed + b.missed, covered: a.covered + b.covered }), { missed: 0, covered: 0 });

const debugXml = join(reports, 'reportFull.xml');
const coreXml = join(reports, 'reportCore.xml');
if (!existsSync(debugXml) || !existsSync(coreXml)) {
  console.error(`Kover reports not found in ${reports}`);
  process.exit(1);
}

const all = packages(debugXml);
const area = (prefix) => sum([...all].filter(([name]) => name === prefix || name.startsWith(prefix + '.')).map(([, c]) => c));
const rows = [
  ['domain/ and data/ (core, checked by the minimum)', sum([...packages(coreXml).values()])],
  ['domain/', area('br.vendas.app.domain')],
  ['data/ (all, with Supabase and Room)', area('br.vendas.app.data')],
  ['ui/ (ViewModels and helpers, no composables)', area('br.vendas.app.ui')],
  ['Whole app', sum([...all.values()])],
];

const lines = rows.map(([name, c]) => `| ${name} | ${percent(c).toFixed(1)}% | ${c.covered} / ${c.missed + c.covered} |`);
const table = ['### Unit test coverage (lines)', '', '| Area | Coverage | Lines covered |', '|---|---|---|', ...lines, ''].join('\n');
console.log(table);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, table + '\n');

// The badge shows the core number, the one the minimum protects.
const core = percent(rows[0][1]);
const color = core >= 80 ? 'brightgreen' : core >= 60 ? 'yellow' : 'orange';
writeFileSync(badgePath, JSON.stringify({ schemaVersion: 1, label: 'coverage', message: `${Math.floor(core)}%`, color }) + '\n');
