// Checks public.update_purchase and public.update_purchase_details: what a sale
// can change, how kept items keep their price, and what payments block.
// Also public.delete_purchase: what it removes and what it refuses.
import { PGlite } from '@electric-sql/pglite';
import { A, B, MIGRATIONS, SUPABASE, as, fails, finish, ok, rows } from './helpers.mjs';

const db = new PGlite();
await db.exec(SUPABASE);
for (const migration of MIGRATIONS) await db.exec(migration);
await db.exec(`insert into auth.users (id) values ('${A}'), ('${B}')`);
await as(db, 'authenticated', A);

const [ana] = await rows(db, `insert into customers (name, phone) values ('Ana', '+5521977776666') returning id`);
const [bia] = await rows(db, `insert into customers (name, phone) values ('Bia', '+5521977775555') returning id`);
const [bloco] = await rows(db, `insert into products (name, price) values ('Bloco', 20) returning id`);
const [caneta] = await rows(db, `insert into products (name, price) values ('Caneta', 5) returning id`);

const items = (...list) => JSON.stringify(list.map(([product, quantity]) => ({ product_id: product.id, quantity })));

async function sale(list, count) {
  const [{ create_purchase: id }] = await rows(db, `select create_purchase($1, $2::jsonb, $3, '2026-12-01')`, [ana.id, items(...list), count]);
  return id;
}
async function edit(id, { customer = ana, list, count, date = '2026-12-01', firstDue = null, notes = null }) {
  await db.query(`select update_purchase($1, $2, $3::jsonb, $4, $5, $6, $7)`, [id, customer.id, items(...list), count, date, firstDue, notes]);
}
async function purchase(id) {
  return (await rows(db, `select customer_id, purchase_date::text, payment_type::text, installment_count, total_amount::text, notes
    from purchases where id = $1`, [id]))[0];
}
async function itemPrices(id) {
  return (await rows(db, `select pr.name, pi.quantity, pi.unit_price::text from purchase_items pi join products pr on pr.id = pi.product_id
    where pi.purchase_id = $1 order by pr.name`, [id])).map((r) => `${r.quantity}x ${r.name} ${r.unit_price}`);
}
async function installments(id) {
  return (await rows(db, `select amount::text, due_date::text from installments where purchase_id = $1 order by number`, [id]))
    .map((r) => `${r.amount} ${r.due_date}`);
}

{
  // A cash sale becomes 3 installments with another product and customer.
  const p = await sale([[bloco, 1]], 1);
  await edit(p, { customer: bia, list: [[bloco, 2], [caneta, 1]], count: 3, date: '2026-12-02', notes: '  Entregar sexta ' });
  const row = await purchase(p);
  ok(row.customer_id === bia.id && row.purchase_date === '2026-12-02', 'customer and date change');
  ok(row.payment_type === 'installments' && row.installment_count === 3 && row.total_amount === '45.00', 'cash becomes installments with the new total');
  ok(row.notes === 'Entregar sexta', 'the note is trimmed');
  ok(JSON.stringify(await installments(p)) === '["15.00 2027-01-02","15.00 2027-02-02","15.00 2027-03-02"]',
    'installments follow the create_purchase rule');

  await edit(p, { list: [[caneta, 3]], count: 1 });
  ok((await purchase(p)).payment_type === 'cash' && (await installments(p)).length === 0, 'installments become cash');
  ok((await purchase(p)).notes === null, 'an empty note clears it');
}

{
  // Kept items keep the price they were sold for; new ones take today's price.
  const p = await sale([[bloco, 1]], 1);
  await db.query(`update products set price = 25 where id = $1`, [bloco.id]);
  await edit(p, { list: [[bloco, 3], [caneta, 2]], count: 1 });
  ok(JSON.stringify(await itemPrices(p)) === '["3x Bloco 20.00","2x Caneta 5.00"]', 'a kept item keeps its sale price');
  ok((await purchase(p)).total_amount === '70.00', 'the total uses the kept price');

  await edit(p, { list: [[caneta, 2]], count: 1 });
  await edit(p, { list: [[caneta, 2], [bloco, 1]], count: 1 });
  ok(JSON.stringify(await itemPrices(p)) === '["1x Bloco 25.00","2x Caneta 5.00"]', 'a removed and re-added item takes today\'s price');
  await db.query(`update products set price = 20 where id = $1`, [bloco.id]);
}

{
  // A deactivated product can stay in the sale, but cannot be added.
  const p = await sale([[caneta, 1]], 1);
  const q = await sale([[bloco, 1]], 1);
  await db.query(`update products set active = false where id = $1`, [caneta.id]);
  await edit(p, { list: [[caneta, 4]], count: 1 });
  ok(JSON.stringify(await itemPrices(p)) === '["4x Caneta 5.00"]', 'a deactivated product already in the sale stays');
  ok((await fails(db, `select update_purchase($1, $2, $3::jsonb, 1, '2026-12-01')`, [q, ana.id, items([bloco, 1], [caneta, 1])]))
    ?.includes('Invalid product'), 'a deactivated product cannot be added');
  await db.query(`update products set active = true where id = $1`, [caneta.id]);
}

