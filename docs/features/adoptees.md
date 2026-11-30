# Adoptees

**Hidden since 2026-11-30.** The tab, the adopt option, the chooser when creating an event, the card in the event, the
pending votes and the adoptee as chat notification title are all off. Data and server code are kept. To bring it back:
`adoptees: true` in [features.ts](../../loreapp-mobile/src/app/features.ts) and `features.adoptees=true` on the server.
What follows describes the feature when it is on.

> The group can "adopt" a person, a pet or a thing. The whole group votes on it, and afterwards members give it points for
> sightings, interactions and masterclasses, producing a ranking.

**Status:** Implemented
**Related decisions:** [0004 Lazy resolution of votes](../decisions/0004-lazy-resolution-of-votes.md),
[0003 Private photos on Cloudinary](../decisions/0003-private-photos-on-cloudinary.md)

## What the user sees

- On the Group tab, the **Adoptats** tab lists the group's adoptees ranked from most to fewest points, each with its
  photo (tap to enlarge), description, position (`#1`), total points and a **Puntuar** button.
- **+ Adoptar** opens a form: name, description and an optional photo. This starts a **vote**, it does not adopt at once.
- **Puntuar** opens a small sheet with three options. Choosing one gives the points at once and re-sorts the list:

  | Option | Meaning | Points |
  |---|---|---|
  | Avistament | you saw it | +1 |
  | Interacció | you interacted with it | +2 |
  | Masterclass | a special occasion | +3 |

- Open proposals appear above the list with *Sí* / *No* buttons, who proposed them and how many "yes" are needed. They are also
  listed in the **Votacions pendents** of the Perfil tab (with the tab badge).

## Rules

### Adopting (the vote)

- Any member can propose; the proposer's "yes" is automatic.
- **Everyone in the group votes**, the proposer included: N = all members.
- It needs **more than half** of all members saying yes (`yes × 2 > N`). People who do not vote count as "no".
- It is **approved** the moment that majority is reached, and **rejected** as soon as it can no longer be reached
  (`no × 2 ≥ N`) or when the time (`adoptee.vote-hours`, 24 h) runs out.
- A rejected proposal **deletes its photo** from the cloud.
- Name ≤ 60 characters (required), description ≤ 500, **100 adoptees per group** at most, and no two open proposals with the
  same name.
- If the group fills up while a vote is open, approval turns into rejection.

### How points are earned

- Every point is an **action** stored in `adoptee_actions` with its type and points. A total is the sum of the
  adoptee's actions.
- Besides the *Puntuar* button, **creating an event that involves an adoptee gives it a Masterclass (+3)**, credited to the
  event's creator ([events](events.md)).
- Any member can give points, as often as they like. There is no cooldown and no limit.

### Ranking

Points descending; ties are broken by **the oldest adoption first**, then by id. `AdopteeService.topName` uses the same order
to pick "the top adoptee", whose name is shown as the title of chat notifications
([push](push-notifications.md)).

## How it works

- [AdopteeVoteService](../../loreapp/src/main/java/com/loreapp/loreapp/service/AdopteeVoteService.java) runs proposals and votes.
  Like nicknames, **expired votes are closed lazily** whenever someone looks
  ([decision 0004](../decisions/0004-lazy-resolution-of-votes.md)). On approval it creates the `Adoptee` and moves the photo
  reference over; on rejection it deletes the photo.
- [AdopteeService](../../loreapp/src/main/java/com/loreapp/loreapp/service/AdopteeService.java) lists the ranking
  (`list`), records an action (`act`) and computes the leader (`topName`). A single grouped query gives the points of all
  adoptees at once.
- On the phone the [group page](../../loreapp-mobile/src/app/group/group.page.ts) shows the ranking, the proposals and the
  *Puntuar* sheet; proposals waiting for the user come from
  [VoteNoticeService](../../loreapp-mobile/src/app/services/vote-notice.service.ts).

## Data

Tables `adoptees`, `adoptee_actions`, `adoptee_votes`, `adoptee_ballots`, `event_adoptees`
([data-model.md](../data-model.md)). Endpoints under `/groups/{id}/adoptees`, `/adoptee-votes`, `/adoptees/{id}/actions`
([api.md](../api.md)).

## Code

- Backend: [AdopteeController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/AdopteeController.java),
  [AdopteeService](../../loreapp/src/main/java/com/loreapp/loreapp/service/AdopteeService.java),
  [AdopteeVoteService](../../loreapp/src/main/java/com/loreapp/loreapp/service/AdopteeVoteService.java),
  entities [Adoptee](../../loreapp/src/main/java/com/loreapp/loreapp/entity/Adoptee.java),
  [AdopteeAction](../../loreapp/src/main/java/com/loreapp/loreapp/entity/AdopteeAction.java),
  [AdopteeActionType](../../loreapp/src/main/java/com/loreapp/loreapp/entity/AdopteeActionType.java) (the point values),
  [AdopteeVote](../../loreapp/src/main/java/com/loreapp/loreapp/entity/AdopteeVote.java),
  [AdopteeBallot](../../loreapp/src/main/java/com/loreapp/loreapp/entity/AdopteeBallot.java),
  [AdopteeActionRepository](../../loreapp/src/main/java/com/loreapp/loreapp/repository/AdopteeActionRepository.java)
- App: [group page](../../loreapp-mobile/src/app/group/group.page.ts),
  [profile tab](../../loreapp-mobile/src/app/tab3/tab3.page.ts),
  [VoteNoticeService](../../loreapp-mobile/src/app/services/vote-notice.service.ts),
  [GroupService](../../loreapp-mobile/src/app/services/group.service.ts)

## Known limitations

- **Points can be farmed**: nothing stops one person from pressing *Puntuar* repeatedly. Ideas for limits (a daily bonus for
  the first interaction, caps) are in the [roadmap](../roadmap.md).
- An adoptee **cannot be edited, renamed or removed** after adoption.
- The majority counts **current** members, so people joining mid-vote move the threshold.
- Adoption votes and points are not announced by push notification.
- Per-action history is stored but not shown anywhere in the app.
