// Checks how public.register_payment spreads a payment over the installments:
// what is due now is paid in full, and the rest is split over the future ones;
// with a list of ticked installments, only those are paid (the split cases
// themselves are in shared/rule-cases/payments.json).
import { PGlite } from '@electric-sql/pglite';
import { A, B, MIGRATIONS, SUPABASE, as, fails, finish, ok, rows } from './helpers.mjs';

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

{
  // Ticked installments: what is refused.
  const p = await sale(3, 3);
  const [one, two] = [await installmentId(p, 1), await installmentId(p, 2)];
  const tick = (amount, ids) =>
    fails(db, `select register_payment($1, $2, null, $3, p_installment_ids => $4::uuid[])`, [customer.id, amount, p, ids]);

  ok((await tick(40.01, [one, two]))?.includes('larger than the open amount'), 'ticked: more than the ticked installments owe is refused');
  ok((await fails(db, `select register_payment($1, 20, null, $2, $3, p_installment_ids => $4::uuid[])`, [customer.id, p, two, [one]]))
    ?.includes('either p_installment_id'),
    'ticked: an installment and a list together are refused');

  const [other] = await rows(db, `insert into customers (name, phone) values ('Bia', '+5521911112222') returning id`);
  const [{ create_purchase: q }] = await rows(db, `select create_purchase($1, $2::jsonb, 2)`,
    [other.id, JSON.stringify([{ product_id: product.id, quantity: 2 }])]);
  const otherInstallment = (await rows(db, `select id from installments where purchase_id = $1 and number = 1`, [q]))[0].id;
  ok((await tick(20, [otherInstallment]))?.includes('not open for this customer'), 'ticked: another customer\'s installment is refused');

  await rows(db, `select register_payment($1, 20, null, $2, p_installment_ids => $3::uuid[])`, [customer.id, p, [two]]);
  ok(JSON.stringify(await paid(p)) === '["0.00","20.00","0.00"]', 'ticked: the second installment alone is paid');
  ok((await tick(20, [two]))?.includes('not open for this customer'), 'ticked: an installment already paid is refused');
  ok((await tick(20, [one, one])) === null, 'ticked: a repeated id counts once');
  ok(JSON.stringify(await paid(p)) === '["20.00","20.00","0.00"]', 'ticked: the repeated id paid the first installment once');

  const [{ register_payment: empty }] = await rows(db,
    `select register_payment($1, 10, null, $2, p_installment_ids => '{}'::uuid[])`, [customer.id, p]);
  ok(empty && JSON.stringify(await paid(p)) === '["20.00","20.00","10.00"]', 'ticked: an empty list is the usual split');

  // Another seller cannot pay A's installments, even through their own customer.
  const three = await installmentId(p, 3);
  await db.exec(`reset role; insert into auth.users (id) values ('${B}')`);
  await as(db, 'authenticated', B);
  const [mine] = await rows(db, `insert into customers (name, phone) values ('Caio', '+5521933334444') returning id`);
  ok((await fails(db, `select register_payment($1, 10, p_installment_ids => $2::uuid[])`, [mine.id, [three]]))
    ?.includes('not open for this customer'), 'ticked: B cannot pay A\'s installment');
  await as(db, 'authenticated', A);
}

await db.close();
finish();
