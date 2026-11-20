# 0003. Photos as private Cloudinary assets with signed URLs

**Status:** Accepted
**Date:** 2026-11-16 (recorded; decided when photos were first added)
**Affects:** [Photos](../features/photos.md), [Groups](../features/groups-and-membership.md),
[Adoptees](../features/adoptees.md); superseded in part by [0012](0012-direct-signed-uploads-for-video.md) if accepted

## Context

Photos are the heart of the app and they are **private memories of a friend group**. We need storage that does not lose files
when the server is redeployed, serves them quickly to phones, produces thumbnails, and does not make pictures publicly
guessable. A free tier is needed during development.

## Decision

- Store every picture in **Cloudinary** as an **`authenticated`** asset: it has no public address. The API builds **signed URLs** when it
  answers, one for a 400×400 thumbnail and one for the full-screen version (≤ 1600 px). The database stores only a
  reference (`publicId`, `version`, `format`).
- **Clean before storing**, twice: the app shrinks and strips metadata on the phone; the server decodes and re-encodes as a plain
  JPEG (≤ 2000 px), which proves it is a picture and removes EXIF (GPS, camera).
- **One class talks to Cloudinary**: `MediaStorage`. Replacing the provider, or switching to expiring URLs, means editing only
  that class.

## Alternatives considered

| Option | Why not |
|---|---|
| Image bytes in PostgreSQL | Bloats the database and backups; the server would have to serve every image |
| Files on the server's disk | Lost or duplicated on redeploy; no CDN; no thumbnails without extra code |
| S3 / Cloudflare R2 | Fine, but needs setup and its own thumbnail pipeline; Cloudinary resizes on the fly |
| Public Cloudinary URLs | Anyone who gets a link can see the photo, forever |

## Consequences

- **Good:** thumbnails on demand, a CDN, a free tier, privacy by default, a single replaceable class.
- **Bad:** signed URLs **do not expire**, so a leaked URL stays valid for that one image.
- **Bad:** uploads pass **through our API** and are read fully into memory. That is fine for photos of a few hundred KB, but it
  does not scale to large files, which is why video needs [0012](0012-direct-signed-uploads-for-video.md).
- **Bad:** free-tier limits (storage, bandwidth, transformations) bound how much the app can hold.
- **How to undo it:** reimplement `upload`, `delete` and the URL builders of
  [MediaStorage](../../loreapp/src/main/java/com/loreapp/loreapp/service/MediaStorage.java) for another provider and migrate the stored
  assets.

## Notes

The upload pipeline is in [ImageNormalizer](../../loreapp/src/main/java/com/loreapp/loreapp/service/ImageNormalizer.java) and
[MediaService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MediaService.java).
