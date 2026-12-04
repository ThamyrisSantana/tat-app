// PostToolUse hook for Edit/Write: checks the file Claude just changed, so a
// mistake shows up at once instead of in CI. Exit code 2 sends the message back
// to Claude; it never blocks the edit itself.
//   - .kt/.kts: formats it with ktlint, if the pinned jar is already downloaded
//     (scripts/ktlint.sh downloads it; the hook never downloads anything);
//   - strings.xml: checks the text exists in pt-BR and English;
//   - shared/rule-cases or a mirrored rule: reminds to run both test suites.
import { execFileSync } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { join, relative, resolve } from 'node:path';

const input = JSON.parse(readFileSync(0, 'utf8'));
const root = process.env.CLAUDE_PROJECT_DIR ?? input.cwd ?? process.cwd();
const path = input.tool_input?.file_path;
if (!path) process.exit(0);
const abs = resolve(root, path);
const file = relative(root, abs).split('\\').join('/');
const messages = [];

if (/\.kts?$/.test(file) && file.startsWith('android/')) {
  const jar = process.env.KTLINT_JAR ?? join(homedir(), '.cache/tat/ktlint-cli-1.8.0-all.jar');
  if (existsSync(jar)) {
    try {
      execFileSync('java', ['-jar', jar, '--format', '--relative', abs], { cwd: join(root, 'android'), stdio: 'pipe' });
    } catch (e) {
      const out = `${e.stdout ?? ''}`.split('\n').filter((l) => l.includes('(standard:')).join('\n');
      if (out) messages.push(`ktlint found style problems it cannot fix in ${file}:\n${out}`);
    }
  }
}

if (/android\/app\/src\/main\/res\/values(-en)?\/strings\.xml$/.test(file)) {
  try {
    execFileSync('node', [join(root, 'scripts/check-strings.mjs')], { stdio: 'pipe' });
  } catch (e) {
    messages.push(`${e.stderr ?? e.stdout}`.trim() + '\nAdd the text to the other language too (pt-BR in values/, English in values-en/).');
  }
}

if (file.startsWith('shared/rule-cases/') || /domain\/(InstallmentPlan|PaymentAllocator)\.kt$/.test(file)) {
  messages.push('This is a rule mirrored between the database and the app: run the database tests (cd supabase/tests && npm test); SharedRuleCasesTest runs the same cases in CI.');
}

if (messages.length) {
  process.stderr.write(messages.join('\n\n') + '\n');
  process.exit(2);
}
