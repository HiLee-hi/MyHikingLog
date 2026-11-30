// step 5: mountain address -> coords via Naver Geocoding, cached in mountain_coords
// secrets: NAVER_MAP_CLIENT_ID, NAVER_MAP_CLIENT_SECRET (Edge Functions > Secrets)
// deployed with verify_jwt off (publishable keys aren't JWTs), signed-in users checked below
import { createClient } from "npm:@supabase/supabase-js@2.45.4";

const NAVER_GEOCODE = "https://maps.apigw.ntruss.com/map-geocode/v2/geocode";
const MAX_ITEMS = 50;
const MAX_ADDRESS = 120;
const CONCURRENCY = 5;

type Item = { id: string; address: string };
type Point = { lat: number; lng: number };
// ok false = network / quota error -> don't cache
type Lookup = { ok: boolean; point: Point | null };

const db = createClient(
  Deno.env.get("SUPABASE_URL")!,
  Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
);

Deno.serve(async (req) => {
  if (req.method !== "POST") return json({ error: "method not allowed" }, 405);
  // signed-in users only, keeps the Naver quota off anonymous callers
  const token = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "") ?? "";
  const { data: auth } = token ? await db.auth.getUser(token) : { data: { user: null } };
  if (!auth.user) return json({ error: "sign in required" }, 401);
  const items = parse(await req.json().catch(() => null));
  if (!items) return json({ error: "bad request" }, 400);

  const { data: cached, error } = await db
    .from("mountain_coords")
    .select("mountain_id, address, latitude, longitude")
    .in("mountain_id", items.map((i) => i.id));
  if (error) console.error("cache read failed", error.message);
  const byId = new Map((cached ?? []).map((r) => [r.mountain_id, r]));

  const results: { id: string; lat: number | null; lng: number | null }[] = [];
  const todo: Item[] = [];
  for (const item of items) {
    const hit = byId.get(item.id);
    if (hit && hit.address === item.address) {
      results.push({ id: item.id, lat: hit.latitude, lng: hit.longitude });
    } else {
      todo.push(item);
    }
  }

  const looked = await mapLimit(todo, CONCURRENCY, (i) => lookup(i.address));
  const rows = [];
  for (const [i, item] of todo.entries()) {
    const { ok, point } = looked[i];
    // failed lookups are left out -> app retries later
    if (!ok) continue;
    results.push({ id: item.id, lat: point?.lat ?? null, lng: point?.lng ?? null });
    rows.push({
      mountain_id: item.id,
      address: item.address,
      latitude: point?.lat ?? null,
      longitude: point?.lng ?? null,
      updated_at: new Date().toISOString(),
    });
  }
  if (rows.length) {
    const { error: saveError } = await db.from("mountain_coords").upsert(rows);
    if (saveError) console.error("cache write failed", saveError.message);
  }
  console.log(`items=${items.length} cached=${items.length - todo.length} looked=${todo.length} saved=${rows.length}`);
  return json({ results });
});

function parse(body: unknown): Item[] | null {
  const list = (body as { mountains?: unknown })?.mountains;
  if (!Array.isArray(list) || list.length === 0 || list.length > MAX_ITEMS) return null;
  const items: Item[] = [];
  for (const raw of list) {
    const id = (raw as Item)?.id;
    const address = (raw as Item)?.address;
    if (typeof id !== "string" || id.length === 0 || id.length > 64) return null;
    if (typeof address !== "string" || address.trim().length === 0 || address.length > MAX_ADDRESS) return null;
    items.push({ id, address: address.trim() });
  }
  return items;
}

// "강원도 홍천군 두촌면ㆍ화촌면, 춘천시 ..." -> "강원도 홍천군 두촌면"
// no hit -> drop the last word, up to 2 times (리 / 산 번지 often unknown)
async function lookup(address: string): Promise<Lookup> {
  let words = address.split(",")[0].split(/\s+/).map((w) => w.split("ㆍ")[0]).filter(Boolean);
  for (let attempt = 0; attempt < 3 && words.length >= 2; attempt++) {
    const res = await geocode(words.join(" "));
    if (!res.ok || res.point) return res;
    words = words.slice(0, -1);
  }
  return { ok: true, point: null };
}

async function geocode(query: string): Promise<Lookup> {
  try {
    const res = await fetch(`${NAVER_GEOCODE}?query=${encodeURIComponent(query)}`, {
      headers: {
        "x-ncp-apigw-api-key-id": Deno.env.get("NAVER_MAP_CLIENT_ID")!,
        "x-ncp-apigw-api-key": Deno.env.get("NAVER_MAP_CLIENT_SECRET")!,
        "Accept": "application/json",
      },
    });
    if (!res.ok) {
      console.error(`naver ${res.status}`, await res.text());
      return { ok: false, point: null };
    }
    const body = await res.json();
    const first = body?.addresses?.[0];
    if (!first) return { ok: true, point: null };
    return { ok: true, point: { lat: Number(first.y), lng: Number(first.x) } };
  } catch (e) {
    console.error("naver fetch failed", String(e));
    return { ok: false, point: null };
  }
}

async function mapLimit<T, R>(list: T[], limit: number, fn: (t: T) => Promise<R>): Promise<R[]> {
  const out = new Array<R>(list.length);
  let next = 0;
  const workers = Array.from({ length: Math.min(limit, list.length) }, async () => {
    while (next < list.length) {
      const i = next++;
      out[i] = await fn(list[i]);
    }
  });
  await Promise.all(workers);
  return out;
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}
