# 0016. The Wrapped's photos are chosen by a person-weighted algorithm

**Status:** Accepted
**Date:** 2026-11-24
**Affects:** [Wrapped](../features/wrapped.md), [Photos](../features/photos.md)

## Context

The Wrapped used a weighted score ([decision 0015](0015-relevance-score-for-wrapped.md)) that looked at the photos' totals: hearts and
comments counted by amount, with a logarithmic scale. Two things were missing: it did not take **who** did each thing into account (one
generous member who hearts everything weighs as much as a selective one), and it did not make sure that **everybody** appears. The
project also has to show **an algorithm the author controls and can explain**, so it had to be small, readable and tunable.

## Decision

The photos are chosen by `WrappedAlgorithmService`, with one rule that repeats: **what a person does is worth less each time they do
it** (`1/√N` per action, so a person's total grows as `√N`). It is applied to hearts (per person, over the year), to presence (per person,
over the events they appear in) and to comments (per person **and photo**, at most 3, adding the comments of the photo's event). The
score is `1.0·hearts + 0.5·comments + 1.0·presence`, `× 1.10` for planned events; photos are sorted by it and picked at most 2 per event,
up to 8. A photo needs no heart or comment to be chosen. Details and numbers: [wrapped.md](../features/wrapped.md#how-the-photos-are-chosen).

The class has no dependency on the database and every parameter is a named constant, so it is tested on its own and can be changed by
hand.

## Alternatives considered

| Option | Why not |
|---|---|
| Keep the totals with a logarithm (`EventRanking`) | Ignores who gives the hearts and who appears; the balance depended on the group's size |
| `1/N` instead of `1/√N` | Every person would have the same total (1 point) however much they do, so being active never counted |
| A counter of the whole year also for comments | It would punish whoever comments on many photos; the aim (nobody inflates one photo) is already met by the cap per photo |
| Dividing the hearts by the number of members | Not needed: groups are small (up to about 15) and ordering inside a group does not depend on the scale |
| Counting how many *different* people gave hearts | The maximum per person and photo (2 then, level 5 since 27 November 2026) bounds one person's influence |

## Consequences

- **Good:** small, explainable, tunable; rewards members who appear little and different people commenting; one rule for everything.
- **Bad:** "who appears" is only the participants of the event until photos can be tagged; `PRESENCE_WEIGHT` needs tuning with real data;
  a hearts counter over the whole year makes a heart's value change as the year goes on.
- **How to undo it:** `WrappedService.topPhotos` would call `EventRanking.rankPhotos` again (still in the code, with its tests).

## Notes

[WrappedAlgorithmService](../../loreapp/src/main/java/com/loreapp/loreapp/service/WrappedAlgorithmService.java) ·
[its tests](../../loreapp/src/test/java/com/loreapp/loreapp/service/WrappedAlgorithmServiceTest.java).

---
*A decision record is never rewritten to hide history. If the decision changes, write a new record and mark this one
"Superseded by …".*
