# Mobile app (Ionic + Angular + Capacitor)

Code: [loreapp-mobile/](../loreapp-mobile) · Ionic 9, Angular 22 (NgModules, **zoneless**), Capacitor 8, Android only so far.
The app is a web app running inside the phone's WebView; Capacitor packages it and gives it access to native features
(push notifications, haptics, status bar).

## Structure

```
src/app/
  app.module.ts, app-routing.module.ts     root module and top-level routes
  tabs/                                    the shell: 3 tabs (Timeline, Grup, Perfil)
  tab1/   group/   tab3/                   the three tab pages (Timeline, Group, Profile+search)
  pages/                                   full pages: login, register, forgot-password, chat,
                                           event-detail, member-profile, wrapped
  services/                                shared state and API calls (one file per concern)
  shared/                                  reusable components: avatar, photo viewer, music picker
  guards/  interceptors/  utils/           route guard, HTTP interceptor, helpers
```

Every page is a lazily loaded module with its own routing module, following Ionic's default layout. Components use
`ChangeDetectionStrategy.Eager` (see [zoneless rendering](#zoneless-rendering)).

## Routing

[app-routing.module.ts](../loreapp-mobile/src/app/app-routing.module.ts):

| Route | Page | Notes |
|---|---|---|
| `/login`, `/register`, `/forgot-password` | auth pages | public |
| `/tabs/...` | the tab shell | guarded by [AuthGuard](../loreapp-mobile/src/app/guards/auth.guard.ts) |
| `/chat/:groupId`, `/wrapped/:groupId` | full-screen pages | **outside** the tabs so the tab bar is hidden; guarded |

Inside the shell ([tabs-routing.module.ts](../loreapp-mobile/src/app/tabs/tabs-routing.module.ts)): `tab1` (Timeline),
`group`, `tab3` (Profile), plus `member/:groupId/:userId` and `event/:id`, which keep the tab bar visible.

## State and services

There is no state library. State lives in a few `providedIn: 'root'` services, plus `localStorage` for what must survive
a restart.

| Service | Holds | Polling |
|---|---|---|
| [AuthService](../loreapp-mobile/src/app/services/auth.service.ts) | login, register, logout, the stored session | – |
| [SelectedGroupService](../loreapp-mobile/src/app/services/selected-group.service.ts) | the user's groups and which one is selected; shared by Timeline and Group tabs | – |
| [GroupService](../loreapp-mobile/src/app/services/group.service.ts) | every call about groups, members, nicknames, votes, adoptees, chat, wrapped | – |
| [EventService](../loreapp-mobile/src/app/services/event.service.ts) | events, photos, comments, music | – |
| [ChatUnreadService](../loreapp-mobile/src/app/services/chat-unread.service.ts) | unread messages per group (badge) | every 15 s |
| [VoteNoticeService](../loreapp-mobile/src/app/services/vote-notice.service.ts) | votes waiting for my answer (badge on "Perfil") | every 30 s |
| [PushService](../loreapp-mobile/src/app/services/push.service.ts) | push registration | – |
| [MusicService](../loreapp-mobile/src/app/services/music.service.ts), [UserService](../loreapp-mobile/src/app/services/user.service.ts) | song search; profile and search | – |

`localStorage` keys: `token`, `userId`, `username` (session), `selectedGroupId`, `pushToken`.

## HTTP and session

[auth.interceptor.ts](../loreapp-mobile/src/app/interceptors/auth.interceptor.ts) does three things on every call:

1. Adds `Authorization: Bearer <token>`.
2. Stores the renewed token the server may send in the `X-Auth-Token` response header
   ([features/authentication.md](features/authentication.md#sliding-session)).
3. On a 401/403 from anything but `/auth/**`: clears the session and goes to `/login?expired=1`.

The API base URL is in [environment.ts](../loreapp-mobile/src/environments/environment.ts) (`apiUrl`).
Errors are turned into a message with [errors.ts](../loreapp-mobile/src/app/utils/errors.ts) (`apiErrorMessage`).

## Zoneless rendering

The app runs **without zone.js**. Angular then only re-renders views that were marked as changed, which in practice
means a callback that updates a field does not update the screen by itself. Two rules follow:

- Components use `ChangeDetectionStrategy.Eager` (re-check on every change-detection pass).
- The interceptor forces a re-render of the whole app after every HTTP response
  (`markForCheck` + `detectChanges` on the root components), and code that changes state outside HTTP calls
  (timers, events) calls `this.cdr.detectChanges()` explicitly.

If a value changes and the screen does not, a missing `detectChanges()` is the first suspect.
See [decision 0009](decisions/0009-ionic-capacitor-zoneless.md).

## Shared components

[SharedModule](../loreapp-mobile/src/app/shared/shared.module.ts) exports:

- [AvatarComponent](../loreapp-mobile/src/app/shared/avatar.component.ts): a photo or an initial on the accent black; `size`,
  `shape` (`circle`/`rounded`), `zoom` (magnifies the picture inside its box).
- `appPinchZoom` (directive): pinch to enlarge the picture of a full-screen viewer; used by the event photos and by
  `app-photo-viewer` (profile, group, member and adoptee pictures).
- [PhotoViewerComponent](../loreapp-mobile/src/app/shared/photo-viewer.component.ts): full-screen image viewer.
- [MusicPickerComponent](../loreapp-mobile/src/app/shared/music-picker.component.ts): song search and choice.

## Visual design

The look is **black and white with one lively colour, salmon**, light theme only (`color-scheme: light`): the pages have a
**warm off-white background** (`#f6f4f1`), cards, labels and lists are **white**, text is near-black, and the action buttons,
the timeline line and markers, own chat bubbles, avatars without a photo and the selected tab are **black**. Salmon
(`--lore-pop` `#f28c7c`, `--lore-pop-ink` `#cf5a47` for text on white, `--lore-on-pop` `#111` for text on a salmon fill) is for
what is alive and what you press: today's dot, the future (its lighter line, `--lore-future` `#f7b8ac`, and the plans), the day
chosen in the date strip, the round and primary buttons, a small circle behind the icon of the selected tab (the tab bar has icons only, no text, with an `aria-label` on each button; the icon stays black; pressing a tab makes the circle stronger; Ionic's ripple is turned off because it is a big circle clipped by the button), the underline of the active group tab, the avatars
without a photo and your chat bubbles. The timeline's own line and markers, the outline buttons and the header stay black. (It was blue from
2026-11-16 to 2026-11-20, then plain black, white and grey; the tokens below make a change of colour a one-place edit.)

- [global.scss](../loreapp-mobile/src/global.scss): the **palette as design tokens**: `--lore-bg` (page background),
  `--lore-accent` and `--lore-accent-press` (the black), `--lore-band`, `--lore-behind`, `--lore-tick`, `--lore-chat-bg` (timeline and
  chat greys), `--lore-pop`, `--lore-pop-ink` and `--lore-future` (the salmon), plus `--lore-ink`, `--lore-muted` and radii. It also has the shared look of outline buttons and the
  app-icon style of every tab header. **To change the colour scheme, change the tokens here.**
- [variables.scss](../loreapp-mobile/src/theme/variables.scss): Ionic's *primary* colour is the same black, so default Ionic
  elements (alert buttons, send arrows) match.
- The page styles use the tokens for the colours that belong to the palette (background and accent). Other colours are still
  literals in the stylesheets (white cards, grey text, the red of badges and hearts); replacing the rest is a pending clean-up
  ([roadmap.md](roadmap.md)). The photo viewer stays black on purpose, because photos look better on black.
- Text on the pale background uses `#6b6b6b` or darker, to keep enough contrast.

## Android project

[loreapp-mobile/android/](../loreapp-mobile/android) is generated by Capacitor and committed. What was changed by hand:

- [AndroidManifest.xml](../loreapp-mobile/android/app/src/main/AndroidManifest.xml): `POST_NOTIFICATIONS` permission and
  the default Firebase notification icon and channel.
- `android/app/google-services.json` (the app's Firebase client configuration, see
  [operations/local-development.md](operations/local-development.md)); the Gradle build applies the Google Services plugin only
  when that file exists. It is **git-ignored** (it holds the app's Firebase client settings, not the private
  service-account key, but it is kept out of Git all the same; see
  [decision 0014](decisions/0014-secrets-out-of-tracked-properties.md)). A fresh clone does not contain it: keep a copy.
- Launcher icons: generated by [icons.cjs](../loreapp-mobile/scripts/icons.cjs) (`npm run icons`) from
  `src/assets/icon/app-icon.png`.
- [capacitor.config.ts](../loreapp-mobile/capacitor.config.ts): app id `com.loreapp.app`; `androidScheme: http` and
  `cleartext: true` so it can reach the plain-HTTP development server (**must change for production**,
  [operations/production-checklist.md](operations/production-checklist.md)).
