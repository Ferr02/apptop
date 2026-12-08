# Events

> An event is something the group did on a given day: a title, a description, who was there, optionally the adoptees
> involved, a song and photos. Events are the content of the timeline.

**Status:** Implemented
**Related decisions:** [0013 Timeline positions are true to time](../decisions/0013-timeline-positions-true-to-time.md)

## What the user sees

- The date is chosen on a **horizontal timeline with every day marked** ([date-strip.component.ts](../../loreapp-mobile/src/app/shared/date-strip.component.ts)):
  it opens on today, you slide it (left of the centre is the past, right the future; a discreet "‹ passat · futur ›" says
  so) and the day under the centre marker is the chosen one; a tap on a day brings it to the centre. The line is dark up to
  today and lighter after it, like the Timeline. It covers two years back and two ahead. The chosen day is also written out
  ("Dilluns, 23 de novembre · d'ací 3 dies").
- The "+" in the Timeline header opens a **new event** form: title (required), description, date (required),
  participants (chips of the group's members), adoptees (chips), an optional song and up to 10 photos.
- Tapping an event on the timeline opens its **detail page**: date, title, description, "created by", the **total hearts**
  of its photos ([photos](photos.md#hearts)), the song (if any), the photos grid, the participants and the **comments** thread.
  A comment box is pinned at the bottom.
- On the detail page, as on the timeline, the **future is above and the past below**: **swiping down** goes to the **following
  event in time** and **swiping up** to the earlier one. A line at the top and another at the bottom name those two events
  (date and title) and can be tapped. All without going back to the timeline (events of the same day, in the order they were created; plans included; same group only). On a
  page that scrolls, the swipe has to start at the bottom (up) or at the top (down). Nothing happens at the first or last
  event, nor while something is being saved. The back button still returns to where you came from.
- The creator can add or change the song during the 48 hours from the day of the event, never while it is a plan ([music](music.md)).

**Camera button** (the camera icon in the tab bar): opens the phone's camera and comes back to the Timeline with the
new-event form, today's date and the photo already in it (with the form open, it adds one more). Nothing is published
until *Create event*. Needs the `IMAGE_CAPTURE` entry in `AndroidManifest.xml` `<queries>`. A copy of the photo is saved in the
phone's gallery (`Pictures/LoreApp`) by our own native plugin,
[GalleryPlugin](../../loreapp-mobile/android/app/src/main/java/com/loreapp/app/GalleryPlugin.java), even if the event is not
published. Code: [tabs.page.ts](../../loreapp-mobile/src/app/tabs/tabs.page.ts),
[camera-capture.service.ts](../../loreapp-mobile/src/app/services/camera-capture.service.ts).

## Rules

- Only **members** of the group can create or see its events.
- The event date is a calendar day (no time), and may be any day, past or future.
- The form chooses it on a horizontal day strip. Two arrows above it move **one month** back or forward (same day, or the last of a shorter month), within two years each way.
- **Past or today:** the participants are chosen when creating the event.
- **Future (a plan, date after today):** the form hides participants and adoptees. The creator is in by default, and each
  member marks or unmarks **themselves** from the detail page ("M'hi apunte" / "Hi vaig") only **while it is a plan**
  (`PUT /events/{id}/attendance`). **From the day of the event on** (today included) the
  participants are fixed, so a plan that happened is an ordinary event with the people who said they were going. A plan
  cannot have adoptees: it may not happen, so it gives no masterclass points (the server refuses them).
- Plans do not count in the [Wrapped](wrapped.md) until their day has come (it only reads events up to today).
- **Adoptees** chosen on an event are validated to belong to the same group. Each one immediately earns
  **+3 points** (`MASTERCLASS`), credited to the person who created the event
  ([adoptees](adoptees.md#how-points-are-earned)).
- If a song is requested, it is looked up **before** anything is saved, so a failure of the music service never leaves
  half an event behind.
- Comments on the event itself are kept separate from comments on a single photo: the event thread only lists comments
  with no photo ([photos](photos.md#comments-on-photos)).
- A comment (of the event or of a photo) can be deleted by **its author or the group admin**, after a confirmation. The server
  checks it and tells the app with `canDelete` ([CommentService](../../loreapp/src/main/java/com/loreapp/loreapp/service/CommentService.java)).
- **Editing and deleting** (pencil at the top of the event): the creator or the group admin. Title, description, date and,
  for today or past dates, participants. A future date turns it into a plan (creator only as participant if it was not one, no
  song, refused if it has adoptees); a new date resets the plan reminders. Deleting removes its photos (also from the cloud,
  after the database commit), comments, hearts and adoptee points.
- Comment text may not be blank. All names shown (creator, commenters) go through the nickname system
  ([nicknames](nicknames.md)).

## How it works

- [EventService](../../loreapp/src/main/java/com/loreapp/loreapp/service/EventService.java).`createEvent` validates
  membership, builds the event, resolves participants and adoptees, looks up the song, saves, then writes the
  masterclass actions. All in one transaction.
- `getGroupTimeline` returns **every event of the group** oldest first, each with a cover thumbnail and photo count that
  [MediaService](../../loreapp/src/main/java/com/loreapp/loreapp/service/MediaService.java).`summaries` computes for all
  events in a single query.
- On the phone, the form is in the [Timeline page](../../loreapp-mobile/src/app/tab1/tab1.page.ts). Photos chosen in the
  form are prepared on the device first, then uploaded **after** the event exists; if the upload fails the event is kept
  and a notice says the photos were not uploaded. The detail page is
  [event-detail](../../loreapp-mobile/src/app/pages/event-detail/event-detail.page.ts).

## Data

Tables `events`, `event_participants`, `event_adoptees`, `comments`
([data-model.md](../data-model.md)). Endpoints `/groups/{id}/events`, `/events/{id}`, `/events/{id}/comments`
([api.md](../api.md)).

## Code

- Backend: [EventController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/EventController.java),
  [EventService](../../loreapp/src/main/java/com/loreapp/loreapp/service/EventService.java),
  [Event](../../loreapp/src/main/java/com/loreapp/loreapp/entity/Event.java),
  [Comment](../../loreapp/src/main/java/com/loreapp/loreapp/entity/Comment.java),
  [EventResponse](../../loreapp/src/main/java/com/loreapp/loreapp/dto/response/EventResponse.java),
  [CreateEventRequest](../../loreapp/src/main/java/com/loreapp/loreapp/dto/request/CreateEventRequest.java)
- App: [Timeline page](../../loreapp-mobile/src/app/tab1/tab1.page.ts),
  [event-detail page](../../loreapp-mobile/src/app/pages/event-detail/event-detail.page.ts),
  [EventService](../../loreapp-mobile/src/app/services/event.service.ts)

## Known limitations

- **Events cannot be edited or deleted**, and participants cannot be changed after creation.
- **No pagination**: the whole timeline of a group is returned at once. Fine for hundreds of events, not for tens of
  thousands.
- Event comments cannot be edited.
- The comments of an event and of its photos are loaded one request at a time; there is no live update.
