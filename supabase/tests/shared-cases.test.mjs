// Runs the rule cases in shared/rule-cases against the database functions.
// The app's SharedRuleCasesTest runs the same files against domain/, so the
// database and its mirror in the app always agree.
import { readFileSync } from 'node:fs';
import { PGlite } from '@electric-sql/pglite';
import { A, MIGRATIONS, SUPABASE, as, finish, ok, rows } from './helpers.mjs';

const cases = (name) => JSON.parse(readFileSync(new URL(`../../shared/rule-cases/${name}`, import.meta.url), 'utf8')).cases;

const db = new PGlite();
await db.exec(SUPABASE);
for (const migration of MIGRATIONS) await db.exec(migration);
await db.exec(`insert into auth.users (id) values ('${A}')`);
await as(db, 'authenticated', A);

const [customer] = await rows(db, `insert into customers (name, phone) values ('Ana', '+5521977776666') returning id`);

let products = 0;
async function product(price) {
  products += 1;
  return (await rows(db, `insert into products (name, price) values ($1, $2) returning id`, [`Item ${products}`, price]))[0].id;
}
async function sale(productId, quantity, count, purchaseDate, firstDue) {
  const [{ create_purchase: id }] = await rows(db, `select create_purchase($1, $2::jsonb, $3, $4, $5)`,
    [customer.id, JSON.stringify([{ product_id: productId, quantity }]), count, purchaseDate, firstDue]);
  return id;
}
async function installments(purchase) {
  return rows(db, `select number, amount::text as amount, due_date::text as due, paid_amount::text as paid
    from installments where purchase_id = $1 order by number`, [purchase]);
}

for (const c of cases('installment-plan.json')) {
  const p = await sale(await product(c.total), 1, c.count, c.purchase_date, c.first_due);
  const got = (await installments(p)).map(({ amount, due }) => ({ amount, due }));
  if (c.expect) {
    ok(JSON.stringify(got) === JSON.stringify(c.expect), `installment plan: ${c.name}`);
  } else {
    ok(got.length === c.count
      && JSON.stringify(got[0]) === JSON.stringify(c.expect_first)
      && JSON.stringify(got.at(-1)) === JSON.stringify(c.expect_last), `installment plan: ${c.name}`);
  }
}

for (const c of cases('interest.json')) {
  const [{ create_purchase: p }] = await rows(db, `select create_purchase($1, $2::jsonb, $3, '2026-03-10', '2026-04-10', p_interest_percent => $4)`,
    [customer.id, JSON.stringify([{ product_id: await product(c.subtotal), quantity: 1 }]), c.count, c.percent]);
  const [sold] = await rows(db, `select interest_amount::text as interest, total_amount::text as total from purchases where id = $1`, [p]);
  const amounts = (await installments(p)).map((r) => r.amount);
  ok(sold.interest === c.expect_interest && sold.total === c.expect_total
    && JSON.stringify(amounts) === JSON.stringify(c.expect),
  `interest: ${c.name} (got ${sold.interest}, ${sold.total}, ${JSON.stringify(amounts)})`);
}

for (const c of cases('payments.json')) {
  const [{ first }] = await rows(db, `select (public.local_today() + $1::int)::text as first`, [c.sale.first_due_in_days ?? 0]);
  const p = await sale(await product(c.sale.unit_price), c.sale.quantity, c.sale.installments, null,
    c.sale.first_due_in_days === null ? null : first);
  for (const [i, payment] of c.payments.entries()) {
    const chosen = payment.installment === null ? null
      : (await rows(db, `select id from installments where purchase_id = $1 and number = $2`, [p, payment.installment]))[0].id;
    const ticked = payment.installments === undefined ? null
      : (await rows(db, `select id from installments where purchase_id = $1 and number = any($2::int[])`,
        [p, payment.installments])).map((r) => r.id);
    await db.query(`select register_payment($1, $2, null, $3, $4, p_installment_ids => $5::uuid[])`,
      [customer.id, payment.amount, p, chosen, ticked]);
    const paid = (await installments(p)).map((r) => r.paid);
    ok(JSON.stringify(paid) === JSON.stringify(payment.expect_paid),
      `payments: ${c.name} (payment ${i + 1}: got ${JSON.stringify(paid)})`);
  }
}

await db.close();
finish();
