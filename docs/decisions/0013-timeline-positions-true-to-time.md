# 0013. Timeline positions are proportional to time

**Status:** Accepted
**Date:** 2026-11-16 (recorded; decided when the Timeline was designed)
**Affects:** [Timeline](../features/timeline.md), [Events](../features/events.md)

## Context

The Timeline is the home screen and the app's identity. A list of events ordered by date would work, but it would not show **how
much time passed** between them: a week of nothing and a month of nothing would look the same.

## Decision

Draw a vertical axis where **the height of each event is proportional to its date**
(`y = today + days-ago × pixels-per-day`). Today is a dot at the top and the past goes down. Pinching changes the pixels per day,
between one and thirteen weeks per screen, starting in the middle. Events too close to fit side by side use **lanes** and, if
still overlapping, **take turns** coming to the front.

## Alternatives considered

| Option | Why not |
|---|---|
| A plain list sorted by date | Easy, but hides gaps and bursts of activity |
| Equal spacing between events | Looks tidy but misleads about time |
| Sections by month | Loses the sense of continuous time; the month shading keeps what is useful of it |

## Consequences

- **Good:** gaps and bursts are visible at a glance; zooming gives a natural way to see a week or a season; it is distinctive.
- **Bad:** long empty stretches when nothing happened (a deliberate effect, but costly in scrolling); busy zones need the lane and
  rotation logic, which is the most intricate code in the app.
- **Bad:** all events are drawn at once on one tall page (no windowing) and the geometry is repeated in TypeScript and SCSS, so the
  two must be kept in step.
- **Bad:** event dates are days, so events on the same day cannot be ordered among themselves.
- **How to undo it:** the page only consumes `GET /groups/{id}/events`; a list view can replace it without touching the API.

## Notes

*Update 2026-11-16: the starting zoom is no longer "the middle of the range" but exactly one month from today at the bottom of the
screen (see [the feature document](../features/timeline.md)). The decision itself is unchanged.*

Code: [tab1.page.ts](../../loreapp-mobile/src/app/tab1/tab1.page.ts),
[tab1.page.scss](../../loreapp-mobile/src/app/tab1/tab1.page.scss).
