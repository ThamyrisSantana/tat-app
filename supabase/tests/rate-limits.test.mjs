// Checks the per-seller write limits (migration 20261208000000_write_rate_limits):
// past a limit a new customer, product, sale or payment is refused with PT429
// (HTTP 429 through PostgREST), one seller's writes never use up another's,
// and sellers cannot read or reset the counters.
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
const setLimit = async (bucket, max) => {
  await db.exec('reset role');
  await db.query('update rate_limit_settings set max_hits = $1 where bucket = $2', [max, bucket]);
};
const resetCounters = async () => { await db.exec('reset role; delete from rate_limits;'); };
let phone = 5521900000000;
const addCustomer = (name) => error(`insert into customers (name, phone) values ($1, $2)`, [name, `+${phone++}`]);

// ---- Defaults --------------------------------------------------------------
{
  const settings = await rows(db, `select bucket, window_seconds, max_hits from rate_limit_settings order by bucket`);
  ok(JSON.stringify(settings) === JSON.stringify([
    { bucket: 'day', window_seconds: 86400, max_hits: 2000 },
    { bucket: 'minute', window_seconds: 60, max_hits: 120 },
  ]), 'defaults: 120 writes a minute and 2000 a day per seller');
}

// ---- The minute limit refuses the write after the last allowed one -----------
{
  await setLimit('minute', 3);
  await as(db, 'authenticated', A);
  const results = [];
  for (const name of ['Ana', 'Bia', 'Cris', 'Duda']) results.push(await addCustomer(name));
  ok(results.slice(0, 3).every((r) => r === null), 'the first 3 writes in the minute go through');
  ok(results[3]?.code === 'PT429' && results[3]?.hint === 'rate_limited', 'the 4th is refused with PT429 / rate_limited');
  const [{ n }] = await rows(db, `select count(*)::int as n from customers where name = 'Duda'`);
  ok(n === 0, 'the refused customer was not recorded');

  // Another seller has her own counters.
  await as(db, 'authenticated', B);
  ok(await addCustomer('Eva') === null, "seller B is not blocked by seller A's writes");
}

// ---- A new window starts once the old one is over ---------------------------
{
  await db.exec('reset role');
  await db.query(`update rate_limits set window_start = now() - interval '61 seconds' where owner_id = $1 and bucket = 'minute'`, [A]);
  await as(db, 'authenticated', A);
  ok(await addCustomer('Fabi') === null, 'after the minute is over, seller A can write again');
}

// ---- Sales and payments count too (through the SQL functions) ---------------
{
  await resetCounters();
  await setLimit('minute', 120);
  await setLimit('day', 4);
  await as(db, 'authenticated', A);
  const [ana] = await rows(db, `select id from customers where name = 'Ana'`);
  const [bloco] = await rows(db, `insert into products (name, price) values ('Bloco', 30) returning id`); // 1
  const items = JSON.stringify([{ product_id: bloco.id, quantity: 1 }]);
  const SALE = '33333333-3333-4333-8333-333333333333';
  const sale = () => error(
    `select create_purchase(p_customer_id => $1, p_items => $2::jsonb, p_installment_count => 3,
       p_purchase_date => '2026-12-01', p_id => $3)`, [ana.id, items, SALE]);
  ok(await sale() === null, 'a sale counts as one write'); // 2
  ok(await sale() === null, 'the same offline sale sent again does not count (nothing is inserted)');
  const pay = (amount) => error(`select register_payment($1, $2, '2026-12-02', $3)`, [ana.id, amount, SALE]);
  ok(await pay(10) === null, 'a payment counts as one write'); // 3
  ok(await addCustomer('Gabi') === null, 'the 4th write of the day goes through'); // 4
  const refused = await pay(5);
  ok(refused?.code === 'PT429', 'the 5th write of the day (a payment) is refused');
  const [{ n }] = await rows(db, `select count(*)::int as n from payments`);
  ok(n === 1, 'the refused payment left nothing behind');
  await db.exec('reset role');
  const [{ hits }] = await rows(db, `select hits from rate_limits where owner_id = $1 and bucket = 'day'`, [A]);
  ok(hits === 4, 'a refused write does not count');
}

// ---- Sellers cannot see, reset or raise the limits --------------------------
{
  await as(db, 'authenticated', A);
  ok(await fails(db, `select * from rate_limits`) !== null, 'a seller cannot read the counters');
  ok(await fails(db, `delete from rate_limits`) !== null, 'a seller cannot reset the counters');
  ok(await fails(db, `update rate_limit_settings set max_hits = 1000000`) !== null, 'a seller cannot raise a limit');
  ok(await fails(db, `select count_seller_write()`) !== null, 'a seller cannot call the check by hand');
  await as(db, 'anon');
  ok(await fails(db, `select * from rate_limit_settings`) !== null, 'anon cannot read the limits');
}

// ---- The counters go away with the account ------------------------------------
{
  await as(db, 'authenticated', A);
  await db.query(`select delete_my_account()`);
  await db.exec('reset role');
  const [{ n }] = await rows(db, `select count(*)::int as n from rate_limits where owner_id = $1`, [A]);
  ok(n === 0, "deleting the account deletes the seller's counters");
}

finish();
