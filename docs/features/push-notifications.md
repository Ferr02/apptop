# Push notifications

> When someone writes in a group chat, the other members' phones show a notification, even if the app is closed.

**Status:** Implemented for chat messages · Partial (other events are not notified yet)
**Related decisions:** [0006 Push notifications with FCM](../decisions/0006-push-notifications-with-fcm.md),
[0011 Configuration and secrets](../decisions/0011-configuration-and-secrets.md)

## What the user sees

- On first start the phone asks for **notification permission** (Android 13+).
- A message in a group chat produces a notification on every *other* member's phone. Its **title is the name of the group's
  top adoptee** (the group's name if it has none) and its text is `sender: message`, cut to 120 characters.
- Tapping the notification opens that group's chat.
- With the app open nothing is shown by the system; the app refreshes its own unread counters.
- Logging out stops the notifications on that phone.

## Rules

- The sender is never notified of their own message.
- A phone belongs to **one user at a time**: if another account logs in on the same phone, the token is re-assigned.
- Logging out unregisters the token (and only the owner can unregister their own).
- Notifications use the Android channel `chat` (high importance) and carry `type=chat` and `groupId` so a tap knows where to go.
- If Google says a token no longer exists (app uninstalled or reset), the server **deletes it**.
- Without the Firebase key file the server starts with push **off** and everything else works.
- A failed notification never makes sending a message fail.

## How it works

```mermaid
sequenceDiagram
    participant Phone
    participant API
    participant FCM as Firebase (FCM)
    Note over Phone,FCM: Registration (every start, when permission is granted)
    Phone->>FCM: register()
    FCM-->>Phone: device token
    Phone->>API: POST /users/me/devices { token }
    Note over Phone,FCM: Sending
    API->>API: ChatService saves message
    API->>API: PushService: find recipients' tokens
    API->>FCM: sendEachForMulticast (background thread)
    FCM->>Phone: notification
    Phone->>Phone: tap → open /chat/:groupId
```

**Backend**

- [PushService](../../loreapp/src/main/java/com/loreapp/loreapp/service/PushService.java) loads the Firebase service-account key
  at start-up and sends with the Firebase Admin SDK. `send(users, title, body, channel, data)` looks up the users' tokens and hands
  the work to a **single background thread**, so a request never waits on Google. Messages go out in batches of up to 500
  with high priority.
- The server logs one line per send: `Push '<title>': N sent, M failed`, plus a warning per failure. Use it first when
  something does not arrive.
- [DeviceService](../../loreapp/src/main/java/com/loreapp/loreapp/service/DeviceService.java) stores tokens (upsert by token).
- [ChatService](../../loreapp/src/main/java/com/loreapp/loreapp/service/ChatService.java).`notifyOthers` builds the message and
  picks the title through [AdopteeService](../../loreapp/src/main/java/com/loreapp/loreapp/service/AdopteeService.java).`topName`.

**App**

- [PushService](../../loreapp-mobile/src/app/services/push.service.ts) (native only): creates the channel, asks permission,
  registers, posts the token to the server, refreshes the unread counters when a push arrives with the app open, and
  navigates on tap. It is started from the [Tabs page](../../loreapp-mobile/src/app/tabs/tabs.page.ts) and its
  `forgetThisDevice()` is called by [AuthService](../../loreapp-mobile/src/app/services/auth.service.ts).`logout` **before** the session
  is cleared.
- Android: the `POST_NOTIFICATIONS` permission, the default notification icon and channel are in
  [AndroidManifest.xml](../../loreapp-mobile/android/app/src/main/AndroidManifest.xml); the icon is
  [ic_stat_notify.xml](../../loreapp-mobile/android/app/src/main/res/drawable/ic_stat_notify.xml). The Google Services Gradle plugin is
  applied only when `android/app/google-services.json` exists.

**Setup** (Firebase project, `google-services.json`, the service-account key and where each goes):
[operations/local-development.md](../operations/local-development.md#push-notifications).

## Data

Table `device_tokens` ([data-model.md](../data-model.md)). Endpoints `/users/me/devices` and `/users/me/devices/unregister`
([api.md](../api.md)).

## Code

- Backend: [PushService](../../loreapp/src/main/java/com/loreapp/loreapp/service/PushService.java),
  [DeviceService](../../loreapp/src/main/java/com/loreapp/loreapp/service/DeviceService.java),
  [DeviceController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/DeviceController.java),
  [DeviceToken](../../loreapp/src/main/java/com/loreapp/loreapp/entity/DeviceToken.java),
  [DeviceTokenRepository](../../loreapp/src/main/java/com/loreapp/loreapp/repository/DeviceTokenRepository.java),
  [ChatService](../../loreapp/src/main/java/com/loreapp/loreapp/service/ChatService.java)
- App: [push.service.ts](../../loreapp-mobile/src/app/services/push.service.ts),
  [tabs.page.ts](../../loreapp-mobile/src/app/tabs/tabs.page.ts),
  [AndroidManifest.xml](../../loreapp-mobile/android/app/src/main/AndroidManifest.xml)

## Known limitations

- **Open issue, observed in testing**: with the phone **unlocked** and the app in the background, FCM delivered the message to
  the app's JavaScript (`pushNotificationReceived`) instead of the system showing it, so **no notification appeared**. With the screen
  locked, it showed normally. The cause was not fully established. The planned remedy is the
  `@capacitor/local-notifications` plugin: when the app receives a push it is not displaying, it shows the notification itself
  ([roadmap](../roadmap.md)).
- Google's connection to the phone is sometimes delayed by tens of seconds (`Heartbeat timeout` in the phone log). This is
  outside our control.
- **Only chat messages notify.** Votes, join requests, new events and mute-per-group are planned
  ([roadmap](../roadmap.md)).
- **Android 13+ permission**: if the user denies it twice, Android stops asking and it must be enabled in the system settings.
- The notification shows no picture of the adoptee (text only); that would need a data-only message and a native or local
  notification.
- Push needs the Firebase key and, on the phone, Google Play services; phones without them cannot receive push.
- Polling stays as the in-app source of truth for the badges (`ChatUnreadService`, `VoteNoticeService`); push only reaches the phone
  when the app is not showing.
