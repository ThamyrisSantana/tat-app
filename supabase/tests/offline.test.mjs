// Checks that create_purchase and register_payment can be sent twice with the
// same phone-made id (p_id) and record once, as the offline queue relies on
// (docs/adr/0009-offline-writes.md).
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

const SALE = '11111111-1111-4111-8111-111111111111';
const PAY = '22222222-2222-4222-8222-222222222222';
const count = async (table, where = 'true') => Number((await rows(db, `select count(*)::int as n from ${table} where ${where}`))[0].n);
const sale = () => rows(db,
  `select create_purchase(p_customer_id => $1, p_items => $2::jsonb, p_installment_count => 3,
     p_purchase_date => '2026-12-01', p_id => $3) as id`, [ana.id, items, SALE]);
const pay = (amount) => rows(db,
  `select register_payment(p_customer_id => $1, p_amount => $2, p_paid_on => '2026-12-02',
     p_purchase_id => $3, p_id => $4) as id`, [ana.id, amount, SALE, PAY]);

// ---- A sale sent twice is recorded once, with the phone's id ----------------
{
  const [{ id: first }] = await sale();
  const [{ id: second }] = await sale();
  ok(first === SALE && second === SALE, 'create_purchase returns the id made on the phone, also on a retry');
  ok(await count('purchases') === 1, 'a retried sale is recorded once');
  ok(await count('installments', `purchase_id = '${SALE}'`) === 3, 'a retried sale keeps its 3 installments, no more');
}

// ---- A payment sent twice is recorded once -----------------------------------
{
  const [{ id: first }] = await pay(30);
  // The retry would be refused as "more than what is open" if it were applied again.
  const [{ id: second }] = await pay(30);
  ok(first === PAY && second === PAY, 'register_payment returns the id made on the phone, also on a retry');
  ok(await count('payments') === 1, 'a retried payment is recorded once');
  const [{ paid }] = await rows(db, `select sum(paid_amount)::text as paid from installments where purchase_id = $1`, [SALE]);
  ok(paid === '30.00', 'a retried payment is allocated once (30.00 paid)');
}

// ---- A retry after the row was deleted does not bring it back --------------
{
  await db.query(`select delete_payment($1)`, [PAY]);
  const [{ id }] = await pay(30);
  ok(id === PAY && await count('payments') === 0, 'a retry of an undone payment does not record it again');

  await db.query(`select delete_purchase($1)`, [SALE]);
  await sale();
  ok(await count('purchases') === 0, 'a retry of a deleted sale does not record it again');
}

// ---- Without p_id nothing changes for older app versions and the bot -------
{
  const [{ create_purchase: id }] = await rows(db, `select create_purchase($1, $2::jsonb, 2, '2026-12-01')`, [ana.id, items]);
  ok(id && id !== SALE, 'create_purchase without p_id makes a new id');
  const [{ register_payment: payment }] = await rows(db, `select register_payment($1, 10)`, [ana.id]);
  ok(payment && payment !== PAY, 'register_payment without p_id makes a new id');
}

// ---- Another seller cannot reuse or read an id -------------------------------
{
  const OTHER = '33333333-3333-4333-8333-333333333333';
  await rows(db, `select create_purchase(p_customer_id => $1, p_items => $2::jsonb, p_installment_count => 1, p_id => $3)`,
    [ana.id, items, OTHER]);
  await as(db, 'authenticated', B);
  const [bia] = await rows(db, `insert into customers (name, phone) values ('Bia', '+5521977775555') returning id`);
  const [caneta] = await rows(db, `insert into products (name, price) values ('Caneta', 5) returning id`);
  const error = await fails(db, `select create_purchase(p_customer_id => $1, p_items => $2::jsonb, p_installment_count => 1, p_id => $3)`,
    [bia.id, JSON.stringify([{ product_id: caneta.id, quantity: 1 }]), OTHER]);
  ok(error !== null, 'another seller cannot record a sale with an id already used');
  ok(await count('purchases') === 0, "another seller still sees none of A's sales");
}

finish();
