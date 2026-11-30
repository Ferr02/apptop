# Backend (Spring Boot API)

Code: [loreapp/](../loreapp) · Java package `com.loreapp.loreapp` ·
Spring Boot 4.1, Java, PostgreSQL, Spring Security + JWT, Spring Data JPA (Hibernate).

## Layers

Every feature follows the same path:

```
HTTP request
   │
   ▼
controller/   reads the request, calls ONE service method, returns the response. No logic.
   │
   ▼
service/      all the rules: permissions, validation, transactions, calls to other services
   │
   ▼
repository/   Spring Data interfaces: database queries only
   │
   ▼
entity/       JPA classes: one per table
```

`dto/request` and `dto/response` hold the shapes that travel over HTTP. They are Java `record`s, so they are immutable
and have no boilerplate. **Entities never leave the service layer**: a service converts them to a response record, so
the API can change without touching the tables and the other way round. See
[decision 0002](decisions/0002-layered-backend-and-dto-records.md).

| Package | Contains | Example |
|---|---|---|
| [controller](../loreapp/src/main/java/com/loreapp/loreapp/controller) | One class per area, `@RestController` | [ChatController](../loreapp/src/main/java/com/loreapp/loreapp/controller/ChatController.java) |
| [service](../loreapp/src/main/java/com/loreapp/loreapp/service) | Business rules, `@Service` | [ChatService](../loreapp/src/main/java/com/loreapp/loreapp/service/ChatService.java) |
| [repository](../loreapp/src/main/java/com/loreapp/loreapp/repository) | `JpaRepository` interfaces | [ChatMessageRepository](../loreapp/src/main/java/com/loreapp/loreapp/repository/ChatMessageRepository.java) |
| [entity](../loreapp/src/main/java/com/loreapp/loreapp/entity) | Tables | [ChatMessage](../loreapp/src/main/java/com/loreapp/loreapp/entity/ChatMessage.java) |
| [dto](../loreapp/src/main/java/com/loreapp/loreapp/dto) | Request and response records | [SendChatMessageRequest](../loreapp/src/main/java/com/loreapp/loreapp/dto/request/SendChatMessageRequest.java) |
| [security](../loreapp/src/main/java/com/loreapp/loreapp/security) | JWT creation, validation and the request filter | [JwtFilter](../loreapp/src/main/java/com/loreapp/loreapp/security/JwtFilter.java) |
| [config](../loreapp/src/main/java/com/loreapp/loreapp/config) | Spring Security rules, global error handling | [SecurityConfig](../loreapp/src/main/java/com/loreapp/loreapp/config/SecurityConfig.java) |

## Authentication

Everything under `/api` requires a valid JWT except `/api/auth/**`.
[SecurityConfig](../loreapp/src/main/java/com/loreapp/loreapp/config/SecurityConfig.java) switches CSRF off (there are
no cookies), makes sessions stateless and installs [JwtFilter](../loreapp/src/main/java/com/loreapp/loreapp/security/JwtFilter.java)
before Spring's own login filter. Details: [features/authentication.md](features/authentication.md).

The controllers receive the logged-in user as `@AuthenticationPrincipal UserDetails`; its `getUsername()` is the
**e-mail** (the JWT subject), which every service then turns into a `User` with `UserService.getByEmail`.

## Authorization

There is no role framework and no `@PreAuthorize`. Each service method checks what it needs, and always the same
way:

- **Group member**: `groupMemberRepository.existsByGroupAndUser(group, user)`, else
  `"No ets membre d'aquest grup"`. Almost every service has a private `requireMember` helper.
- **Group administrator**: the `role` column of `GroupMember` is `"ADMIN"` (the creator) or `"MEMBER"`.
  Used for join requests and for deleting other people's photos.
- **Owner**: compare the entity's author with the logged-in user (e.g. only the event's creator can set its song).

> Consequence: a new endpoint is **not safe by default** beyond "has a valid token". Whoever writes it must add the
> membership check. This is the first thing to review in any new service method.

## Error handling

[GlobalExceptionHandler](../loreapp/src/main/java/com/loreapp/loreapp/config/GlobalExceptionHandler.java) turns
exceptions into JSON `{ "message": "..." }`:

| Exception | HTTP status | Message |
|---|---|---|
| `ApiException` (what services throw for any rule violation) | 400 | `code` and its translated `message` |
| Any other `RuntimeException` | 400 | the exception's own text |
| `MethodArgumentNotValidException` (a `@Valid` request failed) | 400 | "Invalid data", translated |
| `AuthenticationException` (bad credentials) | 401 | "Wrong credentials", translated |

Services therefore throw `new ApiException("code", values...)` ([languages](features/languages.md)). A missing
or expired token never reaches this handler: Spring Security answers 401/403 itself, and the app treats both as
"session over" ([mobile.md](mobile.md#http-and-session)).

## Conventions

- **No user-facing text in the code**: it lives in `messages*.properties` ([languages](features/languages.md)). Code,
  comments and documentation are in English.
- **Field injection** with `@Autowired` is used everywhere (consistent, short; constructor injection would be the more
  testable choice if tests are added).
- **Limits are constants** in the service that owns them (`MAX_PER_EVENT`, `MAX_LENGTH`...), or properties when they
  must change without recompiling (vote durations).
- **Transactions**: `@Transactional` on methods that write more than one row or that resolve votes.
- **Collections of names** are built once per request (`DisplayNameService.names(group)`) and passed down, never
  queried per item. See [features/nicknames.md](features/nicknames.md).
- **External services sit behind one class each** ([architecture.md](architecture.md#principles-that-run-through-the-whole-system)).

## Configuration

[application.properties](../loreapp/src/main/resources/application.properties) holds the defaults; private values come
from `secrets.properties` and the Firebase key file (both git-ignored). The backend **does not start without**
`secrets.properties` (it holds the database password and the JWT secret). See
[decision 0011](decisions/0011-configuration-and-secrets.md) and [decision 0014](decisions/0014-secrets-out-of-tracked-properties.md).

| Property | Meaning |
|---|---|
| `spring.datasource.*` | PostgreSQL connection |
| `spring.jpa.hibernate.ddl-auto=update` | Hibernate creates and alters tables on start |
| `jwt.secret`, `jwt.expiration` | Signing key and token lifetime (90 days, renewed while used) |
| `nickname.vote-hours`, `nickname.effect-minutes` | How long a nickname vote lasts, and how long an approved nickname is shown |
| `adoptee.vote-hours` | How long an adoption vote lasts |
| `firebase.service-account-path` | Firebase key file; without it, push is switched off and everything else works |
| `spring.servlet.multipart.max-file-size` / `max-request-size` | Upload limits (8 MB per file, 50 MB per request) |
| `spring.config.import=optional:file:./secrets.properties` | Loads the git-ignored secrets: **`spring.datasource.password`, `jwt.secret`**, Cloudinary and mail credentials ([decision 0014](decisions/0014-secrets-out-of-tracked-properties.md)) |

## Adding a feature: the usual checklist

1. Entity + repository (and a [data-model.md](data-model.md) update).
2. Request/response records.
3. Service with the membership/ownership check **first**.
4. Thin controller, then an [api.md](api.md) entry.
5. A feature document in [features/](features/README.md), and a decision record if a real choice was made.
