# STELLAVERSE IR wire protocol (as used by `stellair-read-only`)

This document records what the library implements. It was derived from the reference
CustomIR module (`StellaverseIR_OpenLR2`, C++) and from read-only probes against
`https://ir.stellabms.xyz`. Probes used invalid credentials; no writes were made.

## Transport

- Base URL: `https://ir.stellabms.xyz` (port 443)
- HTTP/2 preferred, TLS 1.2/1.3, gzip/deflate accepted
- All requests are `GET` for the read paths below
- Error bodies are JSON: `{"error": "...", "message": "..."}`

## Request headers

```
Content-Type: application/json
User-Agent:   Mozilla/5.0 (…) Chrome/120.0.0.0 Safari/537.36 STELLAVERSE_IR_<version>
x-api-key:    <key>            (may be absent when unauthenticated)
x-timestamp:  <unix seconds>
x-signature:  <lowercase hex HMAC-SHA256>
```

### Client version gate

The service inspects the `User-Agent` **before** authentication:

| `User-Agent`                          | Result                                  |
|---------------------------------------|-----------------------------------------|
| browser UA without `STELLAVERSE_IR_`  | `403 outdated or unsupported IR client` |
| `STELLAVERSE_IR` without a version    | `403`                                   |
| `STELLAVERSE_IR_v1.0.0` (leading `v`) | `403`                                   |
| lowercase `stellaverse_ir_1.0.0`      | `403`                                   |
| `STELLAVERSE_IR_0.0.x`                | `403`                                   |
| `STELLAVERSE_IR_0.1` and above        | accepted                                |

The comparison is case-sensitive, the marker must be followed by a digit, and versions
are compared numerically. The reference module advertises `1.0.0`; this library defaults
to the same value.

## Signing

```
signature = HMAC_SHA256(key = api_key, message = timestamp + "." + payload)
```

- `timestamp` is Unix **seconds**, decimal, no padding.
- `payload` is the **exact bytes sent**:
    - `GET`: the raw query string, without `?` (empty string when there are no parameters),
    - `POST`: the raw request body.
- The digest is lowercase hex.
- With no query parameters the message ends with the dot, e.g. `1700000000.`.
- The query string is percent-encoded as RFC 3986 unreserved characters; the parameter
  order is part of the signature.

Reference vectors (key `test-api-key`, timestamp `1700000000`):

| payload                                                                 | signature                                                          |
|-------------------------------------------------------------------------|--------------------------------------------------------------------|
| `hash=24b84a5f70b67bb54b4da39bcead1e56&limit=999&offset=0`              | `e63e30ceb76e06f9020efa17241fc7f9eb5a0fdfae7b8a7ad48389d86644570d` |
| `` (empty)                                                              | `08c56ce60a4955b1aabc302e5db43bd593fe4eb25fc0e16c526d362edd8b55b5` |
| `hash=24b84a5f70b67bb54b4da39bcead1e56&target_player_id=23110&mode=top` | `6626122b684a20d37e126cd43197000b0f9f7ec20e249a537a35e96543dea4f5` |
| `{"isPB":true,"exscore":2345}`                                          | `ec9d51843619ef21d996e7c4075dbcb474c4a38354198475be86712a286d9901` |

## Authentication layers

Observed ordering for the data endpoints:

```
1. User-Agent version gate            → 403 {"error":"forbidden","message":"outdated or unsupported IR client"}
2. presence of the three auth headers → 401 {"error":"unauthorized","message":"missing or invalid authentication headers"}
3. signature check                    → 401 {"error":"unauthorized","message":"invalid signature"}
4. API key lookup                     → 401 {"error":"unauthorized","message":"missing or invalid x-api-key"}
```

Two conclusions from probing:

- The signature is verified **statelessly, using the `x-api-key` header itself as the HMAC
  key**. A syntactically valid signature over an unknown key therefore passes step 3 and
  fails step 4 with `missing or invalid x-api-key`.
- `GET /api/ir/login` is different: it does not require or validate the auth headers at
  all. It answers `200 {"logged_in": false}` for missing, empty or unknown keys, and
  `{"logged_in": true}` for a valid one. A `200` from that endpoint therefore does **not**
  prove the key is valid; inspect the body.