{
  const p = await sale([[bloco, 1]], 1);
  ok((await fails(db, `select update_purchase($1, $2, $3::jsonb, 1, '2026-12-01')`, [p, ana.id, items([bloco, 1], [bloco, 2])]))
    ?.includes('Invalid product'), 'the same product twice is refused');
  ok((await fails(db, `select update_purchase($1, $2, $3::jsonb, 1, '2026-12-01')`, [p, ana.id, items([bloco, 0])]))
    ?.includes('Invalid product'), 'a zero quantity is refused');
  ok((await fails(db, `select update_purchase($1, $2, '[]'::jsonb, 1, '2026-12-01')`, [p, ana.id]))
    ?.includes('at least one item'), 'an empty sale is refused');
  ok((await fails(db, `select update_purchase($1, $2, $3::jsonb, 2, '2026-12-01', '2026-11-01')`, [p, ana.id, items([bloco, 1])]))
    ?.includes('before the purchase'), 'a first due date before the purchase is refused');
  ok(JSON.stringify(await itemPrices(p)) === '["1x Bloco 20.00"]', 'a refused edit changes nothing');
}

{
  // With a payment, items and installments are locked; date and note are not.
  const p = await sale([[bloco, 3]], 3);
  await db.query(`select register_payment($1, 10, null, $2)`, [ana.id, p]);
  ok((await fails(db, `select update_purchase($1, $2, $3::jsonb, 3, '2026-12-01')`, [p, ana.id, items([bloco, 4])]))
    ?.includes('Remove the payments'), 'a sale with payments cannot change items');
  await db.query(`select update_purchase_details($1, '2026-11-30', 'Pagou um pouco')`, [p]);
  const row = await purchase(p);
  ok(row.purchase_date === '2026-11-30' && row.notes === 'Pagou um pouco' && row.total_amount === '60.00',
    'a sale with payments can change its date and note');
  const [{ paid }] = await rows(db, `select sum(paid_amount)::text as paid from installments where purchase_id = $1`, [p]);
  ok(paid === '10.00', 'the payment is untouched');
}

{
  // Once the payment is removed, the sale can be fully edited again.
  const p = await sale([[bloco, 2]], 2);
  const [{ register_payment: payment }] = await rows(db, `select register_payment($1, 20, null, $2)`, [ana.id, p]);
  await db.query(`select delete_payment($1)`, [payment]);
  await edit(p, { list: [[bloco, 1]], count: 1 });
  ok((await purchase(p)).total_amount === '20.00', 'after removing the payment, the sale can be edited');
}

{
  const p = await sale([[bloco, 1]], 1);
  await db.query(`select cancel_purchase($1)`, [p]);
  ok((await fails(db, `select update_purchase($1, $2, $3::jsonb, 1, '2026-12-01')`, [p, ana.id, items([bloco, 2])]))
    ?.includes('canceled'), 'a canceled sale cannot be edited');
  ok((await fails(db, `select update_purchase_details($1, '2026-12-01', null)`, [p]))
    ?.includes('canceled'), 'a canceled sale cannot change its details');
}

// --- delete_purchase ---

async function count(table, id) {
  const [{ n }] = await rows(db, `select count(*)::int as n from ${table} where ${table === 'purchases' ? 'id' : 'purchase_id'} = $1`, [id]);
  return n;
}

{
  // A sale without payments disappears with its items and installments.
  const p = await sale([[bloco, 2], [caneta, 1]], 3);
  await db.query(`select delete_purchase($1)`, [p]);
  ok(await count('purchases', p) === 0, 'the deleted sale is gone');
  ok(await count('purchase_items', p) === 0 && await count('installments', p) === 0, 'its items and installments are gone');
  ok((await fails(db, `select delete_purchase($1)`, [p]))?.includes('not found'), 'deleting it again says not found');
}

{
  // A canceled sale can be deleted too.
  const p = await sale([[bloco, 1]], 1);
  await db.query(`select cancel_purchase($1)`, [p]);
  await db.query(`select delete_purchase($1)`, [p]);
  ok(await count('purchases', p) === 0, 'a canceled sale can be deleted');
}

{
  // With a payment the sale stays; once the payment is removed it can go.
  const p = await sale([[bloco, 3]], 3);
  const [{ register_payment: payment }] = await rows(db, `select register_payment($1, 10, null, $2)`, [ana.id, p]);
  ok((await fails(db, `select delete_purchase($1)`, [p]))?.includes('Remove the payments'), 'a sale with payments cannot be deleted');
  ok(await count('purchases', p) === 1 && await count('installments', p) === 3, 'a refused delete changes nothing');
  await db.query(`select delete_payment($1)`, [payment]);
  await db.query(`select delete_purchase($1)`, [p]);
  ok(await count('purchases', p) === 0, 'after removing the payment, the sale can be deleted');
}

