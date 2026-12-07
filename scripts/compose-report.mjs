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
// Each compile writes its own folder (release/, debug/, debugUnitTest/); older compilers wrote
// app_release-… files side by side.
const releaseDir = join(folder, 'release');
const dir = existsSync(releaseDir) ? releaseDir : folder;
const names = readdirSync(dir);
const rootNames = readdirSync(folder);
/** The file ending in suffix, from release/ first, then from the reports folder itself. */
function pick(suffix) {
  const found = (list) => list.find((name) => name.endsWith(`_release${suffix}`)) ?? list.find((name) => name.endsWith(suffix));
  const inDir = found(names);
  if (inDir) return join(dir, inDir);
  const inRoot = found(rootNames);
  return inRoot ? join(folder, inRoot) : undefined;
}

const metricsFile = pick('-module.json');
const classesFile = pick('-classes.txt');
const metrics = metricsFile ? JSON.parse(readFileSync(metricsFile, 'utf8')) : {};
console.log(`Reports: ${metricsFile ?? 'no metrics'}, ${classesFile ?? 'no classes'}`);

// Classes never passed to a composable: Android entry points, Room, ViewModels, errors.
const NOT_UI = /(Exception|ViewModel|_Impl|Database|Activity|Application|Worker|Repository|Remote|Sender|Queue|Result)$/;

// "unstable class Foo {" blocks, with the fields that make them unstable.
const unstable = [];
if (classesFile) {
  const text = readFileSync(classesFile, 'utf8');
  for (const m of text.matchAll(/^unstable class (\S+) \{([\s\S]*?)^\}/gm)) {
    if (NOT_UI.test(m[1])) continue;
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
  `- Unstable classes that screens may receive: ${unstable.length}`,
  '',
];
if (unstable.length) lines.push('| Unstable class | Unstable fields |', '|---|---|', ...unstable, '');
const table = lines.join('\n');
console.log(table);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, table + '\n');
