# 0007. Music search and storage go through the backend (iTunes)

**Status:** Accepted
**Date:** 2026-11-16 (recorded; decided when the music feature was designed)
**Affects:** [Music](../features/music.md), [Events](../features/events.md)

## Context

An event can have a song that plays while its photos are viewed. We need a catalogue to search, a way to play a short clip, and no
cost or approval process for what is a small feature in a friends' app.

## Decision

- Use the **free iTunes Search API** (no key). It returns songs with a 30-second preview URL and a cover.
- **The app never calls iTunes.** It asks our backend (`/music/search`), which calls iTunes, filters to real songs with a preview, and
  caches answers in memory for 10 minutes.
- When choosing a song, the app sends **only its track id**. The server looks the id up again and **stores what iTunes returns**
  (title, artist, cover, preview, link) on the event. A client therefore cannot store arbitrary titles or links.
- Only the event's creator can set it, during the first 48 hours.

## Alternatives considered

| Option | Why not |
|---|---|
| Spotify or other catalogues | Need developer keys and often user authorisation or review; heavier than the feature deserves |
| YouTube / video links | Not a clean audio source to play inside the app, and terms of use are stricter |
| Letting people upload their own audio | Storage, copyright and moderation problems |
| Calling iTunes straight from the app | Cannot control what is stored, no cache (iTunes rate-limits), and swapping the provider would need an app release |

## Consequences

- **Good:** no keys, no cost, no approval; provider replaceable without touching the app; stored data can be trusted.
- **Bad:** only 30-second previews, which nobody chooses; the feature depends on an unguaranteed third-party service.
- **Bad:** stored preview URLs can become invalid; after the 48-hour window nobody can fix the song.
- **Bad:** the cache is per server instance and lost on restart.
- **How to undo it:** reimplement [MusicService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MusicService.java) (`search` and `lookup`);
  the app and the data model do not change.
