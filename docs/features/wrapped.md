# Wrapped

> A yearly summary of the group, like a "year in review", played as a slideshow (like stories) with the year's songs in
> the background.

**Status:** Implemented
**Related decisions:** [0010 Wrapped is computed on demand](../decisions/0010-wrapped-computed-on-demand.md), [0015 Relevance score](../decisions/0015-relevance-score-for-wrapped.md)

## What the user sees

From the Group tab, *Wrapped 2026* (for now **only for the administrator of the group**) opens a full-screen page (no tab bar). The
header has the back arrow, a **mute button** (only if the year has songs) and a year switcher (‹ 2026 ›).

Below it, a **slideshow of the year's best photos**: **one photo per slide**, up to 8, best first, at most 2 per event.
At the top left of each slide is the name of the event the photo belongs to (tap it to open the event); at the bottom left, the
photo's hearts and comments. Which photos are shown is decided by an algorithm, see
[How the photos are chosen](#how-the-photos-are-chosen).

**Whole photos, and TV mode.** A photo is never cropped: it is shown whole, over a blurred copy of itself where its shape does not match the
screen's, between a top band (progress bars, event name) and a bottom one (hearts, song). With the phone **sideways** the page
header and the phone's status and navigation bars disappear (leave with the system's back button or gesture) and the texts grow, so it can be watched on a TV by mirroring
the phone's screen. While the page is open the screen is asked to stay on (Screen Wake Lock, where the phone supports it).

**The group photo.** If a photo of the year is marked as the group photo ([photos](photos.md)), it is added as the **last slide**
("Tots junts"), so that everybody appears in the Wrapped, even if the algorithm would not have chosen it (if it was already among the best
photos, it moves to the end). The response carries it as `groupPhoto`.

*Taken out of the slideshow on purpose (2026-11-16): the title, the figures, the categories, the events, the soundtrack slide and the
goodbye. The server still calculates the totals, categories, `topEvents` and songs, but the app only draws the photos (and plays the
songs in the background).*

**Controls.** A bar at the top for each slide fills in 6 seconds and then the next slide comes in by itself. Tap the right side
for the next slide, the left third for the previous one, **hold to pause**. The last slide stops and waits.

**Music.** The songs that the year's events had play one after another in the background, and start over after the last one.
The line at the bottom shows what is playing. The mute button silences it; leaving the page stops it.

## Rules

- The "year" is the calendar year, January to December, for the group the user is in (any member can open it).
- A **total or category with nothing to show is left out**, not shown as zero.
- **Ties show every winner** (the most commented photo shows at most 3).
- **The year so far.** The photos are chosen among the photos of events **up to today** (a plan that has not happened yet is not in it).
- **Which date counts.** Events (and the busiest month) are counted by the event's own **date**; photos, comments, points and
  nicknames by the moment they were **recorded** (`createdAt`). An event dated last December but
  created in January counts as December for events and as January for its photos.
