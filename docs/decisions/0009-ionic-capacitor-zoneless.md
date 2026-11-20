# 0009. Ionic + Capacitor, Angular NgModules, zoneless rendering

**Status:** Accepted
**Date:** 2026-11-16 (recorded; the stack was chosen at the start of the project)
**Affects:** [mobile.md](../mobile.md), [Timeline](../features/timeline.md), [Push notifications](../features/push-notifications.md)

## Context

One developer, learning as they build, wants a mobile app with ordinary web skills, one codebase, and a path to Android (and
possibly iOS later). Native features needed are modest: push notifications, haptics, the status bar.

## Decision

- **Ionic 9 + Angular 22**, packaged for Android by **Capacitor 8**. The UI is web technology inside a WebView, with Ionic's
  mobile-style components.
- **Angular NgModules** (not standalone components), as the Ionic starter generates them.
- **Zoneless** change detection (Angular's current default): no zone.js. Components use `ChangeDetectionStrategy.Eager`, and the
  HTTP interceptor forces a re-render of the whole app after each response. Code that changes state outside an HTTP call
  calls `detectChanges()` itself.
- Native capabilities come through Capacitor plugins (push notifications, haptics, status bar, keyboard, app).

## Alternatives considered

| Option | Why not |
|---|---|
| Native Android (Kotlin) | A second language and toolchain, and no path to iOS from the same code |
| React Native / Flutter | Another framework to learn from scratch; Angular/TypeScript was the chosen path |
| A plain PWA | No reliable push notifications, no store distribution |

## Consequences

- **Good:** one TypeScript codebase; fast iteration with a browser; a rich component library; Capacitor opens the native door
  when needed.
- **Bad:** it is a WebView: heavier than native, and long timelines or animations need care. Audio and notifications follow the
  WebView's rules (a tap is needed before sound can start; see [Music](../features/music.md)).
- **Bad (zoneless):** a value changed in a timer or event handler does **not** update the screen unless `detectChanges()` is
  called. A missing call is the first suspect in "the data changed but the screen did not".
- **Bad:** NgModules are the older Angular style; new Angular examples use standalone components.
- **How to undo it:** the API is independent of the app, so a different client can be built against it unchanged.

## Notes

Android project and build: [mobile.md](../mobile.md#android-project) and
[operations/local-development.md](../operations/local-development.md).
