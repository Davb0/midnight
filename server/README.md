# Midnight server

The small free server behind Midnight's friends features and AI playlists. It runs on
Cloudflare Workers' free plan: one Durable Object per friend group stores members,
what each person is playing, their crate, song takes and votes. No audio and no
YouTube account data ever reach it.

## Deploy (once, about 5 minutes)

From the Cloudflare dashboard, with no tools on your computer:

1. Workers & Pages → Create → Import a repository → `Davb0/midnight`.
2. Project name: `midnight-server` (it must match `name` in `wrangler.toml`).
3. Advanced settings → Path (root directory): `server`.
4. Leave the build command empty and the deploy command as `npx wrangler deploy`. Preview builds are not needed.
5. Deploy. The address looks like `https://midnight-server.<your-subdomain>.workers.dev`;
   that address goes into Midnight. Every push that changes `server/` redeploys it.

Or from a terminal in this folder: `npm install`, `npx wrangler login`, `npm run deploy`.

Optional backup AI: get a free key at <https://aistudio.google.com/apikey> and add it in the
dashboard under the Worker → Settings → Variables and Secrets as a secret named `GEMINI_API_KEY`. It is only used when Workers AI fails or
runs out for the day. The key stays on Cloudflare, never in the app.

## Costs and limits

Everything stays on free tiers. When a daily limit is reached the request fails until
the reset; nothing is billed because the free plan has no card attached.

- Workers: about 100,000 requests a day.
- Durable Objects: free on the Workers Free plan (SQLite-backed objects only).
- Workers AI: 10,000 neurons a day. Each member may make `AI_DAILY_LIMIT` (10)
  AI playlists a day so one person cannot use everyone's allowance.

## API

All group calls send `Authorization: Bearer <token>`.

| Call | Does |
| --- | --- |
| `POST /v1/groups {name}` | New group. Returns `groupId`, `invite`, `memberId`, `token`. |
| `POST /v1/join {invite, name}` | Join with an invite code. Returns `groupId`, `memberId`, `token`. |
| `GET /v1/g/{groupId}/feed` | Members (crate, now playing, `live`) and the latest 50 takes with votes. |
| `GET /v1/g/{groupId}/invite` | The group's invite code, to show as a QR code. |
| `PUT /v1/g/{groupId}/presence {title, artist, songId?, thumbnail?, listenTogetherRoom?}` | Now playing. Counts as live for 10 minutes. |
| `DELETE /v1/g/{groupId}/presence` | Stop sharing what is playing. |
| `PUT /v1/g/{groupId}/crate {albums[≤6], badges[≤12]}` | Your crate. |
| `POST /v1/g/{groupId}/takes {song, rating 1-5, tags[≤6], text≤140}` | Post a take. |
| `DELETE /v1/g/{groupId}/takes/{id}` | Delete your own take. |
| `PUT /v1/g/{groupId}/takes/{id}/vote {vote: "agree"\|"disagree"\|null}` | Vote on a take. |
| `POST /v1/g/{groupId}/ai/playlist {prompt, topArtists?}` | Up to 25 `{title, artist}` suggestions; the app finds them on YouTube Music. |
| `DELETE /v1/g/{groupId}/me` | Leave and delete everything you posted. |
| `GET /v1/g/{groupId}/ws?token=…` | WebSocket; sends `{"type":"changed","what":…}` so the app refetches the feed. |

## Test locally

```sh
npm run check            # TypeScript
npm run dev:local        # local server without AI (AI needs a Cloudflare login)
npm run test:e2e         # in a second terminal: 32 end-to-end checks
```