Consequences for clients:

- A key is a long-lived, account-bound credential issued while signed in on the website.
  There is no session, token or cookie exchange, and no request depends on a previous
  `login` call. The reference module also calls `login` only once at startup and keeps no
  state from it.
- Because the signing secret is the transmitted key itself, the signature adds no
  protection beyond TLS: anyone holding the key can produce valid signatures.

## Endpoints

### `GET /api/ir/login`

No query parameters. Response: `{"logged_in": true|false}`.

### `GET /api/chart/board` and `GET /api/course/board`

Query: `hash=<encoded>&limit=<n>&offset=<n>` (fixed order).

Response fields (both snake_case and camelCase spellings are accepted):

| Meaning           | Keys                                                         |
|-------------------|--------------------------------------------------------------|
| my rank           | `my_rank`, `myRank`, `rank`                                  |
| my player id      | `my_player_id`, `myPlayerId`                                 |
| player count      | `player_count`, `playerCount`, `total_player`, `totalPlayer` |
| total plays       | `total_playcount`, `totalPlaycount`                          |
| lamp distribution | `clear_distribution` — six ints, LR2 order                   |
| snapshot time     | `fetched_at` — Unix seconds                                  |
| rows              | `entries[]`                                                  |

Entry fields: `rank`, `player_id`/`playerId`, `display_name`/`displayName`, `exscore`,
`notes`, `clear_type`/`clearType` (or a `lamp` string), `pgreat`, `great`, `good`, `bad`,
`poor`, `maxcombo`, `minbp`, `playcount`, `option_packed`/`optionPacked`, `keymode`.

`personal` data (`my_rank`, `my_player_id`) is derived by the service from the API key;
the request has no player parameter.

The chart/course choice is not represented in the request; the reference client uses
"hash length ≥ 64 means course".

### `GET /api/chart/ghost`

Query: `hash=<encoded>&target_player_id=<n>&mode=<target|top|next|average>` (fixed order;
`target_player_id` is always sent, `0` when unknown).

Response fields:

| Meaning                    | Keys                                |
|----------------------------|-------------------------------------|
| owner display name         | `display_name`, `displayName`       |
| replay payload             | `ghost_data`, `ghostData`           |
| packed options             | `option_packed`, `optionPacked`     |
| random seed (`-1` unknown) | `random_seed`, `randomSeed`         |
| average exscore            | `average_exscore`, `averageExscore` |

`option_packed` digits, from the least significant digit:

| digit | meaning                                                                |
|-------|------------------------------------------------------------------------|
| 1     | gauge: 0 groove, 1 survival, 2 death, 3 easy, 4 P-attack, 5 G-attack   |
| 2     | P1 random: 0 no, 1 mirror, 2 random, 3 S-random, 4 scatter, 5 converge |
| 3     | P2 random, same encoding                                               |
| 4     | DP flip, non-zero means flipped                                        |

`mode=next` needs the caller's rank, which again comes from the key.

### `GET /api/ir/rivals`

Response: `{"player_id": N, "rivals": [{"id": N, "name": "...", "lastupdate": N}]}`.

### `GET /api/ir/rival?rival_id=<n>`

Response: `{"lastupdate": N, "scores": [{"hash", "clear", "notes", "combo", "pg", "gr",
"gd", "bd", "pr", "minbp", "option", "lastupdate"}]}`. `option` is exposed raw because the
endpoint does not document it as the packed ghost encoding.

## Not implemented

- `POST /api/chart/score` and `POST /api/course/score` (score submission, including the
  optional `ghost_data` upload and `previous_best` payload)
- web ranking pages (`https://ir.stellabms.xyz/redirecthash/<hash>`) — HTML, no API
- any caching, throttling or persistence; those are caller concerns

## Unverified

The following could not be established without a valid key:

- the tolerated clock skew for `x-timestamp` (the service documents that a wrong system
  clock prevents score submission, but the window size is not observable from an
  unauthenticated request),
- whether `logged_in` means "key valid" or something session-like (it is `false` for every
  invalid key),
- whether a prior `login` call is required before `POST` (the client sends no state, so
  this seems unlikely).
