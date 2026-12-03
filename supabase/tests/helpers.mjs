// Shared setup for the database tests: the migrations, a minimal Supabase-like
// auth schema, and small query helpers.
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const dir = fileURLToPath(new URL('../migrations/', import.meta.url));
const read = (name) => readFileSync(dir + name, 'utf8');

/** Every migration, in the order they run on Supabase. */
export const MIGRATIONS = [
  '20261125000000_initial_schema.sql',
  '20261126000000_flexible_payments.sql',
  '20261127000000_per_seller_data.sql',
  '20261129000000_drop_single_column_foreign_keys.sql',
  '20261130000000_shops_and_account_deletion.sql',
  '20261201000000_spread_extra_payment.sql',
  '20261203000000_edit_purchase.sql',
  '20261204000000_delete_purchase.sql',
].map(read);

export const SUPABASE = `
create schema auth;
create table auth.users (id uuid primary key, created_at timestamptz not null default now());
create function auth.uid() returns uuid language sql stable
  as $$ select nullif(current_setting('request.jwt.claim.sub', true), '')::uuid $$;
create role anon nologin;
create role authenticated nologin;
create role service_role nologin bypassrls;
grant usage on schema public, auth to anon, authenticated, service_role;
grant execute on function auth.uid() to anon, authenticated, service_role;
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

export async function as(db, role, user) {
  await db.exec(`reset role; select set_config('request.jwt.claim.sub', '${user ?? ''}', false); set role ${role};`);
}
export async function rows(db, sql, params) { return (await db.query(sql, params)).rows; }
export async function fails(db, sql, params) {
  try { await db.query(sql, params); return null; } catch (e) { return e.message; }
}
