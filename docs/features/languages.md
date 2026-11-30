# Languages

> The app is written in English, with Valencian as a second language, and made so that adding another one means adding
> files, not changing screens.

## What the user sees

- The app opens in the phone's language if it has it, otherwise in **English**.
- **Settings → Language** changes it. The app reloads so nothing keeps text of the previous language.
- Dates, month names and plurals follow the chosen language. Server errors, notifications and the password e-mail do too.
- What people write (events, comments, nicknames...) is never translated. The privacy policy is only in English.

## How it works

| Where | Texts | Notes |
|---|---|---|
| App | [translations/en.json](../../loreapp-mobile/src/app/i18n/translations/en.json), `ca.json` | [Transloco](https://jsverse.gitbook.io/transloco); the files travel inside the app |
| Server | [messages.properties](../../loreapp/src/main/resources/messages.properties), `messages_ca.properties` | Spring `MessageSource` |

- A text missing in a language shows in English.
- The app sends `Accept-Language` with every request ([interceptor](../../loreapp-mobile/src/app/interceptors/auth.interceptor.ts)).
- A server error is `{ "code": "comment.notFound", "message": "..." }`: the code is stable, the message is translated.
- Notifications are written with no request around, so the user's language is saved (`users.language`) each time their
  phone registers ([DeviceService](../../loreapp/src/main/java/com/loreapp/loreapp/service/DeviceService.java)).

## Writing a new text

- **Never** write visible text in a template or a class.
- App: add the key to `en.json` and every other file. Template: `{{ 'section.name' | transloco }}`. TypeScript:
  `t('section.name', { value })` from [i18n.ts](../../loreapp-mobile/src/app/i18n/i18n.ts).
- Values use single braces, `{name}`. Plurals: `{count, plural, one {# photo} other {# photos}}`.
- Dates: only through [dates.ts](../../loreapp-mobile/src/app/i18n/dates.ts) (or the `when` pipe).
- Server: `throw new ApiException("section.name", values...)` or `messages.get(...)`; add the code to every
  `messages*.properties`. Values are `{0}`, `{1}`; an apostrophe is written twice (`''`).
- Do not build a sentence by joining translated pieces: word order changes between languages.

## Adding a language (say, Spanish)

1. Copy `en.json` to `es.json` and translate it.
2. Add one line to [languages.ts](../../loreapp-mobile/src/app/i18n/languages.ts): code, name, date locale, file.
3. Copy `messages.properties` to `messages_es.properties` and translate it.
4. Run the checks.

## Checks

- App: `npm run i18n:check` (same keys and values as English; no unknown key in the code).
- Server: [MessagesTest](../../loreapp/src/test/java/com/loreapp/loreapp/service/MessagesTest.java), part of `mvnw test`.
