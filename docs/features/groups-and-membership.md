# Groups and membership

> A group is a private space for a set of friends. People are members, one of them administers it, and others can ask to
> join. Each person also has a profile.

**Status:** Implemented
**Related decisions:** [0002 Layered backend](../decisions/0002-layered-backend-and-dto-records.md),
[0003 Private photos on Cloudinary](../decisions/0003-private-photos-on-cloudinary.md)

## What the user sees

- **Grup tab**: the selected group's photo, name, chat button (with an unread badge), a link to Wrapped, and two tabs:
  *Membres* and *Adoptats* ([adoptees](adoptees.md)).
- **The group menu**: in the **Grup tab header**, at the top right, the active group's name with an arrow opens a drop-down with
  (1) **your groups** (tap one to make it the active group; the Timeline and Grup both read the choice), (2) **"Crear un grup nou"**
  (asks for a name and a description; the creator becomes its administrator and the new group becomes the active one) and
  (3) the **search box**. The Timeline header only shows the active group's name, and the Perfil tab has none of this. The Android
  back button closes the menu.
- **More options of the group**: a round button with three lines, to the left of the group's name in the Grup tab, opens a small menu
  with three boxes: **Convidar** (✚ person), **Adoptar** (✚ paw) and **Eixir del grup** (in red). The old *Convidar* and *Adoptar*
  buttons that sat above the lists are gone.
- **Inviting**: *Convidar* adds a person **by exact username**, immediately.
- **Joining**: in the search box of the group menu, groups appear with a button to ask to join; the administrator sees the
  pending requests in the Group tab and accepts or rejects them.
- **Group photo**: tap the photo (any member can change it).

## Rules

- A member can see who else is in the group; a non-member cannot.
- Two roles, stored as text on the membership: `ADMIN` (the creator) and `MEMBER`. There is currently **one admin per group**
  and no way to transfer or add admins.
- **Administrators** handle join requests and can delete anyone's photos. Everything else is open to every member.
- One pending join request per person and group; the requester can cancel it.
- Search results show a group's name, description and photo, plus the searcher's relation to it
  (`MEMBER`, `PENDING` or `NONE`), and **not** who created it.
- Names shown inside a group go through the nickname system ([nicknames](nicknames.md)).

## Profile and search

- Every user has a **username** (unique), an optional **description** and an optional **photo**, edited in the
  Perfil tab. Tapping another member in the list opens their profile (with the nicknames the group gave them) with a
  back arrow; tapping yourself opens the Perfil tab, also with a back arrow.
- The search box in the group menu (Grup tab) searches **groups** by name and **people** by username (up to 20), and lets you add a
  found person to the currently selected group.

## Leaving a group

*Eixir del grup* (in the more-options menu) asks for confirmation ("Perdràs l'accés als events, les fotos i el xat. Per tornar a
entrar hauràs de demanar-ho") and calls `DELETE /groups/{id}/members/me` ([GroupService.leave](../../loreapp/src/main/java/com/loreapp/loreapp/service/GroupService.java)).
Afterwards the app loads the groups again and the next one becomes the active one (or the "no group" state if there is none).

- **What stays**: the events, photos, comments and chat messages the person made stay in the group, with their name.
- **What goes**: the membership (so no access, no chat notifications), and the person is removed as a **participant of the events
  from today on** (a plan is a promise to go).
- **The last administrator**: if the person is the only administrator and other members remain, the member who joined **first**
  becomes the administrator (`successor`, tested in `GroupLeaveTest`), so a group is never left without one. If the person was the
  last member, the group is left empty.
- Coming back means asking to join again (and an administrator accepting).
- **Not covered yet**: what happens to the votes in progress (nicknames, adoptions) whose majority depends on the number of members;
  an administrator cannot remove somebody else.

## How it works

- [GroupService](../../loreapp/src/main/java/com/loreapp/loreapp/service/GroupService.java) creates groups (and the
  creator's `ADMIN` membership), lists them, searches, invites, lists members and replaces the group photo
  (uploading the new picture first, then deleting the old one, so a failure never leaves the group without a photo).
- [JoinRequestService](../../loreapp/src/main/java/com/loreapp/loreapp/service/JoinRequestService.java) handles requests;
  accepting creates the membership and deletes the request in one transaction.
- Photos go through [MediaStorage](../../loreapp/src/main/java/com/loreapp/loreapp/service/MediaStorage.java) and
  [ImageNormalizer](../../loreapp/src/main/java/com/loreapp/loreapp/service/ImageNormalizer.java) ([photos](photos.md)).
- On the phone, [SelectedGroupService](../../loreapp-mobile/src/app/services/selected-group.service.ts) keeps the group list
  and the current choice (also saved in `localStorage`) so the Timeline and Group tabs always agree.

## Data

Tables `lore_groups`, `group_members`, `join_requests`, `users` ([data-model.md](../data-model.md)).
Endpoints under `/groups` and `/users` ([api.md](../api.md#groups-and-membership--featuresgroups-and-membershipmd)).

## Code

- Backend: [GroupController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/GroupController.java),
  [GroupService](../../loreapp/src/main/java/com/loreapp/loreapp/service/GroupService.java),
  [JoinRequestController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/JoinRequestController.java),
  [JoinRequestService](../../loreapp/src/main/java/com/loreapp/loreapp/service/JoinRequestService.java),
  [UserController](../../loreapp/src/main/java/com/loreapp/loreapp/controller/UserController.java),
  [UserService](../../loreapp/src/main/java/com/loreapp/loreapp/service/UserService.java),
  entities [LoreGroup](../../loreapp/src/main/java/com/loreapp/loreapp/entity/LoreGroup.java),
  [GroupMember](../../loreapp/src/main/java/com/loreapp/loreapp/entity/GroupMember.java),
  [JoinRequest](../../loreapp/src/main/java/com/loreapp/loreapp/entity/JoinRequest.java),
  [User](../../loreapp/src/main/java/com/loreapp/loreapp/entity/User.java)
- App: [group page](../../loreapp-mobile/src/app/group/group.page.ts),
  [profile + search page](../../loreapp-mobile/src/app/tab3/tab3.page.ts),
  [member profile page](../../loreapp-mobile/src/app/pages/member-profile/member-profile.page.ts),
  [GroupService](../../loreapp-mobile/src/app/services/group.service.ts),
  [UserService](../../loreapp-mobile/src/app/services/user.service.ts),
  [SelectedGroupService](../../loreapp-mobile/src/app/services/selected-group.service.ts),
  [AvatarComponent](../../loreapp-mobile/src/app/shared/avatar.component.ts)

## Known limitations

- **Inviting needs no consent**: `POST /groups/{id}/invite` adds the person straight away. Fine among friends, not for
  a public app (a stranger could add you to a group).
- There is **no way to leave a group, remove a member, delete a group, or change who administers it**.
- Any member can invite and change the group photo; there is no finer permission model.
- Group names are not unique, so search can return several groups with the same name.
