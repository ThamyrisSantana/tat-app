// Turns the lines of scripts/build-time.sh (label, scenario, seconds) into a before/after table
// for the job summary and the log. Run by CI: node scripts/build-time-report.mjs <results.tsv>
import { appendFileSync, readFileSync } from 'node:fs';

const NAMES = {
  full: 'Clean build of the whole app',
  screen: 'Edit inside a screen (private change)',
  api: "Edit a screen's public functions",
  rule: 'Edit inside a business rule (domain)',
  design: 'New public function in a design component',
};
const results = new Map();
for (const line of readFileSync(process.argv[2], 'utf8').split('\n')) {
  const [label, scenario, seconds] = line.split('\t');
  if (!seconds) continue;
  if (!results.has(scenario)) results.set(scenario, {});
  results.get(scenario)[label] = Number(seconds);
}
const rows = [...results].map(([scenario, { before, after }]) => {
  const change = before && after ? `${after < before ? '−' : '+'}${Math.abs(Math.round((100 * (after - before)) / before))}%` : '—';
  const s = (v) => (v === undefined ? '—' : `${v.toFixed(1)} s`);
  return `| ${NAMES[scenario] ?? scenario} | ${s(before)} | ${s(after)} | ${change} |`;
});
const table = ['### Debug build time (assembleDebug, median)', '', '| After this edit | Before | After | Change |', '|---|---|---|---|', ...rows, ''].join('\n');
console.log(table);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, table + '\n');
