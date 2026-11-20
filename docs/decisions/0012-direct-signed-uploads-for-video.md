# 0012. Videos: direct signed uploads to Cloudinary, limited to 15 seconds

**Status:** **Proposed** (not implemented)
**Date:** 2026-11-16
**Affects:** [Photos](../features/photos.md) (would extend it), [Music](../features/music.md), [Timeline](../features/timeline.md);
extends [0003](0003-private-photos-on-cloudinary.md)

## Context

The project owner wants members to be able to upload **short videos**, "like an Instagram story": 15 seconds. They want the
approach that is **most scalable**, so that allowing more time later means changing as little as possible.

Today every upload goes through the API, which reads the whole file into memory and has an 8 MB limit
([0003](0003-private-photos-on-cloudinary.md)). A 15-second phone video is roughly 15–30 MB at 1080p (more at 4K), so the current path
does not fit.

## Decision (proposed)

1. **One place for the limits.** Properties `media.video-max-seconds` (15), `media.video-max-mb` and `media.max-videos-per-event`.
   An endpoint `GET /api/config/media` exposes them and **the app reads them** instead of hard-coding "15". Raising the limit is
   changing one value; no app release.
2. **The app uploads straight to Cloudinary** with a **signature** issued by the API.
   1. The app asks `POST /events/{id}/media/signature`. The server checks membership and the event's video count.
   2. It returns the upload parameters and a signature made with the Cloudinary secret. The signed parameters include the folder, the
      `authenticated` type and an **incoming transformation that caps the duration**, so the client cannot remove the limit.
   3. The app sends the file to Cloudinary directly, showing progress. The API never handles the bytes.
   4. The app reports the result with `POST /events/{id}/media`; the server **asks Cloudinary for the real duration, size and format**
      (it does not trust the client) before saving, and deletes the asset if it does not comply.
3. **The app checks first**: it reads the video's duration from its metadata and refuses an over-long one *before* uploading.
4. **Model**: `EventMedia` gains a type (photo/video), the duration and the size. `MediaStorage` builds URLs by type, adds a poster frame
   and serves MP4/H.264 for compatibility.
5. **Playback**: the viewer plays video; **the event's song is paused** while a video plays. Timeline cards may loop a muted clip.
6. **Upgrade path**: replace "the app reports the result" with a Cloudinary **webhook**, so the state never depends on the app
   reaching the server again.

## Alternatives considered

| Option | Why not |
|---|---|
| Keep uploading through the API (simple version, ≤ ~30 MB) | Quick, and fine to try, but memory and timeouts bite as soon as videos grow; raising the duration would mean reworking the upload path |
| Another storage/video service (Cloudflare R2/Stream, Mux) | Possible and sometimes cheaper, but adds a second provider; `MediaStorage` keeps this option open |
| Trimming on the phone with a native editor plugin | Added native complexity; start by refusing over-long videos and asking the user to trim in their gallery |
| Silently trimming over-long videos | Surprising; the incoming transformation is kept only as a safety net |

## Consequences

- **Good:** the server never carries video bytes; limits are changed in one place; the duration cannot be bypassed from the client; the
  same pattern is what professional services use (presigned/direct uploads).
- **Bad:** roughly two to three times the work of the simple version (signature and registration endpoints, progress UI, poster and
  playback).
- **Bad:** an upload interrupted by closing the app is lost (a background-upload plugin would be needed to avoid it).
- **Bad:** video costs more in Cloudinary credits (storage, transformation, bandwidth) than photos; a per-event cap is part of the design.
- **Open questions:** maximum videos per event; whether a video may be an event's cover on the timeline; maximum size.

## Notes

Order of work proposed: config + endpoint → signature + registration → model and `MediaStorage` → upload UI with progress and viewer
→ the features that make video worthwhile (an "event story" with the song, looping clips on timeline cards, attaching a clip when
scoring an adoptee). See [roadmap](../roadmap.md).
