// Checks migration 20261208200000_money_writes_only_through_functions: a
// signed-in seller can read her sales, items, installments, payments and
// payment splits but never write them directly, the functions still write
// them and still keep each seller to her own rows.
import { PGlite } from '@electric-sql/pglite';
import { A, B, MIGRATIONS, SUPABASE, as, fails, finish, ok, rows } from './helpers.mjs';

const MONEY = ['purchases', 'purchase_items', 'installments', 'payments', 'payment_allocations'];
const FUNCTIONS = ['create_purchase', 'update_purchase', 'update_purchase_details', 'cancel_purchase',
  'delete_purchase', 'register_payment', 'delete_payment'];

const db = new PGlite();
await db.exec(SUPABASE);
for (const migration of MIGRATIONS) await db.exec(migration);
await db.exec(`insert into auth.users (id) values ('${A}'), ('${B}')`);

// ---- What the catalog says ---------------------------------------------------
{
  for (const t of MONEY) {
    for (const role of ['anon', 'authenticated']) {
      const [p] = await rows(db, `select has_table_privilege($1, $2, 'insert') i, has_table_privilege($1, $2, 'update') u,
        has_table_privilege($1, $2, 'delete') d, has_table_privilege($1, $2, 'truncate') t`, [role, `public.${t}`]);
      ok(!p.i && !p.u && !p.d && !p.t, `${role} cannot insert, update, delete or truncate ${t}`);
    }
    const policies = await rows(db, `select cmd from pg_policies where schemaname = 'public' and tablename = $1`, [t]);
    ok(policies.length > 0 && policies.every((p) => p.cmd === 'SELECT'), `${t} only has a read policy`);
    const [s] = await rows(db, `select has_table_privilege('service_role', $1, 'insert') i`, [`public.${t}`]);
    ok(s.i, `the service role still writes ${t}`);
  }
  const fns = await rows(db, `select proname, prosecdef from pg_proc where pronamespace = 'public'::regnamespace and proname = any($1)`, [FUNCTIONS]);
  ok(fns.length === FUNCTIONS.length && fns.every((f) => f.prosecdef), 'every money function is security definer');
}

// ---- Seller A's data, made through the functions ------------------------------
await as(db, 'authenticated', A);
const [c] = await rows(db, `insert into customers (name, phone) values ('Ana', '+5521977776666') returning id`);
const [p] = await rows(db, `insert into products (name, price) values ('Camiseta', 60) returning id`);
const items = JSON.stringify([{ product_id: p.id, quantity: 2 }]);
const [{ create_purchase: sale }] = await rows(db, `select create_purchase($1, $2::jsonb, 3)`, [c.id, items]);
const [{ register_payment: payment }] = await rows(db, `select register_payment($1, 40)`, [c.id]);
const [{ create_purchase: unpaid }] = await rows(db, `select create_purchase($1, $2::jsonb, 1)`, [c.id, items]);

// ---- A reads her rows but cannot write them directly --------------------------
{
  for (const t of MONEY) ok((await rows(db, `select * from ${t}`)).length > 0, `A reads her ${t}`);

  const denied = async (sql, params, label) => ok((await fails(db, sql, params))?.includes('permission denied'), label);
  await denied(`insert into purchases (customer_id, payment_type, installment_count, total_amount) values ($1, 'cash', 1, 10)`, [c.id],
    'A cannot create a sale without the function');
  await denied(`update purchases set total_amount = 1 where id = $1`, [sale], 'A cannot change a sale total directly');
  await denied(`delete from purchases where id = $1`, [sale], 'A cannot delete a sale directly');
  await denied(`insert into purchase_items (purchase_id, product_id, quantity, unit_price) values ($1, $2, 1, 0.01)`, [sale, p.id],
    'A cannot add an item directly');
  await denied(`update purchase_items set unit_price = 0.01 where purchase_id = $1`, [sale], 'A cannot change an item price directly');
  await denied(`update installments set paid_amount = amount where purchase_id = $1`, [sale],
    'A cannot mark an installment as paid without a payment');
  await denied(`delete from installments where purchase_id = $1`, [sale], 'A cannot delete installments directly');
  await denied(`insert into payments (customer_id, amount) values ($1, 1000)`, [c.id], 'A cannot record a payment without the function');
  await denied(`update payments set amount = 1 where id = $1`, [payment], 'A cannot change a payment directly');
  await denied(`delete from payments where id = $1`, [payment], 'A cannot delete a payment directly');
  await denied(`update payment_allocations set amount = 0 where payment_id = $1`, [payment], 'A cannot change a payment split directly');
  await denied(`truncate payments cascade`, [], 'A cannot empty the payments table');

  const [s] = await rows(db, `select total_amount::text from purchases where id = $1`, [sale]);
  const [i] = await rows(db, `select sum(paid_amount)::text paid from installments where purchase_id = $1`, [sale]);
  ok(s.total_amount === '120.00' && i.paid === '40.00', 'nothing changed after the refused writes');
}

