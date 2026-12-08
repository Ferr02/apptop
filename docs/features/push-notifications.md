# Push notifications

> When someone writes in a group chat, the other members' phones show a notification, even if the app is closed.

**Status:** Implemented for chat messages, plan reminders, new events and new photos · Partial (votes and join requests are not notified yet)
**Related decisions:** [0006 Push notifications with FCM](../decisions/0006-push-notifications-with-fcm.md),
[0011 Configuration and secrets](../decisions/0011-configuration-and-secrets.md)

## What the user sees

- On first start the phone asks for **notification permission** (Android 13+).
- A message in a group chat produces a notification on every *other* member's phone. Its **title is the name of the group's
  top adoptee** (the group's name if it has none) and its text is `sender: message`, cut to 120 characters.
- Tapping the notification opens that group's chat.
- **Notifications show also with the app open** (and it refreshes its counters), except a chat message of the chat on screen.
- Tapping a plan reminder opens the event; tapping the December group photo reminder opens that group.
- Logging out stops the notifications on that phone.
- **New events and photos.** When someone adds an event or photos, the rest of the group is told, in one notification: *"Anna added
  the event \"Dinner\" with 3 photos"*, *"Anna proposed a plan: \"Hike\", December 5, 2026"* or *"Anna added 2 photos to \"Dinner\""*.
  The title is the group's name and tapping it opens the event. Channel `activity` (normal importance).
- **Plan reminders.** When the day of an event that was created as a **plan** arrives, the members who marked themselves as
  going get a notification when the day starts (`00:00`): *"Hui és el dia! Si tens fotos, puja-les."* Ten minutes later (a day in
  production) those who **still have not uploaded any photo** of that event get a second one: *"Encara no has pujat cap foto
  d'aquest event."* Tapping either opens the event. They use the channel `plans`.

## Rules

- The sender is never notified of their own message.
- A phone belongs to **one user at a time**: if another account logs in on the same phone, the token is re-assigned.
- Logging out unregisters the token (and only the owner can unregister their own).
- Notifications use the Android channel `chat` (high importance) and carry `type=chat` and `groupId` so a tap knows where to go.
- If Google says a token no longer exists (app uninstalled or reset), the server **deletes it**.
- Without the Firebase key file the server starts with push **off** and everything else works.
- A failed notification never makes sending a message fail.

## New events and photos

[ActivityNotificationService](../../loreapp/src/main/java/com/loreapp/loreapp/service/ActivityNotificationService.java):

- It is sent once the author has added nothing to that event for `activity.notification-delay-seconds` (`60`), so an event and
  its photos, or photos uploaded one by one, make a single notification. Each new photo starts the wait again.
- It goes to every member except the author, through the user's settings (kind `ACTIVITY`) and group mutes.
- What happened is read again when sending: a deleted event sends nothing and deleted photos are not counted.
- TTL `activity.notification-ttl-hours` (`48`).
- What is waiting is kept **in memory**: restarting the server during that minute loses it.
- Editing an event, comments and hearts do not notify.

## Plan reminders

[PlanReminderService](../../loreapp/src/main/java/com/loreapp/loreapp/service/PlanReminderService.java) runs every 30 seconds
(`@Scheduled`, enabled in `LoreappApplication`):

- A **plan** is an event whose `createdAt` day is before its `eventDate` (`wasPlan`). One created on its own day, or for a past
  day, never gets reminders.
- **First reminder**: events dated today, not reminded yet, once `plan.reminder-time` (`00:00` by default) has passed. A server
  that was off at midnight sends it as soon as it is back, the same day.
- **Second reminder**: `plan.second-reminder-delay-minutes` after the first (`10` for testing; use `1440` in production), only to
  the participants with no photo uploaded to that event (`existsByEventAndUploadedBy`).
- **Time to live.** Each reminder is sent with a TTL (`plan.first-reminder-ttl-hours` and `plan.second-reminder-ttl-hours`, **6 h
  each**). If the phone cannot be reached within that time (it is off or has no connection), Firebase **drops** the message
  instead of delivering it late: Firebase otherwise keeps a message for 4 weeks and delivers it when the phone reconnects, so a
  "today is the day" reminder could arrive days later. A phone that reconnects inside the 6 hours still gets it. Chat messages
  keep Firebase's default (4 weeks) on purpose: a late message is still worth reading. `PushService.send(..., ttl)` takes the TTL;
  without it the default applies.
- What was sent is stored on the event (`first_reminder_at`, `second_reminder_at`), so nothing is sent twice, even after a restart.
- The decisions are static, tested methods (`wasPlan`, `firstDue`, `secondDue`) in
  [PlanReminderServiceTest](../../loreapp/src/test/java/com/loreapp/loreapp/service/PlanReminderServiceTest.java).
- **Trying them (development).** With `plan.test-endpoints=true` (on in `application.properties`, **off in production**), the
  **Perfil** tab shows a **"Provar avisos"** card with an event selector (newest first) and the buttons *Primer*, *Segon* and
  *Tots dos*, **only to the administrator of a group**, with the events of the groups they administer. It calls `POST /events/{id}/test-reminders` (`{"stage": "first"|"second"|"both"}`), which sends the
  reminder to the participants **right now, whatever the date**, with the same text, channel and rule as the real ones (the second one
  only to those without photos). It does **not** mark the reminder as sent, so it can be repeated, and it does not test the scheduler
  (the date rules are covered by the unit tests). The event response carries `canTestReminders`, so the button only appears when the
  server allows it.
- The time is the **server's clock and time zone**: in the cloud, if the server is on UTC the "00:00" is not 00:00 in Spain.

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
  navigates on tap. `presentationOptions` in [capacitor.config.ts](../../loreapp-mobile/capacitor.config.ts) makes the
  plugin show a notification that Firebase hands to the running app (until 2026-12-01 those were lost). It is started from the [Tabs page](../../loreapp-mobile/src/app/tabs/tabs.page.ts) and its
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

- Google's connection to the phone is sometimes delayed by tens of seconds (`Heartbeat timeout` in the phone log). This is
  outside our control.
- **A reminder that was not delivered inside its 6 hours is lost**; there is no inbox of missed notifications in the app, and no
  badge on the icon (only the chat has unread counters, inside the app).
- **Votes, join requests, comments and hearts do not notify** (see the [roadmap](../roadmap.md)).
- **Android 13+ permission**: if the user denies it twice, Android stops asking and it must be enabled in the system settings.
- The notification shows no picture of the adoptee (text only); that would need a data-only message and a native or local
  notification.
- Push needs the Firebase key and, on the phone, Google Play services; phones without them cannot receive push.
- Polling stays as the in-app source of truth for the badges (`ChatUnreadService`, `VoteNoticeService`); push only reaches the phone
  when the app is not showing.

## What each user chooses

In Profile → gear → **Notificacions** (its own page), in two drop-downs folded by default (each says its state): four switches (chat messages, plan reminders, December group photo, new events and photos; all on by default) and,
for each group, **mute** it for 8 hours, a week or for good (it silences every kind of that group). The server decides: every
sender passes the possible recipients through
[NotificationSettingsService](../../loreapp/src/main/java/com/loreapp/loreapp/service/NotificationSettingsService.java)
(`users.notify_chat`, `notify_plans`, `notify_group_photo`, `notify_activity`, `group_members.muted_until`). **A new kind of notification must go
through it too.** Muting only stops push messages: the unread counter of the chat keeps counting. Leaving a group forgets its mute.

Endpoints: `GET`/`PUT /users/me/notifications`, `PUT /users/me/notifications/groups/{groupId}` `{duration}`.

The main page of the gear shows the app's version (`versionName` and `versionCode` in `android/app/build.gradle`: raise them for each APK
that is shared).
