# Timeline

> The home screen: a vertical time axis with "today" at the top and the past going down, with each event as a card
> hanging off the line at the height of its date.

**Status:** Implemented
**Related decisions:** [0013 Timeline positions are true to time](../decisions/0013-timeline-positions-true-to-time.md),
[0009 Ionic, Capacitor and zoneless Angular](../decisions/0009-ionic-capacitor-zoneless.md)

## What the user sees

- **Floating look.** The background is light along the line and darker towards the sides (the same from top to bottom), with a faint grid that does not scroll, and the
  cards cast a wide, soft shadow.
- **Pile of photos.** A card shows sheets under it according to how many photos its event has: 0 or 1 none, 2 or 3 one,
  4 to 6 two, 7 to 10 three (`STACK_FROM` in `tab1.page.ts`). A card shared by several events shows the one in front.
- A salmon dot at the top is **today**. A thick black vertical line runs down from it; small ticks mark every week.
- Each event is a **square marker on the line**, a short connector, and a **card** with the date and title (on the event's
  first photo, darkened, when it has one). Cards alternate between the right and the left of the line.
- The background is divided into **bands, one per calendar month**, alternating the page grey and a slightly darker grey.
  Dashed lines labelled with the year mark each New Year.
- **Pinch with two fingers** to zoom: from five days to three months on screen. The short black bar under the header
  shows the zoom level. The zoom starts so that **exactly one month fits the screen**: the same day of the previous month falls at
  the bottom edge, with today's dot at the top.
- When two events are close in time their cards would overlap: they **take turns** coming to the front every three
  seconds. The marker of the card in front is normal size, the ones hidden behind it are a little smaller.
- Tap the card in front to open the event. Tap a hidden card to bring it to the front (it stays there for six seconds).
- Scroll far enough down that "today" leaves the screen and a black **round arrow** appears at the top; tapping it
  scrolls back to the present.
- **Past and future.** There are no buttons: you go from one to the other **only by dragging** (see below). The past is the default.
  In the **future** mode the dot is at the bottom, the plans go up from it on a
  **lighter salmon line**, and scrolling up goes further into the future. Tapping the chosen button again brings "today" back.
- **Dragging the dot.** At the top of the past (or the bottom of the future), dragging the finger towards the other side
  moves the timeline with **resistance**; after a short drag the dot **comes loose** and follows the finger. Let go anywhere short of an end
  and **it stays right there** (plans above, past below), free to be dragged up and down: nothing pulls it. Only if it
  actually reaches the top (past) or the bottom (future) does it lock there (that button lights up). Let go before it comes loose and it springs back.
- **Search by filters** (round button at the bottom left). For now there is one filter, **Temps**: a year and a month,
  each with its two arrows (the month ones carry over to the next year). **The timeline goes there as you change them.** The
  window opens to the right of the button, over the new-event button, on the month being shown. In the past
  the month's last day goes to the top; in the future its first day goes to the bottom. The choice stays between the oldest event and the furthest
  plan; a month with events is highlighted. (It
  replaces the old "visualization mode" that hid the header and the tab bar.)
- **Day dots.** Zoomed in enough (30 px per day or more, about three weeks on screen) every day has a small dot on the line.
  **Holding** a day (half a second, within 28 px of the line) opens the new-event form with that date: a past day or today makes
  an event, a future one a [plan](events.md). The day is worked out from where the finger is (`startLongPress`).
- **Month names.** At the left, resting on the change of background colour where each month begins (its 1st), in small capitals;
  with the year only if it is not this one. They are part of the background, so a card can cover one.
