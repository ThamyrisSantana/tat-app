// Checks what incremental sync relies on: every change the app shows moves the
// updated_at of a row it downloads, and rows deleted for good leave a line in
// public.deleted_rows that only their seller can read.
import { PGlite } from '@electric-sql/pglite';
import { A, B, MIGRATIONS, SUPABASE, as, fails, finish, ok, rows } from './helpers.mjs';

const db = new PGlite();
await db.exec(SUPABASE);
for (const migration of MIGRATIONS) await db.exec(migration);
await db.exec(`insert into auth.users (id) values ('${A}'), ('${B}')`);
await as(db, 'authenticated', A);

const [ana] = await rows(db, `insert into customers (name, phone) values ('Ana', '+5521977776666') returning id`);
const [bloco] = await rows(db, `insert into products (name, price) values ('Bloco', 30) returning id`);
const items = JSON.stringify([{ product_id: bloco.id, quantity: 1 }]);

async function sale(count) {
  const [{ create_purchase: id }] = await rows(db, `select create_purchase($1, $2::jsonb, $3, '2026-12-01')`, [ana.id, items, count]);
  return id;
}
async function stamp(table, id) {
  return (await rows(db, `select updated_at::text as t from ${table} where id = $1`, [id]))[0]?.t;
}
/** Runs [change] and says whether the row's updated_at moved forward. */
async function moves(table, id, change) {
  const before = await stamp(table, id);
  await change();
  const after = await stamp(table, id);
  return (await rows(db, `select $1::timestamptz > $2::timestamptz as moved`, [after, before]))[0].moved;
}
async function deleted(table, id) {
  return (await rows(db, `select 1 from deleted_rows where table_name = $1 and row_id = $2`, [table, id])).length === 1;
}

{
  const p = await sale(3);
  ok(await stamp('purchases', p) !== undefined, 'a new sale has an updated_at');

  let payment;
  ok(await moves('purchases', p, async () => {
    [{ register_payment: payment }] = await rows(db, `select register_payment($1, 10, null, $2)`, [ana.id, p]);
  }), 'a payment moves its sale\'s updated_at');

  ok(await moves('purchases', p, () => db.query(`select delete_payment($1)`, [payment])),
    'removing the payment moves the sale\'s updated_at again');
  ok(await deleted('payments', payment), 'a removed payment leaves a deleted_rows line');

  ok(await moves('purchases', p, () => db.query(`select update_purchase_details($1, '2026-12-02', 'nota')`, [p])),
    'editing the date and note moves the sale');
  ok(await moves('purchases', p, () => db.query(`select update_purchase($1, $2, $3::jsonb, 2, '2026-12-02')`, [p, ana.id, items])),
    'editing the sale moves it');
  ok(await moves('purchases', p, () => db.query(`select cancel_purchase($1)`, [p])), 'cancelling the sale moves it');

  await db.query(`select delete_purchase($1)`, [p]);
  ok(await deleted('purchases', p), 'a deleted sale leaves a deleted_rows line');
}

{
  ok(await moves('customers', ana.id, () => db.query(`update customers set name = 'Ana Paula' where id = $1`, [ana.id])),
    'editing a customer moves her updated_at');
  ok(await moves('products', bloco.id, () => db.query(`update products set price = 35 where id = $1`, [bloco.id])),
    'editing a product moves its updated_at');
}

{
  // Access: lines are read-only and private to their seller.
  ok((await rows(db, `select count(*)::int as n from deleted_rows`))[0].n === 2, 'the seller reads her own lines');
  ok(await fails(db, `insert into deleted_rows (owner_id, table_name, row_id) values ($1, 'purchases', gen_random_uuid())`, [A]) !== null,
    'the app cannot write deleted_rows');
  ok(await fails(db, `delete from deleted_rows`) !== null
    || (await rows(db, `select count(*)::int as n from deleted_rows`))[0].n === 2, 'the app cannot erase deleted_rows');
  await as(db, 'authenticated', B);
  ok((await rows(db, `select count(*)::int as n from deleted_rows`))[0].n === 0, 'another seller reads none of them');
  await as(db, 'anon');
  ok((await fails(db, `select * from deleted_rows`)) !== null
    || (await rows(db, `select count(*)::int as n from deleted_rows`))[0].n === 0, 'signed out, nothing is readable');
}

{
  // Deleting the account removes her lines too.
  await as(db, 'authenticated', A);
  await db.query(`select delete_my_account()`);
  await as(db, 'service_role');
  ok((await rows(db, `select count(*)::int as n from deleted_rows`))[0].n === 0, 'deleting the account removes her deleted_rows lines');
}

finish();
