# Data model

PostgreSQL. Tables are created and altered by Hibernate from the entity classes
([decision 0011](decisions/0011-configuration-and-secrets.md)). All entities are in
[entity/](../loreapp/src/main/java/com/loreapp/loreapp/entity); every relation is `LAZY`.

## Diagram

```mermaid
erDiagram
    USERS ||--o{ GROUP_MEMBERS : "belongs to"
    LORE_GROUPS ||--o{ GROUP_MEMBERS : "has"
    LORE_GROUPS ||--o{ JOIN_REQUESTS : "receives"
    USERS ||--o{ JOIN_REQUESTS : "sends"

    LORE_GROUPS ||--o{ EVENTS : "contains"
    EVENTS }o--o{ USERS : "participants (event_participants)"
    EVENTS }o--o{ ADOPTEES : "involves (event_adoptees)"
    EVENTS ||--o{ EVENT_MEDIA : "has photos"
    EVENTS ||--o{ COMMENTS : "has"
    EVENT_MEDIA ||--o{ COMMENTS : "has (optional)"
    EVENT_MEDIA ||--o{ PHOTO_HEARTS : "receives"
    USERS ||--o{ PHOTO_HEARTS : "gives"

    LORE_GROUPS ||--o{ CHAT_MESSAGES : "has"
    LORE_GROUPS ||--o{ CHAT_READS : "tracks"
    USERS ||--o{ CHAT_READS : "reads"

    LORE_GROUPS ||--o{ NICKNAMES : "has"
    LORE_GROUPS ||--o{ NICKNAME_VOTES : "runs"
    NICKNAME_VOTES ||--o{ NICKNAME_BALLOTS : "collects"

    LORE_GROUPS ||--o{ ADOPTEES : "adopts"
    ADOPTEES ||--o{ ADOPTEE_ACTIONS : "earns points from"
    LORE_GROUPS ||--o{ ADOPTEE_VOTES : "runs"
    ADOPTEE_VOTES ||--o{ ADOPTEE_BALLOTS : "collects"

    USERS ||--o{ DEVICE_TOKENS : "owns phones"
    USERS ||--o| PASSWORD_RESET_CODES : "may have"
```

## Tables

### People and groups

| Table | Entity | Purpose | Notes |
|---|---|---|---|
| `users` | [User](../loreapp/src/main/java/com/loreapp/loreapp/entity/User.java) | An account | `username` and `email` unique; `password` is a BCrypt hash; photo stored as three Cloudinary columns |
| `lore_groups` | [LoreGroup](../loreapp/src/main/java/com/loreapp/loreapp/entity/LoreGroup.java) | A group of friends | name, description, creator, optional photo |
| `group_members` | [GroupMember](../loreapp/src/main/java/com/loreapp/loreapp/entity/GroupMember.java) | Membership | unique (group, user); `role` is the text `ADMIN` or `MEMBER` |
| `join_requests` | [JoinRequest](../loreapp/src/main/java/com/loreapp/loreapp/entity/JoinRequest.java) | A pending request to join | unique (group, user) |

### Events

| Table | Entity | Purpose | Notes |
|---|---|---|---|
| `events` | [Event](../loreapp/src/main/java/com/loreapp/loreapp/entity/Event.java) | Something that happened | `eventDate` is the day it happened, `createdAt` when it was recorded; the song is stored as `music_*` columns on the same row (one song per event) |
| `event_participants` | join table | Who was there | Event ↔ User |
| `event_adoptees` | join table | Adoptees involved | Event ↔ Adoptee |
| `event_media` | [EventMedia](../loreapp/src/main/java/com/loreapp/loreapp/entity/EventMedia.java) | One photo | Cloudinary `publicId`, `version`, `format`, size; `group_photo` = marked by hand as "everybody in the group appears" |
| `comments` | [Comment](../loreapp/src/main/java/com/loreapp/loreapp/entity/Comment.java) | A comment | `media` is null for a comment on the event itself, set for a comment on one photo |
| `photo_hearts` | [PhotoHeart](../loreapp/src/main/java/com/loreapp/loreapp/entity/PhotoHeart.java) | The heart one member gives one photo | unique (photo, user); `hearts` is its level, 1 to 5 (taking it off deletes the row). A photo's total is the sum of its rows; an event's total is the sum over its photos |

