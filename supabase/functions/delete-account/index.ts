// account deletion (Play policy): caller's photos, then the auth user -> summit_records go by ON DELETE CASCADE
// deployed with verify_jwt off like geocode, caller checked below
import { createClient } from "npm:@supabase/supabase-js@2.45.4";

const BUCKET = "summit-photos";
// storage list / remove page size
const PAGE = 1000;

const db = createClient(
  Deno.env.get("SUPABASE_URL")!,
  Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
);

Deno.serve(async (req) => {
  if (req.method !== "POST") return json({ error: "method not allowed" }, 405);
  const token = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "") ?? "";
  const { data: auth } = token ? await db.auth.getUser(token) : { data: { user: null } };
  if (!auth.user) return json({ error: "sign in required" }, 401);
  const userId = auth.user.id;

  // photos first: user only goes once they're gone, so a failed run can be retried
  const removed = await removePhotos(userId);
  if (removed === null) return json({ error: "photo cleanup failed" }, 500);

  const { error } = await db.auth.admin.deleteUser(userId);
  if (error) {
    console.error("delete user failed", error.message);
    return json({ error: "delete failed" }, 500);
  }
  console.log(`account deleted, photos=${removed}`);
  return json({ deleted: true, photos: removed });
});

// null = storage error
async function removePhotos(userId: string): Promise<number | null> {
  let total = 0;
  // removing shrinks the folder -> always read the first page again
  while (true) {
    const { data, error } = await db.storage.from(BUCKET).list(userId, { limit: PAGE });
    if (error) {
      console.error("photo list failed", error.message);
      return null;
    }
    const paths = (data ?? []).filter((f) => f.id).map((f) => `${userId}/${f.name}`);
    if (paths.length === 0) return total;
    const { error: removeError } = await db.storage.from(BUCKET).remove(paths);
    if (removeError) {
      console.error("photo remove failed", removeError.message);
      return null;
    }
    total += paths.length;
  }
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}
