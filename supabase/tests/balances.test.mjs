// customer_balances: a removed customer who still owes stays listed (marked
// removed) until paid off, so the overdue list agrees with the home screen.
// Mirrors SalesSnapshotTest and CustomerListViewModelTest in the app.
import { PGlite } from '@electric-sql/pglite';
import { A, MIGRATIONS, SUPABASE, as, fails, finish, ok, rows } from './helpers.mjs';

const db = new PGlite();
await db.exec(SUPABASE);
for (const migration of MIGRATIONS) await db.exec(migration);
await db.exec(`insert into auth.users (id) values ('${A}')`);
await as(db, 'authenticated', A);

const [owing] = await rows(db, `insert into customers (name, phone) values ('Ana', '+5521977776666') returning id`);
const [settled] = await rows(db, `insert into customers (name, phone) values ('Bia', '+5521977775555') returning id`);
const [active] = await rows(db, `insert into customers (name, phone) values ('Cris', '+5521977774444') returning id`);
const [bloco] = await rows(db, `insert into products (name, price) values ('Bloco', 30) returning id`);
const items = JSON.stringify([{ product_id: bloco.id, quantity: 1 }]);
for (const customer of [owing, settled]) {
  await rows(db, `select create_purchase(p_customer_id => $1, p_items => $2::jsonb, p_installment_count => 2, p_purchase_date => '2026-01-01')`, [customer.id, items]);
}
await rows(db, `select register_payment($1, 30)`, [settled.id]);
await rows(db, `update customers set deleted_at = now() where id = any($1)`, [[owing.id, settled.id]]);

const balances = await rows(db, `select customer_id, open_amount::text, overdue_amount::text, removed from customer_balances order by name`);
ok(balances.length === 2, 'a removed customer who paid everything leaves the balances');
const ana = balances.find((b) => b.customer_id === owing.id);
ok(ana?.removed === true && ana.open_amount === '30.00' && ana.overdue_amount === '30.00', 'a removed customer who owes stays, marked removed, with the overdue amount');
ok(balances.find((b) => b.customer_id === active.id)?.removed === false, 'an active customer with nothing open is listed and not removed');

ok((await fails(db, `select create_purchase($1, $2::jsonb, 1)`, [owing.id, items]))?.includes('Customer not found'), 'a removed customer gets no new sale');
await rows(db, `select register_payment($1, 30)`, [owing.id]);
ok((await rows(db, `select 1 from customer_balances where customer_id = $1`, [owing.id])).length === 0, 'once paid off, the removed customer leaves the balances');

finish();
