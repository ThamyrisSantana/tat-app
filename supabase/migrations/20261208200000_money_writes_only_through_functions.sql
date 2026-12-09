-- Money tables change only through the database functions.
--
-- Until now the "Sellers manage their own rows" policy let a signed-in seller
-- insert, update and delete her own sales, items, installments, payments and
-- payment splits directly through the API. The app never does that (it calls
-- the functions below), but anyone holding a seller's session could, and
-- would skip every money rule: a payment larger than what is open, an
-- installment marked as paid with no payment behind it, a sale whose total
-- does not match its items. From here on:
--
--   * sellers (role authenticated) can only READ their rows in purchases,
--     purchase_items, installments, payments and payment_allocations; insert,
--     update, delete and truncate are revoked, and the policy is select only;
--   * create_purchase, update_purchase, update_purchase_details,
--     cancel_purchase, delete_purchase, register_payment and delete_payment
--     become security definer: they run as their owner, so they can still
--     write. RLS no longer filters inside them, so each one now checks the
--     seller itself, with public.money_caller() and owner_id filters on the
--     row it starts from (a customer, a sale or a payment). The composite
--     foreign keys (migration per_seller_data) keep every item, installment
--     and split with the same owner as its sale or payment;
--   * the service role (the WhatsApp bot) keeps its direct access and may
--     still call the functions for any seller, as before;
--   * customers and products do not change: the app still writes them
--     directly, and they hold no money.
--
-- The rules themselves and the error messages do not change. One order
-- changes: cancel_purchase and delete_payment now look for the sale or
-- payment first, so another seller's row is "not found" before anything else
-- is said about it.
-- Decision: docs/adr/0019-money-writes-only-through-functions.md.

-- ---------------------------------------------------------------------------
-- Who is calling
-- ---------------------------------------------------------------------------

-- The signed-in seller's id. Null only for the service role, which may act
-- for any seller; anyone else without a seller is refused.
create function public.money_caller()
returns uuid
language plpgsql
stable
set search_path = ''
as $$
declare
  v_uid uuid := auth.uid();
begin
  if v_uid is null and coalesce(auth.jwt() ->> 'role', '') <> 'service_role' then
    raise exception 'Sign in first' using errcode = '42501';
  end if;
  return v_uid;
end;
$$;

-- Only the functions below call it.
revoke all on function public.money_caller() from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- Sellers read the money tables, never write them
-- ---------------------------------------------------------------------------

drop policy "Sellers manage their own rows" on public.purchases;
drop policy "Sellers manage their own rows" on public.purchase_items;
drop policy "Sellers manage their own rows" on public.installments;
drop policy "Sellers manage their own rows" on public.payments;
drop policy "Sellers manage their own rows" on public.payment_allocations;

create policy "Sellers read their own rows" on public.purchases
  for select to authenticated using (owner_id = (select auth.uid()));
create policy "Sellers read their own rows" on public.purchase_items
  for select to authenticated using (owner_id = (select auth.uid()));
create policy "Sellers read their own rows" on public.installments
  for select to authenticated using (owner_id = (select auth.uid()));
create policy "Sellers read their own rows" on public.payments
  for select to authenticated using (owner_id = (select auth.uid()));
create policy "Sellers read their own rows" on public.payment_allocations
  for select to authenticated using (owner_id = (select auth.uid()));

revoke insert, update, delete, truncate
  on public.purchases, public.purchase_items, public.installments, public.payments, public.payment_allocations
  from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- The functions: bodies of migrations 7, 8, 10 and 12, now security definer
-- and checking the seller themselves. Signatures and grants do not change.
-- ---------------------------------------------------------------------------

