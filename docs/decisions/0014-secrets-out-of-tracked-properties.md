# 0014. Database password and JWT secret leave the tracked properties file

**Status:** Accepted (partly supersedes [0011](0011-configuration-and-secrets.md))
**Date:** 2026-11-16
**Affects:** [Authentication](../features/authentication.md), [operations/local-development.md](../operations/local-development.md),
[operations/production-checklist.md](../operations/production-checklist.md)

## Context

[0011](0011-configuration-and-secrets.md) left two secrets in the **tracked** `application.properties`: the development database password
and the JWT signing secret. Both were committed to Git (commit `d17e54e`) and the 0011 record flagged them as a defect to fix.

## Decision

- Both properties are **removed from `application.properties`** and live in the git-ignored
  [`secrets.properties`](../operations/local-development.md#2-backend), which the application already imported
  (`spring.config.import=optional:file:./secrets.properties`). `application.properties` keeps only a comment saying where they went.
- The **JWT secret was replaced by a newly generated one** (64 random bytes). The old value is no longer used.
- Consequence for users: every token signed with the old secret stopped being valid, so **everybody has to log in once again**.
- `google-services.json` (the Firebase client configuration) is now **git-ignored** through the Android project's `.gitignore`.

## Alternatives considered

| Option | Why not (yet) |
|---|---|
| Environment variables instead of `secrets.properties` | The right target for production; no gain on a single development PC, and it needs a server to hold them |
| Keep the values and only rotate them | Leaves the next secret to leak the same way; the file would keep inviting it |
| Rewrite Git history to erase the old values | Does not undo the exposure (anyone who has cloned the repository keeps them) and is destructive; rotating is what counts |

## Consequences

- **Good:** a new secret from now on never enters Git by accident; the JWT secret is already rotated.
- **Bad (still open):** the **database password was moved, not changed**: it is still the value that sits in the Git history. The
  PostgreSQL password must be changed in the database (`ALTER USER`) and in `secrets.properties`. Until then, treat the history as
  exposing it.
- **Bad:** a fresh clone of the repository **does not start** until `secrets.properties` has `spring.datasource.password` and
  `jwt.secret` (see [local-development](../operations/local-development.md#2-backend)); this is the point of the change.
- **Bad:** the repository history still contains the old values. If the repository is ever made public, the history must be considered
  burned.
- **How to undo it:** put the two properties back in `application.properties`. Not recommended.
