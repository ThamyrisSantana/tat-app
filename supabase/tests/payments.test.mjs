// Checks how public.register_payment spreads a payment over the installments:
// what is due now is paid in full, and the rest is split over the future ones.
import { PGlite } from '@electric-sql/pglite';
import { A, MIGRATIONS, SUPABASE, as, finish, ok, rows } from './helpers.mjs';

const db = new PGlite();
await db.exec(SUPABASE);
for (const migration of MIGRATIONS) await db.exec(migration);
await db.exec(`insert into auth.users (id) values ('${A}')`);
await as(db, 'authenticated', A);

const [customer] = await rows(db, `insert into customers (name, phone) values ('Ana', '+5521977776666') returning id`);
const [product] = await rows(db, `insert into products (name, price) values ('Bloco', 20) returning id`);

/** A sale of [quantity] × R$ 20 in [count] installments, the first due on [firstDue] (default: in a month). */
async function sale(quantity, count, firstDue = null) {
  const [{ create_purchase: id }] = await rows(db, `select create_purchase($1, $2::jsonb, $3, null, $4)`,
    [customer.id, JSON.stringify([{ product_id: product.id, quantity }]), count, firstDue]);
  return id;
}
/** Paid amount of each installment of [purchase], in number order. */
async function paid(purchase) {
  return (await rows(db, `select paid_amount::text from installments where purchase_id = $1 order by number`, [purchase]))
    .map((r) => r.paid_amount);
}
async function installmentId(purchase, number) {
  return (await rows(db, `select id from installments where purchase_id = $1 and number = $2`, [purchase, number]))[0].id;
}
async function pay(amount, purchase, installment = null) {
  await db.query(`select register_payment($1, $2, null, $3, $4)`, [customer.id, amount, purchase, installment]);
}

{
  const p = await sale(3, 3); // 3 × R$ 20
  await pay(20, p);
  ok(JSON.stringify(await paid(p)) === '["20.00","0.00","0.00"]', 'the exact amount pays the oldest installment');
  await pay(35, p);
  ok(JSON.stringify(await paid(p)) === '["20.00","20.00","15.00"]', 'with only one future installment, the extra goes to it');
}

{
  const p = await sale(4, 4); // 4 × R$ 20
  await pay(35, p);
  ok(JSON.stringify(await paid(p)) === '["20.00","5.00","5.00","5.00"]', 'the extra is split equally over the future installments');
  await pay(10, p);
  ok(JSON.stringify(await paid(p)) === '["20.00","15.00","5.00","5.00"]', 'less than an installment stays on the next one');
}

{
  const p = await sale(3, 3);
  await pay(20.01, p);
  ok(JSON.stringify(await paid(p)) === '["20.00","0.01","0.00"]', 'cents that do not divide go to the earliest installments');
}

{
  const p = await sale(3, 3);
  await pay(15, p, await installmentId(p, 3));
  ok(JSON.stringify(await paid(p)) === '["0.00","0.00","15.00"]', 'the chosen installment is paid first');
  await pay(40, p);
  ok(JSON.stringify(await paid(p)) === '["20.00","15.00","20.00"]', 'an installment needing less than its share is settled, the others share the rest');
  const [settled] = await rows(db, `select paid_at is not null as done from installments where id = $1`, [await installmentId(p, 3)]);
  ok(settled.done, 'a settled installment gets its paid date');
}

{
  // First due 45 days ago: #1 and #2 are overdue, #3 and #4 are still ahead.
  const [{ d }] = await rows(db, `select (public.local_today() - 45)::text as d`);
  const p = await sale(4, 4, d);
  await pay(70, p);
  ok(JSON.stringify(await paid(p)) === '["20.00","20.00","15.00","15.00"]', 'overdue installments are paid in full before the rest is split');
}

{
  const p = await sale(3, 3);
  await pay(60, p);
  const open = await rows(db, `select count(*)::int n from installments where purchase_id = $1 and paid_at is null`, [p]);
  ok(open[0].n === 0, 'paying everything settles every installment');
}

await db.close();
finish();
