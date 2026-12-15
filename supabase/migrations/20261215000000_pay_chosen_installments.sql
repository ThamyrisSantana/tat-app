-- Pay exactly the installments the seller ticked (decided 2026-12-15, ADR 0025).
--
-- register_payment gets an optional list, p_installment_ids. With the list,
-- the payment goes only to those installments, in due order (due date, sale,
-- number), each paid in full before the next; nothing is split over other
-- installments. They can be any of the customer's open installments, in any
-- order (paying parcela 3 before parcela 2 is fine). The amount cannot be more
-- than what those installments still owe; a smaller amount leaves the last one
-- partly open, as before.
--
-- Without the list (null or empty) nothing changes: the rule of migration 6
-- (due now in full, the rest split over the future installments).
--
-- An id in the list that is not an open installment of this customer (another
-- customer's, another seller's, already paid, of a cancelled sale, or outside
-- p_purchase_id) refuses the whole payment with hint installment_not_open.
-- p_installment_id and p_installment_ids together are refused too.
--
-- The new parameter changes the signature, so the old function is dropped
-- first; otherwise PostgREST would see two overloads.

drop function if exists public.register_payment(uuid, numeric, date, uuid, uuid, text, uuid);

create or replace function public.register_payment(
  p_customer_id uuid,
  p_amount numeric,
  p_paid_on date default null,
  p_purchase_id uuid default null,
  p_installment_id uuid default null,
  p_notes text default null,
  p_id uuid default null,
  p_installment_ids uuid[] default null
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
  v_chosen uuid[];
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

  -- Without duplicates; null and empty both mean "no list".
  select array_agg(distinct x) into v_chosen
  from unnest(p_installment_ids) as x
  where x is not null;

  if v_chosen is not null and p_installment_id is not null then
    raise exception 'Send either p_installment_id or p_installment_ids' using errcode = '22023';
  end if;

  select owner_id into v_owner from public.customers
  where id = p_customer_id and owner_id = coalesce(v_uid, owner_id);

  if v_owner is null then
    raise exception 'Customer not found' using errcode = 'P0002';
  end if;

  if v_chosen is not null and (
    select count(*)
    from public.installments i
    join public.purchases p on p.id = i.purchase_id
    where i.id = any (v_chosen)
      and p.customer_id = p_customer_id
      and p.canceled_at is null
      and i.paid_amount < i.amount
      and (p_purchase_id is null or p.id = p_purchase_id)
  ) <> array_length(v_chosen, 1) then
    raise exception 'An installment is not open for this customer'
      using errcode = 'P0001', hint = 'installment_not_open';
  end if;

  select coalesce(sum(i.amount - i.paid_amount), 0)
    into v_open
  from public.installments i
  join public.purchases p on p.id = i.purchase_id
  where p.customer_id = p_customer_id
    and p.canceled_at is null
    and i.paid_amount < i.amount
    and (p_purchase_id is null or p.id = p_purchase_id)
    and (v_chosen is null or i.id = any (v_chosen));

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
      and (v_chosen is null or i.id = any (v_chosen))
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

  if v_chosen is not null then
    -- Only the ticked installments, in order, each in full; nothing is split.
    for v_i in 1..v_count loop
      exit when v_left = 0;
      v_take[v_i] := least(v_left, v_remaining[v_i]);
      v_left := v_left - v_take[v_i];
    end loop;
  else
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

revoke all on function public.register_payment(uuid, numeric, date, uuid, uuid, text, uuid, uuid[]) from public, anon;
grant execute on function public.register_payment(uuid, numeric, date, uuid, uuid, text, uuid, uuid[]) to authenticated, service_role;

notify pgrst, 'reload schema';
