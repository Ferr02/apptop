# Photos

> Members add photos to an event. They are stored privately in the cloud, shown as thumbnails and in a full-screen viewer,
> and can be commented one by one.

**Status:** Implemented (photos only; videos are only a [proposal](../decisions/0012-direct-signed-uploads-for-video.md))
**Related decisions:** [0003 Private photos on Cloudinary](../decisions/0003-private-photos-on-cloudinary.md),
[0012 Direct signed uploads for video](../decisions/0012-direct-signed-uploads-for-video.md) (proposed)

## What the user sees

- In the event form or the event detail page: choose one or several pictures (up to **10 per event**), see tiny previews,
  upload.
- The detail page shows a grid of thumbnails with a comment counter and a **heart counter** on each. Tapping one opens the
  **full-screen viewer** (pinch to enlarge, drag to move around; while enlarged, swiping does not change photo; where the
  picture does not fill the screen, a blurred copy of it fills the rest), where the event's song plays ([music](music.md)) and the photo can be commented and given hearts.
- **Hearts.** In the viewer, one heart that **fills by tapping fast**, in five levels: rosa clar, rosa, coral, roig and roig
  daurat (1, 4, 9, 17 and 28 taps from empty). Between taps what is on the way to the next level slides back, faster the higher
  you are; a level reached is kept. When it settles the whole heart takes that colour. **Holding** it for a second shrinks it a little and then takes it off: it turns white at once and gets its size back; letting go earlier changes nothing. Next to it,
  **"Total"** (everybody's levels added up). On the grid, a tile shows the photo's total, with a filled red heart if you gave one.
  The event's header says **"N cors en total"**: the hearts of all its photos.
- The uploader and the group administrator see a delete option and a **people button** to mark the photo as the **group photo** (everybody in
  the group appears in it). A marked photo says "Foto de grup (hi som tots)". It is used by the December reminder and the [Wrapped](wrapped.md).
- The first photo of an event is its **cover** on the timeline card.

## The viewer

A tap on a photo opens [event-viewer](../../loreapp-mobile/src/app/viewer/event-viewer.component.ts). Sideways goes through the
event's photos; **up and down goes through the group's events that have photos** (finger up: older; down: newer). The top
The photo fills the screen; at the bottom there are only a small heart and a comment button, which opens the
comments in a panel. The top, over the photo, shows how long ago it was, the title and the date; tapping it opens that event. Closing it from an event leaves you on the
event you were looking at. Up and down is not taken while the picture is enlarged.

The **Memories tab** ([memories.page.ts](../../loreapp-mobile/src/app/pages/memories/memories.page.ts)) is the same viewer
opened on a **random event** of the selected group, with the music muted. It jumps again each time the tab is entered or its
icon is tapped, but not after going to look at the event. Events of the last 14 days and the last ten offered are avoided
while there are others ([memories.service.ts](../../loreapp-mobile/src/app/services/memories.service.ts)).

## Rules

- **Group photo.** Marked by hand (the app does not tag people, so it cannot know who appears). Only the uploader or the group admin can
  mark or unmark it (tagging people in photos could replace the mark in the future). Several can be marked; the Wrapped uses the newest.

- Maximum **10 photos per event**; uploading more fails and nothing is stored.
- Any member can add photos to any event of the group.
- Only **the uploader or the group admin** can delete a photo. Deleting a photo removes its comments and hearts too.
- **Hearts**: each member gives a photo a heart of **level 1 to 5** (or none); they can raise it or take it off at any time. Any
  member can heart any photo, their own included. Everybody sees the totals (the sum of the levels); your own level is yours.
  Anything outside 0 to 5 is refused. Hearts given before the levels existed (1 or 2) count as levels 1 and 2.
- All pictures of the app (event photos, profile pictures, group photos, adoptee photos) go through the same pipeline.

## How it works

```mermaid
sequenceDiagram
    participant App
    participant API
    participant C as Cloudinary
    App->>App: shrink to ≤ 1600 px JPEG, drop metadata (canvas)
    App->>API: multipart upload
    API->>API: decode, rescale ≤ 2000 px, re-encode JPEG 0.85 (drops EXIF)
    API->>C: upload as "authenticated" asset
    C-->>API: publicId, version, format, size
    API->>API: save EventMedia
    API-->>App: thumbnail + full signed URLs
    App->>C: load images by signed URL
```

Two independent clean-ups happen on purpose:

1. **On the phone** ([image.ts](../../loreapp-mobile/src/app/utils/image.ts)): the picture is drawn on a canvas and
   re-exported as JPEG at most 1600 px wide. A 5–10 MB photo becomes a few hundred KB, saving mobile data, and GPS
   and camera metadata disappear.
2. **On the server** ([ImageNormalizer](../../loreapp/src/main/java/com/loreapp/loreapp/service/ImageNormalizer.java)):
   whatever arrives is decoded as an image (proving it is one), scaled to at most 2000 px and written again as a plain
   JPEG. Even a client that forgot step 1 cannot leak metadata or upload something that is not a picture.
   A picture over 40 megapixels is refused.

**Storage.** [MediaStorage](../../loreapp/src/main/java/com/loreapp/loreapp/service/MediaStorage.java) is the only class
that talks to Cloudinary. Assets are `authenticated`: they have **no public URL**, only signed ones the API creates
when it builds a response. Folders: `loreapp/group-{id}` (event photos), `.../cover` (group photo), `.../adoptees`,
`loreapp/users/user-{id}`.

**URLs.** For each photo the API returns a *thumbnail* (400×400, cropped to fill with automatic gravity) and a *full* version
(at most 1600 px wide), both with automatic quality.

**Consistency.** [MediaService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MediaService.java).`upload` normalises
**every** file first, uploads one by one, and if anything fails half-way it deletes what already went up and the rows
saved, so no orphan files stay in the cloud. Replacing a profile or group photo uploads the new picture first and
deletes the old one afterwards.

### Hearts

[MediaService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MediaService.java).`setHearts` stores one row per (photo, member)
in `photo_hearts` ([PhotoHeart](../../loreapp/src/main/java/com/loreapp/loreapp/entity/PhotoHeart.java)); 0 deletes it. It answers with
the member's hearts, the photo's total and the event's total, so the screen updates without reloading. Listing the photos computes
the totals and the viewer's own hearts for the **whole event in one query**, and the timeline's per-event total comes from another single
query, so showing hearts adds no per-photo queries. In the app, the tapping is in
[HeartFillComponent](../../loreapp-mobile/src/app/shared/heart-fill.component.ts) (thresholds and slide-back speeds are constants
there); `setHearts` in the [event detail page](../../loreapp-mobile/src/app/pages/event-detail/event-detail.page.ts) saves each level
reached, one request at a time. The vibration needs the `VIBRATE` permission on Android.

### Comments on photos

Each photo has its own thread (`/media/{id}/comments`). They are stored in the same `comments` table as event comments,
with the `media` column set. The viewer shows the thread of the photo being looked at.

## Data

Tables `event_media`, `comments` and `photo_hearts` ([data-model.md](../data-model.md)). Endpoints `/events/{id}/media`, `/media/{id}`,
`/media/{id}/comments` and `/media/{id}/hearts` ([api.md](../api.md)). Limits: 8 MB per file and 50 MB per request in
[application.properties](../../loreapp/src/main/resources/application.properties).

## Code

- Backend: [MediaController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/MediaController.java),
  [MediaService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MediaService.java),
  [MediaStorage](../../loreapp/src/main/java/com/loreapp/loreapp/service/MediaStorage.java),
  [ImageNormalizer](../../loreapp/src/main/java/com/loreapp/loreapp/service/ImageNormalizer.java),
  [EventMedia](../../loreapp/src/main/java/com/loreapp/loreapp/entity/EventMedia.java),
  [MediaResponse](../../loreapp/src/main/java/com/loreapp/loreapp/dto/response/MediaResponse.java)
- App: [image.ts](../../loreapp-mobile/src/app/utils/image.ts) (shrink),
  [event-detail page](../../loreapp-mobile/src/app/pages/event-detail/event-detail.page.ts) (grid, viewer, upload, delete),
  [Timeline page](../../loreapp-mobile/src/app/tab1/tab1.page.ts) (photos in the new-event form),
  [PhotoViewerComponent](../../loreapp-mobile/src/app/shared/photo-viewer.component.ts)

## Known limitations

- **Photos only.** Videos are not supported; the design for them is in
  [decision 0012](../decisions/0012-direct-signed-uploads-for-video.md).
- Every upload goes **through the API** and the file is read fully into memory (`file.getBytes()`). Fine for ~300 KB
  photos; it would not scale to large files.
- Signed URLs do not expire (they are signed, not time-limited). Anyone who obtains a URL can open that one image.
- Comment counts are queried per photo (N+1) when the grid is built.
- No re-ordering of photos and no choice of which one is the cover.
- **Hearts are not shown on the timeline cards** (only on the event page), and nobody can see *who* gave the hearts of a photo,
  only the total and their own. Hearts do not appear in the [Wrapped](wrapped.md) either.
- No notification when someone hearts your photo.

## Viewer layout

Under the photo: your hearts and the totals, with **Pujada per** at the right edge. The **comments are folded** behind a
button with their number ("Comentar" when there are none); opening it shows them and the text box. They fold again each time
the viewer is opened (swiping between photos keeps the choice).
