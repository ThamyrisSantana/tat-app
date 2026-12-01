-- Accounts that sellers create themselves:
--   * public.shops keeps each seller's shop name and WhatsApp number on the
--     server, so they come back on a new phone (before, they lived only on the
--     phone that typed them).
--   * public.delete_my_account() lets a seller delete her account and all of
--     her data from inside the app, as Google Play requires.

-- ---------------------------------------------------------------------------
-- Shops: one row per seller
-- ---------------------------------------------------------------------------

create table public.shops (
  owner_id uuid primary key default auth.uid() references auth.users (id) on delete cascade,
  name text not null check (length(btrim(name)) between 1 and 80),
  -- WhatsApp number in E.164 format, e.g. +5511999998888, or null.
  phone text check (phone ~ '^\+[1-9][0-9]{7,14}$'),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create trigger shops_set_updated_at
  before update on public.shops
  for each row execute function public.set_updated_at();

alter table public.shops enable row level security;

-- A seller reads, creates and changes only her own shop. There is no delete
-- policy: the shop goes away with the account.
create policy "Sellers read their own shop" on public.shops
  for select to authenticated
  using (owner_id = (select auth.uid()));
create policy "Sellers create their own shop" on public.shops
  for insert to authenticated
  with check (owner_id = (select auth.uid()));
create policy "Sellers change their own shop" on public.shops
  for update to authenticated
  using (owner_id = (select auth.uid())) with check (owner_id = (select auth.uid()));

revoke all on public.shops from anon;
revoke delete, truncate on public.shops from authenticated;

-- ---------------------------------------------------------------------------
-- Account deletion
-- ---------------------------------------------------------------------------

-- Deletes everything the signed-in seller owns, then her login. Runs as the
-- function owner because sellers cannot touch auth.users themselves; it only
-- ever acts on auth.uid(), so no one can delete someone else's account.
create function public.delete_my_account()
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

  -- Bot records that point to her sales or come from her WhatsApp numbers.
  delete from public.whatsapp_messages
  where purchase_id in (select id from public.purchases where owner_id = v_owner)
     or from_phone in (select phone from public.authorized_senders where owner_id = v_owner);
  delete from public.bot_conversations where owner_id = v_owner;
  delete from public.authorized_senders where owner_id = v_owner;

  -- Children first: payments and sales point to customers and products.
  delete from public.payment_allocations where owner_id = v_owner;
  delete from public.payments where owner_id = v_owner;
  delete from public.installments where owner_id = v_owner;
  delete from public.purchase_items where owner_id = v_owner;
  delete from public.purchases where owner_id = v_owner;
  delete from public.customers where owner_id = v_owner;
  delete from public.products where owner_id = v_owner;
  delete from public.shops where owner_id = v_owner;

  -- Her login, sessions and identities (they cascade from auth.users).
  delete from auth.users where id = v_owner;
end;
$$;

revoke all on function public.delete_my_account() from public, anon;
grant execute on function public.delete_my_account() to authenticated;

notify pgrst, 'reload schema';
