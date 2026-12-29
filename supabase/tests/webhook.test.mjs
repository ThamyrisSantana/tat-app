// Checks the revenuecat-webhook Edge Function against the real database
// function: the shared secret, which events change the plan, repeated and late
// events, the grace period, refunds, and what makes RevenueCat try again.
import { PGlite } from '@electric-sql/pglite';
import { handle, serverKeyFrom } from '../functions/revenuecat-webhook/index.ts';
import { A, B, MIGRATIONS, SUPABASE, as, finish, ok, rows } from './helpers.mjs';

const db = new PGlite();
await db.exec(SUPABASE);
for (const migration of MIGRATIONS) await db.exec(migration);
await db.exec(`insert into auth.users (id) values ('${A}'), ('${B}')`);
await db.exec(`update plan_settings set pro_enabled = true`);
console.log = ((log) => (...args) => { if (!String(args[0]).startsWith('Ignored')) log(...args); })(console.log);
console.error = () => {};

const SECRET = 'Bearer um-segredo-de-teste';
let serverDown = false;
let lastRequest = null;

/** Stands in for PostgREST: runs the function with the named arguments, as the service role. */
async function rpc(url, { headers, body }) {
  lastRequest = { url, headers };
  if (serverDown) return new Response('{}', { status: 503 });
  const args = JSON.parse(body);
  const names = Object.keys(args);
  await as(db, 'service_role');
  try {
    const sql = `select apply_billing_event(${names.map((name, i) => `${name} => $${i + 1}`).join(', ')}) ok`;
    return Response.json((await rows(db, sql, Object.values(args)))[0].ok);
  } catch (e) {
    return Response.json({ message: e.message }, { status: 400 });
  }
}
const env = { webhookSecret: SECRET, supabaseUrl: 'https://x.supabase.co', serverKey: 'sb_secret_teste', fetch: rpc };

const DAY = 86_400_000;
const now = Date.now();
let nextId = 1;
const event = (type, extra = {}) => ({
  id: `evt-${nextId++}`, type, app_user_id: A, store: 'PLAY_STORE', environment: 'PRODUCTION',
  product_id: 'tat_pro:mensal', event_timestamp_ms: now, expiration_at_ms: now + 30 * DAY, ...extra,
});
async function send(body, { auth = SECRET, method = 'POST', with: over = {} } = {}) {
  const request = new Request('https://x/functions/v1/revenuecat-webhook', {
    method, headers: auth ? { Authorization: auth } : {},
    body: method === 'POST' ? (typeof body === 'string' ? body : JSON.stringify({ api_version: '1.0', event: body })) : undefined,
  });
  const response = await handle(request, { ...env, ...over });
  return { status: response.status, result: (await response.json()).result };
}
const admin = async (sql) => { await db.exec('reset role'); return rows(db, sql); };
const row = async (owner = A) => (await admin(
  `select status, product_id, source, extract(epoch from expires_at) * 1000 as expires from entitlements where owner_id = '${owner}'`))[0];
const isPro = async (owner = A) => (await admin(`select has_pro('${owner}') pro`))[0].pro;
const near = (value, expected) => Math.abs(Number(value) - expected) < 1000;
const reset = () => admin('delete from entitlements; ').then(() => admin('delete from billing_events'));

// ---- Who may call -----------------------------------------------------------------
{
  const purchase = event('INITIAL_PURCHASE');
  ok((await send(purchase, { auth: 'Bearer outro' })).status === 401, 'a wrong secret is refused');
  ok((await send(purchase, { auth: null })).status === 401, 'no secret is refused');
  ok((await send(purchase, { auth: null, with: { webhookSecret: '' } })).status === 500, 'an unset secret never lets a call in');
  ok((await send(null, { method: 'GET' })).status === 405, 'only POST');
  ok((await send('{')).status === 400 && (await send(undefined)).status === 400, 'a body without an event is refused');
  ok(!(await isPro()), 'none of them made the account Pro');
}

// ---- A subscription's life ----------------------------------------------------------
{
  const purchase = event('INITIAL_PURCHASE');
  ok((await send(purchase)).result === 'applied' && await isPro(), 'a purchase makes the account Pro');
  ok(lastRequest.headers.apikey === 'sb_secret_teste' && !lastRequest.headers.Authorization, 'a secret key goes only as apikey');
  ok(!(await isPro(B)), 'the other account stays free');
  const again = await send(purchase);
  ok(again.status === 200 && again.result === 'nothing_to_apply', 'the same event sent twice is applied once');

  await send(event('RENEWAL', { event_timestamp_ms: now + 10, expiration_at_ms: now + 60 * DAY }));
  ok(near((await row()).expires, now + 60 * DAY), 'a renewal moves the end forward');
  await send(event('RENEWAL', { event_timestamp_ms: now - DAY, expiration_at_ms: now + 5 * DAY }));
  ok(near((await row()).expires, now + 60 * DAY), 'a late event does not move it back');

  await send(event('CANCELLATION', { event_timestamp_ms: now + 20, cancel_reason: 'UNSUBSCRIBE', expiration_at_ms: now + 60 * DAY }));
  ok((await row()).status === 'canceled' && await isPro(), 'canceling keeps Pro until the end of the paid period');
  await send(event('UNCANCELLATION', { event_timestamp_ms: now + 30, expiration_at_ms: now + 60 * DAY }));
  ok((await row()).status === 'active', 'and can be taken back');
}

