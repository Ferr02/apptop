# 0005. The name shown for a person is decided in one place

**Status:** Accepted
**Date:** 2026-11-16 (recorded; decided with the nickname votes)
**Affects:** [Nicknames](../features/nicknames.md); every feature that shows a person's name
([Chat](../features/chat.md), [Events](../features/events.md), [Photos](../features/photos.md),
[Groups](../features/groups-and-membership.md))

## Context

Once a group can vote that a person is to be called by a nickname, **that nickname must replace their username everywhere in the
group**: the member list, chat, comments, who uploaded a photo, who created an event, notifications. It applies only inside
that group, and only for a limited time.

## Decision

All of it goes through [DisplayNameService](../../loreapp/src/main/java/com/loreapp/loreapp/service/DisplayNameService.java):

- `names(group)` returns, in **one query**, the map *user id → active nickname* for the group.
- `DisplayNameService.of(user, names)` returns the nickname if there is one, else the username.
- **Every service that puts a person's name in a response** asks for `names(group)` once per request and applies `of(...)`.

## Alternatives considered

| Option | Why not |
|---|---|
| Copy the shown name onto each row when it is created | It would go stale the moment a nickname starts or ends |
| Look up the nickname per person while building each response | One query per person (N+1) |
| Substitute names in the app | Every screen would have to repeat the rule; the real username would still travel over the wire to people who should see the nickname |

## Consequences

- **Good:** the rule has a single definition; nicknames start and end at the right moment without touching any other table.
- **Bad:** it is **a convention that must be remembered**: a new response that shows a person and forgets `of(...)` shows the real
  username, silently. Review this whenever a DTO gains a person's name.
- **Bad:** [Wrapped](../features/wrapped.md) currently shows real usernames instead (it is built from per-person statistics, not
  through this service).
- **How to undo it:** none needed; to make it harder to forget, DTOs could be built from a helper that requires the map.

## Notes

Applied in [ChatService](../../loreapp/src/main/java/com/loreapp/loreapp/service/ChatService.java),
[GroupService](../../loreapp/src/main/java/com/loreapp/loreapp/service/GroupService.java),
[EventService](../../loreapp/src/main/java/com/loreapp/loreapp/service/EventService.java),
[MediaService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MediaService.java) and the vote services.
