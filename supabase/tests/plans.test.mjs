// Checks migration 20261211000000_plans_and_entitlements: Pro switched off
// changes nothing, the free plan's customer limit (PT402 / plan_limit), the
// 30-day trial on first access, the receipt settings that need Pro, the Pix key
// formats, current_plan(), RevenueCat events applied once and in the right
// order, and that sellers only read their own plan and never write it.
import { PGlite } from '@electric-sql/pglite';
import { A, B, MIGRATIONS, SUPABASE, as, fails, finish, ok, rows } from './helpers.mjs';

const db = new PGlite();
await db.exec(SUPABASE);
for (const migration of MIGRATIONS) await db.exec(migration);
await db.exec(`insert into auth.users (id) values ('${A}'), ('${B}')`);

/** Runs sql and returns the error's code and hint, or null when it worked. */
async function error(sql, params) {
  try { await db.query(sql, params); return null; } catch (e) { return { code: e.code, hint: e.hint }; }
}
const admin = async (sql, params) => { await db.exec('reset role'); return rows(db, sql, params); };
const plan = async (user) => { await as(db, 'authenticated', user); return (await rows(db, 'select current_plan() p'))[0].p; };
let phone = 5521900000000;
const addCustomer = (name) => error(`insert into customers (name, phone) values ($1, $2)`, [name, `+${phone++}`]);
const addCustomers = async (n) => { for (let i = 0; i < n; i++) await addCustomer(`C${i}`); };
const event = (id, owner, type, at, status, expires, source = 'play') => rows(db,
  `select apply_billing_event($1, $2, $3, $4, $5, $6, 'tat_pro:mensal', $7) ok`, [id, owner, type, at, source, status, expires]);

// ---- Defaults: Pro off, nobody is limited -----------------------------------
{
  const [s] = await admin(`select pro_enabled, free_customer_limit, trial_days from plan_settings`);
  ok(!s.pro_enabled && s.free_customer_limit === 30 && s.trial_days === 30, 'defaults: Pro off, 30 customers, 30-day trial');
  await admin(`update plan_settings set free_customer_limit = 3`);
  await as(db, 'authenticated', A);
  await addCustomers(3);
  ok(await addCustomer('Quarta') === null, 'with Pro off, a seller without Pro passes the limit');
  const p = await plan(A);
  ok(p.pro === true && p.pro_enabled === false && p.customer_limit === null, 'with Pro off, current_plan says Pro');
  ok(p.features.includes('year_report') && p.features.includes('unlimited_customers'), 'with Pro off, every feature is listed');
  ok(p.customer_count === 4, 'current_plan counts the customers');
  await admin(`delete from customers`);
}

// ---- Pro on: the free limit ------------------------------------------------------
await admin(`update plan_settings set pro_enabled = true`);
{
  await as(db, 'authenticated', A);
  await addCustomers(2);
  ok(await addCustomer('Terceira') === null, 'the last free place (3rd of 3) goes through');
  const refused = await addCustomer('Quarta');
  ok(refused?.code === 'PT402' && refused?.hint === 'plan_limit', 'the next customer is refused with PT402 / plan_limit');
  const [{ n }] = await rows(db, `select count(*)::int n from customers where name = 'Quarta'`);
  ok(n === 0, 'the refused customer was not recorded');

  const p = await plan(A);
  ok(p.pro === false && p.customer_limit === 3 && p.customer_count === 3, 'current_plan: free, 3 of 3');
  ok(!p.features.includes('year_report') && p.features.length === 0, 'a free account gets no Pro feature');

  // Removing one frees a place; bringing a removed one back counts again.
  const [{ id: removed }] = await rows(db, `update customers set deleted_at = now() where name = 'Terceira' returning id`);
  ok(await addCustomer('Quinta') === null, 'removing a customer frees a place');
  const back = await error(`update customers set deleted_at = null where id = $1`, [removed]);
  ok(back?.code === 'PT402', 'bringing a removed customer back past the limit is refused');
  ok(await error(`update customers set name = 'C0 Silva' where name = 'C0'`) === null, 'editing a customer is never limited');

  // Another seller has her own count.
  await as(db, 'authenticated', B);
  ok(await addCustomer('Eva') === null, "seller B is not blocked by seller A's customers");
}

