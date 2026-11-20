# 0001. Stateless JWT sessions with a sliding renewal

**Status:** Accepted
**Date:** 2026-11-16 (recorded; the decision dates from the start of the project)
**Affects:** [Authentication](../features/authentication.md)

## Context

A mobile app talks to a REST API. The server should stay simple (one instance, no shared session store) and users should
**not be asked to log in again and again** on a phone they use daily.

## Decision

- The server issues a **signed JWT** (subject = the user's e-mail) on login and registration, and every request carries it in
  the `Authorization: Bearer` header. No server-side session exists; Spring Security runs in `STATELESS` mode and CSRF
  protection is off (no cookies are used).
- A token is valid for **90 days**. When **less than half** of its life is left, the next response carries a **fresh token** in
  the `X-Auth-Token` header, which the app stores instead. The session therefore ends only after 90 days without use.
- The token is kept in the WebView's `localStorage`.

## Alternatives considered

| Option | Why not |
|---|---|
| Server-side sessions with a cookie | Awkward in a Capacitor WebView; needs session storage on the server and sticky sessions if it ever scales to two instances |
| Short-lived access token + refresh token | The better security design, but twice the moving parts (two tokens, a refresh endpoint, revocation storage) for a friends' app |
| One long token with no renewal | Users would be thrown out abruptly after the period even while using the app daily |

## Consequences

- **Good:** nothing to store or share on the server; trivial to run, easy to scale horizontally; users stay logged in while active.
- **Bad:** a token **cannot be revoked** before it expires (logout only forgets it on the phone; changing the password does not
  cancel old tokens). `localStorage` is readable by any script in the WebView.
- **Bad:** the signing secret is critical; if it leaks, anyone can forge tokens. It must be rotated before production
  ([0011](0011-configuration-and-secrets.md)).
- **How to undo it:** introduce a refresh-token table and short access tokens; the filter and the interceptor are the only
  places that would change.

## Notes

Code: [JwtUtil](../../loreapp/src/main/java/com/loreapp/loreapp/security/JwtUtil.java),
[JwtFilter](../../loreapp/src/main/java/com/loreapp/loreapp/security/JwtFilter.java),
[SecurityConfig](../../loreapp/src/main/java/com/loreapp/loreapp/config/SecurityConfig.java),
[auth.interceptor.ts](../../loreapp-mobile/src/app/interceptors/auth.interceptor.ts).
