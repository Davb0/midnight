// Midnight friends server: one Durable Object per friend group holds members, now-playing,
// crates, song takes and the AI playlist allowance. No audio or YouTube data passes through here.

import { Group } from "./group";
import { AiQuota } from "./quota";
import { json, error, readJson } from "./http";

export { Group, AiQuota };

export interface Env {
  GROUP: DurableObjectNamespace;
  AI_QUOTA: DurableObjectNamespace;
  AI: Ai;
  AI_MODEL: string;
  AI_DAILY_LIMIT: string;
  AI_TOTAL_DAILY_LIMIT?: string;
  GEMINI_API_KEY?: string;
  GEMINI_MODEL: string;
}

const GROUP_ID = /^[A-Za-z0-9_-]{16}$/;

function randomId(bytes: number): string {
  const data = crypto.getRandomValues(new Uint8Array(bytes));
  return btoa(String.fromCharCode(...data)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function groupStub(env: Env, groupId: string): DurableObjectStub {
  return env.GROUP.get(env.GROUP.idFromName(groupId));
}

function forward(stub: DurableObjectStub, request: Request, path: string, body?: unknown): Promise<Response> {
  const url = new URL(request.url);
  url.pathname = path;
  const init: RequestInit = { method: request.method, headers: request.headers };
  if (body !== undefined) {
    init.body = JSON.stringify(body);
  } else if (request.method !== "GET" && request.method !== "HEAD") {
    init.body = request.body;
  }
  return stub.fetch(new Request(url.toString(), init));
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    const parts = url.pathname.split("/").filter(Boolean);

    if (parts.length === 0) return json({ name: "midnight-server", ok: true });
    if (parts[0] !== "v1") return error(404, "not_found");

    // POST /v1/groups {name} -> a new group with its creator as the first member.
    if (parts.length === 2 && parts[1] === "groups" && request.method === "POST") {
      const body = await readJson(request);
      if (body instanceof Response) return body;
      const groupId = randomId(12);
      return forward(groupStub(env, groupId), request, `/create/${groupId}`, body);
    }

    // POST /v1/ai/playlist {prompt, topArtists, device} -> a playlist for anyone with the app, capped per day.
    if (parts.length === 3 && parts[1] === "ai" && parts[2] === "playlist" && request.method === "POST") {
      const stub = env.AI_QUOTA.get(env.AI_QUOTA.idFromName("public"));
      return stub.fetch(new Request(request.url, { method: "POST", headers: request.headers, body: request.body }));
    }

    // POST /v1/join {invite, name} -> joins the group the invite code names.
    if (parts.length === 2 && parts[1] === "join" && request.method === "POST") {
      const body = await readJson(request);
      if (body instanceof Response) return body;
      const invite = typeof body.invite === "string" ? body.invite.trim() : "";
      const groupId = invite.split(".")[0] ?? "";
      if (!GROUP_ID.test(groupId)) return error(400, "bad_invite");
      return forward(groupStub(env, groupId), request, `/join/${groupId}`, body);
    }

    // /v1/g/{groupId}/... -> the group's Durable Object, which checks the member token.
    if (parts.length >= 3 && parts[1] === "g" && GROUP_ID.test(parts[2])) {
      return forward(groupStub(env, parts[2]), request, "/" + parts.slice(3).join("/"));
    }

    return error(404, "not_found");
  },
} satisfies ExportedHandler<Env>;
