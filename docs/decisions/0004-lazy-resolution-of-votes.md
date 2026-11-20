# 0004. Votes are closed when someone looks at them, not by a scheduler

**Status:** Accepted
**Date:** 2026-11-16 (recorded; decided when nickname votes were designed)
**Affects:** [Nicknames](../features/nicknames.md), [Adoptees](../features/adoptees.md)

## Context

Nickname and adoption votes have a deadline (24 hours). When it passes, the vote must end and, if approved, take effect.
Something has to *notice* that the time is up.

## Decision

There is **no background job**. A vote that has run out of time is **resolved the next time anyone touches it**: listing the group's
votes, casting a ballot, or asking what is pending for me all begin by calling `resolveDue(group)`. Every counting rule is also
re-evaluated after each ballot, so a vote ends the instant its outcome is decided.

What "takes effect" is **derived from the clock** rather than stored as a state change: a nickname is shown while its vote is
`APPROVED` and `activeUntil` is still in the future, so it needs no job to switch it off.

## Alternatives considered

| Option | Why not |
|---|---|
| A `@Scheduled` job that closes expired votes | An extra moving part to run, monitor and keep to a single instance; precision limited by its period; nothing it would do could not be done at the moment someone looks |
| A delayed message queue / timers per vote | Infrastructure out of proportion for the problem |
| Closing votes on the client | Cannot be trusted; two phones would disagree |

## Consequences

- **Good:** no scheduler, no timers, no state to recover after a restart; the behaviour is the same however many instances run;
  the rules live in one place per vote type.
- **Bad:** a vote nobody looks at remains `OPEN` in the database after its deadline (without any visible effect, since activity is
  derived). Reports that count open votes straight from the table would be wrong.
- **Bad:** a "closed" *event* does not exist, so **nothing can react to a vote ending** (for example a push notification "the
  vote was approved") unless it happens at the moment somebody resolves it.
- **Pattern to keep:** any new feature with a deadline should follow the same rule (resolve on access, derive state from the
  clock), unless it truly needs to push something at the deadline, in which case this record should be revisited.
- **How to undo it:** add a scheduled call to the existing `resolveDue` methods; no rule has to change.

## Notes

Code: [NicknameVoteService](../../loreapp/src/main/java/com/loreapp/loreapp/service/NicknameVoteService.java),
[AdopteeVoteService](../../loreapp/src/main/java/com/loreapp/loreapp/service/AdopteeVoteService.java),
[DisplayNameService](../../loreapp/src/main/java/com/loreapp/loreapp/service/DisplayNameService.java).
