# Roadmap

What is planned, proposed or only an idea. Nothing here exists in the code unless stated. Items move to a
[feature document](features/README.md) when built and, if they involve a real choice, get a
[decision record](decisions/README.md).

Labels: **Planned** (agreed, not started) · **Proposed** (designed, awaiting a go-ahead) · **Idea** (discussed only).

## Notifications

- **Planned, fixes a bug:** make notifications appear when the phone is unlocked and the app is in the background, using
  `@capacitor/local-notifications`: when a push reaches the app without being displayed, the app shows it
  ([push notifications](features/push-notifications.md#known-limitations)).
- **Planned:** phase 2 notifications: votes waiting for me, join requests (for administrators), new events.
- **Planned:** mute notifications **per group**.
- **Idea:** show the top adoptee's **picture** in the notification (needs a data-only message and a native/local notification).

## Video

- **Proposed:** short videos of 15 seconds with signed direct uploads, limits in one place
  ([decision 0012](decisions/0012-direct-signed-uploads-for-video.md)).
- **Idea (after video):** an **event story**: photos and clips played in sequence, with the event's song, like Instagram stories.
- **Idea:** timeline cards that play the event's clip muted in a loop when they come to the front.
- **Idea:** attach a short clip as proof when scoring an adoptee.
- **Idea:** "a year ago today" notifications.

## Points and adoptees

- **Idea:** limit point farming: a bonus for the first interaction of the day, daily caps per person.
- **Idea:** show the history of actions for an adoptee.
- **Idea:** let events carry an **importance** (small, medium, large) derived from participants, photos, comments and a rating, and draw
  less important events smaller on the [timeline](features/timeline.md).

## Groups

- **Idea:** leave a group, remove a member, transfer administration, delete a group.
- **Idea:** invitations that the invited person accepts, instead of adding them directly
  ([groups](features/groups-and-membership.md#known-limitations)).

## Quality and structure

- **Planned:** replace literal colours in the stylesheets with the design tokens in
  [global.scss](../loreapp-mobile/src/global.scss) (323 literal colours across 12 files at the time of writing).
- **Planned:** the items of the [production checklist](operations/production-checklist.md).
- **Idea:** pagination or windowing for very long timelines; WebSockets if the number of users grows
  ([decision 0008](decisions/0008-polling-instead-of-websockets.md)).
- **Idea:** automated tests, starting with the vote counting rules.

## Wrapped relevance

- Apply the interaction window (only the last 2–3 months of hearts and comments count) once there is real data.
- Retune the weights of [0015](decisions/0015-relevance-score-for-wrapped.md) after real use.
- Idea: per-event star ratings hidden until the Wrapped, to add a vote without spoiling it.

## Documentation

- **Idea:** keep these documents current by checking, when a change touches a file listed under a feature's "Code" heading, whether
  that feature document (and a decision record) needs an update. For now the maintenance is manual.
