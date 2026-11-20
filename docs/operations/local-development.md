# Local development

Everything runs on one Windows PC: PostgreSQL, the Spring Boot backend, and the app on an Android emulator or a USB-connected phone.

## What you need installed

| Tool | Used for |
|---|---|
| JDK 21 | The backend (`java.version` in [pom.xml](../../loreapp/pom.xml)); the Maven wrapper downloads Maven itself |
| PostgreSQL | The database; the backend expects a database named `loreapp` on `localhost:5432` |
| Node.js + npm | Building the app |
| Android Studio (SDK, platform-tools, emulator) | `adb`, the emulator and the Android build. The SDK is at `%LOCALAPPDATA%\Android\Sdk`; `adb` is in `platform-tools` and is usually **not on the PATH** |
| An AVD (virtual phone) | The Pixel 8 emulator is called `Pixel_8`; use an image **with Google Play** if you want push notifications |

## 1. Database

Create an empty PostgreSQL database `loreapp`. The user and password the backend uses are in
[application.properties](../../loreapp/src/main/resources/application.properties). Tables are created by Hibernate the first time the
backend starts ([decision 0011](../decisions/0011-configuration-and-secrets.md)).

## 2. Backend

```
cd loreapp
./mvnw spring-boot:run          # on Windows PowerShell: .\mvnw.cmd spring-boot:run
```

It listens on **port 8080**. In the log, look for `Started LoreappApplication` and, if push is configured, `Push notifications ON`
(otherwise `Push notifications OFF: no Firebase key file`; that is fine).

Private settings go in `loreapp/secrets.properties` (git-ignored). **The backend does not start without it**: it holds the database
password and the JWT secret ([decision 0014](../decisions/0014-secrets-out-of-tracked-properties.md)). On a fresh clone, create it first.
The names the code reads:

| Property | Purpose |
|---|---|
| `spring.datasource.password` | The PostgreSQL password of the user set in `application.properties` |
| `jwt.secret` | The key that signs sessions; any long random string (64 random bytes in base64 is plenty) |
| `cloudinary.cloud-name`, `cloudinary.api-key`, `cloudinary.api-secret` | Photos. Without them, uploading says the photo service is not configured |
| `spring.mail.host` (and the usual `spring.mail.*`), `app.mail.from` | Real e-mail. **Without a mail host, the password-reset code is written to the backend log instead**, which is what you want in development |

Dev-time shortcuts: the nickname effect lasts 5 minutes (`nickname.effect-minutes`) and votes 24 h; change them in
`application.properties` to test faster.

## 3. The app

```
cd loreapp-mobile
npm install
npx ng build --configuration development     # wait for "Application bundle generation complete"
npx cap sync android
cd android
.\gradlew.bat assembleDebug
```

The debug APK is `android/app/build/outputs/apk/debug/app-debug.apk`.

> **Pitfall.** If `ng build` fails, an older bundle may still be in `www/` and the following steps will happily install the *old* app.
> Only continue when the build prints **Application bundle generation complete**.
>
> The production configuration (`ng build` without `--configuration development`) currently fails on SCSS size budgets and uses
> the same `apiUrl`; see [production-checklist.md](production-checklist.md).

## 4. Install and connect

The app finds the backend at `http://localhost:8080/api` ([environment.ts](../../loreapp-mobile/src/environments/environment.ts)); on a phone
or emulator `localhost` is the phone itself, so the port is **forwarded** over USB/ADB:

```
adb devices                                   # the device must say "device"
adb -s <serial> reverse tcp:8080 tcp:8080     # repeat after every reconnect or emulator restart
adb -s <serial> install -r -t app-debug.apk   # -t is needed for this debug build
adb -s <serial> shell am start -n com.loreapp.app/.MainActivity
```

- **Emulator**: serial `emulator-5554`. Start it from Android Studio, or with `emulator -avd Pixel_8`. If it freezes on a black screen,
  kill the `emulator`/`qemu` processes, delete `*.lock` in the AVD folder and cold-boot it.
- **Real phone**: enable *Developer options → USB debugging*, connect the cable, choose *File transfer*, and accept the
  "Allow USB debugging" prompt. If `adb devices` shows `unauthorized`, revoke the USB debugging authorisations in the phone's developer options
  and reconnect. The `adb reverse` forward is lost whenever the cable is unplugged.

## Push notifications

Push needs three things, none of them committed to Git:

1. A **Firebase project** (the free plan is enough; Analytics is not needed) with an Android app registered as `com.loreapp.app`.
2. **`google-services.json`** from that app, saved as `loreapp-mobile/android/app/google-services.json` (the Gradle build applies the Google
   Services plugin only when this file exists). It is git-ignored, so a fresh clone needs it downloaded again from the Firebase console.
3. A **service-account private key** (Firebase console → Project settings → Service accounts → *Generate new private key*), saved as
   `loreapp/firebase-service-account.json` (**git-ignored; never share or paste it**). The property `firebase.service-account-path` points to it.
   Make sure the file name really ends in a single `.json`: Windows hides extensions and downloads sometimes end up as
   `....json.json`, and the server will report that the key was not found.

On the device, push also needs **Google Play services** (the emulator image must be a "Google Play" one) and, on Android 13+, the
notification permission. See [push notifications](../features/push-notifications.md) for behaviour and the open issue.

## Useful checks

| Question | Where to look |
|---|---|
| Did the server start, and is push on? | The backend log (`Started LoreappApplication`, `Push notifications ON`) |
| Did a notification leave the server? | The log line `Push '<title>': N sent, M failed` |
| Did the phone receive it? | `adb logcat` filtered by `com.loreapp.app` / `FCM` |
| Is this phone registered for push? | Table `device_tokens` |
| What code did the password-reset e-mail contain? | The backend log (`[MAIL NOT CONFIGURED] Would send ...`) |
| Is the notification permission granted? | `adb shell dumpsys package com.loreapp.app` → `POST_NOTIFICATIONS: granted=` |

Changing the app icon: replace `loreapp-mobile/src/assets/icon/app-icon.png` and run `npm run icons`
([icons.cjs](../../loreapp-mobile/scripts/icons.cjs)).
