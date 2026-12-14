import type { Env } from "./index";

export type Track = { title: string; artist: string };
export type PlaylistSuggestion = { name: string | null; tracks: Track[]; source: "workers-ai" | "gemini" | null };

const TRACK_COUNT = 25;

function instructions(prompt: string, topArtists: string[]): string {
  const taste =
    topArtists.length > 0
      ? `The listener's most played artists are: ${topArtists.join(", ")}. Lean towards their taste but include discoveries.`
      : "";
  return [
    `Make a playlist of ${TRACK_COUNT} real, existing songs for this request: "${prompt}".`,
    taste,
    "Answer with JSON only, no prose: {\"name\": \"short playlist name\", \"tracks\": [{\"title\": \"song title\", \"artist\": \"main artist\"}]}.",
    "Use each song once. Do not invent songs.",
  ]
    .filter(Boolean)
    .join("\n");
}

/** Pulls {name, tracks} out of a model answer that may wrap the JSON in prose or code fences. */
export function parseSuggestion(answer: string): { name: string | null; tracks: Track[] } {
  const start = answer.indexOf("{");
  const end = answer.lastIndexOf("}");
  if (start < 0 || end <= start) return { name: null, tracks: [] };
  let parsed: unknown;
  try {
    parsed = JSON.parse(answer.slice(start, end + 1));
  } catch {
    return { name: null, tracks: [] };
  }
  const value = parsed as { name?: unknown; tracks?: unknown };
  const seen = new Set<string>();
  const tracks: Track[] = [];
  for (const item of Array.isArray(value.tracks) ? value.tracks : []) {
    const t = item as { title?: unknown; artist?: unknown };
    if (typeof t.title !== "string" || typeof t.artist !== "string") continue;
    const title = t.title.trim().slice(0, 200);
    const artist = t.artist.trim().slice(0, 200);
    const key = `${title.toLowerCase()}|${artist.toLowerCase()}`;
    if (!title || !artist || seen.has(key)) continue;
    seen.add(key);
    tracks.push({ title, artist });
    if (tracks.length === TRACK_COUNT) break;
  }
  const name = typeof value.name === "string" && value.name.trim() ? value.name.trim().slice(0, 80) : null;
  return { name, tracks };
}

async function workersAi(env: Env, request: string): Promise<string | null> {
  try {
    const result = (await env.AI.run(env.AI_MODEL as keyof AiModels, {
      messages: [
        { role: "system", content: "You are a music curator who only answers with JSON." },
        { role: "user", content: request },
      ],
      max_tokens: 1500,
    } as never)) as { response?: unknown; choices?: { message?: { content?: unknown } }[] };
    // Newer models return the JSON already parsed, or an OpenAI-style choices list.
    const answer = result?.response ?? result?.choices?.[0]?.message?.content;
    if (typeof answer === "string") return answer;
    if (answer && typeof answer === "object") return JSON.stringify(answer);
    console.warn("workers ai returned no text", JSON.stringify(result).slice(0, 300));
    return null;
  } catch (e) {
    console.warn("workers ai failed", String(e));
    return null;
  }
}

async function gemini(env: Env, request: string): Promise<string | null> {
  if (!env.GEMINI_API_KEY) return null;
  try {
    const response = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(env.GEMINI_MODEL)}:generateContent`,
      {
        method: "POST",
        headers: { "content-type": "application/json", "x-goog-api-key": env.GEMINI_API_KEY },
        body: JSON.stringify({
          contents: [{ role: "user", parts: [{ text: request }] }],
          generationConfig: { responseMimeType: "application/json" },
        }),
      },
    );
    if (!response.ok) {
      console.warn("gemini failed", response.status);
      return null;
    }
    const data = (await response.json()) as { candidates?: { content?: { parts?: { text?: string }[] } }[] };
    return data.candidates?.[0]?.content?.parts?.map((p) => p.text ?? "").join("") || null;
  } catch (e) {
    console.warn("gemini failed", String(e));
    return null;
  }
}

/** Asks Workers AI first and Gemini (when a key is set) if that fails or returns nothing usable. */
export async function suggestPlaylist(env: Env, prompt: string, topArtists: string[]): Promise<PlaylistSuggestion> {
  const request = instructions(prompt, topArtists);
  const workersAnswer = (await workersAi(env, request)) ?? "";
  const fromWorkers = parseSuggestion(workersAnswer);
  if (fromWorkers.tracks.length > 0) return { ...fromWorkers, source: "workers-ai" };
  console.warn("workers ai answer had no tracks", workersAnswer.length, workersAnswer.slice(0, 200), workersAnswer.slice(-200));
  const fromGemini = parseSuggestion((await gemini(env, request)) ?? "");
  if (fromGemini.tracks.length > 0) return { ...fromGemini, source: "gemini" };
  return { name: null, tracks: [], source: null };
}