{
  // A bot message that created the sale is kept, without the link.
  const p = await sale([[bloco, 1]], 1);
  await as(db, 'service_role');
  await db.query(`insert into whatsapp_messages (wa_message_id, from_phone, purchase_id) values ('wa-1', '+5521977776666', $1)`, [p]);
  await as(db, 'authenticated', A);
  await db.query(`select delete_purchase($1)`, [p]);
  await as(db, 'service_role');
  const [msg] = await rows(db, `select purchase_id from whatsapp_messages where wa_message_id = 'wa-1'`);
  await as(db, 'authenticated', A);
  ok(msg && msg.purchase_id === null, 'a bot message keeps existing without the deleted sale');
}

{
  // Another seller cannot delete it.
  const p = await sale([[bloco, 1]], 1);
  await as(db, 'authenticated', B);
  ok((await fails(db, `select delete_purchase($1)`, [p]))?.includes('not found'), 'another seller cannot delete the sale');
  await as(db, 'authenticated', A);
  ok(await count('purchases', p) === 1, 'the sale is still there for its owner');
  await as(db, 'anon');
  ok((await fails(db, `select delete_purchase($1)`, [p]))?.includes('permission denied'), 'anonymous users cannot call it');
  await as(db, 'authenticated', A);
}

{
  // Interest (migration 12): checked on create, kept or changed on edit, never on a cash sale.
  const create = (count, percent) => fails(db, `select create_purchase($1, $2::jsonb, $3, '2026-12-01', p_interest_percent => $4)`,
    [ana.id, items([bloco, 1]), count, percent]);
  ok((await create(3, '100.01'))?.includes('between 0 and 100'), 'interest above 100% is refused');
  ok((await create(3, '-1'))?.includes('between 0 and 100'), 'negative interest is refused');
  ok((await create(3, '2.555'))?.includes('two decimals'), 'interest with three decimals is refused');
  ok((await create(1, '5'))?.includes('Only a sale in installments'), 'a cash sale cannot have interest');

  const [{ create_purchase: p }] = await rows(db, `select create_purchase($1, $2::jsonb, 2, '2026-12-01', p_interest_percent => 10)`,
    [ana.id, items([bloco, 3])]);
  const interest = async () => (await rows(db, `select interest_percent::text as percent, interest_amount::text as amount, total_amount::text as total
    from purchases where id = $1`, [p]))[0];
  ok(JSON.stringify(await interest()) === JSON.stringify({ percent: '10.00', amount: '6.00', total: '66.00' }), 'a sale records its interest');

  // An edit that does not send the percent (an older app) keeps it, over the new items.
  await edit(p, { list: [[bloco, 2]], count: 2 });
  ok(JSON.stringify(await interest()) === JSON.stringify({ percent: '10.00', amount: '4.00', total: '44.00' }), 'an edit without the percent keeps it');
  ok(JSON.stringify(await installments(p)) === JSON.stringify(['22.00 2027-01-01', '22.00 2027-02-01']), 'the installments include the kept interest');

  await db.query(`select update_purchase($1, $2, $3::jsonb, 2, '2026-12-01', p_interest_percent => 5)`, [p, ana.id, items([bloco, 2])]);
  ok(JSON.stringify(await interest()) === JSON.stringify({ percent: '5.00', amount: '2.00', total: '42.00' }), 'an edit can change the percent');

  ok((await fails(db, `select update_purchase($1, $2, $3::jsonb, 1, '2026-12-01', p_interest_percent => 5)`, [p, ana.id, items([bloco, 2])]))
    ?.includes('Only a sale in installments'), 'an edit to cash cannot keep interest');
  await edit(p, { list: [[bloco, 2]], count: 1 });
  ok(JSON.stringify(await interest()) === JSON.stringify({ percent: '0.00', amount: '0.00', total: '40.00' }), 'an edit to cash drops the interest');

  await db.query(`select update_purchase($1, $2, $3::jsonb, 2, '2026-12-01', p_interest_percent => 10)`, [p, ana.id, items([bloco, 2])]);
  await db.query(`select update_purchase($1, $2, $3::jsonb, 2, '2026-12-01', p_interest_percent => 0)`, [p, ana.id, items([bloco, 2])]);
  ok(JSON.stringify(await interest()) === JSON.stringify({ percent: '0.00', amount: '0.00', total: '40.00' }), 'an edit with 0 removes the interest');

  const plain = await sale([[bloco, 1]], 2);
  ok((await rows(db, `select interest_percent::text as p from purchases where id = $1`, [plain]))[0].p === '0.00', 'a sale without the parameter has no interest');
}

await db.close();
finish();
