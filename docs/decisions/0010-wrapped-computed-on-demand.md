# 0010. Wrapped is computed on every request

**Status:** Accepted
**Date:** 2026-11-16 (recorded; decided when the Wrapped was built)
**Affects:** [Wrapped](../features/wrapped.md)

## Context

The Wrapped summarises a year of a group's activity in about a dozen categories (events, photos, comments, messages, adoptions,
points, nicknames...). It is opened rarely, and the data of a past year does not change.

## Decision

Compute it **when asked**, with one aggregating query per category over the live tables, and build the answer in memory. Nothing is stored
or cached.

## Alternatives considered

| Option | Why not |
|---|---|
| A yearly/nightly job that stores the results | A scheduler and a table to maintain for a page opened a few times a year; results would be stale for the running year |
| A cache of the answer | Needs invalidation and gains little at this scale |
| Materialised views | Database-specific complexity for the same reason |

## Consequences

- **Good:** always up to date, no extra tables or jobs, a new category is a new query plus one line.
- **Bad:** the cost grows with the group's activity on every opening. Fine for friends over a few years, noticeable with large data.
- **Was bad, fixed on 2026-11-16:** the first implementation loaded **all** users of the database (`findAll()`) to resolve winners'
  names, which does not scale. It now loads only the people who appear in some ranking of the group. That was a defect of the
  implementation, not of the decision.
- **How to undo it:** store a snapshot per (group, year) when a year ends and serve past years from it.
