const MAX_BODY_BYTES = 16 * 1024;

export function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });
}

export function error(status: number, code: string): Response {
  return json({ error: code }, status);
}

/** Parses a small JSON object body, or returns the error response to send. */
export async function readJson(request: Request): Promise<Record<string, unknown> | Response> {
  const text = await request.text();
  if (text.length > MAX_BODY_BYTES) return error(413, "too_large");
  if (text.length === 0) return {};
  try {
    const value: unknown = JSON.parse(text);
    if (value === null || typeof value !== "object" || Array.isArray(value)) return error(400, "bad_json");
    return value as Record<string, unknown>;
  } catch {
    return error(400, "bad_json");
  }
}

/** A trimmed string of at most [max] characters, or null when absent, empty or not a string. */
export function text(value: unknown, max: number): string | null {
  if (typeof value !== "string") return null;
  const trimmed = value.trim();
  if (trimmed.length === 0) return null;
  return trimmed.length > max ? trimmed.slice(0, max) : trimmed;
}
