-- Forget a customer who asks for it (LGPD, decided with the owner on 2026-12-08).
--
-- The seller is the controller of her customers' data. When a customer asks to
-- be forgotten, the seller taps "Apagar dados pessoais" on the customer's
-- screen and the app calls public.anonymize_customer(id). For good, it:
--   * replaces the name with 'Cliente anônimo' and blanks the WhatsApp number;
--   * removes the customer's notes and the notes of her sales and payments
--     (they often hold an address or a nickname);
--   * hides the customer from the lists, like "Remover cliente" does.
-- Amounts, dates, products, installments and payments stay, so balances and
-- reports do not change. There is no undo: the old values are not kept
-- anywhere, and backups that still hold them expire within 30 days.
--
-- A customer who still owes something cannot be anonymised (hint
-- 'customer_has_open_balance'): the seller needs her name and number to
-- collect. The sales are cancelled or paid first.
--
-- An anonymised customer has an empty phone (and anonymized_at set); the phone
-- check accepts an empty phone only then. The app reads "empty phone" as
-- "anonymised".
--
-- Decision: docs/adr/0021-forget-a-customer-and-export.md.

alter table public.customers add column anonymized_at timestamptz;

alter table public.customers drop constraint customers_phone_check;
alter table public.customers add constraint customers_phone_check
  check (phone ~ '^\+[1-9][0-9]{7,14}$' or (anonymized_at is not null and phone = ''));

-- Runs as the function owner so it keeps working when sellers lose direct
-- write access to the money tables; it only ever touches rows of auth.uid().
create or replace function public.anonymize_customer(p_customer_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_owner uuid := auth.uid();
begin
  if v_owner is null then
    raise exception 'Not signed in' using errcode = '42501';
  end if;

  perform 1 from public.customers
  where id = p_customer_id and owner_id = v_owner
  for update;
  if not found then
    raise exception 'Customer not found' using errcode = 'P0002';
  end if;

  if exists (
    select 1
    from public.installments i
    join public.purchases p on p.id = i.purchase_id
    where p.customer_id = p_customer_id
      and p.owner_id = v_owner
      and p.canceled_at is null
      and i.paid_at is null
  ) then
    raise exception 'The customer still owes something'
      using errcode = 'P0001', hint = 'customer_has_open_balance';
  end if;

  update public.customers
     set name = 'Cliente anônimo',
         phone = '',
         notes = null,
         deleted_at = coalesce(deleted_at, now()),
         anonymized_at = coalesce(anonymized_at, now())
   where id = p_customer_id and owner_id = v_owner;

  update public.purchases
     set notes = null
   where customer_id = p_customer_id and owner_id = v_owner and notes is not null;

  update public.payments
     set notes = null
   where customer_id = p_customer_id and owner_id = v_owner and notes is not null;
end;
$$;

revoke all on function public.anonymize_customer(uuid) from public, anon;
grant execute on function public.anonymize_customer(uuid) to authenticated, service_role;

notify pgrst, 'reload schema';
