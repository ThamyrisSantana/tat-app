-- Editing a sale.
--
-- update_purchase replaces a sale's customer, items, payment plan, date and
-- note, as long as nothing was paid on it yet: its installments are made
-- again from scratch, with the same rule as create_purchase.
--
-- update_purchase_details changes only the date and the note, and works on
-- a sale that already has payments, since neither changes what is owed.
--
-- Prices: an item that was already in the sale keeps the price it was sold
-- for (even if the product's price changed or the product was deactivated
-- since). A product added while editing takes its current price.

create or replace function public.update_purchase(
  p_purchase_id uuid,
  p_customer_id uuid,
  p_items jsonb,
  p_installment_count integer,
  p_purchase_date date,
  p_first_due_date date default null,
  p_notes text default null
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
    into v_item_count, v_total
  from priced;

  if v_item_count <> jsonb_array_length(p_items) then
    raise exception 'Invalid product or quantity' using errcode = '22023';
  end if;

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
set search_path = ''
as $$
begin
  if p_purchase_date is null then
    raise exception 'The purchase date is required' using errcode = '22023';
  end if;

  update public.purchases
     set purchase_date = p_purchase_date,
         notes = nullif(trim(p_notes), '')
   where id = p_purchase_id and canceled_at is null;

  if not found then
    raise exception 'Purchase not found or canceled' using errcode = 'P0002';
  end if;
end;
$$;

revoke all on function public.update_purchase(uuid, uuid, jsonb, integer, date, date, text) from public, anon;
grant execute on function public.update_purchase(uuid, uuid, jsonb, integer, date, date, text) to authenticated, service_role;

revoke all on function public.update_purchase_details(uuid, date, text) from public, anon;
grant execute on function public.update_purchase_details(uuid, date, text) to authenticated, service_role;
