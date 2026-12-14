// End-to-end checks against a local `wrangler dev` of midnight-server.
const base = process.argv[2] ?? "http://127.0.0.1:8787";
let failures = 0;
function check(label, ok, detail = "") {
  console.log(`${ok ? "PASS" : "FAIL"}  ${label}${ok ? "" : "  " + detail}`);
  if (!ok) failures++;
}
async function call(method, path, body, token) {
  const headers = { "content-type": "application/json" };
  if (token) headers.authorization = `Bearer ${token}`;
  const r = await fetch(base + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const text = await r.text();
  let data = null;
  try { data = JSON.parse(text); } catch {}
  return { status: r.status, data };
}

const a = await call("POST", "/v1/groups", { name: "Ana" });
check("create group", a.status === 201 && a.data.invite && a.data.token, JSON.stringify(a));
const g = a.data.groupId;
const ana = a.data.token;

check("create needs a name", (await call("POST", "/v1/groups", {})).status === 400);
check("bad json rejected", (await fetch(base + "/v1/groups", { method: "POST", body: "{nope" })).status === 400);

const badJoin = await call("POST", "/v1/join", { invite: `${g}.wrongsecret`, name: "Eve" });
check("wrong invite secret refused", badJoin.status === 403, JSON.stringify(badJoin));
check("garbage invite refused", (await call("POST", "/v1/join", { invite: "x", name: "Eve" })).status === 400);

const b = await call("POST", "/v1/join", { invite: a.data.invite, name: "Bogdan" });
check("join with invite", b.status === 201 && b.data.token && b.data.groupId === g, JSON.stringify(b));
const bogdan = b.data.token;

check("no token -> 401", (await call("GET", `/v1/g/${g}/feed`)).status === 401);
check("wrong token -> 401", (await call("GET", `/v1/g/${g}/feed`, undefined, "nope")).status === 401);
check("token of another group -> 401", (await call("GET", `/v1/g/AAAAAAAAAAAAAAAA/feed`, undefined, ana)).status === 401);

// Live updates over WebSocket for Bogdan.
const events = [];
const ws = new WebSocket(`${base.replace("http", "ws")}/v1/g/${g}/ws?token=${encodeURIComponent(bogdan)}`);
await new Promise((resolve, reject) => { ws.onopen = resolve; ws.onerror = reject; });
ws.onmessage = (e) => events.push(String(e.data));

check("presence needs a song", (await call("PUT", `/v1/g/${g}/presence`, { title: "x" }, ana)).status === 400);
const p = await call("PUT", `/v1/g/${g}/presence`, { title: "Midnight City", artist: "M83", songId: "dX3k_QDnzHE" }, ana);
check("set now playing", p.status === 200, JSON.stringify(p));

const crate = await call("PUT", `/v1/g/${g}/crate`, {
  albums: Array.from({ length: 8 }, (_, i) => ({ title: `Album ${i}`, artist: "Someone" })),
  badges: ["Night owl", "Superfan"],
}, ana);
check("set crate", crate.status === 200, JSON.stringify(crate));

check("take rating must be 1-5", (await call("POST", `/v1/g/${g}/takes`, { song: { title: "a", artist: "b" }, rating: 9 }, ana)).status === 400);
const t = await call("POST", `/v1/g/${g}/takes`, {
  song: { title: "Ivy", artist: "Frank Ocean" }, rating: 5, tags: ["Peak", "Nostalgia"], text: "x".repeat(300),
}, ana);
check("add take", t.status === 201 && t.data.id, JSON.stringify(t));

check("vote must be agree/disagree", (await call("PUT", `/v1/g/${g}/takes/${t.data.id}/vote`, { vote: "meh" }, bogdan)).status === 400);
check("vote agree", (await call("PUT", `/v1/g/${g}/takes/${t.data.id}/vote`, { vote: "agree" }, bogdan)).status === 200);
check("vote on missing take -> 404", (await call("PUT", `/v1/g/${g}/takes/nothere/vote`, { vote: "agree" }, bogdan)).status === 404);
check("someone else cannot delete a take", (await call("DELETE", `/v1/g/${g}/takes/${t.data.id}`, undefined, bogdan)).status === 403);

const feed = await call("GET", `/v1/g/${g}/feed`, undefined, bogdan);
const fa = feed.data.members.find((m) => m.name === "Ana");
check("feed lists both members", feed.data.members.length === 2, JSON.stringify(feed.data.members));
check("Ana is live with her song", fa.live === true && fa.nowPlaying.title === "Midnight City");
check("crate capped at 6 albums", fa.crate.albums.length === 6 && fa.crate.badges.length === 2);
const take = feed.data.takes[0];
check("take text capped at 140", take.text.length === 140);
check("vote counted and mine shown", take.agree === 1 && take.disagree === 0 && take.myVote === "agree", JSON.stringify(take));
check("feed says who I am", feed.data.me === b.data.memberId);

check("invite readable by members", (await call("GET", `/v1/g/${g}/invite`, undefined, bogdan)).data.invite === a.data.invite);

const ai = await call("POST", `/v1/g/${g}/ai/playlist`, { prompt: "rainy night drive" }, ana);
if (process.env.LIVE_AI) {
  check("AI suggests a playlist", ai.status === 200 && ai.data.tracks?.length > 0, JSON.stringify(ai));
  console.log("   ", ai.data.name, "-", ai.data.tracks?.slice(0, 5).map((t) => `${t.title} / ${t.artist}`).join("; "));
} else {
  check("AI without models answers 502 instead of crashing", ai.status === 502 && ai.data.error === "ai_unavailable", JSON.stringify(ai));
}
check("AI needs a prompt", (await call("POST", `/v1/g/${g}/ai/playlist`, {}, ana)).status === 400);

await new Promise((r) => setTimeout(r, 300));
const kinds = new Set(events.map((e) => JSON.parse(e).what));
check("live updates arrived", ["presence", "crate", "takes"].every((k) => kinds.has(k)), [...kinds].join(","));

check("Ana can delete her take", (await call("DELETE", `/v1/g/${g}/takes/${t.data.id}`, undefined, ana)).status === 200);
check("Bogdan leaves", (await call("DELETE", `/v1/g/${g}/me`, undefined, bogdan)).status === 200);
check("Bogdan's token stops working", (await call("GET", `/v1/g/${g}/feed`, undefined, bogdan)).status === 401);
const after = await call("GET", `/v1/g/${g}/feed`, undefined, ana);
check("only Ana remains, takes gone", after.data.members.length === 1 && after.data.takes.length === 0, JSON.stringify(after.data));
ws.close();

console.log(failures === 0 ? "ALL PASSED" : `${failures} FAILED`);
process.exit(failures === 0 ? 0 : 1);