// ---- Trial on first access ---------------------------------------------------------
{
  await as(db, 'authenticated', A);
  await rows(db, `insert into shops (name) values ('Loja da Ana')`);
  const [t] = await admin(`select source, status, expires_at > now() + interval '29 days' as month from entitlements where owner_id = $1`, [A]);
  ok(t?.source === 'trial' && t.status === 'active' && t.month, 'creating the shop starts a 30-day trial');
  await as(db, 'authenticated', A);
  ok(await addCustomer('Sexta') === null, 'during the trial the limit does not apply');
  const p = await plan(A);
  ok(p.pro && p.source === 'trial' && p.customer_limit === null && p.features.includes('pix_qr'), 'current_plan: Pro through the trial');

  await admin(`update entitlements set expires_at = now() - interval '1 second' where owner_id = $1`, [A]);
  await as(db, 'authenticated', A);
  ok((await addCustomer('Setima'))?.code === 'PT402', 'once the trial is over the limit is back');
  const [{ n }] = await admin(`select count(*)::int n from customers where owner_id = $1 and deleted_at is null`, [A]);
  ok(n === 4, 'customers recorded during the trial stay');
}

// ---- Sellers read only their own plan and never write it --------------------------
{
  await as(db, 'authenticated', B);
  ok((await rows(db, `select * from entitlements`)).length === 0, 'B does not see the entitlements of A');
  ok((await fails(db, `insert into entitlements (owner_id, source, status, expires_at) values ($1, 'gift', 'active', now() + interval '1 year')`, [B]))?.includes('permission denied'),
    'a seller cannot give herself Pro');
  await as(db, 'authenticated', A);
  ok((await fails(db, `update entitlements set expires_at = now() + interval '1 year'`))?.includes('permission denied'), 'a seller cannot extend her plan');
  for (const t of ['plan_settings', 'plan_features', 'billing_events']) {
    ok((await fails(db, `select * from ${t}`))?.includes('permission denied'), `a seller cannot read ${t}`);
  }
  ok((await fails(db, `update plan_settings set free_customer_limit = 999`))?.includes('permission denied'), 'a seller cannot raise the limit');
  for (const f of [`apply_billing_event('x', '${A}', 'INITIAL_PURCHASE', now(), 'play', 'active', null, now() + interval '1 year')`,
    `has_pro('${B}')`]) {
    ok((await fails(db, `select ${f}`))?.includes('permission denied'), `a seller cannot call ${f.split('(')[0]}`);
  }
  await as(db, 'anon', null);
  ok((await fails(db, `select current_plan()`)) !== null, 'anon cannot call current_plan');
}

