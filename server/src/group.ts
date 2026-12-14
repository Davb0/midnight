import { DurableObject } from "cloudflare:workers";
import type { Env } from "./index";
import { json, error, readJson, text } from "./http";
import { suggestPlaylist } from "./ai";

const MAX_MEMBERS = 20;
const MAX_TAKES_LISTED = 50;
const MAX_CRATE_ALBUMS = 6;
const MAX_BADGES = 12;
const MAX_TAGS = 6;
const LIVE_WINDOW_MS = 10 * 60 * 1000;
const VOTES = new Set(["agree", "disagree"]);

type Member = { id: string; name: string };

function randomToken(bytes: number): string {
  const data = crypto.getRandomValues(new Uint8Array(bytes));
  return btoa(String.fromCharCode(...data)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

async function sha256(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

/** Constant-time comparison of two hex digests of equal length. */
function sameDigest(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

function bearer(request: Request): string | null {
  const header = request.headers.get("authorization") ?? "";
  if (header.toLowerCase().startsWith("bearer ")) return header.slice(7).trim();
  // WebSocket clients that cannot set headers pass the token as a query parameter.
  return new URL(request.url).searchParams.get("token");
}

function song(value: unknown): Record<string, string> | null {
  if (value === null || typeof value !== "object") return null;
  const v = value as Record<string, unknown>;
  const title = text(v.title, 200);
  const artist = text(v.artist, 200);
  if (!title || !artist) return null;
  const out: Record<string, string> = { title, artist };
  for (const key of ["songId", "albumId", "thumbnail", "album"]) {
    const field = text(v[key], 400);
    if (field) out[key] = field;
  }
  return out;
}

export class Group extends DurableObject<Env> {
  private sql: SqlStorage;

  constructor(ctx: DurableObjectState, env: Env) {
    super(ctx, env);
    this.sql = ctx.storage.sql;
    this.sql.exec(`
      CREATE TABLE IF NOT EXISTS meta (k TEXT PRIMARY KEY, v TEXT NOT NULL);
      CREATE TABLE IF NOT EXISTS members (
        id TEXT PRIMARY KEY, name TEXT NOT NULL, token_hash TEXT NOT NULL, joined_at INTEGER NOT NULL,
        crate TEXT, presence TEXT, presence_at INTEGER
      );
      CREATE TABLE IF NOT EXISTS takes (
        id TEXT PRIMARY KEY, member_id TEXT NOT NULL, song TEXT NOT NULL, rating INTEGER NOT NULL,
        tags TEXT NOT NULL, body TEXT, created_at INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS votes (
        take_id TEXT NOT NULL, member_id TEXT NOT NULL, vote TEXT NOT NULL, PRIMARY KEY (take_id, member_id)
      );
      CREATE TABLE IF NOT EXISTS ai_usage (
        member_id TEXT NOT NULL, day TEXT NOT NULL, count INTEGER NOT NULL, PRIMARY KEY (member_id, day)
      );
    `);
  }

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    const parts = url.pathname.split("/").filter(Boolean);
    const method = request.method;

    if (parts[0] === "create" && method === "POST") return this.create(request, parts[1]);
    if (parts[0] === "join" && method === "POST") return this.join(request, parts[1]);

    const member = await this.authenticate(request);
    if (!member) return error(401, "unauthorized");

    const route = parts.join("/");
    if (route === "ws") return this.openSocket(request, member);
    if (route === "feed" && method === "GET") return json(this.feed(member));
    if (route === "invite" && method === "GET") return json({ invite: this.invite() });
    if (route === "presence" && method === "PUT") return this.setPresence(request, member);
    if (route === "presence" && method === "DELETE") return this.clearPresence(member);
    if (route === "crate" && method === "PUT") return this.setCrate(request, member);
    if (route === "takes" && method === "POST") return this.addTake(request, member);
    if (parts[0] === "takes" && parts.length === 2 && method === "DELETE") return this.deleteTake(parts[1], member);
    if (parts[0] === "takes" && parts[2] === "vote" && parts.length === 3 && method === "PUT") {
      return this.vote(request, parts[1], member);
    }
    if (route === "ai/playlist" && method === "POST") return this.aiPlaylist(request, member);
    if (route === "me" && method === "DELETE") return this.leave(member);
    return error(404, "not_found");
  }

  // Membership

  private invite(): string {
    const row = this.sql.exec("SELECT v FROM meta WHERE k = 'invite'").toArray()[0];
    return row ? String(row.v) : "";
  }

  private async addMember(name: string): Promise<{ memberId: string; token: string }> {
    const memberId = randomToken(9);
    const token = randomToken(32);
    this.sql.exec(
      "INSERT INTO members (id, name, token_hash, joined_at) VALUES (?, ?, ?, ?)",
      memberId,
      name,
      await sha256(token),
      Date.now(),
    );
    return { memberId, token };
  }

  private async create(request: Request, groupId: string | undefined): Promise<Response> {
    const body = await readJson(request);
    if (body instanceof Response) return body;
    const name = text(body.name, 40);
    if (!name || !groupId) return error(400, "name_required");
    if (this.invite()) return error(409, "exists");
    const invite = `${groupId}.${randomToken(9)}`;
    this.sql.exec("INSERT INTO meta (k, v) VALUES ('invite', ?)", invite);
    this.sql.exec("INSERT INTO meta (k, v) VALUES ('group_id', ?)", groupId);
    const added = await this.addMember(name);
    return json({ groupId, invite, ...added }, 201);
  }

  private async join(request: Request, groupId: string | undefined): Promise<Response> {
    const body = await readJson(request);
    if (body instanceof Response) return body;
    const name = text(body.name, 40);
    const invite = text(body.invite, 100);
    const expected = this.invite();
    if (!name) return error(400, "name_required");
    if (!expected || !invite || !sameDigest(await sha256(invite), await sha256(expected))) {
      return error(403, "bad_invite");
    }
    const count = Number(this.sql.exec("SELECT COUNT(*) AS n FROM members").one().n);
    if (count >= MAX_MEMBERS) return error(409, "group_full");
    const added = await this.addMember(name);
    this.broadcast("members");
    return json({ groupId, ...added }, 201);
  }

  private async authenticate(request: Request): Promise<Member | null> {
    const token = bearer(request);
    if (!token) return null;
    const hash = await sha256(token);
    const row = this.sql.exec("SELECT id, name, token_hash FROM members WHERE token_hash = ?", hash).toArray()[0];
    if (!row || !sameDigest(String(row.token_hash), hash)) return null;
    return { id: String(row.id), name: String(row.name) };
  }

  private leave(member: Member): Response {
    this.sql.exec("DELETE FROM votes WHERE member_id = ? OR take_id IN (SELECT id FROM takes WHERE member_id = ?)", member.id, member.id);
    this.sql.exec("DELETE FROM takes WHERE member_id = ?", member.id);
    this.sql.exec("DELETE FROM ai_usage WHERE member_id = ?", member.id);
    this.sql.exec("DELETE FROM members WHERE id = ?", member.id);
    for (const ws of this.ctx.getWebSockets(member.id)) ws.close(1000, "left");
    this.broadcast("members");
    return json({ ok: true });
  }

  // Feed

  private feed(member: Member) {
    const now = Date.now();
    const members = this.sql
      .exec("SELECT id, name, crate, presence, presence_at FROM members ORDER BY joined_at")
      .toArray()
      .map((row) => {
        const presenceAt = row.presence_at === null ? null : Number(row.presence_at);
        return {
          id: String(row.id),
          name: String(row.name),
          crate: row.crate ? JSON.parse(String(row.crate)) : null,
          nowPlaying: row.presence ? JSON.parse(String(row.presence)) : null,
          nowPlayingAt: presenceAt,
          live: row.presence !== null && presenceAt !== null && now - presenceAt < LIVE_WINDOW_MS,
        };
      });
    const takes = this.sql
      .exec(
        `SELECT t.id, t.member_id, t.song, t.rating, t.tags, t.body, t.created_at,
          (SELECT COUNT(*) FROM votes v WHERE v.take_id = t.id AND v.vote = 'agree') AS agree,
          (SELECT COUNT(*) FROM votes v WHERE v.take_id = t.id AND v.vote = 'disagree') AS disagree,
          (SELECT vote FROM votes v WHERE v.take_id = t.id AND v.member_id = ?) AS mine
        FROM takes t ORDER BY t.created_at DESC LIMIT ?`,
        member.id,
        MAX_TAKES_LISTED,
      )
      .toArray()
      .map((row) => ({
        id: String(row.id),
        memberId: String(row.member_id),
        song: JSON.parse(String(row.song)),
        rating: Number(row.rating),
        tags: JSON.parse(String(row.tags)),
        text: row.body === null ? null : String(row.body),
        createdAt: Number(row.created_at),
        agree: Number(row.agree),
        disagree: Number(row.disagree),
        myVote: row.mine === null ? null : String(row.mine),
      }));
    return { me: member.id, members, takes };
  }

  // Now playing

  private async setPresence(request: Request, member: Member): Promise<Response> {
    const body = await readJson(request);
    if (body instanceof Response) return body;
    const playing = song(body);
    if (!playing) return error(400, "song_required");
    const room = text(body.listenTogetherRoom, 64);
    if (room) playing.listenTogetherRoom = room;
    this.sql.exec("UPDATE members SET presence = ?, presence_at = ? WHERE id = ?", JSON.stringify(playing), Date.now(), member.id);
    this.broadcast("presence");
    return json({ ok: true });
  }

  private clearPresence(member: Member): Response {
    this.sql.exec("UPDATE members SET presence = NULL, presence_at = NULL WHERE id = ?", member.id);
    this.broadcast("presence");
    return json({ ok: true });
  }

  // Crate

  private async setCrate(request: Request, member: Member): Promise<Response> {
    const body = await readJson(request);
    if (body instanceof Response) return body;
    if (!Array.isArray(body.albums)) return error(400, "albums_required");
    const albums = body.albums.map(song).filter((a): a is Record<string, string> => a !== null).slice(0, MAX_CRATE_ALBUMS);
    const badges = Array.isArray(body.badges)
      ? body.badges.map((b) => text(b, 40)).filter((b): b is string => b !== null).slice(0, MAX_BADGES)
      : [];
    this.sql.exec("UPDATE members SET crate = ? WHERE id = ?", JSON.stringify({ albums, badges, updatedAt: Date.now() }), member.id);
    this.broadcast("crate");
    return json({ ok: true });
  }

  // Takes

  private async addTake(request: Request, member: Member): Promise<Response> {
    const body = await readJson(request);
    if (body instanceof Response) return body;
    const takeSong = song(body.song);
    const rating = Number(body.rating);
    if (!takeSong) return error(400, "song_required");
    if (!Number.isInteger(rating) || rating < 1 || rating > 5) return error(400, "rating_1_to_5");
    const tags = Array.isArray(body.tags)
      ? body.tags.map((t) => text(t, 20)).filter((t): t is string => t !== null).slice(0, MAX_TAGS)
      : [];
    const id = randomToken(9);
    this.sql.exec(
      "INSERT INTO takes (id, member_id, song, rating, tags, body, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
      id,
      member.id,
      JSON.stringify(takeSong),
      rating,
      JSON.stringify(tags),
      text(body.text, 140),
      Date.now(),
    );
    this.broadcast("takes");
    return json({ id }, 201);
  }

  private deleteTake(takeId: string, member: Member): Response {
    const row = this.sql.exec("SELECT member_id FROM takes WHERE id = ?", takeId).toArray()[0];
    if (!row) return error(404, "not_found");
    if (String(row.member_id) !== member.id) return error(403, "not_yours");
    this.sql.exec("DELETE FROM votes WHERE take_id = ?", takeId);
    this.sql.exec("DELETE FROM takes WHERE id = ?", takeId);
    this.broadcast("takes");
    return json({ ok: true });
  }

  private async vote(request: Request, takeId: string, member: Member): Promise<Response> {
    const body = await readJson(request);
    if (body instanceof Response) return body;
    if (this.sql.exec("SELECT 1 FROM takes WHERE id = ?", takeId).toArray().length === 0) return error(404, "not_found");
    const vote = typeof body.vote === "string" ? body.vote : null;
    if (vote === null) {
      this.sql.exec("DELETE FROM votes WHERE take_id = ? AND member_id = ?", takeId, member.id);
    } else if (VOTES.has(vote)) {
      this.sql.exec(
        "INSERT INTO votes (take_id, member_id, vote) VALUES (?, ?, ?) ON CONFLICT (take_id, member_id) DO UPDATE SET vote = excluded.vote",
        takeId,
        member.id,
        vote,
      );
    } else {
      return error(400, "vote_agree_or_disagree");
    }
    this.broadcast("takes");
    return json({ ok: true });
  }

  // AI playlists

  private async aiPlaylist(request: Request, member: Member): Promise<Response> {
    const body = await readJson(request);
    if (body instanceof Response) return body;
    const prompt = text(body.prompt, 300);
    if (!prompt) return error(400, "prompt_required");
    const topArtists = Array.isArray(body.topArtists)
      ? body.topArtists.map((a) => text(a, 60)).filter((a): a is string => a !== null).slice(0, 20)
      : [];
    const limit = Number(this.env.AI_DAILY_LIMIT) || 10;
    const day = new Date().toISOString().slice(0, 10);
    const used = Number(
      this.sql.exec("SELECT count FROM ai_usage WHERE member_id = ? AND day = ?", member.id, day).toArray()[0]?.count ?? 0,
    );
    if (used >= limit) return error(429, "daily_limit");
    const result = await suggestPlaylist(this.env, prompt, topArtists);
    if (result.tracks.length === 0) return error(502, "ai_unavailable");
    this.sql.exec(
      "INSERT INTO ai_usage (member_id, day, count) VALUES (?, ?, 1) ON CONFLICT (member_id, day) DO UPDATE SET count = count + 1",
      member.id,
      day,
    );
    this.sql.exec("DELETE FROM ai_usage WHERE day < ?", day);
    return json({ ...result, remainingToday: limit - used - 1 });
  }

  // Live updates: clients hold a socket and refetch /feed when told something changed.

  private openSocket(request: Request, member: Member): Response {
    if (request.headers.get("upgrade")?.toLowerCase() !== "websocket") return error(426, "websocket_required");
    const pair = new WebSocketPair();
    this.ctx.acceptWebSocket(pair[1], [member.id]);
    return new Response(null, { status: 101, webSocket: pair[0] });
  }

  private broadcast(what: string): void {
    const message = JSON.stringify({ type: "changed", what });
    for (const ws of this.ctx.getWebSockets()) {
      try {
        ws.send(message);
      } catch {
        // A socket that closed between listing and sending is dropped by the runtime.
      }
    }
  }

  async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer): Promise<void> {
    if (message === "ping") ws.send("pong");
  }

  async webSocketClose(ws: WebSocket, code: number): Promise<void> {
    ws.close(code, "closing");
  }
}
