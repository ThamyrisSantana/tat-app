// Sums up the Compose compiler reports of CI's release build (-PcomposeReports): how many
// composables can be skipped when their inputs did not change, and which classes the compiler
// treats as unstable (a composable that takes one recomposes every time its parent does).
// Writes the numbers and the unstable classes to the job log and the job summary.
// Run by CI: node scripts/compose-report.mjs [reports-folder]
import { appendFileSync, existsSync, readdirSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';

const repo = resolve(new URL('..', import.meta.url).pathname);
const folder = process.argv[2] ?? join(repo, 'android/app/build/compose-reports');
if (!existsSync(folder)) {
  console.error(`Compose reports not found in ${folder}`);
  process.exit(1);
}
const names = readdirSync(folder);
const pick = (suffix) =>
  names.find((name) => name.includes('release') && name.endsWith(suffix)) ?? names.find((name) => name.endsWith(suffix));

const metricsFile = pick('-module.json');
const classesFile = pick('-classes.txt');
const metrics = metricsFile ? JSON.parse(readFileSync(join(folder, metricsFile), 'utf8')) : {};

// "unstable class Foo {" blocks, with the fields that make them unstable.
const unstable = [];
if (classesFile) {
  const text = readFileSync(join(folder, classesFile), 'utf8');
  for (const m of text.matchAll(/^unstable class (\S+) \{([\s\S]*?)^\}/gm)) {
    const fields = [...m[2].matchAll(/^\s*unstable (?:val|var) (\w+): (.+)$/gm)].map((f) => `${f[1]}: ${f[2]}`);
    unstable.push(`| \`${m[1]}\` | ${fields.map((f) => `\`${f}\``).join(', ') || '—'} |`);
  }
}

const skippable = metrics.skippableComposables ?? 0;
const restartable = metrics.restartableComposables ?? 0;
const lines = [
  '### Compose compiler (release)',
  '',
  `- Restartable composables: ${restartable}, of which skippable: ${skippable}`,
  `- Unstable classes: ${unstable.length}`,
  '',
];
if (unstable.length) lines.push('| Unstable class | Unstable fields |', '|---|---|', ...unstable, '');
const table = lines.join('\n');
console.log(table);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, table + '\n');
