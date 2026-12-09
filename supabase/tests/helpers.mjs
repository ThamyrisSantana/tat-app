// Shared setup for the database tests: the migrations, a minimal Supabase-like
// auth schema, and small query helpers.
import { readFileSync, readdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const dir = fileURLToPath(new URL('../migrations/', import.meta.url));
const read = (name) => readFileSync(dir + name, 'utf8');

/**
 * Every migration in supabase/migrations, in the order they run on Supabase
 * (their names start with a timestamp, so name order is run order).
 */
export const MIGRATIONS = readdirSync(dir).filter((name) => name.endsWith('.sql')).sort().map(read);

export const SUPABASE = `
create schema auth;
create table auth.users (id uuid primary key, created_at timestamptz not null default now());
create function auth.uid() returns uuid language sql stable
  as $$ select nullif(current_setting('request.jwt.claim.sub', true), '')::uuid $$;
-- Same body as Supabase's: the claims PostgREST puts in the request.
create function auth.jwt() returns jsonb language sql stable
  as $$ select coalesce(nullif(current_setting('request.jwt.claim', true), ''), nullif(current_setting('request.jwt.claims', true), ''))::jsonb $$;
create role anon nologin;
create role authenticated nologin;
create role service_role nologin bypassrls;
grant usage on schema public, auth to anon, authenticated, service_role;
grant execute on function auth.uid(), auth.jwt() to anon, authenticated, service_role;
alter default privileges in schema public grant all on tables to anon, authenticated, service_role;
alter default privileges in schema public grant all on functions to anon, authenticated, service_role;
`;

export const A = '00000000-0000-0000-0000-00000000000a';
export const B = '00000000-0000-0000-0000-00000000000b';

let failures = 0;
export const ok = (cond, label) => { console.log((cond ? 'PASS ' : 'FAIL ') + label); if (!cond) failures++; };

/** Prints the result and exits with 1 when any check failed. */
export function finish() {
  console.log(failures === 0 ? '\nALL PASSED' : `\n${failures} FAILED`);
  process.exit(failures === 0 ? 0 : 1);
}

/** Acts as PostgREST does for a request: the role, and the token's claims. */
export async function as(db, role, user) {
  const claims = JSON.stringify(user ? { sub: user, role } : { role });
  await db.exec(`reset role; select set_config('request.jwt.claim.sub', '${user ?? ''}', false),
    set_config('request.jwt.claims', '${claims}', false); set role ${role};`);
}
export async function rows(db, sql, params) { return (await db.query(sql, params)).rows; }
export async function fails(db, sql, params) {
  try { await db.query(sql, params); return null; } catch (e) { return e.message; }
}
