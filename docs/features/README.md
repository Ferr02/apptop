# Features

One file per feature, describing **how it works today**. Each one lists the code that implements it, so when you change
a file you can find the documents that mention it (search the file name in this folder).

| Feature | In one line |
|---|---|
| [Authentication](authentication.md) | Register, log in, stay logged in, recover a forgotten password |
| [Groups and membership](groups-and-membership.md) | Groups, roles, inviting, join requests, profile and search |
| [Events](events.md) | The things that happened: who was there, comments, adoptees involved |
| [Photos](photos.md) | Uploading, storing privately, thumbnails, deleting, per-photo comments |
| [Timeline](timeline.md) | The screen that draws the events along a time axis |
| [Chat](chat.md) | The group chat, unread counters |
| [Nicknames](nicknames.md) | Nicknames proposed by members and put to a vote; names shown everywhere |
| [Adoptees](adoptees.md) | Adopting someone by vote; points and the ranking |
| [Music](music.md) | A song per event that plays when the photos are viewed |
| [Push notifications](push-notifications.md) | Notifications to the phone when a chat message arrives |
| [Wrapped](wrapped.md) | The yearly summary as a slideshow, with the year's songs in the background |
| [Languages](languages.md) | English base, Valencian, and how to add more |

## Who calls whom

```mermaid
flowchart TD
    Events --> Photos
    Events --> Music
    Events --> Adoptees
    Chat --> Push["Push notifications"]
    Push --> Adoptees
    Nicknames --> Names["Display names"]
    Names --> Chat
    Names --> Events
    Names --> Groups["Groups and membership"]
    Wrapped --> Events
    Wrapped --> Chat
    Wrapped --> Photos
    Wrapped --> Adoptees
    Wrapped --> Nicknames
```

*(An arrow means "uses" or "depends on the data of".)*

Writing a new feature document? Copy [_template.md](_template.md).
