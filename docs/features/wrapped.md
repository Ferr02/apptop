# Wrapped

> A yearly summary of the group, like a "year in review", played as a slideshow (like stories) with the year's songs in
> the background.

**Status:** Implemented
**Related decisions:** [0010 Wrapped is computed on demand](../decisions/0010-wrapped-computed-on-demand.md), [0015 Relevance score](../decisions/0015-relevance-score-for-wrapped.md)

## What the user sees

From the Group tab, *Wrapped 2026* opens a full-screen page (no tab bar). The header has the back arrow, a **mute button**
(only if the year has songs) and a year switcher (‹ 2026 ›). Below it, a **slideshow**; dark and light slides alternate:

1. **Title**: the year and the group's name.
2. **One slide per figure**: events and photos uploaded ("Entre tots heu fet **19** events").
3. **One slide per category**, with the winner's picture and name and the amount: busiest month, who goes to most events, who uploads
   most photos, who comments most, who gives most points to adoptees, the adoptee of the year, the adoptee with most
   masterclasses, who has most nicknames, and the most commented photo (with a *Veure l'event* button).

   *Taken out on purpose (2026-11-16): the total of chat messages, the total of comments, who writes most in the chat, who
   adopts most, and who gives most nicknames.*
4. **The event of the year**: the most relevant event, with its cover, date, the three reasons that weighed most ("3 cors · 3 de 5
   participants · 3 adoptats") and a *Veure l'event* button.
5. **Also relevant**: the next two events, as tappable rows with cover and reasons.
6. **The most loved photos**: up to 3 photos with their hearts and comments (tap to open the event).
7. **The soundtrack of the year**: the songs of the year's events with their covers (the one playing is highlighted).
8. **Goodbye**, with a button to watch it again.

**Controls.** A bar at the top for each slide fills in 6 seconds and then the next slide comes in by itself. Tap the right side
for the next slide, the left third for the previous one, **hold to pause**. The last slide stops and waits.

**Music.** The songs that the year's events had play one after another in the background, and start over after the last one.
The line at the bottom shows what is playing. The mute button silences it; leaving the page stops it.

## Rules

- The "year" is the calendar year, January to December, for the group the user is in (any member can open it).
- A **total or category with nothing to show is left out**, not shown as zero.
- **Ties show every winner** (the most commented photo shows at most 3).
- **Which date counts.** Events (and the busiest month) are counted by the event's own **date**; photos, comments, points and
  nicknames by the moment they were **recorded** (`createdAt`). An event dated last December but
  created in January counts as December for events and as January for its photos.
- **Relevant events and photos** are chosen by a score, see [decision 0015](../decisions/0015-relevance-score-for-wrapped.md).
  There is **no minimum**: an event with little activity can still appear if little is all there is. The slides are left out
  when there is nothing to rank. The interaction window (only the last 2–3 months) is not applied yet.
- The year parameter is optional (the current year) and must be between 2000 and 2100.
- People are shown by their **real username**, not by a nickname.
- Nothing is stored: it is recomputed on every request ([decision 0010](../decisions/0010-wrapped-computed-on-demand.md)).

## How it works

- [WrappedService](../../loreapp/src/main/java/com/loreapp/loreapp/service/WrappedService.java) runs one counting query
  per category through [WrappedRepository](../../loreapp/src/main/java/com/loreapp/loreapp/repository/WrappedRepository.java)
  and turns each result into a `Category` with its winner(s). The helper `category(...)` keeps the highest amount and
  every row that ties with it.
- The shape of the answer is [WrappedResponse](../../loreapp/src/main/java/com/loreapp/loreapp/dto/response/WrappedResponse.java)
  (a list of totals, a list of categories and a list of songs), so a new category needs no change in the app's layout code:
  the app makes one slide for whatever arrives.
- **Songs.** `WrappedService.soundtrack` takes the year's events that have a song (query `eventsWithMusic`, oldest first), lists a
  song only once even if several events chose it, and keeps at most **8**. Each entry has the 30-second preview URL, the title,
  artist, cover and the event it came from ([Music](music.md)).
- The page is [wrapped.page.ts](../../loreapp-mobile/src/app/pages/wrapped/wrapped.page.ts) (reached from the group page).
  It turns the answer into a list of slides (`buildSlides`), and the bars are a CSS animation: when the bar of the current slide
  finishes (`animationend`) the page moves to the next one, so there is no timer to manage; holding pauses the animation.
  Two transparent zones over the slide catch the taps (a press shorter than 250 ms is a tap). Music is a plain `Audio` element
  that moves to the next song when one ends. A tap is also what lets the phone start sound if it refused to at first.

## Data

Reads `events`, `event_media`, `comments`, `adoptees`, `adoptee_actions` and `nicknames`
([data-model.md](../data-model.md)). Chat messages and votes are not counted. Endpoint `GET /groups/{id}/wrapped?year=` ([api.md](../api.md)).

## Code

- Backend: [WrappedController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/WrappedController.java),
  [WrappedService](../../loreapp/src/main/java/com/loreapp/loreapp/service/WrappedService.java),
  [WrappedRepository](../../loreapp/src/main/java/com/loreapp/loreapp/repository/WrappedRepository.java),
  [WrappedResponse](../../loreapp/src/main/java/com/loreapp/loreapp/dto/response/WrappedResponse.java)
- App: [wrapped page](../../loreapp-mobile/src/app/pages/wrapped/wrapped.page.ts),
  [GroupService](../../loreapp-mobile/src/app/services/group.service.ts)

## Known limitations

- Cost grows with the group's activity, since nothing is cached.
- There is no sharing (a screenshot or a video of the slideshow) and no per-person Wrapped.
- **The music is not tied to the slide**: the songs play in order from the start, regardless of which slide is shown. Playing the
  song of the event that a slide is about (for example, the most commented photo's event) would need the slides to carry an event.
- The soundtrack is only the 30-second previews, in date order of their events, at most 8; with no event songs in the year the
  slideshow is silent and there is no mute button.
- The slides are fixed at 6 seconds each; a slide with a lot to read (many winners tied) is not given more time. Holding pauses it.
- Because winners are shown by real username, a nickname-heavy group sees names that differ from the rest of the app.