- Plan cards show how many are going ("27 NOV · 3 HI VAN").
- The header has the app icon, the title, the **group selector** (the group's photo, zoomed in, and its name) and the
  "+" that opens the new-event form ([events](events.md)).

## Rules

- **Vertical position is proportional to time**: `y = nowY + (days ago) × pixelsPerDay`. A week without events is a long
  empty stretch, which is the point.
- **Zoom range**: `pixelsPerDay` goes from *(usable height ÷ 91)* (three months fit the screen) to *(usable height ÷ 7)*
  (five days fit). The default is **one calendar month back from today** at the bottom of the screen (`oneMonthPxPerDay`: the same
  day of the previous month, or the last day of it when that month is shorter, so it is 28 to 31 days depending on the month),
  i.e. `(visible height − today's position) ÷ days in that month` pixels per day. Changing group resets it.
- **One card per side**, so two cards can stand side by side. Events are placed newest first; each takes the first side
  (alternating right/left) where it does not collide with the previous card. If both are busy it takes the side whose last
  card is furthest away.
- **Card size.** The width is what is left of half the screen (`--card-w`: 50vw minus `$connector` and the 16 px margin to the
  screen edge, `$edge`; about 173 px on a 411 px screen). The **height follows the zoom**: as tall as one day is on screen
  (minus 4 px), so consecutive days do not touch, and never under 80 px (`MIN_CARD_HEIGHT`). Fully zoomed in the screen shows
  five days (`MAX_ZOOM_DAYS`) and cards are about 110 px tall on a Pixel 8. The dot's anchors leave room for that tallest card. (Until 2026-11-30 there were two narrower lanes per side.)
- **Same day, no free side:** events of the same day that find both sides taken **share one card**, and the card
  rotates between them (small dots at its foot show how many).
- **Clusters.** Consecutive cards of the same side that overlap form a cluster. Every cluster cycles through all its
  events; the left and right sides start one step apart so they do not all flip at the same moment.
- **Month shading** depends on the calendar month's parity (`year × 12 + month`), not on screen position, so a month
  keeps its shade as the days pass. The current month is the page colour.
- **Days are signed**: positive in the past, 0 today, negative for plans. `nowY` is the dot in timeline coordinates: near the
  top in the past mode (`topOffset`), and in the future mode high enough for the furthest plan, at least the screen height
  minus the room for the buttons (`bottomOffset`). The zoom is shared by both modes and always computed from `topOffset`.
- **Both sides are always laid out.** The `.timeline` box clips (`overflow: hidden`) and holds a `.tl-track` that is moved with a
  transform while pulling or animating; the side not chosen lies outside the box and only shows then. Its cards are also hidden
  at rest (`.other`), so neither mode shows the other side's events near the dot. Today's events show in both.
- **Sides, past and future.** The past is placed going down from today; the plans going up, each side starting from its card
  nearest to today, so a plan for tomorrow does not land on today's event. Clusters are then formed over all the cards.
- **Inertia** (`startGlide`): letting go of a loose dot while moving keeps the timeline sliding and slowing down
  (`GLIDE_TAU_MS`) within the two anchors; it locks only if it gets to one. Touching it stops it where it is.
- **Dragging** (`movePull`, `endPull`): anchored, the first 70 px of the finger move the dot only 35 % (`PULL_RELEASE`,
  `PULL_RESISTANCE`), then 1:1. The dot stays between its two anchors. It is anchored only if it is left at an anchor
  (`ANCHOR_TOLERANCE`, 1 px for rounding); otherwise the mode is `free`: no native scroll, `nowY` is where it was dropped, and no card
  is hidden. To scroll further back or ahead, take the dot to an anchor. Two fingers still zoom (and cancel a drag).

## How it works

All of it lives in [tab1.page.ts](../../loreapp-mobile/src/app/tab1/tab1.page.ts); the geometry is repeated in
[tab1.page.scss](../../loreapp-mobile/src/app/tab1/tab1.page.scss) (card size and margins) and **the two must stay in
step** (the code says so next to each constant).

1. `loadTimeline()` fetches the events; `computeLayout()` turns them into pixel positions.
2. `buildCards()` assigns sides and groups cards into clusters; `updateRotation()` chooses which event is in front.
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

## Where "today" locks

Dragging past the end of the scroll pulls the dot loose; taken all the way to an end it locks there (the dot grows to announce it),
dropped anywhere else it stays. Top: just under the zoom bar, leaving half a card. Bottom (future): half a card above the bottom
edge, level with the two round buttons. When the dot is scrolled out of sight, a round arrow at that end brings it back.