// ---- RevenueCat events (service role) ------------------------------------------------
{
  await as(db, 'service_role', null);
  const [first] = await event('e1', A, 'INITIAL_PURCHASE', '2026-12-10T10:00:00Z', 'active', '2099-01-10T10:00:00Z');
  ok(first.ok === true, 'a purchase is applied');
  const [again] = await event('e1', A, 'INITIAL_PURCHASE', '2026-12-10T10:00:00Z', 'active', '2099-01-10T10:00:00Z');
  ok(again.ok === false, 'the same event sent twice is applied once');
  ok((await plan(A)).pro && (await plan(A)).source === 'play', 'after the purchase the account is Pro through Play');
  await as(db, 'authenticated', A);
  ok(await addCustomer('Oitava') === null, 'with Play Pro the limit does not apply');

  await as(db, 'service_role', null);
  await event('e3', A, 'RENEWAL', '2026-12-12T10:00:00Z', 'active', '2099-02-10T10:00:00Z');
  await event('e2', A, 'BILLING_ISSUE', '2026-12-11T10:00:00Z', 'billing_issue', '2099-01-17T10:00:00Z');
  const [late] = await admin(`select status, expires_at from entitlements where owner_id = $1 and source = 'play'`, [A]);
  ok(late.status === 'active' && late.expires_at.toISOString() === '2099-02-10T10:00:00.000Z', 'an older event arriving late changes neither status nor access end');

  await as(db, 'service_role', null);
  await event('e4', A, 'CANCELLATION', '2026-12-13T10:00:00Z', 'canceled', '2099-02-10T10:00:00Z');
  ok((await plan(A)).pro && (await plan(A)).status === 'canceled', 'a cancelled subscription keeps Pro until the paid period ends');

  await as(db, 'service_role', null);
  await event('e5', A, 'REFUND', '2026-12-14T10:00:00Z', 'refunded', '2099-02-10T10:00:00Z');
  const p = await plan(A);
  ok(p.pro === false, 'a refund ends Pro at once');

  await as(db, 'service_role', null);
  const [ghost] = await event('e6', '00000000-0000-0000-0000-0000000000ff', 'INITIAL_PURCHASE', '2026-12-14T10:00:00Z', 'active', '2099-01-01T00:00:00Z');
  ok(ghost.ok === false, 'an event for an account that no longer exists is ignored');
}

// ---- Receipt settings need Pro; Pix key is free --------------------------------------
{
  await as(db, 'authenticated', A);
  ok((await error(`update shops set receipt_message = 'Volte sempre!'`))?.hint === 'plan_feature', 'a receipt message without Pro is refused');
  ok((await error(`update shops set receipt_hide_brand = true`))?.hint === 'plan_feature', 'hiding the TAT mark without Pro is refused');
  ok(await error(`update shops set pix_key_type = 'phone', pix_key = '+5521977776666', pix_name = 'Ana Lima', pix_city = 'Rio de Janeiro'`) === null,
    'saving a Pix key is free');
  ok((await error(`update shops set pix_key_type = 'cpf', pix_key = '123'`))?.code === '23514', 'a CPF key must have 11 digits');
  ok((await error(`update shops set pix_key = null`))?.code === '23514', 'the Pix fields go together');
  ok((await error(`update shops set pix_name = 'Um nome muito comprido demais para o Pix'`))?.code === '23514', 'the Pix name has at most 25 letters');

  await admin(`insert into entitlements (owner_id, source, status, expires_at) values ($1, 'gift', 'active', now() + interval '3 months')`, [A]);
  await as(db, 'authenticated', A);
  ok(await error(`update shops set receipt_message = 'Volte sempre!', receipt_hide_brand = true`) === null, 'with Pro the receipt settings are saved');
  await admin(`delete from entitlements where owner_id = $1 and source = 'gift'`, [A]);
  await as(db, 'authenticated', A);
  ok(await error(`update shops set name = 'Ana Doces'`) === null, 'after losing Pro the shop can still be renamed');
  const [shop] = await rows(db, `select receipt_message, receipt_hide_brand from shops`);
  ok(shop.receipt_message === 'Volte sempre!' && shop.receipt_hide_brand, 'saved receipt settings are kept for when Pro comes back');
}

// ---- Changing the package from the database -------------------------------------
{
  await admin(`update plan_features set tier = 'free' where feature = 'rankings'`);
  const p = await plan(A);
  ok(JSON.stringify(p.features) === '["rankings"]', 'a feature moved to free shows up for a free account');
}

// ---- Deleting the account removes the plan rows -----------------------------------
{
  await as(db, 'authenticated', A);
  await db.query(`select delete_my_account()`);
  const left = await admin(`select 'e' t from entitlements where owner_id = $1 union all select 'b' from billing_events where owner_id = $1`, [A]);
  ok(left.length === 0, 'deleting the account removes its entitlements and billing events');
}

await db.close();
finish();
