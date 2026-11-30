# Authentication

> Create an account, log in with e-mail and password, stay logged in while using the app, and recover a forgotten
> password with a code sent by e-mail.

**Status:** Implemented
**Related decisions:** [0001 Stateless JWT sessions](../decisions/0001-stateless-jwt-sessions.md),
[0011 Configuration and secrets](../decisions/0011-configuration-and-secrets.md)

## What the user sees

- **Register**: username, e-mail and password (at least 6 characters). The user is logged in at once.
- **Log in**: e-mail and password. The first screen after login is the Timeline.
- **Session over**: if the token is missing or expired, the app goes back to the login page with a message
  ("expired") and nothing else is lost.
- **Forgot password**: type the e-mail → a 6-digit code arrives by e-mail → type the code and a new password → back to the
  login page with a confirmation.

## Rules

- Username and e-mail must each be unique (checked on register).
- Passwords are stored only as **BCrypt** hashes.
- The login identity is the **e-mail**. The username is only a display name.

### Sliding session

A token lasts **90 days**, but it renews itself while the app is used: when less than half of a token's life is left,
the server answers the request with a fresh token in the `X-Auth-Token` header, and the app swaps it in. A user who opens
the app at least every ~45 days never has to log in again; one who disappears for 90 days must.

### Password recovery

| Rule | Value |
|---|---|
| Code | 6 digits, random, stored **hashed** |
| Valid for | 15 minutes |
| Wrong guesses | 5 and the code is discarded |
| Asking again | ignored if the previous code is under 60 s old |
| New password | at least 6 characters |

The answer to "forgot password" is **always the same**, whether or not the e-mail belongs to an account, so the
endpoint cannot be used to find out who is registered. A wrong, expired or missing code all give the same message.

## How it works

```mermaid
sequenceDiagram
    participant App
    participant F as JwtFilter
    participant S as Service
    App->>F: request + "Authorization: Bearer token"
    F->>F: token valid? load user by e-mail
    F->>F: less than half its life left?
    F-->>App: (response carries X-Auth-Token: new token)
    F->>S: authenticated user
```

1. [AuthService](../../loreapp/src/main/java/com/loreapp/loreapp/service/AuthService.java) registers or logs in and
   returns a token made by [JwtUtil](../../loreapp/src/main/java/com/loreapp/loreapp/security/JwtUtil.java). The token's
   subject is the e-mail.
2. On every later request [JwtFilter](../../loreapp/src/main/java/com/loreapp/loreapp/security/JwtFilter.java) reads the
   `Authorization` header, validates the signature and expiry, loads the user and puts it in Spring's security context.
   An invalid token is simply ignored, so the request continues unauthenticated and Spring answers 401/403.
3. [SecurityConfig](../../loreapp/src/main/java/com/loreapp/loreapp/config/SecurityConfig.java) lets `/api/auth/**`
   through and requires authentication for everything else.
4. On the phone, the [interceptor](../../loreapp-mobile/src/app/interceptors/auth.interceptor.ts) attaches the token,
   stores renewed tokens, and sends the user to the login page on 401/403.
5. Recovery is in [PasswordResetService](../../loreapp/src/main/java/com/loreapp/loreapp/service/PasswordResetService.java);
   the e-mail goes through [MailService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MailService.java), which
   **only logs the message** to the server console when no mail server is configured. In development the code is read
   from the backend log.

## Data

