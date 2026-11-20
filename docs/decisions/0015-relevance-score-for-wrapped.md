# 0015. A weighted score picks the most relevant events and photos

**Status:** Accepted
**Date:** 2026-11-16
**Affects:** [Wrapped](../features/wrapped.md), [Photos](../features/photos.md)

## Context

The Wrapped should show the year's most relevant events and photos. "Relevant" has no single measure: an event can be big
(many people), lively (comments), loved (hearts) or rich (photos). The app is still in test use, so the numbers only need to
be reasonable, not tuned.

## Decision

Each event gets a score from 0 to 14: the sum of normalised signals (0 to 1) times a weight. All the maths is in
`EventRanking` (pure code, unit-tested).

| Signal | Weight | Normalised as |
|---|---|---|
| Participants | 3 | participants / group members |
| Conversation | 3 | different commenters (60%) and comments (40%), log scale against the year's maximum |
| Hearts | 3 | log scale against the year's maximum |
| Photos | 2 | photos / 10, capped at 1 |
| People who uploaded photos | 1 | uploaders / members |
| Adoptees | 1.5 | adoptees / 3, capped at 1 |
| Song | 0.5 | yes or no |

Different people count more than repeated actions; hearts and comments use a log scale so one huge event does not flatten
the rest. Ties: more participants, then the older event, then the lower id. Each event also gets its **three signals with the
most points** as "reasons", shown in the app. Photos use hearts (3), different commenters (2) and comments (1), at most 2 per
event. There is **no minimum** to be listed, and the interaction window (last 2–3 months only) is left for later.

## Alternatives considered

| Option | Why not |
|---|---|
| Only hearts | Ignores quiet but important events. |
| Group vote at year end | Reviewing every event kills the surprise of the Wrapped. Not discarded: per-event stars hidden until the Wrapped. |
| Machine learning | No data, and nobody could explain the result. |

## Consequences

- **Good:** explainable (reasons shown), deterministic, no stored data, easy to retune (constants at the top of `EventRanking`).
- **Bad:** weights are guesses; they should be revisited with real use.
- **How to undo it:** swap `EventRanking` for another ranking; the API only carries the result.
