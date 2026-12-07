-- Write rate limits per seller.
--
-- A seller records a few dozen customers, sales and payments a day. A stolen
-- session, a bug that loops or a script with a seller's token could record
-- thousands a minute and fill the database (and its bill). From here on every
-- new customer, product, sale or payment counts against two windows per
-- seller:
--
--   * minute: at most 120 in 60 seconds (a burst, such as the phone sending a
--     day of offline sales at once, still fits);
--   * day:    at most 2000 in 24 hours.
--
-- Past a limit the write is refused with SQLSTATE PT429, which PostgREST turns
-- into HTTP 429 "Too Many Requests", and hint 'rate_limited'. The app's offline
-- queue already treats 429 as "try again later", so nothing queued is lost.
--
-- The counters live in public.rate_limits and the limits in
-- public.rate_limit_settings. Sellers can read or change neither (RLS on, no
-- policies, no grants): only the trigger below, which runs as the function
-- owner, and the service role touch them. The owner can raise a limit in the
-- SQL Editor without a new migration:
--   update public.rate_limit_settings set max_hits = 200 where bucket = 'minute';
--
-- A repeated offline call (same p_id, migration 10) returns before inserting,
-- so it does not count. Reads are not limited here; see docs/security.md.

-- ---------------------------------------------------------------------------
-- Limits and counters
-- ---------------------------------------------------------------------------

create table public.rate_limit_settings (
  bucket text primary key,
  window_seconds integer not null check (window_seconds > 0),
  max_hits integer not null check (max_hits > 0)
);

insert into public.rate_limit_settings (bucket, window_seconds, max_hits) values
  ('minute', 60, 120),
  ('day', 86400, 2000);

create table public.rate_limits (
  owner_id uuid not null references auth.users (id) on delete cascade,
  bucket text not null references public.rate_limit_settings (bucket) on delete cascade,
  window_start timestamptz not null,
  hits integer not null,
  primary key (owner_id, bucket)
);

alter table public.rate_limit_settings enable row level security;
alter table public.rate_limits enable row level security;
revoke all on public.rate_limit_settings, public.rate_limits from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- The check
-- ---------------------------------------------------------------------------

-- Counts one write for the row's seller in every window and refuses it when a
-- window is full. A window starts with the first write after the last one
-- ended (fixed window). A refused write rolls back with its transaction, so it
-- does not count.
create function public.count_seller_write()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_owner uuid := coalesce(new.owner_id, auth.uid());
  v_setting record;
  v_hits integer;
begin
  if v_owner is null then
    return new;
  end if;

  for v_setting in select bucket, window_seconds, max_hits from public.rate_limit_settings order by bucket loop
    insert into public.rate_limits as r (owner_id, bucket, window_start, hits)
    values (v_owner, v_setting.bucket, now(), 1)
    on conflict (owner_id, bucket) do update
      set window_start = case
            when r.window_start <= now() - make_interval(secs => v_setting.window_seconds) then now()
            else r.window_start end,
          hits = case
            when r.window_start <= now() - make_interval(secs => v_setting.window_seconds) then 1
            else r.hits + 1 end
    returning hits into v_hits;

    if v_hits > v_setting.max_hits then
      raise exception 'Too many changes in a short time. Try again later.'
        using errcode = 'PT429', hint = 'rate_limited',
              detail = format('limit %s per %s seconds', v_setting.max_hits, v_setting.window_seconds);
    end if;
  end loop;

  return new;
end;
$$;

-- Only the triggers call it.
revoke all on function public.count_seller_write() from public, anon, authenticated;

create trigger customers_count_write
  before insert on public.customers
  for each row execute function public.count_seller_write();

create trigger products_count_write
  before insert on public.products
  for each row execute function public.count_seller_write();

create trigger purchases_count_write
  before insert on public.purchases
  for each row execute function public.count_seller_write();

create trigger payments_count_write
  before insert on public.payments
  for each row execute function public.count_seller_write();

notify pgrst, 'reload schema';
