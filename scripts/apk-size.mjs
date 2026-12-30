// Measures the release APK after CI's release build, so a change that makes the app bigger
// shows up on its pull request. It:
//   - lists the APK's size (what a seller downloads) split into code, resources, assets,
//     native libraries and the rest, in the job log and the job summary;
//   - compares with master's last measure (apk-size.json on the "badges" branch);
//   - fails when the APK grows more than MAX_GROWTH over master and is past the size the owner
//     accepted (ACCEPTED_BYTES), and warns from WARN_GROWTH;
//   - writes apk-size.json (sizes in bytes plus a Shields badge) for the "badges" branch.
// Run by CI: node scripts/apk-size.mjs <apk> [output-json]
import { execFileSync } from 'node:child_process';
import { appendFileSync, statSync, writeFileSync } from 'node:fs';

const MAX_GROWTH = 0.1;
const WARN_GROWTH = 0.02;
// A bigger jump the owner approved, up to this size only. 2026-12-29: 4.77 MB with the RevenueCat
// and Play Billing libraries (ADR 0025). Has no effect once master is about this size.
const ACCEPTED_BYTES = 4.85 * 1024 * 1024;
const MASTER_URL = 'https://raw.githubusercontent.com/ThamyrisSantana/tat-app/badges/apk-size.json';

const [apk, out = 'apk-size.json'] = process.argv.slice(2);
if (!apk) {
  console.error('usage: node scripts/apk-size.mjs <apk> [output-json]');
  process.exit(2);
}

/** Groups each zip entry's compressed size by what it is. */
function parts(file) {
  // "unzip -v" lines: Length Method Size Cmpr Date Time CRC-32 Name
  const listing = execFileSync('unzip', ['-v', file], { encoding: 'utf8', maxBuffer: 64 << 20 });
  const groups = { code: 0, resources: 0, assets: 0, native: 0, other: 0 };
  for (const line of listing.split('\n')) {
    const m = line.match(/^\s*\d+\s+\S+\s+(\d+)\s+\S+\s+\S+\s+\S+\s+[0-9a-f]{8}\s+(.+)$/);
    if (!m) continue;
    const [size, name] = [Number(m[1]), m[2]];
    const group = /^classes\d*\.dex$/.test(name)
      ? 'code'
      : name.startsWith('res/') || name === 'resources.arsc'
        ? 'resources'
        : name.startsWith('assets/')
          ? 'assets'
          : name.startsWith('lib/')
            ? 'native'
            : 'other';
    groups[group] += size;
  }
  return groups;
}

async function masterSize() {
  try {
    const response = await fetch(MASTER_URL, { signal: AbortSignal.timeout(10_000) });
    return response.ok ? (await response.json()).bytes : null;
  } catch {
    return null;
  }
}

const kb = (bytes) => `${(bytes / 1024).toLocaleString('en-US', { maximumFractionDigits: 0 })} KB`;
const mb = (bytes) => `${(bytes / 1024 / 1024).toFixed(2)} MB`;

const total = statSync(apk).size;
const groups = parts(apk);
const master = await masterSize();
const growth = master ? (total - master) / master : 0;

const names = {
  code: 'Code (classes*.dex, after R8)',
  resources: 'Resources (res/, resources.arsc)',
  assets: 'Assets',
  native: 'Native libraries',
  other: 'Other (META-INF, Kotlin metadata, …)',
};
const rows = Object.entries(groups).map(([key, bytes]) => `| ${names[key]} | ${kb(bytes)} |`);
const compare = master
  ? `master: ${mb(master)}, this build: ${mb(total)} (${growth >= 0 ? '+' : ''}${(growth * 100).toFixed(1)}%)`
  : 'no master measure yet';
const table = [
  '### Release APK size',
  '',
  `**${mb(total)}** — ${compare}`,
  '',
  '| Part (compressed) | Size |',
  '|---|---|',
  ...rows,
  '',
].join('\n');
console.log(table);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, table + '\n');

writeFileSync(
  out,
  JSON.stringify({ schemaVersion: 1, label: 'APK', message: mb(total), color: 'blue', bytes: total, parts: groups }) + '\n',
);

if (growth > MAX_GROWTH && total > ACCEPTED_BYTES) {
  console.log(`::error title=APK size::The release APK grew ${(growth * 100).toFixed(1)}% over master (limit ${MAX_GROWTH * 100}%). ${compare}`);
  process.exit(1);
}
if (growth > WARN_GROWTH) {
  console.log(`::warning title=APK size::The release APK grew ${(growth * 100).toFixed(1)}% over master. ${compare}`);
}
