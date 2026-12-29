// Receives RevenueCat's webhook and records it through apply_billing_event
// (migration 20261211000000), which is what makes an account Pro. ADR 0025.
//
// RevenueCat retries an event until it gets a 200, with the same event id, and
// may send events late or out of order; the SQL function applies each id once
// and copes with the order. So: answer 200 for what was applied or does not
// matter here, and 500 only when a retry can help.
//
// One file without imports, so it can be deployed from the Supabase dashboard
// (docs/SETUP.md) and tested on Node (supabase/tests/webhook.test.mjs).
//
// Secrets (Edge Functions > Secrets):
//   REVENUECAT_WEBHOOK_SECRET   the exact Authorization header set in RevenueCat
// SUPABASE_URL and the server key are put there by Supabase itself.

/** What the function needs from outside, so a test can replace it. */
export interface Env {
  webhookSecret: string;
  supabaseUrl: string;
  /** A secret key (sb_secret_...) or the older service_role JWT. */
  serverKey: string;
  fetch: typeof fetch;
}

export interface BillingUpdate {
  p_event_id: string;
  p_owner: string;
  p_type: string;
  p_event_at: string;
  p_source: 'play' | 'app_store';
  p_status: 'active' | 'billing_issue' | 'canceled' | 'expired' | 'refunded';
  p_product_id: string | null;
  p_expires_at: string;
}

const SOURCES: Record<string, BillingUpdate['p_source']> = { PLAY_STORE: 'play', APP_STORE: 'app_store' };

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** The plan status an event leads to, or null for an event that changes nothing. */
function statusOf(event: Record<string, unknown>): BillingUpdate['p_status'] | null {
  switch (event.type) {
    case 'INITIAL_PURCHASE':
    case 'RENEWAL':
    case 'UNCANCELLATION':
    case 'SUBSCRIPTION_EXTENDED':
    case 'REFUND_REVERSED':
      return 'active';
    case 'BILLING_ISSUE':
      return 'billing_issue';
    case 'CANCELLATION':
      if (event.cancel_reason === 'CUSTOMER_SUPPORT') return 'refunded';
      return event.cancel_reason === 'BILLING_ERROR' ? 'billing_issue' : 'canceled';
    case 'EXPIRATION':
      return 'expired';
    // PRODUCT_CHANGE and SUBSCRIPTION_PAUSED only announce something for later, which
    // brings its own RENEWAL or EXPIRATION. TRANSFER does not happen: the RevenueCat
    // project keeps a purchase with the account that made it (docs/SETUP.md).
    default:
      return null;
  }
}

/** The TAT account: the app signs in to RevenueCat with the account's id, never a name or e-mail. */
function accountOf(event: Record<string, unknown>): string | null {
  const aliases = Array.isArray(event.aliases) ? event.aliases : [];
  const ids = [event.app_user_id, event.original_app_user_id, ...aliases];
  return ids.find((id): id is string => typeof id === 'string' && UUID.test(id)) ?? null;
}

const isTime = (value: unknown): value is number => typeof value === 'number' && Number.isFinite(value);

/** Turns a RevenueCat event into the arguments of apply_billing_event; null when there is nothing to record. */
export function toBillingUpdate(event: Record<string, unknown>): BillingUpdate | null {
  const status = statusOf(event);
  const owner = accountOf(event);
  const source = SOURCES[String(event.store)];
  if (!status || !owner || !source) return null;
  if (typeof event.id !== 'string' || !isTime(event.event_timestamp_ms) || !isTime(event.expiration_at_ms)) return null;
  // Apple's sandbox is open to anyone with a sandbox account; Google's only to the license testers.
  if (source === 'app_store' && event.environment !== 'PRODUCTION') return null;

  let expires = event.expiration_at_ms;
  // While the card is being retried, the store keeps the access on for the grace period.
  if (status === 'billing_issue' && isTime(event.grace_period_expiration_at_ms)) {
    expires = Math.max(expires, event.grace_period_expiration_at_ms);
  }
  // Over is over, whatever date the period had.
  if (status === 'expired') expires = Math.min(expires, event.event_timestamp_ms);

  return {
    p_event_id: event.id,
    p_owner: owner.toLowerCase(),
    p_type: String(event.type),
    p_event_at: new Date(event.event_timestamp_ms).toISOString(),
    p_source: source,
    p_status: status,
    p_product_id: typeof event.product_id === 'string' ? event.product_id : null,
    p_expires_at: new Date(expires).toISOString(),
  };
}

/** Compares digests, so the time it takes says nothing about how much of the secret was right. */
async function sameSecret(given: string, expected: string): Promise<boolean> {
  const digest = async (text: string) => new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text)));
  const [a, b] = await Promise.all([digest(given), digest(expected)]);
  let difference = 0;
  for (let i = 0; i < a.length; i++) difference |= a[i] ^ b[i];
  return difference === 0;
}

const answer = (status: number, result: string) => Response.json({ result }, { status });

export async function handle(request: Request, env: Env): Promise<Response> {
  if (request.method !== 'POST') return answer(405, 'method_not_allowed');
  if (!env.webhookSecret || !env.serverKey) {
    console.error('REVENUECAT_WEBHOOK_SECRET or the server key is missing');
    return answer(500, 'not_configured');
  }
  if (!(await sameSecret(request.headers.get('Authorization') ?? '', env.webhookSecret))) return answer(401, 'unauthorized');

  let event: unknown;
  try {
    event = (await request.json())?.event;
  } catch {
    return answer(400, 'not_json');
  }
  if (typeof event !== 'object' || event === null) return answer(400, 'no_event');

  const update = toBillingUpdate(event as Record<string, unknown>);
  // Logs carry the event's id and type only: no account, no amounts.
  const { id, type } = event as Record<string, unknown>;
  if (!update) {
    console.log(`Ignored ${type} ${id}`);
    return answer(200, 'ignored');
  }

  const headers: Record<string, string> = { apikey: env.serverKey, 'Content-Type': 'application/json' };
  // The older service_role key is a JWT and also goes as the bearer; a secret key must not.
  if (!env.serverKey.startsWith('sb_')) headers.Authorization = `Bearer ${env.serverKey}`;
  const response = await env.fetch(`${env.supabaseUrl}/rest/v1/rpc/apply_billing_event`, {
    method: 'POST',
    headers,
    body: JSON.stringify(update),
  });
  if (!response.ok) {
    console.error(`apply_billing_event answered ${response.status} for ${type} ${id}`);
    return answer(500, 'not_applied');
  }
  // False: already applied, or the account was deleted. Neither gets better with a retry.
  return answer(200, (await response.json()) === true ? 'applied' : 'nothing_to_apply');
}

/** Supabase gives the secret keys as JSON by name; older projects only have the service_role key. */
export function serverKeyFrom(get: (name: string) => string | undefined): string {
  try {
    const keys = JSON.parse(get('SUPABASE_SECRET_KEYS') ?? '{}');
    if (typeof keys.default === 'string') return keys.default;
  } catch {
    // Not JSON: use the older key.
  }
  return get('SUPABASE_SERVICE_ROLE_KEY') ?? '';
}

// deno-lint-ignore no-explicit-any
const deno = (globalThis as any).Deno;
if (deno) {
  const get = (name: string): string | undefined => deno.env.get(name);
  deno.serve((request: Request) =>
    handle(request, {
      webhookSecret: get('REVENUECAT_WEBHOOK_SECRET') ?? '',
      supabaseUrl: get('SUPABASE_URL') ?? '',
      serverKey: serverKeyFrom(get),
      fetch,
    })
  );
}
