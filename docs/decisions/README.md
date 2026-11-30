# Decision records

Each file records **one important decision**: what we faced, what we chose, what we rejected and what it costs us. They answer
*"why is it like this?"*, which the code cannot. They are written once and **not edited to rewrite history**; if a decision is
reversed, a new record is added and the old one is marked *Superseded*.

Most of these were taken during development and written down afterwards, on **2026-11-16**; the date inside each file is
that of the record, and the text says so when the decision itself is older.

| # | Decision | Status |
|---|---|---|
| [0001](0001-stateless-jwt-sessions.md) | Stateless JWT sessions with a sliding renewal | Accepted |
| [0002](0002-layered-backend-and-dto-records.md) | Layered backend; DTO records; membership checked in services | Accepted |
| [0003](0003-private-photos-on-cloudinary.md) | Photos as private Cloudinary assets with signed URLs | Accepted |
| [0004](0004-lazy-resolution-of-votes.md) | Votes are closed when someone looks, not by a scheduler | Accepted |
| [0005](0005-display-names-in-one-place.md) | The name shown for a person is decided in one place | Accepted |
| [0006](0006-push-notifications-with-fcm.md) | Push notifications through Firebase Cloud Messaging | Accepted (open issue) |
| [0007](0007-music-through-the-backend.md) | Music search and storage go through the backend (iTunes) | Accepted |
| [0008](0008-polling-instead-of-websockets.md) | Polling instead of WebSockets | Accepted |
| [0009](0009-ionic-capacitor-zoneless.md) | Ionic + Capacitor, Angular NgModules, zoneless rendering | Accepted |
| [0010](0010-wrapped-computed-on-demand.md) | Wrapped is computed on every request | Accepted |
| [0011](0011-configuration-and-secrets.md) | Configuration, secrets and schema management | Accepted for development |
| [0012](0012-direct-signed-uploads-for-video.md) | Videos: direct signed uploads to Cloudinary, 15 s | **Proposed** |
| [0013](0013-timeline-positions-true-to-time.md) | Timeline positions are proportional to time | Accepted |
| [0014](0014-secrets-out-of-tracked-properties.md) | DB password and JWT secret leave the tracked file | Accepted (partly supersedes 0011) |
| [0015](0015-relevance-score-for-wrapped.md) | Weighted score picks the most relevant events and photos | Accepted (photos: replaced in practice by 0016) |
| [0016](0016-photo-selection-algorithm.md) | The Wrapped's photos are chosen by a person-weighted algorithm | Accepted |

## When to write one

Write a record when a change:

- adds an **external service or dependency** (a provider, a plugin, a library with weight);
- changes **how data is stored** or how long it lives;
- changes **security**, authentication, permissions or secrets handling;
- changes the **contract** between app and server in a way other code depends on;
- introduces a **pattern** that will be repeated (and so should be repeated the same way);
- chooses between options where the reasons will be forgotten in a month.

Do **not** write one for visual tweaks, wording, bug fixes or refactors that stay inside one file.

## How to write one

1. Copy [_template.md](_template.md) to `NNNN-short-name.md` (next number, lowercase words joined by hyphens).
2. Fill every section; the *Alternatives* and *Consequences* sections are the valuable ones.
3. Add it to the table above and link it from the feature documents it affects.
4. To reverse an old decision: write a new record, then change the old record's status line to
   `Superseded by [NNNN](...)`. Do not delete its content.
