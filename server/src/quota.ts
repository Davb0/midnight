// Counts public AI playlist requests so anyone with the app can make them without a friends group,
// while a daily cap per device and in total keeps the Workers AI free allowance from running out.

import type { Env } from "./index";
import { suggestPlaylist } from "./ai";
import { json, error, readJson, text } from "./http";

const DEVICE_ID = /^[A-Za-z0-9_-]{16,64}$/;

export class AiQuota implements DurableObject {
  private sql: SqlStorage;

  constructor(
    private state: DurableObjectState,
    private env: Env,
  ) {
    this.sql = state.storage.sql;
    this.sql.exec("CREATE TABLE IF NOT EXISTS usage (device TEXT NOT NULL, day TEXT NOT NULL, count INTEGER NOT NULL, PRIMARY KEY (device, day))");
  }

  async fetch(request: Request): Promise<Response> {
    const body = await readJson(request);
    if (body instanceof Response) return body;
    const prompt = text(body.prompt, 300);
    if (!prompt) return error(400, "prompt_required");
    const device = typeof body.device === "string" ? body.device : "";
    if (!DEVICE_ID.test(device)) return error(400, "bad_device");
    const topArtists = Array.isArray(body.topArtists)
      ? body.topArtists.map((a) => text(a, 60)).filter((a): a is string => a !== null).slice(0, 20)
      : [];

    const day = new Date().toISOString().slice(0, 10);
    const perDevice = Number(this.env.AI_DAILY_LIMIT) || 10;
    const total = Number(this.env.AI_TOTAL_DAILY_LIMIT) || 60;
    const count = (who: string) =>
      Number(this.sql.exec("SELECT count FROM usage WHERE device = ? AND day = ?", who, day).toArray()[0]?.count ?? 0);
    const used = count(device);
    if (used >= perDevice || count("*") >= total) return error(429, "daily_limit");

    // Reserve before the slow model call so parallel requests cannot overshoot the caps.
    const bump = (who: string, by: number) =>
      this.sql.exec(
        "INSERT INTO usage (device, day, count) VALUES (?, ?, ?) ON CONFLICT (device, day) DO UPDATE SET count = count + ?",
        who,
        day,
        by,
        by,
      );
    bump(device, 1);
    bump("*", 1);
    this.sql.exec("DELETE FROM usage WHERE day < ?", day);

    const result = await suggestPlaylist(this.env, prompt, topArtists);
    if (result.tracks.length === 0) {
      bump(device, -1);
      bump("*", -1);
      return error(502, "ai_unavailable");
    }
    return json({ ...result, remainingToday: perDevice - used - 1 });
  }
}
