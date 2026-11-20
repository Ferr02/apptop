# 0008. Polling instead of WebSockets

**Status:** Accepted
**Date:** 2026-11-16 (recorded; decided with the chat)
**Affects:** [Chat](../features/chat.md), [Nicknames](../features/nicknames.md), [Adoptees](../features/adoptees.md),
[Push notifications](../features/push-notifications.md)

## Context

The app needs things to appear without the user refreshing: new chat messages, the unread badge, votes waiting for an answer. A
real-time connection (WebSocket, Server-Sent Events) is the usual answer, but the server is stateless and the traffic is tiny.

## Decision

The app **asks the server on a timer** while it is open:

| What | Every | Service |
|---|---|---|
| New messages in the open chat | 3 s | [chat page](../../loreapp-mobile/src/app/pages/chat/chat.page.ts) |
| Unread messages per group (badge) | 15 s | [ChatUnreadService](../../loreapp-mobile/src/app/services/chat-unread.service.ts) |
| Votes waiting for me (badge on "Perfil") | 30 s | [VoteNoticeService](../../loreapp-mobile/src/app/services/vote-notice.service.ts) |

Polling stops when the page or the app shell is left. **Push notifications** ([0006](0006-push-notifications-with-fcm.md)) cover the
case where the app is not open.

## Alternatives considered

| Option | Why not |
|---|---|
| WebSocket / STOMP | A stateful connection per phone: reconnection logic, heartbeats, and a server that must keep many connections; excessive for a handful of users |
| Server-Sent Events | Simpler, but still long-lived connections and no help for a closed app |
| Longer polling intervals only | A chat delayed by 15 s is not a chat |

## Consequences

- **Good:** stateless requests, trivial to implement and debug, works through any proxy, nothing to reconnect.
- **Bad:** up to 3 s of delay in the chat; a steady trickle of requests while the app is open, which grows with users.
  Not suited to hundreds of simultaneous users.
- **Bad:** each poll is an authenticated call; a session expiring mid-poll sends the user to the login page.
- **How to undo it:** replace the three timers with a subscription to a WebSocket/SSE endpoint that pushes the same data; the
  REST endpoints can stay as the fallback.
