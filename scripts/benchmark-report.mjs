// Sums up the Macrobenchmark results of the Performance workflow: cold start time and
// customer-list scrolling, without and with the Baseline Profile. It reads every
// *benchmarkData.json under the given folder and writes a Markdown table to the job log, the
// job summary and the output file (committed to the "perf-results" branch with the profile).
// Run by CI: node scripts/benchmark-report.mjs <results-folder> [output-md]
import { appendFileSync, readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const [folder, out = 'benchmark-results.md'] = process.argv.slice(2);
if (!folder) {
  console.error('usage: node scripts/benchmark-report.mjs <results-folder> [output-md]');
  process.exit(2);
}

function files(dir) {
  return readdirSync(dir).flatMap((name) => {
    const path = join(dir, name);
    if (statSync(path).isDirectory()) return files(path);
    return name.endsWith('benchmarkData.json') ? [path] : [];
  });
}

const results = new Map();
let device = '';
for (const file of files(folder)) {
  const data = JSON.parse(readFileSync(file, 'utf8'));
  const build = data.context?.build;
  if (build) device = `${build.model ?? build.device ?? 'device'}, Android API ${build.version?.sdk ?? '?'}`;
  for (const b of data.benchmarks ?? []) results.set(b.name, { ...b.metrics, ...b.sampledMetrics });
}
if (results.size === 0) {
  console.error(`No benchmark results found in ${folder}`);
  process.exit(1);
}

const ms = (value) => (value == null ? '—' : `${Math.round(value)} ms`);
const ms1 = (value) => (value == null ? '—' : `${value.toFixed(1)} ms`);
const change = (before, after) =>
  before == null || after == null || before === 0 ? '—' : `${after <= before ? '−' : '+'}${Math.abs(Math.round((100 * (after - before)) / before))}%`;

const startup = (name) => results.get(name)?.timeToInitialDisplayMs?.median;
const frame = (name, p) => results.get(name)?.frameDurationCpuMs?.[p];

const sBefore = startup('startupWithoutProfile');
const sAfter = startup('startupWithBaselineProfile');
const f50Before = frame('scrollCustomersWithoutProfile', 'P50');
const f50After = frame('scrollCustomersWithBaselineProfile', 'P50');
const f90Before = frame('scrollCustomersWithoutProfile', 'P90');
const f90After = frame('scrollCustomersWithBaselineProfile', 'P90');

const table = [
  '### Startup and scrolling (Macrobenchmark)',
  '',
  `Measured on ${device || 'the CI emulator'}, demo mode, release build, 10 runs each (median).`,
  '',
  '| Measure | Without profile | With Baseline Profile | Change |',
  '|---|---|---|---|',
  `| Cold start to Início (time to initial display) | ${ms(sBefore)} | ${ms(sAfter)} | ${change(sBefore, sAfter)} |`,
  `| Customer list: typical frame (P50 CPU time) | ${ms1(f50Before)} | ${ms1(f50After)} | ${change(f50Before, f50After)} |`,
  `| Customer list: slow frames (P90 CPU time) | ${ms1(f90Before)} | ${ms1(f90After)} | ${change(f90Before, f90After)} |`,
  '',
].join('\n');
console.log(table);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, table + '\n');
writeFileSync(out, table);
