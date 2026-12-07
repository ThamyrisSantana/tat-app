-- Sales and payments recorded offline are sent later, maybe more than once
-- (the request reached the server but the answer was lost). The phone now
-- makes the sale's or payment's id itself and passes it as p_id:
--   * a first call records it with that id;
--   * a later call with the same id returns it and changes nothing, also when
--     it was deleted since (it is in deleted_rows), so a retry never brings it back.
-- Without p_id the functions behave as before, so older app versions and the
-- bot keep working. Decision: docs/adr/0009-offline-writes.md.
--
-- The bodies are those of create_purchase (per_seller_data) and register_payment
-- (spread_extra_payment, migration 6), with only the p_id lines added. Running
-- this file therefore also applies migration 6's payment rule.
--
-- A new parameter makes a new signature, so the old ones are dropped first
-- (otherwise a call without p_id would match two functions).

drop function if exists public.create_purchase(uuid, jsonb, integer, date, date, public.purchase_source, text, text);
drop function if exists public.register_payment(uuid, numeric, date, uuid, uuid, text);

create function public.create_purchase(
  p_customer_id uuid,
  p_items jsonb,
  p_installment_count integer,
  p_purchase_date date default null,
  p_first_due_date date default null,
  p_source public.purchase_source default 'app',
  p_created_by_phone text default null,
  p_notes text default null,
  p_id uuid default null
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

  select owner_id into v_owner
  from public.customers
  where id = p_customer_id and deleted_at is null;

  if v_owner is null then
    raise exception 'Customer not found' using errcode = 'P0002';
  end if;

  select count(*), sum((e ->> 'quantity')::integer * pr.price)
    into v_item_count, v_total
  from jsonb_array_elements(p_items) e
  join public.products pr
    on pr.id = (e ->> 'product_id')::uuid and pr.active and pr.owner_id = v_owner
  where (e ->> 'quantity')::integer >= 1;

  if v_item_count <> jsonb_array_length(p_items) then
    raise exception 'Invalid product or quantity' using errcode = '22023';
  end if;

  insert into public.purchases (
    id, owner_id, customer_id, purchase_date, payment_type, installment_count,
    total_amount, source, created_by_phone, notes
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

revoke all on function public.create_purchase(uuid, jsonb, integer, date, date, public.purchase_source, text, text, uuid) from public, anon;
grant execute on function public.create_purchase(uuid, jsonb, integer, date, date, public.purchase_source, text, text, uuid) to authenticated, service_role;

create function public.register_payment(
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
set search_path = ''
as $$
declare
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
    exists (select 1 from public.payments where id = p_id)
    or exists (select 1 from public.deleted_rows where table_name = 'payments' and row_id = p_id)
  ) then
    return p_id;
  end if;

  if p_amount is null or p_amount <= 0 or p_amount <> round(p_amount, 2) then
    raise exception 'Payment amount must be positive with at most 2 decimals' using errcode = '22023';
  end if;

  select owner_id into v_owner from public.customers where id = p_customer_id;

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

revoke all on function public.register_payment(uuid, numeric, date, uuid, uuid, text, uuid) from public, anon;
grant execute on function public.register_payment(uuid, numeric, date, uuid, uuid, text, uuid) to authenticated, service_role;