- **The photos** are chosen by the algorithm of [How the photos are chosen](#how-the-photos-are-chosen)
  ([decision 0016](../decisions/0016-photo-selection-algorithm.md)). There is **no minimum**: a photo does not need a heart or a
  comment to be chosen. With no photos in the year the slideshow is empty ("Encara no hi ha fotos destacades").
  The **events** (`topEvents`, no longer drawn by the app) still use the older score of
  [decision 0015](../decisions/0015-relevance-score-for-wrapped.md).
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
- **Photos.** `WrappedService.topPhotos` loads, in a few queries, every photo of the year's events with its hearts (who gave how many),
  its comments (who wrote each, on the photo and on its event), who appears and whether its event was planned, and passes it all to
  [WrappedAlgorithmService](../../loreapp/src/main/java/com/loreapp/loreapp/service/WrappedAlgorithmService.java), which decides
  ([How the photos are chosen](#how-the-photos-are-chosen)). The method is transactional (read only) because the participants of the
  events are loaded lazily.
- The page is [wrapped.page.ts](../../loreapp-mobile/src/app/pages/wrapped/wrapped.page.ts) (reached from the group page).
  It turns the answer into a list of slides (`buildSlides`), and the bars are a CSS animation: when the bar of the current slide
  finishes (`animationend`) the page moves to the next one, so there is no timer to manage; holding pauses the animation.
  Two transparent zones over the slide catch the taps (a press shorter than 250 ms is a tap). Music is a plain `Audio` element
  that moves to the next song when one ends. A tap is also what lets the phone start sound if it refused to at first.

## Data

Reads `events`, `event_media`, `photo_hearts`, `comments`, `adoptees`, `adoptee_actions` and `nicknames`
([data-model.md](../data-model.md)). Chat messages and votes are not counted. Endpoint `GET /groups/{id}/wrapped?year=` ([api.md](../api.md)).

## Code

- Backend: [WrappedController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/WrappedController.java),
  [WrappedService](../../loreapp/src/main/java/com/loreapp/loreapp/service/WrappedService.java),
  [WrappedRepository](../../loreapp/src/main/java/com/loreapp/loreapp/repository/WrappedRepository.java),
  [WrappedResponse](../../loreapp/src/main/java/com/loreapp/loreapp/dto/response/WrappedResponse.java)
- App: [wrapped page](../../loreapp-mobile/src/app/pages/wrapped/wrapped.page.ts),
  [GroupService](../../loreapp-mobile/src/app/services/group.service.ts)

## December reminder

[GroupPhotoReminderService](../../loreapp/src/main/java/com/loreapp/loreapp/service/GroupPhotoReminderService.java) checks every ten
minutes. From **10:00 on 1 December** (`group-photo.reminder-time`) it sends a push notification to **every member** of each group that has
no photo marked as the group photo among the year's events, once per group and year (`lore_groups.group_photo_reminder_year`). A server that
was off on 1 December sends it as soon as it is back, while it is still December. Tapping it just opens the app.

## Known limitations

- Cost grows with the group's activity, since nothing is cached.
- There is no sharing (a screenshot or a video of the slideshow) and no per-person Wrapped.
- **The music is not tied to the slide**: the songs play in order from the start, regardless of which slide is shown. Playing the
  song of the event that a slide is about (for example, the most commented photo's event) would need the slides to carry an event.
- The soundtrack is only the 30-second previews, in date order of their events, at most 8; with no event songs in the year the
  slideshow is silent and there is no mute button.
- The slides are fixed at 6 seconds each; a slide with a lot to read (many winners tied) is not given more time. Holding pauses it.
- Because winners are shown by real username, a nickname-heavy group sees names that differ from the rest of the app.

## How the photos are chosen

The choice is made by [WrappedAlgorithmService](../../loreapp/src/main/java/com/loreapp/loreapp/service/WrappedAlgorithmService.java).
It touches no database: it receives the candidate photos and returns the chosen ones, so it is tested on its own
(`WrappedAlgorithmServiceTest`). The code is commented line by line in Catalan on purpose, so that it can be modified by hand.
Every number that can be tuned is a named constant at the top of the class.

### The rule that repeats: what a person does is worth less each time they do it

If a person has done something `N` times, each time is worth **`1/√N`**: each one is worth less, but in total they add up more
(`N · 1/√N = √N`). `N` is not counted the same way in the three parts (below).

### The score of a photo

**score = 1.0 × hearts + 0.5 × comments + 1.0 × presence**, and, if the photo's event was **planned**, **everything × 1.10**.

| Part | Added per person | What `N` counts |
|---|---|---|
| **Hearts** (only photos have them) | `hearts that person gave to this photo × 1/√N` | all the hearts that person gave **in the year** (a level counts as that many) |
| **Comments** (the photo's own **and** its event's) | per person: `√n`, where `n` = the comments they wrote on the photo **plus** on its event, **at most 3** | **per photo**: there is no counter for the year |
| **Presence** (who appears) | `1/√N` per person who appears in the photo | the **events** where that person appears in the year (10 photos of one event count as 1) |

Details:

- **Hearts.** Each member's heart on a photo has a level from 0 to 5, and a level counts as that many hearts. A person who has given 1 heart in the whole year gives it full value (1.0);
  one who has given 16 gives each a value of 0.25 (4 in total). Own hearts count. The scale is absolute (not divided by the size of the
  group), there is no effect of time, and a higher level is not worth more than its number.
- **Comments.** A comment on the **event** (its thread) counts for **every** photo of that event, exactly like a comment on the photo
  itself; both go to the same list of the person for that photo. From the 4th comment of a person on a photo (counting both kinds) nothing
  adds up. Each comment is worth `1/√n`, so a person gives 1.00, 1.41 or 1.73 for 1, 2 or 3 comments. **Different people add up**:
  three people with one comment each give 3.00, one person with three comments gives 1.73. The result is then multiplied by **0.5**
  (comments count half of what hearts count), after being calculated.
- **Presence.** "Who appears" is passed in by the caller. Today it is the **participants of the photo's event** (the app does not
  tag people in photos), so all the photos of one event share the same presence and events with more participants add more. With photo
  tags, only the tagged people would be passed and the algorithm would not change. A group photo adds up the weight of everyone in it.
- **Planned events.** An event is planned if it was **created before its own day** (`PlanReminderService.wasPlan`). Its photos get
  `PLANNED_BONUS` = **+10 %** on the final score. It is a percentage, so a photo with score 0 stays at 0.
- There is **no minimum**: a photo does not need a heart or a comment, and there is no logarithm.

### Choosing

1. Compute the score of every photo.
2. Sort from highest to lowest (**ties: the lowest photo id**, so the result is always the same for the same data).
3. Pick from the top, **at most 2 per event**, until there are **8**.

### Parameters

| Constant | Value | What it does |
|---|---|---|
| `HEARTS_WEIGHT` | 1.0 | weight of the hearts part |
| `COMMENTS_WEIGHT` | 0.5 | weight of the comments part |
| `PRESENCE_WEIGHT` | 1.0 | weight of the presence part (the most delicate one: tune it with real data) |
| `PLANNED_BONUS` | 0.10 | extra for photos of planned events |
| `MAX_VALID_COMMENTS` | 3 | comments of a person that count in a photo |
| `weight(N)` | `1/√N` | the repeated rule |
| `MAX_TOP_PHOTOS` / `MAX_PHOTOS_PER_EVENT` | 8 / 2 | in `WrappedService` |

### Example (3 people, 3 events)

Marta, Pau and Laia; the photos F1 (Pau and Laia appear, hearts from Marta ×2 and Laia ×1), F2 (Pau, a heart from Marta) and F3 (Marta,
hearts from Pau ×2 and Laia ×2). Marta has given 2 hearts in total (each worth 0.71), Laia 3 (0.58), Pau 2 (0.71); Laia appears in 1 event
(1.00), Pau in 2 (0.71), Marta in 1 (1.00). F1 gets hearts `2 × 0.71 + 1 × 0.58 = 2.00`, presence `0.71 + 1.00 = 1.71`; so the score of F1 is
3.71, with no comments. Marta's heart on F2 weighs `0.71` and the presence is `0.71`: 1.42. A photo whose event had two comments from two
different people adds `(1 + 1) × 0.5 = 1.0` to every photo of that event.

### Limits and ideas

- **Who appears** is a proxy (the participants of the event). Photo tags would make presence exact.
- The balance between the three parts depends on `PRESENCE_WEIGHT` and the size of the group; it should be checked with real photos
  and with a few friends choosing their favourites by hand.
- Ideas written at the end of the class: a different `weight()`, a fixed list of values for the comments, a second heart worth more,
  a *dynamic* presence (greedy coverage, so that everyone appears), time and diversity (MMR).
- The previous scoring of photos (`EventRanking.rankPhotos`) is no longer used and is kept with its tests.
