# API reference

Base path `/api`. JSON in and out, except uploads (`multipart/form-data`). Every endpoint needs
`Authorization: Bearer <jwt>` except `/api/auth/**`. Errors are `{ "message": "..." }`
([backend.md](backend.md#error-handling)).

"Member" means a member of the group the resource belongs to. "Admin" means the group's `ADMIN`.
The controllers are in [controller/](../loreapp/src/main/java/com/loreapp/loreapp/controller); each row names the feature
document that explains the rules behind it.

## Authentication — [features/authentication.md](features/authentication.md)

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| POST | `/auth/register` | anyone | `username`, `email`, `password` (≥ 6) | token, user id, username, email |
| POST | `/auth/login` | anyone | `email`, `password` | same |
| POST | `/auth/forgot-password` | anyone | `email` | nothing (always the same answer) |
| POST | `/auth/reset-password` | anyone | `email`, `code`, `newPassword` | nothing |

## Users and profile — [features/groups-and-membership.md](features/groups-and-membership.md#profile-and-search)

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| GET | `/users/me` | me | – | my profile |
| PUT | `/users/me` | me | `description` | my profile |
| POST | `/users/me/photo` | me | multipart `file` | my profile |
| GET | `/users?search=` | any user | text | up to 20 users |

## Groups and membership — [features/groups-and-membership.md](features/groups-and-membership.md)

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| POST | `/groups` | any user | `name`, `description` | the group (caller becomes `ADMIN`) |
| GET | `/groups` | me | – | my groups |
| GET | `/groups/search?name=` | any user | text | groups, with my relation (`MEMBER`/`PENDING`/`NONE`) |
| GET | `/groups/{id}` | member | – | the group |
| GET | `/groups/{id}/members` | member | – | members with the name they are shown under |
| POST | `/groups/{id}/photo` | member | multipart `file` | the group |
| DELETE | `/groups/{id}/members/me` | member | – | 204: the user leaves the group (see [groups](features/groups-and-membership.md#leaving-a-group)) |
| POST | `/groups/{id}/invite` | member | `username` | nothing (adds the user at once) |
| POST | `/groups/{groupId}/join-requests` | non-member | – | nothing |
| DELETE | `/groups/{groupId}/join-requests` | requester | – | nothing |
| GET | `/groups/{groupId}/join-requests` | admin | – | pending requests |
| POST | `/join-requests/{id}/accept` | admin | – | nothing |
| POST | `/join-requests/{id}/reject` | admin | – | nothing |

## Events, comments and music — [features/events.md](features/events.md), [features/music.md](features/music.md)

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| POST | `/groups/{groupId}/events` | member | `title`, `description`, `eventDate`, `participantIds`, `adopteeIds`, `musicTrackId` | the event |
| GET | `/groups/{groupId}/events` | member | – | all the group's events (oldest first) |
| GET | `/events/{eventId}` | member | – | the event (with `totalHearts`: the hearts of all its photos; `future`: after today; `attendanceOpen`: members can still mark themselves, only while the event is a plan) |
| PUT | `/events/{eventId}/music` | event creator, not a plan, 48 h from the event's day | `trackId` | the event |
| POST | `/events/{eventId}/test-reminders` | group admin, only if `plan.test-endpoints=true` | `stage` (`first`, `second`, `both`) | how many people each reminder went to; does not mark them as sent |
| PUT | `/events/{eventId}/attendance` | member, until the event's day (included) | `going` (true/false) | the event: the viewer is added to or removed from its participants |
| POST | `/events/{eventId}/comments` | member | `content` | the comment |
| GET | `/events/{eventId}/comments` | member | – | comments on the event itself |
| PUT | `/events/{eventId}` | its creator or the group admin | `title`, `description`, `eventDate`, `participantIds` | the event |
| DELETE | `/events/{eventId}` | its creator or the group admin | – | nothing: the event, its photos, comments, hearts and points |
| DELETE | `/comments/{commentId}` | its author or the group admin | – | nothing (event and photo comments) |
| GET | `/music/search?q=` | any user | text | up to 8 songs with a preview |

## Photos — [features/photos.md](features/photos.md)

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| GET | `/events/{eventId}/media` | member | – | photos with thumbnail and full signed URLs, my hearts and the total hearts of each |
| PUT | `/media/{mediaId}/group-photo` | uploader or group admin | `groupPhoto` = true/false | the photo, marked or not as the group photo (everybody appears) |
| PUT | `/media/{mediaId}/hearts` | member | `hearts` = level 0 to 5 | my hearts, the photo's total and the event's total |
| POST | `/events/{eventId}/media` | member | multipart `files` (several) | the new photos |
| DELETE | `/media/{mediaId}` | uploader or admin | – | nothing |
| GET | `/media/{mediaId}/comments` | member | – | comments on that photo |
| POST | `/media/{mediaId}/comments` | member | `content` | the comment |

## Chat — [features/chat.md](features/chat.md)

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| GET | `/groups/{groupId}/messages` | member | optional `after` or `before` (message id) | messages, oldest first |
| POST | `/groups/{groupId}/messages` | member | `content` (≤ 1000) | the message |
| GET | `/users/me/chat-unread` | me | – | unread count per group (only groups with some) |

## Nicknames — [features/nicknames.md](features/nicknames.md)

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| GET | `/groups/{groupId}/members/{userId}` | member | – | a member's profile with their nicknames |
| POST | `/groups/{groupId}/members/{userId}/nicknames` | member (not the target) | `text` | the nickname |
| DELETE | `/nicknames/{id}` | member (not the target) | – | nothing |
| GET | `/users/me/nicknames` | me | – | my nicknames by group (text only) |
| POST | `/groups/{groupId}/nickname-votes` | member (not the target) | `nicknameId` | the vote |
| GET | `/groups/{groupId}/nickname-votes` | member | – | open votes (except those about me) |
| GET | `/users/me/nickname-votes` | me | – | votes waiting for my answer, all groups |
| POST | `/nickname-votes/{id}/ballot` | member (not the target) | `inFavor` | the vote |

## Adoptees — [features/adoptees.md](features/adoptees.md)

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| GET | `/groups/{groupId}/adoptees` | member | – | ranking, most points first |
| POST | `/groups/{groupId}/adoptees` | member | multipart `name`, `description`, optional `file` | the adoption vote |
| GET | `/groups/{groupId}/adoptee-votes` | member | – | open adoption votes |
| GET | `/users/me/adoptee-votes` | me | – | adoption votes waiting for my answer |
| POST | `/adoptee-votes/{id}/ballot` | member | `inFavor` | the vote |
| POST | `/adoptees/{id}/actions` | member | `type` = `SIGHTING`/`INTERACTION`/`MASTERCLASS` | the adoptee with its new total |

## Wrapped — [features/wrapped.md](features/wrapped.md)

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| GET | `/groups/{groupId}/wrapped` | group admin (temporary) | optional `year` | totals, category winners, the year's songs (title, artist, cover, 30 s preview, event), `topEvents` (up to 3, best first: title, date, cover, score, `reasons`) `groupPhoto` (the newest photo of the year marked as the group photo, or null) and `topPhotos` (up to 8, best first, at most 2 per event: full-size `photoUrl`, event id and title, hearts, comments) |

## Push notifications — [features/push-notifications.md](features/push-notifications.md)

| Method | Path | Who | Body / params | Returns |
|---|---|---|---|---|
| POST | `/users/me/devices` | me | `token` | nothing (registers or re-assigns this phone) |
| POST | `/users/me/devices/unregister` | me | `token` | nothing (only if the token is mine) |

## Response headers

| Header | When | Meaning |
|---|---|---|
| `X-Auth-Token` | any authenticated call, when the token is half used up | a fresh token that replaces the stored one ([features/authentication.md](features/authentication.md#sliding-session)) |

## Account

`PUT /users/me/username` `{username}` · `PUT /users/me/email` `{email, password}` (returns a new session) ·
`PUT /users/me/password` `{currentPassword, newPassword}` · `POST /users/me/delete` `{password}`. See
[authentication](features/authentication.md).
