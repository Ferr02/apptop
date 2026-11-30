# 0002. Layered backend, DTO records, and membership checked in services

**Status:** Accepted
**Date:** 2026-11-16 (recorded; the structure dates from the start of the project)
**Affects:** every feature; see [backend.md](../backend.md)

## Context

The backend is written to be **understandable by its owner**, who is learning it. It needs a structure that is conventional,
small, and where each kind of code has one obvious home.

## Decision

1. **Four layers**: `controller → service → repository → entity`. Controllers only translate HTTP; services hold all rules;
   repositories only query.
2. **DTOs are Java records** (`dto/request`, `dto/response`). Entities never leave the service layer.
3. **Permissions are checked inside each service method** (member of the group, admin, owner), not with annotations.
4. **Rule violations are `RuntimeException`s** (since 2026-11-30 `ApiException`, with a message code: see
   [languages](../features/languages.md)), turned into HTTP 400 + `{message}` by one global handler.
5. Field injection with `@Autowired`.

## Alternatives considered

| Option | Why not |
|---|---|
| Hexagonal / domain-driven layout | Far more structure than the project needs; harder to learn |
| Returning entities directly from controllers | Exposes the schema, risks lazy-loading errors and accidental leaks of fields (e.g. password hash) |
| `@PreAuthorize` rules for membership | Membership depends on data (the group of a resource), so the check needs a database lookup anyway and ends up as a method call |
| A custom exception hierarchy with distinct HTTP codes | More classes for little gain; the app only needs the message |

## Consequences

- **Good:** one obvious place for everything; the code reads top to bottom; records remove boilerplate; the API shape is independent
  of the tables.
- **Bad:** **security is by convention**: a new endpoint is open to any logged-in user until its author adds the check. This
  has already left one gap (`GET /groups/{id}` had none; found by reading the code on 2026-11-16 and fixed the same day).
- **Bad:** every rule error is a 400, so the client cannot tell "forbidden" from "invalid" except by reading the text.
- **Bad:** field injection hides dependencies and makes unit tests harder than constructor injection would.
- **How to undo it:** introduce typed exceptions (and statuses) in `GlobalExceptionHandler`; move checks to a shared
  `GroupAccess` helper; switch to constructor injection class by class.

## Notes

Code: [controller/](../../loreapp/src/main/java/com/loreapp/loreapp/controller),
[service/](../../loreapp/src/main/java/com/loreapp/loreapp/service),
[GlobalExceptionHandler](../../loreapp/src/main/java/com/loreapp/loreapp/config/GlobalExceptionHandler.java).
