# Nicknames

> Members can give each other nicknames. The group can vote to *use* one in place of a person's name, and while it is active
> it is the name shown for that person everywhere inside the group.

**Status:** Implemented (effect time is set to 5 minutes for testing)
**Related decisions:** [0004 Lazy resolution of votes](../decisions/0004-lazy-resolution-of-votes.md),
[0005 Display names resolved in one place](../decisions/0005-display-names-in-one-place.md)

## What the user sees

- **Proposing nicknames.** Open another member's profile (Group tab → a member). Under *Malnoms* every member can
  **add a nickname** (a text box); each one lists who proposed it. Each nickname has a **Votar** button and, when
  allowed, a delete button.
- **Starting a vote.** *Votar* on a nickname starts a vote to use it instead of that person's name.
- **Voting.** Everyone in the group except the person concerned sees the open vote on that profile, and also in the
  **Votacions pendents** list of the Perfil tab, which has a numeric badge on the tab icon. Each answers *Sí* or *No*.
- **The result.** If approved, the nickname replaces the person's name everywhere in the group (member list, chat, comments,
  photos, notifications...). On their profile the real username appears small beside it, with the time the nickname lasts.
- **The person concerned** never sees the vote, only the result. In their own Perfil tab, *Els teus malnoms* lists the nicknames
  they have by group, read-only and without author.

## Rules

- A nickname is at most **30 characters**; **15 per person** at most; duplicates (ignoring case) are refused.
- You cannot give a nickname to yourself, vote on your own nickname, or delete a nickname you carry.
- **Any other member can delete any nickname**, not only its author.
- Only one open vote per person at a time, and none while that person already has an active nickname.
- **Voters** are everybody in the group *except the person concerned*: N = members − 1 (at least 1).
- The proposer's "yes" is cast automatically.
- **Approved** as soon as **yes ≥ N / 2** (half or more). **Rejected** as soon as `no > N / 2` makes approval impossible,
  or when time runs out (people who did not vote count as "no").
- A vote lasts `nickname.vote-hours` (24 h). An approved nickname is active for `nickname.effect-minutes`
  (**5 minutes for now**; the intended production value is 3 days = 4320).

## How it works

- [NicknameService](../../loreapp/src/main/java/com/loreapp/loreapp/service/NicknameService.java) manages the candidate
  nicknames and builds the member profile.
- [NicknameVoteService](../../loreapp/src/main/java/com/loreapp/loreapp/service/NicknameVoteService.java) runs the votes.
  **No background job closes a vote**: `resolveDue(group)` closes any expired vote of a group whenever somebody lists it,
  votes on it or asks what is pending for them (see [decision 0004](../decisions/0004-lazy-resolution-of-votes.md)).
  The counting is in `resolve`.
- [DisplayNameService](../../loreapp/src/main/java/com/loreapp/loreapp/service/DisplayNameService.java) answers "what name
  do I show for this person in this group?". It reads approved votes whose `activeUntil` is still in the future. **Every**
  service that returns a person's name takes the map `names(group)` (one query per request) and applies
  `DisplayNameService.of(user, names)`. When adding a response that shows a person, use it too, or the nickname will
  be missing there ([decision 0005](../decisions/0005-display-names-in-one-place.md)).
- The phone polls pending votes every 30 s ([VoteNoticeService](../../loreapp-mobile/src/app/services/vote-notice.service.ts)),
  merging nickname votes and [adoption votes](adoptees.md) into one list for the badge and the list.

## Data

Tables `nicknames`, `nickname_votes`, `nickname_ballots` ([data-model.md](../data-model.md)). Endpoints `/groups/{id}/members/{userId}`,
`/nicknames`, `/nickname-votes` ([api.md](../api.md)).

## Code

- Backend: [NicknameController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/NicknameController.java),
  [NicknameVoteController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/NicknameVoteController.java),
  [NicknameService](../../loreapp/src/main/java/com/loreapp/loreapp/service/NicknameService.java),
  [NicknameVoteService](../../loreapp/src/main/java/com/loreapp/loreapp/service/NicknameVoteService.java),
  [DisplayNameService](../../loreapp/src/main/java/com/loreapp/loreapp/service/DisplayNameService.java),
  entities [Nickname](../../loreapp/src/main/java/com/loreapp/loreapp/entity/Nickname.java),
  [NicknameVote](../../loreapp/src/main/java/com/loreapp/loreapp/entity/NicknameVote.java),
  [NicknameBallot](../../loreapp/src/main/java/com/loreapp/loreapp/entity/NicknameBallot.java),
  [VoteStatus](../../loreapp/src/main/java/com/loreapp/loreapp/entity/VoteStatus.java)
- App: [member profile](../../loreapp-mobile/src/app/pages/member-profile/member-profile.page.ts),
  [profile tab](../../loreapp-mobile/src/app/tab3/tab3.page.ts) (pending votes, own nicknames),
  [VoteNoticeService](../../loreapp-mobile/src/app/services/vote-notice.service.ts),
  [GroupService](../../loreapp-mobile/src/app/services/group.service.ts)

## Known limitations

- Because votes close lazily, a vote nobody looks at stays `OPEN` in the database after its deadline, with no effect until
  someone queries it. (It can never activate a nickname wrongly: activity is derived from `activeUntil`.)
- Voter count is the **current** number of members, so people joining while a vote is open change the thresholds.
- With very small groups the rule `yes ≥ N/2` can approve with a single "yes" (e.g. a 2-member group: N = 1).
- Voting happens only when the app is polled; there is no push notification for a new vote yet
  ([roadmap](../roadmap.md)).
- Nicknames persist only for the effect time; there is no history of past nicknames beyond the vote rows.
