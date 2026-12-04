// PreToolUse hook: stops tool calls that break the project's fixed rules before
// they run (exit code 2 blocks the call and shows the reason to Claude).
//   - never read, print, edit or commit secrets: android/local.properties, keystores, .env;
//   - never start the Android emulator (the owner's PC freezes);
//   - never change a migration that is already in master (append-only).
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { relative, resolve } from 'node:path';

const input = JSON.parse(readFileSync(0, 'utf8'));
const tool = input.tool_name;
const args = input.tool_input ?? {};
const root = process.env.CLAUDE_PROJECT_DIR ?? input.cwd ?? process.cwd();

const SECRET = /(^|[\/\\\s'"=])(local\.properties|[\w.-]*\.(jks|keystore)|\.env(\.[\w-]+)?)(?=$|[\s'"|;&)])/i;

function block(reason) {
  process.stderr.write(`Blocked by .claude/hooks/guard.mjs: ${reason}\n`);
  process.exit(2);
}

if (tool === 'Bash') {
  const command = String(args.command ?? '');
  if (SECRET.test(command) && !/\.env\.example\b/.test(command)) {
    block('the command touches a secret file (local.properties, a keystore or .env). The owner handles these herself.');
  }
  if (/(^|[\s;&|\/])emulator(\s|$)|avdmanager|connectedAndroidTest|connectedDebugAndroidTest/.test(command)) {
    block('never start the Android emulator or connected tests: the owner\'s PC has about 6 GB of RAM and freezes.');
  }
  process.exit(0);
}

const path = args.file_path ?? args.notebook_path ?? args.path;
if (!path) process.exit(0);
const file = relative(root, resolve(root, String(path))).split('\\').join('/');

if (SECRET.test('/' + file) && !file.endsWith('.env.example')) {
  block(`${file} is a secret file. The owner handles it herself.`);
}

if (['Edit', 'Write', 'MultiEdit', 'NotebookEdit'].includes(tool) && /^supabase\/migrations\/[^/]+\.sql$/.test(file)) {
  try {
    execFileSync('git', ['cat-file', '-e', `origin/master:${file}`], { cwd: root, stdio: 'ignore' });
    block(`${file} is already in master, and the owner has run it in Supabase. Migrations are append-only: add a new file (see supabase/CLAUDE.md).`);
  } catch {
    // Not in master yet (a new migration on this branch): editing is fine.
  }
}
process.exit(0);