// ---- Card refused, expired, refunded ----------------------------------------------------
{
  await reset();
  await send(event('INITIAL_PURCHASE', { event_timestamp_ms: now - 30 * DAY, expiration_at_ms: now - 1000 }));
  ok(!(await isPro()), 'a period that ended gives no access');
  await send(event('BILLING_ISSUE', { expiration_at_ms: now - 1000, grace_period_expiration_at_ms: now + 7 * DAY }));
  ok((await row()).status === 'billing_issue' && await isPro(), 'a refused card keeps Pro during the grace period');
  await send(event('CANCELLATION', { event_timestamp_ms: now + 5, cancel_reason: 'BILLING_ERROR', expiration_at_ms: now - 1000 }));
  ok((await row()).status === 'billing_issue' && await isPro(), 'the cancellation that comes with it changes nothing');

  await reset();
  await send(event('INITIAL_PURCHASE', { event_timestamp_ms: now - 3 * DAY, expiration_at_ms: now - DAY }));
  await send(event('EXPIRATION', { event_timestamp_ms: now - 1000, expiration_at_ms: now + 9 * DAY, expiration_reason: 'UNSUBSCRIBE' }));
  ok((await row()).status === 'expired' && !(await isPro()), 'an expired subscription ends, whatever date it carries');

  await reset();
  await send(event('INITIAL_PURCHASE', { event_timestamp_ms: now - DAY }));
  await send(event('CANCELLATION', { cancel_reason: 'CUSTOMER_SUPPORT' }));
  ok((await row()).status === 'refunded' && !(await isPro()), 'a refund ends Pro at once');
  await send(event('INITIAL_PURCHASE', { event_timestamp_ms: now + 50, product_id: 'tat_pro:anual', expiration_at_ms: now + 365 * DAY }));
  ok((await row()).product_id === 'tat_pro:anual' && await isPro(), 'and subscribing again brings it back');
}

// ---- What is ignored --------------------------------------------------------------------
{
  await reset();
  const ignored = {
    'the dashboard test event': event('TEST'),
    'a change of plan announced for later': event('PRODUCT_CHANGE'),
    'a pause announced for later': event('SUBSCRIPTION_PAUSED'),
    'a purchase without a TAT account': event('INITIAL_PURCHASE', { app_user_id: '$RCAnonymousID:abc' }),
    'another store': event('INITIAL_PURCHASE', { store: 'TEST_STORE' }),
    "Apple's sandbox": event('INITIAL_PURCHASE', { store: 'APP_STORE', environment: 'SANDBOX' }),
    'an event without an end date': event('INITIAL_PURCHASE', { expiration_at_ms: null }),
  };
  for (const [label, body] of Object.entries(ignored)) {
    const { status, result } = await send(body);
    ok(status === 200 && result === 'ignored', `ignored, with a 200: ${label}`);
  }
  ok((await row()) === undefined, 'none of them recorded a plan');
  const deleted = await send(event('RENEWAL', { app_user_id: '00000000-0000-0000-0000-0000000000ff' }));
  ok(deleted.status === 200 && deleted.result === 'nothing_to_apply', 'a deleted account is not an error');
  await send(event('INITIAL_PURCHASE', { app_user_id: '$RCAnonymousID:abc', aliases: ['$RCAnonymousID:abc', A.toUpperCase()] }));
  ok(await isPro(), 'an alias finds the account');
  await send(event('INITIAL_PURCHASE', { app_user_id: B, environment: 'SANDBOX' }));
  ok(await isPro(B), "Google's license testers get Pro");
}

// ---- When to try again --------------------------------------------------------------------
{
  await reset();
  serverDown = true;
  const purchase = event('INITIAL_PURCHASE');
  ok((await send(purchase)).status === 500, 'the database being down asks RevenueCat to try again');
  serverDown = false;
  ok((await send(purchase)).result === 'applied', 'and the new try is applied');
}

ok(serverKeyFrom((n) => ({ SUPABASE_SECRET_KEYS: '{"default":"sb_secret_1"}', SUPABASE_SERVICE_ROLE_KEY: 'eyJ' })[n]) === 'sb_secret_1'
  && serverKeyFrom((n) => ({ SUPABASE_SERVICE_ROLE_KEY: 'eyJ' })[n]) === 'eyJ', 'uses the secret key, or the older service_role key');
await send(event('RENEWAL'), { with: { serverKey: 'eyJ' } });
ok(lastRequest.headers.Authorization === 'Bearer eyJ', 'the older key also goes as the bearer');

finish();
