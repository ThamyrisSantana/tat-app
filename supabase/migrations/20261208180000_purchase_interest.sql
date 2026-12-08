-- Interest on a sale in installments (decided with the owner on 2026-12-08).
--
-- The seller may add a percentage on top of what the items cost, for example
-- 10%: a R$ 300,00 sale in 3 installments becomes R$ 330,00, or 3 x R$ 110,00.
--   * interest_amount = items total x percent / 100, rounded to the cent
--     (half up); total_amount is the items total plus the interest, so what
--     the customer owes, the balances and the reports need no other change;
--   * the installments are made from that total with the usual rule (rounded
--     down to the cent, the last one takes the difference);
--   * only a sale in installments can have interest; a cash sale has none;
--   * the percent goes from 0 to 100, with at most two decimals. 0 (the
--     default) is a sale without interest, as before;
--   * a sale made before this migration has none (both columns default to 0);
--   * late fees are not part of this rule.
-- Decision: docs/adr/0018-interest-on-installments.md.
--
-- create_purchase gets p_interest_percent (default 0). update_purchase gets it
-- too, with default null meaning "keep the sale's percent", so an older app
-- that does not send it does not remove the interest when it edits a sale.
-- A new parameter makes a new signature, so the old ones are dropped first.
-- The bodies are those of migration 10 (create_purchase) and migration 7
-- (update_purchase), with only the interest lines added.

alter table public.purchases
  add column interest_percent numeric(5, 2) not null default 0,
  add column interest_amount numeric(10, 2) not null default 0,
  add constraint purchases_interest_percent_range check (interest_percent between 0 and 100),
  add constraint purchases_interest_amount_not_negative check (interest_amount >= 0),
  add constraint purchases_interest_only_in_installments
    check (payment_type = 'installments' or (interest_percent = 0 and interest_amount = 0));

-- Checks a percent sent by the app: 0 to 100, at most two decimals, and only
-- for a sale in installments.
create function public.check_interest_percent(p_percent numeric, p_installment_count integer)
returns void
language plpgsql
immutable
set search_path = ''
as $$
begin
  if p_percent is null or p_percent < 0 or p_percent > 100 or p_percent <> round(p_percent, 2) then
    raise exception 'Interest must be between 0 and 100 percent, with at most two decimals'
      using errcode = '22023';
  end if;
  if p_percent > 0 and p_installment_count = 1 then
    raise exception 'Only a sale in installments can have interest' using errcode = '22023';
  end if;
end;
$$;

revoke all on function public.check_interest_percent(numeric, integer) from public, anon;
grant execute on function public.check_interest_percent(numeric, integer) to authenticated, service_role;

drop function if exists public.create_purchase(uuid, jsonb, integer, date, date, public.purchase_source, text, text, uuid);
drop function if exists public.update_purchase(uuid, uuid, jsonb, integer, date, date, text);

create function public.create_purchase(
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
set search_path = ''
as $$
declare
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
    exists (select 1 from public.purchases where id = p_id)
    or exists (select 1 from public.deleted_rows where table_name = 'purchases' and row_id = p_id)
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
  where id = p_customer_id and deleted_at is null;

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

revoke all on function public.create_purchase(uuid, jsonb, integer, date, date, public.purchase_source, text, text, uuid, numeric) from public, anon;
grant execute on function public.create_purchase(uuid, jsonb, integer, date, date, public.purchase_source, text, text, uuid, numeric) to authenticated, service_role;

create function public.update_purchase(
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
set search_path = ''
as $$
declare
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

  -- RLS hides other sellers' purchases, so "not found" also covers them.
  select * into v_purchase
  from public.purchases
  where id = p_purchase_id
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
  where id = p_customer_id and deleted_at is null;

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

revoke all on function public.update_purchase(uuid, uuid, jsonb, integer, date, date, text, numeric) from public, anon;
grant execute on function public.update_purchase(uuid, uuid, jsonb, integer, date, date, text, numeric) to authenticated, service_role;