// ---- The functions still work for A --------------------------------------------
{
  await db.query(`select update_purchase_details($1, current_date, 'nota')`, [unpaid]);
  await db.query(`select update_purchase($1, $2, $3::jsonb, 2, current_date)`, [unpaid, c.id, items]);
  ok((await rows(db, `select 1 from installments where purchase_id = $1`, [unpaid])).length === 2, 'A edits her sale');
  await db.query(`select cancel_purchase($1)`, [unpaid]);
  await db.query(`select delete_purchase($1)`, [unpaid]);
  ok((await rows(db, `select 1 from purchases where id = $1`, [unpaid])).length === 0, 'A cancels and deletes her sale');
  const [{ register_payment: second }] = await rows(db, `select register_payment($1, 10)`, [c.id]);
  await db.query(`select delete_payment($1)`, [second]);
  ok((await rows(db, `select 1 from payments where id = $1`, [second])).length === 0, 'A records and removes a payment');
}

// ---- B, through the functions, never reaches A's rows --------------------------
{
  await as(db, 'authenticated', B);
  const notFound = async (sql, params, label) => ok((await fails(db, sql, params))?.includes('not found'), label);
  await notFound(`select cancel_purchase($1)`, [sale], 'B is told A\'s paid sale is "not found", not that it has payments');
  await notFound(`select delete_purchase($1)`, [sale], 'B cannot delete A\'s sale');
  await notFound(`select update_purchase_details($1, current_date, 'x')`, [sale], 'B cannot edit A\'s sale details');
  await notFound(`select update_purchase($1, $2, $3::jsonb, 1, current_date)`, [sale, c.id, items], 'B cannot edit A\'s sale');
  await notFound(`select delete_payment($1)`, [payment], 'B cannot delete A\'s payment');
  await notFound(`select register_payment($1, 10)`, [c.id], 'B cannot pay A\'s customer');
  await notFound(`select create_purchase($1, $2::jsonb, 1)`, [c.id, items], 'B cannot sell to A\'s customer');

  // An offline id that is A's sale or payment is not taken as "already done" for B.
  const [cb] = await rows(db, `insert into customers (name, phone) values ('Bia', '+5521911112222') returning id`);
  const [pb] = await rows(db, `insert into products (name, price) values ('Bolsa', 50) returning id`);
  const itemsB = JSON.stringify([{ product_id: pb.id, quantity: 1 }]);
  ok((await fails(db, `select create_purchase($1, $2::jsonb, 1, null, null, 'app', null, null, $3)`, [cb.id, itemsB, sale])) !== null,
    'B cannot reuse the id of A\'s sale');
  ok((await fails(db, `select register_payment($1, 10, null, null, null, null, $2)`, [cb.id, payment])) !== null,
    'B cannot reuse the id of A\'s payment');

  await as(db, 'authenticated', A);
  const [s] = await rows(db, `select total_amount::text, canceled_at from purchases where id = $1`, [sale]);
  ok(s.total_amount === '120.00' && s.canceled_at === null
    && (await rows(db, `select 1 from payments where id = $1`, [payment])).length === 1, 'A\'s sale and payment are untouched');
}

// ---- Without a signed-in seller the functions refuse --------------------------
{
  await as(db, 'authenticated', null);
  ok((await fails(db, `select create_purchase($1, $2::jsonb, 1)`, [c.id, items]))?.includes('Sign in first'),
    'a call with no seller is refused');
  ok((await fails(db, `select delete_payment($1)`, [payment]))?.includes('Sign in first'), 'a delete with no seller is refused');
}

// ---- The service role (the bot) still acts for the customer's seller -----------
{
  await as(db, 'service_role', null);
  const [{ create_purchase: bot }] = await rows(db,
    `select create_purchase($1, $2::jsonb, 1, null, null, 'whatsapp', '+5511911112222')`, [c.id, items]);
  const [b] = await rows(db, `select owner_id from purchases where id = $1`, [bot]);
  ok(b.owner_id === A, 'a bot sale still belongs to the customer\'s seller');
  await db.query(`select delete_purchase($1)`, [bot]);
}

finish();
