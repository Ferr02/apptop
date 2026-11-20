# 0006. Push notifications through Firebase Cloud Messaging

**Status:** Accepted (one open issue, see Consequences)
**Date:** 2026-11-11 (implemented and first tested that day; recorded on 2026-11-16)
**Affects:** [Push notifications](../features/push-notifications.md), [Chat](../features/chat.md)

## Context

Friends should know a chat message arrived **even when the app is closed**. On Android, an app in the background cannot keep its own
connection to our server: the system freezes it to save battery. The server also sits behind a home router with no address the
phone can reach.

## Decision

Use **Firebase Cloud Messaging (FCM)**, the channel Android itself provides:

- Each phone registers with FCM and gets a **token**; the app tells our server the token, stored per device (`device_tokens`).
- To notify someone the server asks FCM, through the **Firebase Admin SDK** and a service-account key, to deliver a message to their
  tokens. Google delivers it over the connection Android already keeps open.
- Sending runs on a **single background thread** so a request never waits on Google, and any failure is logged but never breaks the
  action that caused it.
- Tokens Google reports as gone are **deleted**; logging out unregisters the phone.
- For chat, the notification's **title is the group's top adoptee** (text only, no picture).

## Alternatives considered

| Option | Why not |
|---|---|
| Our own persistent connection (WebSocket, polling) | The system stops it when the app is in the background or closed: no delivery |
| UnifiedPush / ntfy (open, no Google) | Every user would have to install and configure a second app |
| OneSignal and similar | They simplify the code but still use FCM underneath, plus another account and dependency |

## Consequences

- **Good:** reliable delivery to a closed app, free, the standard solution; one provider class (`PushService`) isolates it.
- **Bad:** depends on Google Play Services on the phone and on a **private key file** on the server (kept out of Git); push is simply
  off without it.
- **Bad (open issue):** with the phone unlocked and the app in the background, FCM handed the message to the app's JavaScript and the
  system displayed nothing. The planned fix (local notifications shown by the app) is in the
  [roadmap](../roadmap.md). While it is open, a notification may not appear in that state.
- **Bad:** Android 13+ requires the user to grant the notification permission.
- **Bad:** a data-only message with the adoptee's picture would need native or local notification code; today it is text only.
- **How to undo it:** reimplement [PushService](../../loreapp/src/main/java/com/loreapp/loreapp/service/PushService.java) for another channel; the rest
  only calls `send(users, title, body, channel, data)`.

## Notes

Why Firebase specifically was explained to the project owner on 2026-11-14: any Android notification to a closed app has to pass through
Google's connection; Firebase is how a developer reaches it, and its Cloud Messaging part is free.
