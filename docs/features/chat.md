# Chat

> One text chat per group, open to every member, with an "unread" badge on the chat button.

**Status:** Implemented
**Related decisions:** [0008 Polling instead of WebSockets](../decisions/0008-polling-instead-of-websockets.md),
[0006 Push notifications with FCM](../decisions/0006-push-notifications-with-fcm.md)

## What the user sees

- On the Group tab, a chat button next to the group name, with a red **counter of unread messages** from other people.
- The chat is a **full page** with no tab bar: bubbles (yours in black on the right, others' in white on the left with
  their picture), day separators, the sender's name on the first message of a run, a text box and a send button.
- New messages appear within a few seconds while the page is open. Scrolling up loads older messages.
- When someone writes while you are not looking, your phone gets a **push notification** ([push](push-notifications.md)).

## Rules

- Text only, at most **1000 characters**, never empty.
- Only members of the group can read or write.
- Names are shown through the nickname system ([nicknames](nicknames.md)).
- **Unread** = messages written by *other people* after your "read up to here" mark for that group. Your own messages never
  count.
- Opening the chat (the latest page) or receiving news while it is open marks everything as read. Scrolling back to older
  messages changes nothing.
- **The first time** the server is asked about a group, everything already in it counts as read, so the old history does
  not appear as a pile of new messages.

## How it works

- Listing ([ChatService](../../loreapp/src/main/java/com/loreapp/loreapp/service/ChatService.java).`list`) has three
  modes, all by message id: no parameter → the latest 50; `after=id` → up to 200 newer (this is the poll);
  `before=id` → the 50 just older (this is scrolling back). Index `(group, id)` makes all three cheap.
- The "read up to here" mark is a row per (group, user) in `chat_reads` holding `lastReadId`; it only ever moves forward.
- Sending saves the message, then calls `notifyOthers`, which gives the other members' phones a push notification. This is
  wrapped so a notification problem can never make sending fail. The notification's **title is the name of the group's
  top adoptee** (falling back to the group name) and its text is `sender: message`, cut to 120 characters
  ([adoptees](adoptees.md)).
- On the phone, the [chat page](../../loreapp-mobile/src/app/pages/chat/chat.page.ts) asks for news **every 3 seconds**
  while it is open, and stops when it is left. The [ChatUnreadService](../../loreapp-mobile/src/app/services/chat-unread.service.ts)
  asks `/users/me/chat-unread` **every 15 seconds** to update the badge.

```mermaid
sequenceDiagram
    participant A as Alice's phone
    participant API
    participant FCM
    participant B as Bob's phone
    A->>API: POST message
    API->>API: save; build notification
    API-->>A: the message
    API->>FCM: notify Bob (background thread)
    FCM->>B: push
    B->>API: GET messages?after=last (every 3 s if the chat is open)
```

## Data

Tables `chat_messages`, `chat_reads` ([data-model.md](../data-model.md)). Endpoints `/groups/{id}/messages` and
`/users/me/chat-unread` ([api.md](../api.md)).

## Code

- Backend: [ChatController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/ChatController.java),
  [ChatUnreadController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/ChatUnreadController.java),
  [ChatService](../../loreapp/src/main/java/com/loreapp/loreapp/service/ChatService.java),
  [ChatMessage](../../loreapp/src/main/java/com/loreapp/loreapp/entity/ChatMessage.java),
  [ChatRead](../../loreapp/src/main/java/com/loreapp/loreapp/entity/ChatRead.java),
  [ChatMessageRepository](../../loreapp/src/main/java/com/loreapp/loreapp/repository/ChatMessageRepository.java)
- App: [chat page](../../loreapp-mobile/src/app/pages/chat/chat.page.ts),
  [ChatUnreadService](../../loreapp-mobile/src/app/services/chat-unread.service.ts),
  [group page](../../loreapp-mobile/src/app/group/group.page.ts) (the button and badge)

## Known limitations

- **Polling**, not a live connection: a message can take up to 3 s to show, and many open chats mean many small requests.
- No editing or deleting messages, no images, no reactions, no replies, no "typing" indicator, no search.
- No muting of a group's notifications yet ([roadmap](../roadmap.md)).
- The unread badge is still driven by polling (every 15 s) while the app is open; push notifications only help when it is not showing.
