# Timeline

> The home screen: a vertical time axis with "today" at the top and the past going down, with each event as a card
> hanging off the line at the height of its date.

**Status:** Implemented
**Related decisions:** [0013 Timeline positions are true to time](../decisions/0013-timeline-positions-true-to-time.md),
[0009 Ionic, Capacitor and zoneless Angular](../decisions/0009-ionic-capacitor-zoneless.md)

## What the user sees

- A salmon dot at the top is **today**. A thick black vertical line runs down from it; small ticks mark every week.
- Each event is a **square marker on the line**, a short connector, and a **card** with the date and title (on the event's
  first photo, darkened, when it has one). Cards alternate between the right and the left of the line.
- The background is divided into **bands, one per calendar month**, alternating the page grey and a slightly darker grey.
  Dashed lines labelled with the year mark each New Year.
- **Pinch with two fingers** to zoom: from one week to three months on screen. The short black bar under the header
  shows the zoom level. The zoom starts so that **exactly one month fits the screen**: the same day of the previous month falls at
  the bottom edge, with today's dot at the top.
- When two events are close in time their cards would overlap: they **take turns** coming to the front every three
  seconds. The marker of the card in front is normal size, the ones hidden behind it are a little smaller.
- Tap the card in front to open the event. Tap a hidden card to bring it to the front (it stays there for six seconds).
- Scroll far enough down that "today" leaves the screen and a black **round arrow** appears at the top; tapping it
  scrolls back to the present.
- **Past and future.** Two discreet buttons at the bottom, **Passat** (left of the line) and **Futur** (right), say which
  side is shown; Passat is the default. In the **future** mode the dot is at the bottom, the plans go up from it on a
  **lighter salmon line**, and scrolling up goes further into the future. Tapping the chosen button again brings "today" back.
- **Pulling to the other side.** At the top of the past (or the bottom of the future), dragging the finger towards the
  other side moves the whole timeline with **resistance**, and the other side peeks out beyond the dot. Let go after a short
  pull and it springs back; pull far enough (the other button lights up) and it switches mode, the dot sliding to its new place.
- Plan cards show how many are going ("27 NOV · 3 HI VAN").
- The header has the app icon, the title, the **group selector** (the group's photo, zoomed in, and its name) and the
  "+" that opens the new-event form ([events](events.md)).

## Rules

- **Vertical position is proportional to time**: `y = nowY + (days ago) × pixelsPerDay`. A week without events is a long
  empty stretch, which is the point.
- **Zoom range**: `pixelsPerDay` goes from *(usable height ÷ 91)* (three months fit the screen) to *(usable height ÷ 7)*
  (one week fits). The default is **one calendar month back from today** at the bottom of the screen (`oneMonthPxPerDay`: the same
  day of the previous month, or the last day of it when that month is shorter, so it is 28 to 31 days depending on the month),
  i.e. `(visible height − today's position) ÷ days in that month` pixels per day. Changing group resets it.
- **Lanes.** Each side has two lanes (an inner and an outer one) so four cards can stand side by side near the line. Events are
  placed newest first; each takes the first lane (alternating right/left, inner before outer) where it does not
  collide with the previous card. If all four are busy it takes the lane whose last card is furthest away.
- **No horizontal margins.** The cards of the two lanes touch each other, and the outer ones reach the edge of the screen. The inner card
  is wider by what used to be the gap between lanes (`$lane-gap`) and the outer card by what used to be the margin to the edge
  (`$edge`); where a card starts on the side of the line has not changed. Vertically the spacing is as it was: the card **height** comes
  from the *base* width (`--card-w`), not from the wider card, so the heights and the collision logic are untouched. `--card-w` is
  measured in `vw` because a percentage in `height` would refer to the container's height.
- **Same day, crowded lane:** events of the same day that find the lane taken **share one card**, and the card
  rotates between them (small dots at its foot show how many).
- **Clusters.** Consecutive cards of the same lane that overlap form a cluster. Every cluster cycles through all its
  events; the left and right sides start one step apart so they do not all flip at the same moment.
- **Month shading** depends on the calendar month's parity (`year × 12 + month`), not on screen position, so a month
  keeps its shade as the days pass. The current month is the page colour.
- **Days are signed**: positive in the past, 0 today, negative for plans. `nowY` is the dot in timeline coordinates: near the
  top in the past mode (`topOffset`), and in the future mode high enough for the furthest plan, at least the screen height
  minus the room for the buttons (`bottomOffset`). The zoom is shared by both modes and always computed from `topOffset`.
- **Both sides are always laid out.** The `.timeline` box clips (`overflow: hidden`) and holds a `.tl-track` that is moved with a
  transform while pulling or animating; the side not chosen lies outside the box and only shows then. Its cards are also hidden
  at rest (`.other`), so neither mode shows the other side's events near the dot. Today's events show in both.
- **Lanes, past and future.** The past is placed going down from today; the plans going up, each lane starting from its card
  nearest to today, so a plan for tomorrow does not land on today's event. Clusters are then formed over all the cards.
- The pull is one finger at the edge where the dot is (`movePull`): rubber band `(1 − 1/(d·0.55/H + 1))·H`; it switches when
  the pull reaches `max(70 px, 10 % of the screen)`. Two fingers still zoom (and cancel a pull).

## How it works

All of it lives in [tab1.page.ts](../../loreapp-mobile/src/app/tab1/tab1.page.ts); the geometry is repeated in
[tab1.page.scss](../../loreapp-mobile/src/app/tab1/tab1.page.scss) (card width, lane gaps) and **the two must stay in
step** (the code says so next to each constant).

1. `loadTimeline()` fetches the events; `computeLayout()` turns them into pixel positions.
2. `buildCards()` assigns lanes and groups cards into clusters; `updateRotation()` chooses which event is in front.
   A timer (`startRotation`) advances the rotation.
3. `computeYearMarks()` and `computeMonthBands()` produce the year lines and the month backgrounds; ticks are every 7 days.
4. The layout is recomputed whenever the screen size, the zoom or the events change. Pinch handlers
   (`onTouchStart/Move/End`) scale `pxPerDay` and keep the point under the fingers (or "today", when visible) in place.
5. The template draws everything **absolutely positioned** inside one tall `div`
   ([tab1.page.html](../../loreapp-mobile/src/app/tab1/tab1.page.html)): month bands first (at the back), then line, ticks,
   markers, connectors and cards.

## Data

Uses the events endpoint only ([events](events.md)): the timeline is a view over `GET /groups/{id}/events`, whose
response includes each event's cover thumbnail and photo count.

## Code

- App: [tab1.page.ts](../../loreapp-mobile/src/app/tab1/tab1.page.ts),
  [tab1.page.html](../../loreapp-mobile/src/app/tab1/tab1.page.html),
  [tab1.page.scss](../../loreapp-mobile/src/app/tab1/tab1.page.scss),
  [SelectedGroupService](../../loreapp-mobile/src/app/services/selected-group.service.ts),
  [AvatarComponent](../../loreapp-mobile/src/app/shared/avatar.component.ts)
- Backend: only [EventService](../../loreapp/src/main/java/com/loreapp/loreapp/service/EventService.java).`getGroupTimeline`.

## Known limitations

- The whole group history is drawn at once; there is no windowing or lazy loading, so very large timelines will get slow.
- When many events fall within a few pixels the clusters cycle through many cards; usable, but busy at the top.
- Event dates are days, so two events on the same day cannot be ordered by time.
- No zoom out beyond three months; to see a whole year you scroll.
- The pinch zoom is not persisted between sessions.
