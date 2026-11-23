# Production checklist

What has to change before friends use LoreApp on their own phones. Items are ordered roughly by when they block you.
This list is a snapshot of what is known to be missing; tick items off and add new ones as they appear.

## Blockers

- [x] **JWT secret**: replaced by a new one and moved to the git-ignored `secrets.properties` on 2026-11-16
  ([decision 0014](../decisions/0014-secrets-out-of-tracked-properties.md)).
- [ ] **Change the database password.** It was moved out of the tracked file but is still the value that was committed to Git
  (commit `d17e54e`). Change it in PostgreSQL (`ALTER USER ... PASSWORD '...'`) and in `secrets.properties`. Treat the old value as compromised.
- [ ] **Put the backend on a public server with HTTPS.** Today it only runs on the developer PC and the phone reaches it through
  `adb reverse`. It needs Java 21, PostgreSQL, a domain, a TLS certificate and an always-on host.
- [ ] **Point the app at that server.** Set `apiUrl` in [environment.prod.ts](../../loreapp-mobile/src/environments/environment.prod.ts)
  (it is still `http://localhost:8080/api`) and make sure the production build is the one that ships.
- [ ] **Turn off the development tools**: set `plan.test-endpoints=false` (it lets a group admin send the plan reminders on demand) and
  `plan.second-reminder-delay-minutes=1440` (it is 10 for testing). Check the reminder TTLs too
  (`plan.first-reminder-ttl-hours`, `plan.second-reminder-ttl-hours`, 6 h each): with a delay of a day between the two reminders
  they are independent, each one expires 6 h after it is sent.
- [ ] **Remove the cleartext allowance**: `androidScheme: 'http'` and `cleartext: true` in
  [capacitor.config.ts](../../loreapp-mobile/capacitor.config.ts) exist only so the app can talk to a plain-HTTP dev server.
- [ ] **Fix the production Angular build.** `ng build` (production) failed on SCSS size budgets (`anyComponentStyle` is 2 kB warning / 4 kB error
  in `angular.json`); raise or reduce them, then build the app with the production configuration.
- [ ] **Build a signed release APK** (Android Studio → *Generate Signed App Bundle / APK*, or `gradlew assembleRelease` with a signing
  config). **Create a keystore and back it up**: without the same keystore an installed app can never be updated.

## Security

- [ ] **Secrets as environment variables or a secrets store** (JWT secret, DB password, Cloudinary, mail, Firebase key) instead of
  properties files; the Firebase key as a server-side secret file.
- [ ] **Restrict CORS**: [SecurityConfig](../../loreapp/src/main/java/com/loreapp/loreapp/config/SecurityConfig.java) allows every origin with credentials.
- [ ] **Rate-limit login and the password-reset endpoints.**
- [x] `google-services.json` is now git-ignored ([decision 0014](../decisions/0014-secrets-out-of-tracked-properties.md)). Keep a copy
  somewhere safe: a fresh clone will not contain it.
- [x] `GET /groups/{id}` now requires membership (fixed 2026-11-16).
- [ ] **Inviting adds a user without their consent**: decide whether invitations should be accepted by the invited person
  ([groups](../features/groups-and-membership.md#known-limitations)).
- [ ] A way to **revoke sessions** if devices are lost ([authentication](../features/authentication.md#known-limitations)).

## Data

- [ ] **Replace `ddl-auto=update` with migrations** (Flyway or Liquibase) and set `ddl-auto=validate`.
- [ ] **Backups** of PostgreSQL, tested by restoring one.
- [ ] Set the **production values** of the feature properties: `nickname.effect-minutes` (intended 4320 = 3 days; it is 5 for testing).

## Services

- [ ] **A real mail server** (`spring.mail.*`) so password-reset codes are e-mailed instead of logged.
- [ ] **Cloudinary limits**: check the plan's storage and bandwidth against expected use; keep an eye on it if videos are added
  ([decision 0012](../decisions/0012-direct-signed-uploads-for-video.md)).
- [ ] The **Firebase service-account key** on the server, with outbound access to Google.
- [ ] Resolve the **open push issue** with the phone unlocked ([push notifications](../features/push-notifications.md#known-limitations)).

## Quality

- [x] The **Wrapped** no longer loads every user of the database (fixed 2026-11-16, [wrapped](../features/wrapped.md#known-limitations)).
- [ ] Add **automated tests** for the rules most likely to break: vote counting, permissions, the point ranking, the music window.
- [ ] Test the **release APK on a different phone** before sharing, and share through Firebase App Distribution, Google Play internal testing, or a direct APK
  (friends must allow "install unknown apps").
