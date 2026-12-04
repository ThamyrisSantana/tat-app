-- Incremental sync: the app downloads only what changed since its last sync,
-- instead of every customer, product, sale and payment on each refresh.
--
--   * Every row the app reads has an updated_at. customers and products had
--     one already; purchases and payments get one here.
--   * A sale is downloaded together with its items and installments, so any
--     change to an item or installment (a payment, an edit) also moves the
--     sale's updated_at. A payment's allocations only change with the payment
--     itself (created or deleted together), so they need nothing extra.
--   * Rows that are deleted for good (a sale or payment removed, the whole
--     account) leave a line in public.deleted_rows, so the app can drop them
--     from its copy. A seller only reads her own lines; the lines go away with
--     her account.
--
-- The app asks for rows changed after its last cursor (minus a safety margin,
-- because now() is the start of a transaction that may commit later), and
-- still downloads everything once a day and when the copy is new.

-- ---------------------------------------------------------------------------
-- updated_at on purchases and payments
-- ---------------------------------------------------------------------------

alter table public.purchases add column updated_at timestamptz not null default now();
alter table public.payments add column updated_at timestamptz not null default now();

create trigger purchases_set_updated_at
  before update on public.purchases
  for each row execute function public.set_updated_at();

create trigger payments_set_updated_at
  before update on public.payments
  for each row execute function public.set_updated_at();

create index customers_owner_updated_at_idx on public.customers (owner_id, updated_at);
create index products_owner_updated_at_idx on public.products (owner_id, updated_at);
create index purchases_owner_updated_at_idx on public.purchases (owner_id, updated_at);
create index payments_owner_updated_at_idx on public.payments (owner_id, updated_at);

-- ---------------------------------------------------------------------------
-- A change to an item or installment moves its sale's updated_at
-- ---------------------------------------------------------------------------

-- Security definer so it keeps working once direct writes to the money tables
-- are revoked (roadmap phase 4). It only touches the sale of the changed row.
create function public.touch_parent_purchase()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_purchase_id uuid;
begin
  if tg_op = 'DELETE' then
    v_purchase_id := old.purchase_id;
  else
    v_purchase_id := new.purchase_id;
  end if;

  -- When the sale itself is being deleted this finds nothing, which is fine.
  update public.purchases set updated_at = now()
  where id = v_purchase_id and updated_at <> now();

  return null;
end;
$$;

revoke all on function public.touch_parent_purchase() from public, anon, authenticated;

create trigger installments_touch_purchase
  after insert or update or delete on public.installments
  for each row execute function public.touch_parent_purchase();

create trigger purchase_items_touch_purchase
  after insert or update or delete on public.purchase_items
  for each row execute function public.touch_parent_purchase();

-- ---------------------------------------------------------------------------
-- Rows deleted for good
-- ---------------------------------------------------------------------------

create table public.deleted_rows (
  id bigint generated always as identity primary key,
  owner_id uuid not null references auth.users (id) on delete cascade,
  table_name text not null check (table_name in ('customers', 'products', 'purchases', 'payments')),
  row_id uuid not null,
  deleted_at timestamptz not null default now()
);

create index deleted_rows_owner_deleted_at_idx on public.deleted_rows (owner_id, deleted_at);

alter table public.deleted_rows enable row level security;

-- Read only: the lines are written by the trigger below, never by the app.
create policy "Sellers read their own deleted rows" on public.deleted_rows
  for select to authenticated
  using (owner_id = (select auth.uid()));

revoke insert, update, delete, truncate on public.deleted_rows from anon, authenticated;

create function public.record_deleted_row()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.deleted_rows (owner_id, table_name, row_id)
  values (old.owner_id, tg_table_name, old.id);
  return null;
end;
$$;

revoke all on function public.record_deleted_row() from public, anon, authenticated;

create trigger customers_record_deleted
  after delete on public.customers
  for each row execute function public.record_deleted_row();

create trigger products_record_deleted
  after delete on public.products
  for each row execute function public.record_deleted_row();

create trigger purchases_record_deleted
  after delete on public.purchases
  for each row execute function public.record_deleted_row();

create trigger payments_record_deleted
  after delete on public.payments
  for each row execute function public.record_deleted_row();
