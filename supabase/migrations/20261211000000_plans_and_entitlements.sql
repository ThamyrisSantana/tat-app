-- Plans: a free plan and TAT Pro (subscription through Google Play, checked
-- by RevenueCat, recorded here by a server function).
--
-- What this migration adds:
--
--   * plan_settings (one row): whether Pro is switched on, how many customers
--     the free plan keeps and how long the trial lasts. While pro_enabled is
--     false (the default) every account is treated as Pro, so this migration
--     changes nothing for anyone until the owner switches it on:
--       update public.plan_settings set pro_enabled = true;
--   * plan_features: which feature belongs to which plan. The app asks
--     current_plan() for the list, so the package can change without a new
--     app version. A feature the table does not name counts as free.
--   * entitlements: who has Pro, where it came from (trial, play, app_store,
--     gift) and until when. One row per source, so a trial and a subscription
--     can live side by side; an account is Pro while any row that was not
--     refunded has expires_at in the future. Sellers only read their own rows;
--     only apply_billing_event (service role) and the triggers below write.
--   * billing_events: the RevenueCat events already applied, so an event sent
--     twice or late is applied once. Only the event id, type and time.
--   * current_plan(): what the app reads (plan, features, customer count).
--   * A 15-day trial for every account, created with its shop (first access).
--   * The free plan's customer limit, checked by a trigger on customers: a
--     new customer, or a removed one brought back, past the limit fails with
--     SQLSTATE PT402 (HTTP 402 through PostgREST) and hint 'plan_limit'.
--     Customers already recorded are never hidden or touched.
--   * The seller's Pix key on shops (free), and a receipt message and "hide
--     the TAT mark" switch (Pro: saving them without Pro fails with PT402 and
--     hint 'plan_feature'; values already saved stay and come back with Pro).
--
-- Every new table belongs to an account through auth.users with on delete
-- cascade, so delete_my_account() removes it all. A Play subscription is not
-- cancelled by deleting the account: the app tells the seller.

-- ---------------------------------------------------------------------------
-- Settings and features
-- ---------------------------------------------------------------------------

create table public.plan_settings (
  id boolean primary key default true check (id),
  pro_enabled boolean not null default false,
  free_customer_limit integer not null default 30 check (free_customer_limit > 0),
  trial_days integer not null default 15 check (trial_days >= 0)
);

insert into public.plan_settings default values;

create table public.plan_features (
  feature text primary key check (feature ~ '^[a-z][a-z0-9_]*$'),
  tier text not null check (tier in ('free', 'pro'))
);

insert into public.plan_features (feature, tier) values
  ('unlimited_customers', 'pro'),
  ('year_report', 'pro'),
  ('old_months', 'pro'),
  ('rankings', 'pro'),
  ('pix_qr', 'pro'),
  ('receipt_custom', 'pro');

alter table public.plan_settings enable row level security;
alter table public.plan_features enable row level security;
revoke all on public.plan_settings, public.plan_features from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- Entitlements and billing events
-- ---------------------------------------------------------------------------

create table public.entitlements (
  owner_id uuid not null references auth.users (id) on delete cascade,
  source text not null check (source in ('trial', 'play', 'app_store', 'gift')),
  status text not null check (status in ('active', 'billing_issue', 'canceled', 'expired', 'refunded')),
  product_id text,
  starts_at timestamptz not null default now(),
  expires_at timestamptz not null,
  last_event_at timestamptz,
  updated_at timestamptz not null default now(),
  primary key (owner_id, source)
);

create trigger entitlements_set_updated_at
  before update on public.entitlements
  for each row execute function public.set_updated_at();

alter table public.entitlements enable row level security;

create policy "Sellers read their own entitlements" on public.entitlements
  for select to authenticated
  using (owner_id = (select auth.uid()));

revoke all on public.entitlements from public, anon;
revoke insert, update, delete, truncate on public.entitlements from authenticated;
grant select on public.entitlements to authenticated;

create table public.billing_events (
  event_id text primary key,
  owner_id uuid references auth.users (id) on delete cascade,
  type text not null,
  event_at timestamptz not null,
  processed_at timestamptz not null default now()
);

alter table public.billing_events enable row level security;
revoke all on public.billing_events from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- Helpers
-- ---------------------------------------------------------------------------