Tables: `users`, `password_reset_codes` ([data-model.md](../data-model.md)). Endpoints: `/auth/*` ([api.md](../api.md#authentication--featuresauthenticationmd)).

## Code

- Backend: [AuthController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/AuthController.java),
  [AuthService](../../loreapp/src/main/java/com/loreapp/loreapp/service/AuthService.java),
  [PasswordResetService](../../loreapp/src/main/java/com/loreapp/loreapp/service/PasswordResetService.java),
  [MailService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MailService.java),
  [JwtUtil](../../loreapp/src/main/java/com/loreapp/loreapp/security/JwtUtil.java),
  [JwtFilter](../../loreapp/src/main/java/com/loreapp/loreapp/security/JwtFilter.java),
  [UserDetailsServiceImpl](../../loreapp/src/main/java/com/loreapp/loreapp/security/UserDetailsServiceImpl.java),
  [SecurityConfig](../../loreapp/src/main/java/com/loreapp/loreapp/config/SecurityConfig.java),
  [User](../../loreapp/src/main/java/com/loreapp/loreapp/entity/User.java),
  [PasswordResetCode](../../loreapp/src/main/java/com/loreapp/loreapp/entity/PasswordResetCode.java)
- App: [login](../../loreapp-mobile/src/app/pages/login/login.page.ts),
  [register](../../loreapp-mobile/src/app/pages/register/register.page.ts),
  [forgot-password](../../loreapp-mobile/src/app/pages/forgot-password/forgot-password.page.ts),
  [AuthService](../../loreapp-mobile/src/app/services/auth.service.ts),
  [AuthGuard](../../loreapp-mobile/src/app/guards/auth.guard.ts),
  [interceptor](../../loreapp-mobile/src/app/interceptors/auth.interceptor.ts)

## Known limitations

- **No rate limiting on login**: someone can try passwords as fast as the server answers. Needed before going public.
- **A token cannot be revoked.** Logging out only deletes it from the phone; a copied token stays valid until it
  expires. Changing the password does not invalidate existing tokens.
- The token is kept in `localStorage`, readable by any script in the WebView. Acceptable for a closed app that loads
  no third-party scripts; worth revisiting otherwise.
- The JWT signing secret now lives in the git-ignored `secrets.properties` and was replaced on 2026-11-16 (the old one had been
  committed to Git); see [decision 0014](../decisions/0014-secrets-out-of-tracked-properties.md). Replacing it logs everybody out once.
- Registration is open to anyone who can reach the server; there is no e-mail verification.

## Account options ("Opcions avançades")

The gear at the top of the Profile tab opens `/tabs/settings` (it replaces the old sign-out icon). Two rows open their own
pages, **Notificacions** (`/tabs/settings/notifications`) and **Compte** (`/tabs/settings/account`). In Compte: change the **name**, the
**e-mail** (asks for the password; returns a new session token) and the **password** (asks for the current one). On the main page: **sign out** and
**delete the account** (asks for the password and a confirmation). A wrong password answers 400, never 401, so the app does not
take it for an expired session.

**Deleting an account** ([AccountService](../../loreapp/src/main/java/com/loreapp/loreapp/service/AccountService.java)) removes the
personal data (name, e-mail, password, description, picture, nicknames, phones, join requests) and leaves every group (the
administration is handed over as when leaving). Events, photos, comments and messages **stay**, signed "Usuari eliminat #id"; the row
remains with an address in `@deleted.invalid` (hidden from the user search), and the real e-mail can register again.

Endpoints: `PUT /users/me/username`, `PUT /users/me/email`, `PUT /users/me/password`, `POST /users/me/delete`.

Limits: changing the password does not sign out other phones (their tokens stay valid until they expire); a new e-mail is not
verified by sending a message to it.

## Registration by invitation

Registering asks for an **invitation code** (`XXXX-XXXX`; capitals and the hyphen do not matter). Each code creates **one** account,
expires after **14 days** and can be revoked while unused. Only the e-mails in `invite.admin-emails` (put it in
`secrets.properties`, never in the repository) see **Profile → gear → Invitacions**, where they create, copy and revoke codes
([InviteService](../../loreapp/src/main/java/com/loreapp/loreapp/service/InviteService.java), table `invite_codes`).
Endpoints: `GET /invites/access`, `GET`/`POST /invites`, `DELETE /invites/{id}`; `POST /auth/register` takes `inviteCode`.
`invite.required=false` opens registration again.

**Before deploying to a server:** add `invite.admin-emails` there, with the e-mail of an account that **already exists** (nobody can
create the first code otherwise). Older APKs can no longer register, because they do not send a code.

Limits: it only closes **registration**; it does not remove anybody who already has an account, and there is no limit of attempts.