create or replace function public.create_purchase(
  p_customer_id uuid,
  p_items jsonb,
  p_installment_count integer,
  p_purchase_date date default null,
  p_first_due_date date default null,
  p_source public.purchase_source default 'app',
  p_created_by_phone text default null,
  p_notes text default null,
  p_id uuid default null,
  p_interest_percent numeric default 0
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid := public.money_caller();
  v_owner uuid;
  v_purchase_id uuid;
  v_purchase_date date := coalesce(p_purchase_date, public.local_today());
  v_first_due_date date;
  v_item_count integer;
  v_subtotal numeric(10, 2);
  v_interest numeric(10, 2);
  v_total numeric(10, 2);
  v_base numeric(10, 2);
begin
  -- Already applied (a retry after a lost answer): return it, change nothing.
  if p_id is not null and (
    exists (select 1 from public.purchases where id = p_id and owner_id = coalesce(v_uid, owner_id))
    or exists (select 1 from public.deleted_rows
               where table_name = 'purchases' and row_id = p_id and owner_id = coalesce(v_uid, owner_id))
  ) then
    return p_id;
  end if;

  if p_items is null
     or jsonb_typeof(p_items) <> 'array'
     or jsonb_array_length(p_items) = 0 then
    raise exception 'A purchase needs at least one item' using errcode = '22023';
  end if;

  if p_installment_count is null
     or p_installment_count < 1
     or p_installment_count > 24 then
    raise exception 'Installment count must be between 1 and 24' using errcode = '22023';
  end if;

  perform public.check_interest_percent(coalesce(p_interest_percent, 0), p_installment_count);

  select owner_id into v_owner
  from public.customers
  where id = p_customer_id and deleted_at is null and owner_id = coalesce(v_uid, owner_id);

  if v_owner is null then
    raise exception 'Customer not found' using errcode = 'P0002';
  end if;

  select count(*), sum((e ->> 'quantity')::integer * pr.price)
    into v_item_count, v_subtotal
  from jsonb_array_elements(p_items) e
  join public.products pr
    on pr.id = (e ->> 'product_id')::uuid and pr.active and pr.owner_id = v_owner
  where (e ->> 'quantity')::integer >= 1;

  if v_item_count <> jsonb_array_length(p_items) then
    raise exception 'Invalid product or quantity' using errcode = '22023';
  end if;

  v_interest := round(v_subtotal * coalesce(p_interest_percent, 0) / 100, 2);
  v_total := v_subtotal + v_interest;

  insert into public.purchases (
    id, owner_id, customer_id, purchase_date, payment_type, installment_count,
    total_amount, interest_percent, interest_amount, source, created_by_phone, notes
  )
  values (
    coalesce(p_id, gen_random_uuid()),
    v_owner,
    p_customer_id,
    v_purchase_date,
    case when p_installment_count = 1
      then 'cash'::public.payment_type
      else 'installments'::public.payment_type
    end,
    p_installment_count,
    v_total,
    coalesce(p_interest_percent, 0),
    v_interest,
    coalesce(p_source, 'app'),
    p_created_by_phone,
    nullif(trim(p_notes), '')
  )
  returning id into v_purchase_id;

  insert into public.purchase_items (owner_id, purchase_id, product_id, quantity, unit_price)
  select v_owner, v_purchase_id, pr.id, (e ->> 'quantity')::integer, pr.price
  from jsonb_array_elements(p_items) e
  join public.products pr on pr.id = (e ->> 'product_id')::uuid and pr.owner_id = v_owner;

  if p_installment_count > 1 then
    v_first_due_date := coalesce(
      p_first_due_date,
      (v_purchase_date + interval '1 month')::date
    );
    v_base := floor(v_total * 100 / p_installment_count) / 100;

    insert into public.installments (owner_id, purchase_id, number, amount, due_date)
    select
      v_owner,
      v_purchase_id,
      n,
      case when n = p_installment_count
        then v_total - v_base * (p_installment_count - 1)
        else v_base
      end,
      (v_first_due_date + make_interval(months => n - 1))::date
    from generate_series(1, p_installment_count) as n;
  end if;

  return v_purchase_id;
end;
$$;

create or replace function public.update_purchase(
  p_purchase_id uuid,
  p_customer_id uuid,
  p_items jsonb,
  p_installment_count integer,
  p_purchase_date date,
  p_first_due_date date default null,
  p_notes text default null,
  p_interest_percent numeric default null
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid := public.money_caller();
  v_owner uuid;
  v_purchase public.purchases;
  v_first_due_date date;
  v_item_count integer;
  v_percent numeric(5, 2);
  v_subtotal numeric(10, 2);
  v_interest numeric(10, 2);
  v_total numeric(10, 2);
  v_base numeric(10, 2);
  v_old_item_ids uuid[];
begin
  if p_items is null
     or jsonb_typeof(p_items) <> 'array'
     or jsonb_array_length(p_items) = 0 then
    raise exception 'A purchase needs at least one item' using errcode = '22023';
  end if;

  if p_installment_count is null
     or p_installment_count < 1
     or p_installment_count > 24 then
    raise exception 'Installment count must be between 1 and 24' using errcode = '22023';
  end if;

  if p_interest_percent is not null then
    perform public.check_interest_percent(p_interest_percent, p_installment_count);
  end if;

  if p_purchase_date is null then
    raise exception 'The purchase date is required' using errcode = '22023';
  end if;

  -- Another seller's sale is "not found" too.
  select * into v_purchase
  from public.purchases
  where id = p_purchase_id and owner_id = coalesce(v_uid, owner_id)
  for update;

  if v_purchase.id is null then
    raise exception 'Purchase not found' using errcode = 'P0002';
  end if;

  if v_purchase.canceled_at is not null then
    raise exception 'A canceled purchase cannot be edited'
      using errcode = 'P0001', hint = 'purchase_canceled';
  end if;

  if exists (
    select 1 from public.installments
    where purchase_id = p_purchase_id and paid_amount > 0
  ) then
    raise exception 'Remove the payments before changing the items or installments'
      using errcode = 'P0001', hint = 'purchase_has_paid_installments';
  end if;

  select owner_id into v_owner
  from public.customers
  where id = p_customer_id and deleted_at is null and owner_id = coalesce(v_uid, owner_id);

  if v_owner is null or v_owner <> v_purchase.owner_id then
    raise exception 'Customer not found' using errcode = 'P0002';
  end if;

  -- Each product once, quantity at least 1; kept items keep their price,
  -- new ones must be active and take today's price.
  with wanted as (
    select (e ->> 'product_id')::uuid as product_id, (e ->> 'quantity')::integer as quantity
    from jsonb_array_elements(p_items) e
  ),
  priced as (
    select w.product_id, w.quantity, coalesce(old.unit_price, pr.price) as unit_price
    from wanted w
    join public.products pr on pr.id = w.product_id and pr.owner_id = v_owner
    left join lateral (
      select max(pi.unit_price) as unit_price
      from public.purchase_items pi
      where pi.purchase_id = p_purchase_id and pi.product_id = w.product_id
    ) old on true
    where w.quantity >= 1
      and (pr.active or old.unit_price is not null)
  )
  select count(distinct product_id), sum(quantity * unit_price)
    into v_item_count, v_subtotal
  from priced;

  if v_item_count <> jsonb_array_length(p_items) then
    raise exception 'Invalid product or quantity' using errcode = '22023';
  end if;

  -- Without p_interest_percent the sale keeps its percent; a cash sale has none.
  v_percent := case when p_installment_count = 1 then 0
    else coalesce(p_interest_percent, v_purchase.interest_percent) end;
  v_interest := round(v_subtotal * v_percent / 100, 2);
  v_total := v_subtotal + v_interest;

  if p_installment_count > 1 then
    v_first_due_date := coalesce(p_first_due_date, (p_purchase_date + interval '1 month')::date);
    if v_first_due_date < p_purchase_date then
      raise exception 'The first due date cannot be before the purchase' using errcode = '22023';
    end if;
    if v_total * 100 < p_installment_count then
      raise exception 'The total is too small for this many installments' using errcode = '22023';
    end if;
  end if;

  -- The new rows are priced while the old ones still exist, then the old ones go.
  select coalesce(array_agg(id), '{}') into v_old_item_ids
  from public.purchase_items
  where purchase_id = p_purchase_id;

  insert into public.purchase_items (owner_id, purchase_id, product_id, quantity, unit_price)
  select v_owner, p_purchase_id, pr.id, (e ->> 'quantity')::integer, coalesce(
    (select max(pi.unit_price) from public.purchase_items pi
      where pi.purchase_id = p_purchase_id and pi.product_id = pr.id),
    pr.price
  )
  from jsonb_array_elements(p_items) e
  join public.products pr on pr.id = (e ->> 'product_id')::uuid and pr.owner_id = v_owner;

  delete from public.purchase_items where id = any (v_old_item_ids);

  -- Nothing was paid, so no payment points at these installments.
  delete from public.installments where purchase_id = p_purchase_id;

  update public.purchases
     set customer_id = p_customer_id,
         purchase_date = p_purchase_date,
         payment_type = case when p_installment_count = 1
           then 'cash'::public.payment_type
           else 'installments'::public.payment_type
         end,
         installment_count = p_installment_count,
         total_amount = v_total,
         interest_percent = v_percent,
         interest_amount = v_interest,
         notes = nullif(trim(p_notes), '')
   where id = p_purchase_id;

  if p_installment_count > 1 then
    v_base := floor(v_total * 100 / p_installment_count) / 100;

    insert into public.installments (owner_id, purchase_id, number, amount, due_date)
    select
      v_owner,
      p_purchase_id,
      n,
      case when n = p_installment_count
        then v_total - v_base * (p_installment_count - 1)
        else v_base
      end,
      (v_first_due_date + make_interval(months => n - 1))::date
    from generate_series(1, p_installment_count) as n;
  end if;
end;
$$;

create or replace function public.update_purchase_details(
  p_purchase_id uuid,
  p_purchase_date date,
  p_notes text default null
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid := public.money_caller();
begin
  if p_purchase_date is null then
    raise exception 'The purchase date is required' using errcode = '22023';
  end if;

  update public.purchases
     set purchase_date = p_purchase_date,
         notes = nullif(trim(p_notes), '')
   where id = p_purchase_id and canceled_at is null and owner_id = coalesce(v_uid, owner_id);

  if not found then
    raise exception 'Purchase not found or canceled' using errcode = 'P0002';
  end if;
end;
$$;

create or replace function public.cancel_purchase(p_purchase_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid := public.money_caller();
begin
  -- Another seller's sale is "not found" too, before anything about it is told.
  perform 1 from public.purchases
  where id = p_purchase_id and canceled_at is null and owner_id = coalesce(v_uid, owner_id)
  for update;
  if not found then
    raise exception 'Purchase not found or already canceled' using errcode = 'P0002';
  end if;

  if exists (
    select 1 from public.installments
    where purchase_id = p_purchase_id and paid_amount > 0
  ) then
    raise exception 'Remove the payments before canceling'
      using errcode = 'P0001', hint = 'purchase_has_paid_installments';
  end if;

  update public.purchases
     set canceled_at = now()
   where id = p_purchase_id;
end;
$$;

create or replace function public.delete_purchase(p_purchase_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid := public.money_caller();
begin
  -- Another seller's sale is "not found" too.
  perform 1 from public.purchases
  where id = p_purchase_id and owner_id = coalesce(v_uid, owner_id)
  for update;
  if not found then
    raise exception 'Purchase not found' using errcode = 'P0002';
  end if;

  if exists (
    select 1 from public.installments
    where purchase_id = p_purchase_id and paid_amount > 0
  ) then
    raise exception 'Remove the payments before deleting'
      using errcode = 'P0001', hint = 'purchase_has_paid_installments';
  end if;

  delete from public.purchases where id = p_purchase_id;
end;
$$;

create or replace function public.register_payment(
  p_customer_id uuid,
  p_amount numeric,
  p_paid_on date default null,
  p_purchase_id uuid default null,
  p_installment_id uuid default null,
  p_notes text default null,
  p_id uuid default null
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid := public.money_caller();
  v_owner uuid;
  v_payment_id uuid;
  v_paid_on date := coalesce(p_paid_on, public.local_today());
  v_open numeric(10, 2);
  -- Everything below is in cents, so the split is exact.
  v_left bigint;
  v_ids uuid[] := '{}';
  v_remaining bigint[] := '{}';
  v_due date[] := '{}';
  v_take bigint[];
  v_pending int[];
  v_count int;
  v_share bigint;
  v_extra bigint;
  v_i int;
  v_k int;
  r record;
begin
  -- Already applied (a retry after a lost answer): return it, change nothing.
  -- Checked first, because after the first call less is open and the amount
  -- check below would refuse the retry.
  if p_id is not null and (
    exists (select 1 from public.payments where id = p_id and owner_id = coalesce(v_uid, owner_id))
    or exists (select 1 from public.deleted_rows
               where table_name = 'payments' and row_id = p_id and owner_id = coalesce(v_uid, owner_id))
  ) then
    return p_id;
  end if;

  if p_amount is null or p_amount <= 0 or p_amount <> round(p_amount, 2) then
    raise exception 'Payment amount must be positive with at most 2 decimals' using errcode = '22023';
  end if;

  select owner_id into v_owner from public.customers
  where id = p_customer_id and owner_id = coalesce(v_uid, owner_id);

  if v_owner is null then
    raise exception 'Customer not found' using errcode = 'P0002';
  end if;

  select coalesce(sum(i.amount - i.paid_amount), 0)
    into v_open
  from public.installments i
  join public.purchases p on p.id = i.purchase_id
  where p.customer_id = p_customer_id
    and p.canceled_at is null
    and i.paid_amount < i.amount
    and (p_purchase_id is null or p.id = p_purchase_id);

  if p_amount > v_open then
    raise exception 'Payment is larger than the open amount'
      using errcode = 'P0001', hint = 'payment_exceeds_open_amount';
  end if;

  insert into public.payments (id, owner_id, customer_id, amount, paid_on, notes)
  values (coalesce(p_id, gen_random_uuid()), v_owner, p_customer_id, p_amount, v_paid_on, nullif(trim(p_notes), ''))
  returning id into v_payment_id;

  for r in
    select i.id, ((i.amount - i.paid_amount) * 100)::bigint as remaining, i.due_date
    from public.installments i
    join public.purchases p on p.id = i.purchase_id
    where p.customer_id = p_customer_id
      and p.canceled_at is null
      and i.paid_amount < i.amount
      and (p_purchase_id is null or p.id = p_purchase_id)
    order by (i.id = p_installment_id) desc nulls last, i.due_date, p.created_at, i.number
    for update of i
  loop
    v_ids := v_ids || r.id;
    v_remaining := v_remaining || r.remaining;
    v_due := v_due || r.due_date;
  end loop;

  v_count := array_length(v_ids, 1);
  v_take := array_fill(0::bigint, array[v_count]);
  v_left := (p_amount * 100)::bigint;

  -- 1. What is due now: the first in line and every overdue installment, in full.
  for v_i in 1..v_count loop
    exit when v_left = 0;
    if v_i = 1 or v_due[v_i] < v_paid_on then
      v_take[v_i] := least(v_left, v_remaining[v_i]);
      v_left := v_left - v_take[v_i];
    end if;
  end loop;

  -- 2. The rest, split equally over the future installments (smallest balance first,
  --    so one that needs less than its share is settled and the others share the rest).
  if v_left > 0 then
    select array_agg(k order by v_remaining[k], k)
      into v_pending
    from generate_series(2, v_count) as k
    where v_due[k] >= v_paid_on;

    while v_left > 0 and coalesce(array_length(v_pending, 1), 0) > 0 loop
      v_k := v_pending[1];
      v_share := v_left / array_length(v_pending, 1);
      if v_remaining[v_k] <= v_share then
        v_take[v_k] := v_remaining[v_k];
        v_left := v_left - v_remaining[v_k];
        v_pending := v_pending[2:];
      else
        v_extra := v_left - v_share * array_length(v_pending, 1);
        for v_k in select k from unnest(v_pending) as k order by k loop
          v_take[v_k] := v_share + case when v_extra > 0 then 1 else 0 end;
          v_extra := greatest(v_extra - 1, 0);
        end loop;
        v_left := 0;
      end if;
    end loop;
  end if;

  for v_i in 1..v_count loop
    continue when v_take[v_i] = 0;

    insert into public.payment_allocations (owner_id, payment_id, installment_id, amount)
    values (v_owner, v_payment_id, v_ids[v_i], v_take[v_i]::numeric / 100);

    update public.installments
       set paid_amount = paid_amount + v_take[v_i]::numeric / 100,
           paid_at = case
             when paid_amount + v_take[v_i]::numeric / 100 >= amount
               then (v_paid_on::timestamp at time zone 'America/Sao_Paulo')
             else null
           end
     where id = v_ids[v_i];
  end loop;

  return v_payment_id;
end;
$$;

create or replace function public.delete_payment(p_payment_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid := public.money_caller();
begin
  -- Another seller's payment is "not found" too, before anything changes.
  perform 1 from public.payments
  where id = p_payment_id and owner_id = coalesce(v_uid, owner_id)
  for update;
  if not found then
    raise exception 'Payment not found' using errcode = 'P0002';
  end if;

  update public.installments i
     set paid_amount = i.paid_amount - a.amount,
         paid_at = null
    from public.payment_allocations a
   where a.payment_id = p_payment_id
     and a.installment_id = i.id;

  delete from public.payments where id = p_payment_id;
end;
$$;

notify pgrst, 'reload schema';
