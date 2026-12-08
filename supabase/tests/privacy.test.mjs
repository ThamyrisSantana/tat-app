// Forgetting a customer (LGPD): anonymize_customer blanks her name, number and
// notes for good, keeps every amount, refuses while she still owes something,
// and only works on the signed-in seller's own customers.
import { PGlite } from '@electric-sql/pglite';
import { A, B, MIGRATIONS, SUPABASE, as, fails, finish, ok, rows } from './helpers.mjs';

const db = new PGlite();
await db.exec(SUPABASE);
for (const migration of MIGRATIONS) await db.exec(migration);
await db.exec(`insert into auth.users (id) values ('${A}'), ('${B}')`);
await as(db, 'authenticated', A);

const [ana] = await rows(db, `insert into customers (name, phone, notes) values ('Ana Lima', '+5521977776666', 'Rua das Flores, 10') returning id`);
const [bloco] = await rows(db, `insert into products (name, price) values ('Bloco', 30) returning id`);
const items = JSON.stringify([{ product_id: bloco.id, quantity: 2 }]);
const [{ create_purchase: sale }] = await rows(db,
  `select create_purchase(p_customer_id => $1, p_items => $2::jsonb, p_installment_count => 2, p_purchase_date => '2026-12-01', p_notes => 'Entregar na casa da mãe')`, [ana.id, items]);
const [{ register_payment: firstPayment }] = await rows(db, `select register_payment(p_customer_id => $1, p_amount => 30, p_paid_on => '2026-12-02', p_notes => 'Pix da Ana')`, [ana.id]);

const customer = async () => (await rows(db, `select name, phone, notes, deleted_at, anonymized_at from customers where id = $1`, [ana.id]))[0];
const totals = async () => (await rows(db, `
  select (select total_amount::text from purchases where id = $1) total,
         (select sum(amount)::text from payments where customer_id = $2) paid,
         (select count(*)::int from installments where purchase_id = $1) installments`, [sale, ana.id]))[0];

// ---- Refused while she owes something ---------------------------------------
{
  const error = await fails(db, `select anonymize_customer($1)`, [ana.id]);
  ok(error?.includes('still owes'), 'refused while an installment is open');
  ok((await customer()).name === 'Ana Lima', 'nothing changed after the refusal');
}

// ---- Another seller cannot reach her ------------------------------------------
{
  await as(db, 'authenticated', B);
  ok((await fails(db, `select anonymize_customer($1)`, [ana.id]))?.includes('Customer not found'), 'B cannot anonymise A\'s customer');
  await as(db, 'anon', null);
  ok((await fails(db, `select anonymize_customer($1)`, [ana.id])) !== null, 'anon cannot call it');
  await as(db, 'authenticated', A);
}

// ---- Paid off: anonymised for good, amounts kept --------------------------------
{
  await rows(db, `select register_payment($1, 30, '2026-12-03')`, [ana.id]);
  const before = await totals();
  const purchaseStamp = (await rows(db, `select updated_at::text t from purchases where id = $1`, [sale]))[0].t;

  await rows(db, `select anonymize_customer($1)`, [ana.id]);
  const c = await customer();
  ok(c.name === 'Cliente anônimo' && c.phone === '' && c.notes === null, 'name, number and notes are gone');
  ok(c.deleted_at !== null && c.anonymized_at !== null, 'hidden from the lists and marked anonymised');
  ok((await rows(db, `select notes from purchases where id = $1`, [sale]))[0].notes === null, 'the sale note is gone');
  ok((await rows(db, `select count(*)::int n from payments where customer_id = $1 and notes is not null`, [ana.id]))[0].n === 0,
    'the payment notes are gone');
  ok(JSON.stringify(await totals()) === JSON.stringify(before), 'total, payments and installments are unchanged');
  ok((await rows(db, `select updated_at::text t from purchases where id = $1`, [sale]))[0].t !== purchaseStamp,
    'the sale is downloaded again by incremental sync');
  ok((await rows(db, `select 1 from payments where id = $1`, [firstPayment])).length === 1, 'payments are kept');

  await rows(db, `select anonymize_customer($1)`, [ana.id]);
  ok((await customer()).phone === '', 'running it twice is harmless');
}

// ---- The phone check still guards normal customers --------------------------------
{
  ok((await fails(db, `insert into customers (name, phone) values ('Bia', '')`)) !== null, 'an empty phone is refused for a normal customer');
  const [bia] = await rows(db, `insert into customers (name, phone) values ('Bia', '+5521977776666') returning id`);
  ok(bia.id !== undefined, 'the number is free again for a new customer');
}

// ---- A customer with a cancelled sale can be anonymised -----------------------------
{
  const [cris] = await rows(db, `insert into customers (name, phone) values ('Cris', '+5521966665555') returning id`);
  const [{ create_purchase: cancelled }] = await rows(db, `select create_purchase($1, $2::jsonb, 3)`, [cris.id, items]);
  await rows(db, `select cancel_purchase($1)`, [cancelled]);
  await rows(db, `select anonymize_customer($1)`, [cris.id]);
  ok((await rows(db, `select phone from customers where id = $1`, [cris.id]))[0].phone === '', 'a cancelled sale does not block it');
}

finish();