-- True while Pro is switched off, or while the account has a valid row.
create function public.has_pro(p_owner uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select not (select pro_enabled from public.plan_settings)
      or exists (
        select 1 from public.entitlements e
        where e.owner_id = p_owner and e.status <> 'refunded' and e.expires_at > now());
$$;

-- True for a free feature, a feature the table does not name, or a Pro account.
create function public.has_feature(p_owner uuid, p_feature text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select coalesce((select tier from public.plan_features where feature = p_feature), 'free') = 'free'
      or public.has_pro(p_owner);
$$;

revoke all on function public.has_pro(uuid) from public, anon, authenticated;
revoke all on function public.has_feature(uuid, text) from public, anon, authenticated;
grant execute on function public.has_pro(uuid), public.has_feature(uuid, text) to service_role;

-- ---------------------------------------------------------------------------
-- What the app reads
-- ---------------------------------------------------------------------------

-- The signed-in account's plan, as one JSON object:
--   pro, pro_enabled, source and status of the row that lasts longest (null
--   without one), expires_at, features (every feature this account may use),
--   customer_limit (null for Pro) and customer_count (customers not removed).
create function public.current_plan()
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_owner uuid := auth.uid();
  v_settings public.plan_settings;
  v_pro boolean;
  v_best public.entitlements;
  v_count integer;
begin
  if v_owner is null then
    raise exception 'Not signed in' using errcode = '42501';
  end if;

  select * into v_settings from public.plan_settings;
  v_pro := public.has_pro(v_owner);

  select * into v_best from public.entitlements
  where owner_id = v_owner and status <> 'refunded'
  order by expires_at desc
  limit 1;

  select count(*) into v_count from public.customers
  where owner_id = v_owner and deleted_at is null;

  return jsonb_build_object(
    'pro', v_pro,
    'pro_enabled', v_settings.pro_enabled,
    'source', v_best.source,
    'status', v_best.status,
    'expires_at', v_best.expires_at,
    'features', coalesce((
      select jsonb_agg(feature order by feature) from public.plan_features
      where tier = 'free' or v_pro), '[]'::jsonb),
    'customer_limit', case when v_pro then null else v_settings.free_customer_limit end,
    'customer_count', v_count);
end;
$$;

revoke all on function public.current_plan() from public, anon;
grant execute on function public.current_plan() to authenticated, service_role;

-- ---------------------------------------------------------------------------
-- Trial on first access
-- ---------------------------------------------------------------------------

create function public.start_trial()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_days integer := (select trial_days from public.plan_settings);
begin
  if v_days > 0 then
    insert into public.entitlements (owner_id, source, status, expires_at)
    values (new.owner_id, 'trial', 'active', now() + make_interval(days => v_days))
    on conflict (owner_id, source) do nothing;
  end if;
  return new;
end;
$$;

revoke all on function public.start_trial() from public, anon, authenticated;

create trigger shops_start_trial
  after insert on public.shops
  for each row execute function public.start_trial();

-- ---------------------------------------------------------------------------
-- Free plan customer limit
-- ---------------------------------------------------------------------------

create function public.check_customer_limit()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_owner uuid := coalesce(new.owner_id, auth.uid());
  v_limit integer;
  v_count integer;
begin
  -- Only a customer that becomes active counts: a new one, or one brought back.
  if v_owner is null or new.deleted_at is not null
     or (tg_op = 'UPDATE' and old.deleted_at is null) then
    return new;
  end if;
  if public.has_feature(v_owner, 'unlimited_customers') then
    return new;
  end if;

  -- Two customers saved at the same moment must not both take the last place.
  perform pg_advisory_xact_lock(hashtextextended('customer_limit:' || v_owner::text, 0));

  v_limit := (select free_customer_limit from public.plan_settings);
  select count(*) into v_count from public.customers
  where owner_id = v_owner and deleted_at is null and id <> new.id;

  if v_count >= v_limit then
    raise exception 'The free plan keeps up to % customers.', v_limit
      using errcode = 'PT402', hint = 'plan_limit';
  end if;
  return new;
end;
$$;

revoke all on function public.check_customer_limit() from public, anon, authenticated;

create trigger customers_plan_limit
  before insert or update of deleted_at on public.customers
  for each row execute function public.check_customer_limit();

-- ---------------------------------------------------------------------------
-- Pix key and receipt settings on the shop
-- ---------------------------------------------------------------------------

alter table public.shops
  add column pix_key_type text check (pix_key_type in ('cpf', 'cnpj', 'phone', 'email', 'random')),
  add column pix_key text,
  add column pix_name text check (length(btrim(pix_name)) between 1 and 25),
  add column pix_city text check (length(btrim(pix_city)) between 1 and 15),
  add column receipt_message text check (length(btrim(receipt_message)) between 1 and 140),
  add column receipt_hide_brand boolean not null default false,
  -- The four Pix fields go together, and the key matches its type
  -- (formats from the Banco Central's Pix rules).
  add constraint shops_pix_complete check (
    (pix_key is null and pix_key_type is null and pix_name is null and pix_city is null)
    or (pix_key is not null and pix_key_type is not null and pix_name is not null and pix_city is not null)),
  add constraint shops_pix_key_format check (
    pix_key is null
    or (pix_key_type = 'cpf' and pix_key ~ '^[0-9]{11}$')
    or (pix_key_type = 'cnpj' and pix_key ~ '^[0-9]{14}$')
    or (pix_key_type = 'phone' and pix_key ~ '^\+55[0-9]{10,11}$')
    or (pix_key_type = 'email' and length(pix_key) <= 77 and pix_key ~ '^[^@\s]+@[^@\s]+\.[^@\s]+$')
    or (pix_key_type = 'random' and pix_key ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'));

-- Saving a receipt message or hiding the TAT mark needs receipt_custom. Only a
-- change is checked, so an account that lost Pro can still rename its shop.
create function public.check_receipt_settings()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if (new.receipt_message is not null or new.receipt_hide_brand)
     and (tg_op = 'INSERT'
          or new.receipt_message is distinct from old.receipt_message
          or new.receipt_hide_brand is distinct from old.receipt_hide_brand)
     and not public.has_feature(new.owner_id, 'receipt_custom') then
    raise exception 'A custom receipt is part of TAT Pro.'
      using errcode = 'PT402', hint = 'plan_feature';
  end if;
  return new;
end;
$$;

revoke all on function public.check_receipt_settings() from public, anon, authenticated;

create trigger shops_receipt_settings
  before insert or update of receipt_message, receipt_hide_brand on public.shops
  for each row execute function public.check_receipt_settings();

-- ---------------------------------------------------------------------------
-- Applying a RevenueCat event (called by the webhook Edge Function)
-- ---------------------------------------------------------------------------

-- Records one event and updates the account's row for that store. Returns
-- false when the event was already applied or the account no longer exists.
--   * The access end only moves forward (events can arrive out of order),
--     except a refund, which ends access at the event's time.
--   * The status follows the newest event.
create function public.apply_billing_event(
  p_event_id text,
  p_owner uuid,
  p_type text,
  p_event_at timestamptz,
  p_source text,
  p_status text,
  p_product_id text,
  p_expires_at timestamptz
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_inserted integer;
begin
  if not exists (select 1 from auth.users where id = p_owner) then
    return false;
  end if;

  insert into public.billing_events (event_id, owner_id, type, event_at)
  values (p_event_id, p_owner, p_type, p_event_at)
  on conflict (event_id) do nothing;
  get diagnostics v_inserted = row_count;
  if v_inserted = 0 then
    return false;
  end if;

  insert into public.entitlements as e
    (owner_id, source, status, product_id, starts_at, expires_at, last_event_at)
  values (p_owner, p_source, p_status, p_product_id, p_event_at,
          case when p_status = 'refunded' then p_event_at else p_expires_at end, p_event_at)
  on conflict (owner_id, source) do update set
    expires_at = case
      when excluded.status = 'refunded' then least(e.expires_at, excluded.expires_at)
      else greatest(e.expires_at, excluded.expires_at) end,
    status = case
      when e.last_event_at is null or excluded.last_event_at >= e.last_event_at then excluded.status
      else e.status end,
    product_id = case
      when e.last_event_at is null or excluded.last_event_at >= e.last_event_at
        then coalesce(excluded.product_id, e.product_id)
      else e.product_id end,
    last_event_at = greatest(e.last_event_at, excluded.last_event_at);

  return true;
end;
$$;

revoke all on function public.apply_billing_event(text, uuid, text, timestamptz, text, text, text, timestamptz)
  from public, anon, authenticated;
grant execute on function public.apply_billing_event(text, uuid, text, timestamptz, text, text, text, timestamptz)
  to service_role;

notify pgrst, 'reload schema';
