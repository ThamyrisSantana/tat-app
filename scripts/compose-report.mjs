// Sums up the Compose compiler reports of CI's release build (-PcomposeReports): how many
// composables can be skipped when their inputs did not change, and which classes the compiler
// treats as unstable (a composable that takes one recomposes every time its parent does).
// Writes the numbers and the unstable classes to the job log and the job summary.
// Run by CI: node scripts/compose-report.mjs [reports-folder]  (one subfolder per module)
import { appendFileSync, existsSync, readdirSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';

const repo = resolve(new URL('..', import.meta.url).pathname);
// One folder per module (app, core-ui, feature-customers, ...), written by the
// tat.android.compose convention plugin.
const root = process.argv[2] ?? join(repo, 'android/build/compose-reports');
if (!existsSync(root)) {
  console.error(`Compose reports not found in ${root}`);
  process.exit(1);
}

/** The report files of one module folder, from release/ first, then from the folder itself. */
function moduleReports(folder) {
  // Each compile writes its own folder (release/, debug/, debugUnitTest/).
  const releaseDir = join(folder, 'release');
  const dir = existsSync(releaseDir) ? releaseDir : folder;
  const names = readdirSync(dir);
  const rootNames = readdirSync(folder);
  const pick = (suffix) => {
    const found = (list) => list.find((name) => name.endsWith(`_release${suffix}`)) ?? list.find((name) => name.endsWith(suffix));
    const inDir = found(names);
    if (inDir) return join(dir, inDir);
    const inRoot = found(rootNames);
    return inRoot ? join(folder, inRoot) : undefined;
  };
  return { metrics: pick('-module.json'), classes: pick('-classes.txt') };
}

// Classes never passed to a composable: Android entry points, Room, ViewModels, errors.
const NOT_UI = /(Exception|ViewModel|_Impl|Database|Activity|Application|Worker|Repository|Remote|Sender|Queue|Result)$/;

const metrics = { skippableComposables: 0, restartableComposables: 0 };
// "unstable class Foo {" blocks, with the fields that make them unstable.
const unstable = [];
const modules = readdirSync(root, { withFileTypes: true }).filter((e) => e.isDirectory()).map((e) => e.name).sort();
for (const module of modules) {
  const files = moduleReports(join(root, module));
  console.log(`${module}: ${files.metrics ?? 'no metrics'}, ${files.classes ?? 'no classes'}`);
  if (files.metrics) {
    const m = JSON.parse(readFileSync(files.metrics, 'utf8'));
    metrics.skippableComposables += m.skippableComposables ?? 0;
    metrics.restartableComposables += m.restartableComposables ?? 0;
  }
  if (!files.classes) continue;
  const text = readFileSync(files.classes, 'utf8');
  for (const m of text.matchAll(/^unstable class (\S+) \{([\s\S]*?)^\}/gm)) {
    if (NOT_UI.test(m[1])) continue;
    const fields = [...m[2].matchAll(/^\s*unstable (?:val|var) (\w+): (.+)$/gm)].map((f) => `${f[1]}: ${f[2]}`);
    unstable.push(`| \`${m[1]}\` (${module}) | ${fields.map((f) => `\`${f}\``).join(', ') || '—'} |`);
  }
}

const skippable = metrics.skippableComposables;
const restartable = metrics.restartableComposables;
const lines = [
  '### Compose compiler (release)',
  '',
  `- Modules: ${modules.length}`,
  `- Restartable composables: ${restartable}, of which skippable: ${skippable}`,
  `- Unstable classes that screens may receive: ${unstable.length}`,
  '',
];
if (unstable.length) lines.push('| Unstable class | Unstable fields |', '|---|---|', ...unstable, '');
const table = lines.join('\n');
console.log(table);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, table + '\n');