### Chat

| Table | Entity | Purpose | Notes |
|---|---|---|---|
| `chat_messages` | [ChatMessage](../loreapp/src/main/java/com/loreapp/loreapp/entity/ChatMessage.java) | A message | index on (group, id): paging and polling go by id |
| `chat_reads` | [ChatRead](../loreapp/src/main/java/com/loreapp/loreapp/entity/ChatRead.java) | "Read up to here" mark | unique (group, user); `lastReadId` only moves forward |

### Nicknames and adoptions

| Table | Entity | Purpose | Notes |
|---|---|---|---|
| `nicknames` | [Nickname](../loreapp/src/main/java/com/loreapp/loreapp/entity/Nickname.java) | A candidate nickname for a member | max 15 per person, text ≤ 30 characters |
| `nickname_votes` | [NicknameVote](../loreapp/src/main/java/com/loreapp/loreapp/entity/NicknameVote.java) | A vote to *use* a nickname | `status` (`OPEN`/`APPROVED`/`REJECTED`), `endsAt`, `activeUntil` |
| `nickname_ballots` | [NicknameBallot](../loreapp/src/main/java/com/loreapp/loreapp/entity/NicknameBallot.java) | One voter's answer | unique (vote, voter) |
| `adoptees` | [Adoptee](../loreapp/src/main/java/com/loreapp/loreapp/entity/Adoptee.java) | A person or thing the group adopted | name, description, optional photo, who adopted it |
| `adoptee_actions` | [AdopteeAction](../loreapp/src/main/java/com/loreapp/loreapp/entity/AdopteeAction.java) | A point-giving action | `type` (`SIGHTING`/`INTERACTION`/`MASTERCLASS`), `points` copied at the time, optional event |
| `adoptee_votes` | [AdopteeVote](../loreapp/src/main/java/com/loreapp/loreapp/entity/AdopteeVote.java) | A proposal to adopt | like a nickname vote, plus the proposed name, description and photo |
| `adoptee_ballots` | [AdopteeBallot](../loreapp/src/main/java/com/loreapp/loreapp/entity/AdopteeBallot.java) | One voter's answer | unique (vote, voter) |

[VoteStatus](../loreapp/src/main/java/com/loreapp/loreapp/entity/VoteStatus.java) is shared by both kinds of vote.

### Technical

| Table | Entity | Purpose | Notes |
|---|---|---|---|
| `device_tokens` | [DeviceToken](../loreapp/src/main/java/com/loreapp/loreapp/entity/DeviceToken.java) | A phone that can receive push | `token` unique (a phone belongs to one user at a time) |
| `password_reset_codes` | [PasswordResetCode](../loreapp/src/main/java/com/loreapp/loreapp/entity/PasswordResetCode.java) | A pending password reset | stores only the **hash** of the 6-digit code, an expiry and the number of attempts |

## Patterns worth knowing

- **Photos are references, not files.** Every picture (user, group, adoptee, event photo) is three columns
  (`photoPublicId`, `photoVersion`, `photoFormat`) that identify an asset on Cloudinary. The URL is generated on demand
  and signed ([features/photos.md](features/photos.md)).
- **Points are stored per action**, not as a running total: an adoptee's points are `SUM(points)` over its actions
  ([features/adoptees.md](features/adoptees.md)). The `points` value is copied into the action so changing the value
  of an action type later does not rewrite history.
- **Votes keep their result.** A closed vote stays in the table with its status; an approved nickname is "active"
  while `activeUntil` is in the future ([features/nicknames.md](features/nicknames.md)).
- **No soft deletes and no cascades declared.** Deleting a photo deletes its comments by hand in the service.
- **Timestamps are `LocalDateTime` without a time zone**, taken from the server clock.
- **Nothing is deleted when a user leaves a group** because there is no "leave group" feature yet.
