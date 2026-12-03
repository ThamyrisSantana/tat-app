-- Deleting a sale.
--
-- cancel_purchase keeps a sale in the history as canceled. delete_purchase
-- removes it for good, together with its items and installments (their
-- foreign keys cascade). It is meant for a sale recorded by mistake.
--
-- Same rule as cancelling and editing: a sale with any amount paid cannot be
-- deleted until those payments are removed, so no payment ever loses the
-- installments it paid. A canceled sale can be deleted.

-- A bot message may point at the sale it created; deleting the sale keeps the
-- message and clears the link instead of refusing.
alter table public.whatsapp_messages
  drop constraint whatsapp_messages_purchase_id_fkey,
  add constraint whatsapp_messages_purchase_id_fkey
    foreign key (purchase_id) references public.purchases (id) on delete set null;

create or replace function public.delete_purchase(p_purchase_id uuid)
returns void
language plpgsql
set search_path = ''
as $$
begin
  -- RLS hides other sellers' purchases, so "not found" also covers them.
  perform 1 from public.purchases where id = p_purchase_id for update;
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

revoke all on function public.delete_purchase(uuid) from public, anon;
grant execute on function public.delete_purchase(uuid) to authenticated, service_role;
