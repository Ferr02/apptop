# Music

> An event can have one song. When the photos are viewed full-screen, a 30-second preview of the song plays in a loop. The
> year's songs are also the soundtrack of the [Wrapped](wrapped.md) slideshow.

**Status:** Implemented
**Related decisions:** [0007 Music through the backend](../decisions/0007-music-through-the-backend.md)

## What the user sees

- When **creating an event**, an optional *Música* field: a search box, a list of results (cover, title, artist), tap to choose.
- On the **event detail page**, a small line with the song's title and artist, only if there is one.
- If you created the event and its 48-hour window is open (never while it is a plan), a button *Afegir una cançó* / *Canviar la cançó*.
- Opening the **photo viewer** starts the song (looping) with a **mute button** while you look at the photos. Closing the
  viewer or leaving the page stops it.

## Rules

- **One song per event.**
- **Only the person who created the event** can set or change the song, and only during the **48 hours from the day of the
  event** (from midnight of that day; if the event was created later than that, for a day that had already passed, from the
  moment it was created). **While the event is a plan (a future date) nobody can set a song**, and the new-event form hides the
  music field then. After the 48 hours nobody can touch it.
- The audio is the **30-second preview** that Apple publishes for each song, so what plays is not chosen by us or by the user.
  Only songs that have a preview are offered.
- The app sends **only the track id**. The title, artist, cover, preview and link saved on the event are the ones the
  music service returns for that id, so a client cannot store arbitrary text or links.
- Searches need at least 2 characters (cut at 100) and return at most 8 songs.

## How it works

```mermaid
sequenceDiagram
    participant App
    participant API
    participant iTunes
    App->>API: GET /music/search?q=...
    API->>iTunes: search (or answer from cache)
    API-->>App: up to 8 songs
    App->>API: PUT /events/{id}/music  { trackId }
    API->>iTunes: lookup(trackId)
    API->>API: check creator, not a plan and the 48 h from the event's day, save title/artist/cover/preview/link
    App->>iTunes: plays previewUrl (viewer open)
```

- [MusicService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MusicService.java) calls the free iTunes Search
  API (no key), filters to real songs with a preview, and keeps answers **in memory for 10 minutes** (at most 200 entries)
  because iTunes limits request rates. Country is fixed to `ES`.
- [EventService](../../loreapp/src/main/java/com/loreapp/loreapp/service/EventService.java).`setMusic` enforces creator and
  window; the window length is the constant `MUSIC_WINDOW_HOURS`. `canSetMusic` in the event response tells the app
  whether to show the button.
- Playing happens in the [event detail page](../../loreapp-mobile/src/app/pages/event-detail/event-detail.page.ts)
  with a plain `Audio` element. The viewer is opened by a tap, which is what lets the phone allow sound to start. If the
  phone refuses to play, the failure is ignored and the viewer works silently.
- The picker is [MusicPickerComponent](../../loreapp-mobile/src/app/shared/music-picker.component.ts), also used in the
  new-event form.

## Data

Six `music_*` columns on `events` ([data-model.md](../data-model.md)). Endpoints `/music/search` and `/events/{id}/music`
([api.md](../api.md)).

## Code

- Backend: [MusicController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/MusicController.java),
  [MusicService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MusicService.java),
  [EventService](../../loreapp/src/main/java/com/loreapp/loreapp/service/EventService.java),
  [MusicResponse](../../loreapp/src/main/java/com/loreapp/loreapp/dto/response/MusicResponse.java),
  [SetEventMusicRequest](../../loreapp/src/main/java/com/loreapp/loreapp/dto/request/SetEventMusicRequest.java)
- App: [MusicPickerComponent](../../loreapp-mobile/src/app/shared/music-picker.component.ts),
  [MusicService](../../loreapp-mobile/src/app/services/music.service.ts),
  [event-detail page](../../loreapp-mobile/src/app/pages/event-detail/event-detail.page.ts)

## Known limitations

- Only 30-second previews: the song cannot be played in full and the user cannot choose which part plays.
- The preview URL is stored at the time of choosing; if Apple changes it, that event's audio stops working until the song is
  set again (which is blocked after the 48 h window).
- The cache lives in the server's memory and is lost on restart; with several server instances each would keep its own.
- Availability and results depend on a third-party service with no agreement; it could change or limit use.
- The music is tied to *viewing photos*: an event with no photos never plays it.
