// Turns a failed Android CI run into short, readable errors. It reads the Gradle
// log, the unit test results and the lint report, then:
//   - prints one line per problem (file:line message), so the job log ends with them;
//   - adds a GitHub annotation per problem (shown on the PR's changed lines, and
//     readable with `gh api repos/<owner>/<repo>/check-runs/<id>/annotations`);
//   - writes the same list to the job summary page.
// Run by CI after a failed step: node scripts/ci-report.mjs <gradle-log>
import { appendFileSync, existsSync, readFileSync, readdirSync } from 'node:fs';
import { join, relative, resolve } from 'node:path';

const repo = resolve(new URL('..', import.meta.url).pathname);
const app = join(repo, 'android/app/build');
const problems = [];
const rel = (path) => relative(repo, path.replace(/^file:\/\//, ''));
const unescape = (s) => s.replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&#10;/g, ' ').replace(/&amp;/g, '&');

// 1. Kotlin compiler errors: "e: file:///…/X.kt:12:5 Unresolved reference 'foo'."
const log = process.argv[2];
if (log && existsSync(log)) {
  const seen = new Set();
  for (const m of readFileSync(log, 'utf8').matchAll(/^e: (file:\/\/\S+?\.kts?):(\d+):(\d+) (.+)$/gm)) {
    const key = m[0];
    if (seen.has(key)) continue;
    seen.add(key);
    problems.push({ kind: 'Compile error', file: rel(m[1]), line: +m[2], col: +m[3], message: m[4] });
  }
}

// 2. Unit test failures (JUnit XML), in every module: Android modules write
// test-results/testDebugUnitTest, the pure Kotlin ones (core/domain) test-results/test.
function moduleDirs(dir, depth = 0) {
  const found = [];
  if (existsSync(join(dir, 'build.gradle.kts')) && dir !== join(repo, 'android')) found.push(dir);
  if (depth >= 2) return found;
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    if (entry.isDirectory() && !['build', 'src', 'build-logic', 'gradle', 'config'].includes(entry.name) && !entry.name.startsWith('.')) {
      found.push(...moduleDirs(join(dir, entry.name), depth + 1));
    }
  }
  return found;
}
for (const module of moduleDirs(join(repo, 'android'))) {
  for (const results of ['build/test-results/testDebugUnitTest', 'build/test-results/test']) {
    const tests = join(module, results);
    if (!existsSync(tests)) continue;
    for (const name of readdirSync(tests).filter((n) => n.endsWith('.xml'))) {
      const xml = readFileSync(join(tests, name), 'utf8');
      for (const m of xml.matchAll(/<testcase name="([^"]*)" classname="([^"]*)"[^>]*>\s*<failure message="([^"]*)"/g)) {
        const cls = m[2];
        const file = `${rel(module)}/src/test/java/${cls.replace(/\./g, '/')}.kt`;
        problems.push({ kind: 'Test failed', file, line: 1, col: 1, message: `${cls.split('.').pop()} > ${unescape(m[1])}: ${unescape(m[3]).slice(0, 400)}` });
      }
    }
  }
}

// 3. Lint errors (only errors fail the build). The app's report covers every module
// (lint checkDependencies).
for (const report of ['reports/lint-results-release.xml', 'reports/lint-results-debug.xml']) {
  const path = join(app, report);
  if (!existsSync(path)) continue;
  const xml = readFileSync(path, 'utf8');
  for (const m of xml.matchAll(/<issue\b([^>]*)>\s*<location\b([^>]*)\/?>/g)) {
    const attr = (s, a) => new RegExp(`\\b${a}="([^"]*)"`).exec(s)?.[1];
    if (attr(m[1], 'severity') !== 'Error' && attr(m[1], 'severity') !== 'Fatal') continue;
    problems.push({
      kind: `Lint ${attr(m[1], 'id')}`,
      file: rel(attr(m[2], 'file') ?? ''),
      line: +(attr(m[2], 'line') ?? 1),
      col: +(attr(m[2], 'column') ?? 1),
      message: unescape(attr(m[1], 'message') ?? ''),
    });
  }
}

// 4. Coverage below the minimum (Kover): "Rule 'domain and data line coverage' violated: ...".
if (log && existsSync(log)) {
  for (const m of readFileSync(log, 'utf8').matchAll(/^Rule '([^']+)' violated:\s*(.+)$/gm)) {
    problems.push({ kind: 'Coverage below minimum', file: 'android/app/build.gradle.kts', line: 1, col: 1, message: `${m[1]}: ${m[2]}` });
  }
}

if (problems.length === 0) {
  console.log('No compile, test or lint errors found in the reports: read the step log above.');
  process.exit(0);
}

console.log(`\n${problems.length} problem(s):`);
const summary = [`### ${problems.length} problem(s)`, '', '| Kind | Where | Message |', '|---|---|---|'];
for (const p of problems) {
  console.log(`${p.kind}: ${p.file}:${p.line}:${p.col} ${p.message}`);
  const msg = p.message.replace(/%/g, '%25').replace(/\r?\n/g, '%0A');
  console.log(`::error file=${p.file},line=${p.line},col=${p.col},title=${p.kind}::${msg}`);
  summary.push(`| ${p.kind} | \`${p.file}:${p.line}\` | ${p.message.replace(/\|/g, '\\|')} |`);
}
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, summary.join('\n') + '\n');
