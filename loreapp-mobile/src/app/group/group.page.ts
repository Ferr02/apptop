import { ChangeDetectionStrategy, ChangeDetectorRef, Component } from '@angular/core';
import { Router } from '@angular/router';
import { ActionSheetController, AlertController } from '@ionic/angular';
import { AuthService } from '../services/auth.service';
import { GroupService } from '../services/group.service';
import { SelectedGroupService } from '../services/selected-group.service';
import { VoteNoticeService } from '../services/vote-notice.service';
import { ChatUnreadService } from '../services/chat-unread.service';
import { apiErrorMessage } from '../utils/errors';
import { resizeToJpeg } from '../utils/image';

@Component({
  selector: 'app-group',
  templateUrl: 'group.page.html',
  styleUrls: ['group.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class GroupPage {
  tab: 'members' | 'adoptees' = 'members';

  members: any[] = [];
  membersLoadedFor: number | null = null;

  joinRequests: any[] = [];
  joinError = '';
  decidingRequest: number | null = null;


  showInvite = false;
  inviteUsername = '';
  inviteMsg = '';

  adoptees: any[] = [];
  adopteesLoaded = false;
  adopteesLoadedFor: number | null = null;
  adopteeError = '';
  actingOn: number | null = null;
  viewingAdopteePhoto: any = null;

  showAdopt = false;
  adoptForm = { name: '', description: '' };
  adoptPhoto: Blob | null = null;
  adoptPhotoPreview: string | null = null;
  adoptError = '';
  adopting = false;

  /** Adoption proposals of this group still being voted, and what to tell the member after proposing one. */
  adopteeVotes: any[] = [];
  adopteeNotice = '';

  viewingPhoto = false;

  // ---------- The group menu (header dropdown): choose, create, search ----------
  menuOpen = false;
  searchQuery = '';
  groupResults: any[] = [];
  userResults: any[] = [];
  pending = 0;
  failed = false;
  // Result of adding a person to the active group, by user id; errors of the join requests, by group id.
  rowMsg: { [userId: number]: { text: string; ok: boolean } } = {};
  groupMsg: { [groupId: number]: string } = {};
  uploadingPhoto = false;
  photoError = '';

  constructor(
    private groupService: GroupService,
    private groupsState: SelectedGroupService,
    private auth: AuthService,
    private router: Router,
    private cdr: ChangeDetectorRef,
    private voteNotice: VoteNoticeService,
    private actionSheet: ActionSheetController,
    private alertCtrl: AlertController,
    public chatUnread: ChatUnreadService
  ) {}

  get groups() { return this.groupsState.groups; }
  get group() { return this.groupsState.selected; }
  get loaded() { return this.groupsState.loaded; }
  get connectionError() { return this.groupsState.connectionError; }

  get isAdmin(): boolean {
    const me = this.auth.getUserId();
    return this.members.some(m => m.id === me && m.role === 'ADMIN');
  }

  // ---------- More options of the group (the lines button next to its name) ----------

  /** Closes the little menu and does what was chosen. */
  async moreAction(action: 'invite' | 'adopt' | 'leave') {
    await (document.querySelector('ion-popover.group-more-popover') as any)?.dismiss();
    if (action === 'invite') this.openInvite();
    else if (action === 'adopt') this.openAdopt();
    else this.confirmLeave();
  }

  /** Asks first: leaving means losing the access, and coming back needs a request. */
  async confirmLeave() {
    const group = this.group;
    if (!group) return;
    const alert = await this.alertCtrl.create({
      header: 'Eixir del grup',
      message: `Segur que vols eixir de «${group.name}»? Perdràs l'accés als events, les fotos i el xat. `
        + 'Per tornar a entrar hauràs de demanar-ho.',
      buttons: [
        { text: 'Cancel·lar', role: 'cancel' },
        { text: 'Eixir', role: 'destructive', handler: () => { this.leaveGroup(group.id); } }
      ]
    });
    await alert.present();
  }

  private leaveGroup(groupId: number) {
    this.groupService.leaveGroup(groupId).subscribe({
      next: () => {
        // The group is not ours any more: the list is loaded again and another one (if any) becomes the active one.
        this.groupsState.refresh(() => { this.loadMembers(); this.cdr.detectChanges(); });
      },
      error: async (err) => {
        const alert = await this.alertCtrl.create({
          header: 'No s\'ha pogut eixir',
          message: apiErrorMessage(err, 'No s\'ha pogut eixir del grup'),
          buttons: ['D\'acord']
        });
        await alert.present();
      }
    });
  }

  // ---------- The group menu ----------

  get searching() { return this.pending > 0; }
  get hasQuery() { return !!this.searchQuery.trim(); }
  get noResults() { return this.hasQuery && !this.searching && !this.failed && !this.groupResults.length && !this.userResults.length; }

  toggleMenu() {
    if (this.menuOpen) this.closeMenu(); else this.menuOpen = true;
  }

  closeMenu() {
    this.menuOpen = false;
    this.clearSearch();
  }

  /** Makes it the active group (the Timeline and Grup both read it). */
  selectGroup(g: any) {
    const changed = g.id !== this.group?.id;
    this.groupsState.select(g);
    this.closeMenu();
    if (changed) {
      this.photoError = '';
      this.loadMembers();
    }
    this.cdr.detectChanges();
  }

  /** "Crear un grup nou": closes the menu and asks for the name and the description. */
  newGroup() {
    this.closeMenu();
    this.createGroup();
  }

  /** Asks for the name and description of a new group; it becomes the active one. */
  async createGroup(error = '', name = '', description = '') {
    const alert = await this.alertCtrl.create({
      header: 'Nou grup',
      subHeader: error || undefined,
      inputs: [
        { name: 'name', type: 'text', placeholder: 'Nom del grup *', value: name },
        { name: 'description', type: 'textarea', placeholder: 'Descripció', value: description }
      ],
      buttons: [
        { text: 'Cancel·lar', role: 'cancel' },
        {
          text: 'Crear grup',
          handler: (data) => {
            const n = (data.name || '').trim();
            if (!n) { setTimeout(() => this.createGroup('Cal un nom', '', data.description)); return; }
            this.groupService.createGroup(n, data.description || '').subscribe({
              next: (created) => {
                this.groupsState.select(created);
                this.groupsState.refresh(() => { this.loadMembers(); this.cdr.detectChanges(); });
              },
              error: (err) => {
                setTimeout(() => this.createGroup(apiErrorMessage(err, 'No s\'ha pogut crear el grup'), n, data.description));
              }
            });
          }
        }
      ]
    });
    await alert.present();
  }

  search() {
    const query = this.searchQuery.trim();
    this.rowMsg = {};
    this.groupMsg = {};
    this.failed = false;
    if (!query) {
      this.groupResults = [];
      this.userResults = [];
      this.pending = 0;
      return;
    }

    this.pending = 2;
    this.groupService.searchGroups(query).subscribe({
      next: (results) => {
        if (query !== this.searchQuery.trim()) return;
        this.groupResults = results;
        this.pending--;
      },
      error: () => this.searchFailed(query)
    });
    this.groupService.searchUsers(query).subscribe({
      next: (results) => {
        if (query !== this.searchQuery.trim()) return;
        const me = this.auth.getUserId();
        this.userResults = results.filter((u: any) => u.id !== me);
        this.pending--;
      },
      error: () => this.searchFailed(query)
    });
  }

  clearSearch() {
    this.searchQuery = '';
    this.search();
  }

  private searchFailed(query: string) {
    if (query !== this.searchQuery.trim()) return;
    this.failed = true;
    this.pending = Math.max(0, this.pending - 1);
  }

  requestJoin(g: any) {
    this.groupMsg[g.id] = '';
    this.groupService.requestJoin(g.id).subscribe({
      next: () => { g.status = 'PENDING'; },
      error: (err) => { this.groupMsg[g.id] = apiErrorMessage(err, 'No s\'ha pogut enviar la sol·licitud'); }
    });
  }

  cancelJoin(g: any) {
    this.groupMsg[g.id] = '';
    this.groupService.cancelJoin(g.id).subscribe({
      next: () => { g.status = 'NONE'; },
      error: (err) => { this.groupMsg[g.id] = apiErrorMessage(err, 'No s\'ha pogut cancel·lar'); }
    });
  }

  /** Adds a person found in the search to the active group. */
  addToCurrentGroup(user: any) {
    const g = this.group;
    if (!g) return;
    this.groupService.inviteMember(g.id, user.username).subscribe({
      next: () => { this.rowMsg[user.id] = { text: `Afegit a ${g.name}`, ok: true }; },
      error: (err) => { this.rowMsg[user.id] = { text: apiErrorMessage(err, 'No s\'ha pogut afegir'), ok: false }; }
    });
  }

  ionViewWillEnter() {
    this.chatUnread.refresh();   // coming back from the chat: what was read there must not stay as "new"
    this.groupsState.refresh(() => this.loadMembers());
  }

  reload() {
    this.groupsState.refresh(() => this.loadMembers());
  }

  private loadMembers() {
    const group = this.group;
    if (!group) {
      this.members = [];
      this.membersLoadedFor = null;
      this.adoptees = [];
      this.adopteesLoadedFor = null;
      return;
    }
    this.loadAdoptees(group.id);
    if (group.id !== this.membersLoadedFor) this.members = [];
    this.groupService.getMembers(group.id).subscribe({
      next: (members) => {
        // Ignore the answer if another group was chosen meanwhile.
        if (this.group?.id !== group.id) return;
        this.members = members;
        this.membersLoadedFor = group.id;
        this.loadJoinRequests(group.id);
      }
    });
  }

  // Only the administrators see who is asking to join.
  private loadJoinRequests(groupId: number) {
    if (!this.isAdmin) {
      this.joinRequests = [];
      return;
    }
    this.groupService.getJoinRequests(groupId).subscribe({
      next: (requests) => { if (this.group?.id === groupId) this.joinRequests = requests; },
      error: () => { this.joinRequests = []; }
    });
  }

  decideRequest(request: any, accept: boolean) {
    if (this.decidingRequest !== null) return;
    this.decidingRequest = request.id;
    this.joinError = '';
    const call = accept ? this.groupService.acceptJoin(request.id) : this.groupService.rejectJoin(request.id);
    call.subscribe({
      next: () => {
        this.decidingRequest = null;
        this.joinRequests = this.joinRequests.filter(r => r.id !== request.id);
        if (accept) this.loadMembers();
      },
      error: (err) => {
        this.decidingRequest = null;
        this.joinError = apiErrorMessage(err, 'No s\'ha pogut gestionar la sol·licitud');
      }
    });
  }

  // ---------- Adoptees ----------

  private loadAdoptees(groupId: number) {
    if (groupId !== this.adopteesLoadedFor) {
      this.adoptees = [];
      this.adopteesLoaded = false;
    }
    this.adopteeError = '';
    this.groupService.getAdoptees(groupId).subscribe({
      next: (adoptees) => {
        if (this.group?.id !== groupId) return;
        this.adoptees = adoptees;
        this.adopteesLoaded = true;
        this.adopteesLoadedFor = groupId;
      },
      error: (err) => {
        this.adopteeError = apiErrorMessage(err, 'No s\'han pogut carregar els adoptats');
      }
    });
    this.groupService.getAdopteeVotes(groupId).subscribe({
      next: (votes) => { if (this.group?.id === groupId) this.adopteeVotes = votes; },
      error: () => { }
    });
  }

  /** How many yes votes an adoption needs: more than half of all the members. */
  neededYes(vote: any): number {
    return Math.floor(vote.voters / 2) + 1;
  }

  castAdopteeVote(vote: any, inFavor: boolean) {
    const group = this.group;
    if (!group) return;
    this.adopteeError = '';
    this.groupService.castAdopteeBallot(vote.id, inFavor).subscribe({
      // It may have been decided with this vote: reload both the adoptees and the open proposals.
      next: () => { this.loadAdoptees(group.id); this.voteNotice.refresh(); },
      error: (err) => {
        this.adopteeError = apiErrorMessage(err, 'No s\'ha pogut votar');
        this.loadAdoptees(group.id);
      }
    });
  }

  /** "Puntuar": a small sheet with the three kinds of points; the chosen one is registered. */
  async openScore(adoptee: any) {
    if (this.actingOn !== null) return;
    const sheet = await this.actionSheet.create({
      header: `Puntuar ${adoptee.name}`,
      buttons: [
        { text: 'Avistament  ·  +1 punt', handler: () => { this.act(adoptee, 'SIGHTING'); } },
        { text: 'Interacció  ·  +2 punts', handler: () => { this.act(adoptee, 'INTERACTION'); } },
        { text: 'Masterclass  ·  +3 punts', handler: () => { this.act(adoptee, 'MASTERCLASS'); } },
        { text: 'Cancel·lar', role: 'cancel' },
      ],
    });
    await sheet.present();
  }

  act(adoptee: any, type: 'SIGHTING' | 'INTERACTION' | 'MASTERCLASS') {
    if (this.actingOn !== null) return;
    this.actingOn = adoptee.id;
    this.adopteeError = '';
    this.groupService.adopteeAction(adoptee.id, type).subscribe({
      next: (updated) => {
        this.actingOn = null;
        this.adoptees = this.adoptees
          .map(a => (a.id === updated.id ? updated : a))
          .sort((a, b) => b.points - a.points || a.createdAt.localeCompare(b.createdAt) || a.id - b.id);
      },
      error: (err) => {
        this.actingOn = null;
        this.adopteeError = apiErrorMessage(err, 'No s\'ha pogut registrar');
      }
    });
  }

  openAdopt() {
    this.adoptForm = { name: '', description: '' };
    this.adoptPhoto = null;
    this.adoptPhotoPreview = null;
    this.adoptError = '';
    this.adopteeNotice = '';
    this.adopting = false;
    this.showAdopt = true;
  }

  async onAdoptPhotoChosen(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    try {
      const photo = await resizeToJpeg(file, 800, 0.85);
      if (this.adoptPhotoPreview) URL.revokeObjectURL(this.adoptPhotoPreview);
      this.adoptPhoto = photo;
      this.adoptPhotoPreview = URL.createObjectURL(photo);
      this.adoptError = '';
    } catch (e: any) {
      this.adoptError = e?.message || 'No s\'ha pogut preparar la foto';
    }
    this.cdr.detectChanges();
  }

  adopt() {
    const group = this.group;
    const name = this.adoptForm.name.trim();
    if (!group || this.adopting) return;
    if (!name) {
      this.adoptError = 'L\'adoptat necessita un nom';
      return;
    }
    this.adopting = true;
    this.adoptError = '';
    this.groupService.adopt(group.id, name, this.adoptForm.description.trim(), this.adoptPhoto).subscribe({
      next: (vote) => {
        this.adopting = false;
        this.showAdopt = false;
        // In a group of one the proposal is decided at once; otherwise the group has to vote.
        this.adopteeNotice = vote.status === 'APPROVED'
          ? `${vote.name} ja és adoptat!`
          : `Proposta enviada: el grup votarà adoptar ${vote.name} durant 24 hores. Cal més de la meitat de "sí".`;
        this.loadAdoptees(group.id);
        this.voteNotice.refresh();
      },
      error: (err) => {
        this.adopting = false;
        this.adoptError = apiErrorMessage(err, 'No s\'ha pogut proposar l\'adopció');
      }
    });
  }

  readonly currentYear = new Date().getFullYear();

  openWrapped() {
    if (this.group) this.router.navigate(['/wrapped', this.group.id]);
  }

  openChat() {
    if (this.group) this.router.navigate(['/chat', this.group.id]);
  }

  // Your own profile is the Perfil tab; the others open the read-only profile (where nicknames are added).
  // The state tells the Perfil tab to show the back arrow, like the other profiles have.
  openMember(member: any) {
    if (member.id === this.auth.getUserId()) {
      this.router.navigate(['/tabs/tab3'], { state: { fromGroup: true } });
    } else if (this.group) {
      this.router.navigate(['/tabs/member', this.group.id, member.id]);
    }
  }

  // ---------- Photo ----------

  async onPhotoChosen(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    const group = this.group;
    if (!file || !group) return;

    this.uploadingPhoto = true;
    this.photoError = '';
    this.cdr.detectChanges();
    try {
      const photo = await resizeToJpeg(file, 800, 0.85);
      this.groupService.uploadGroupPhoto(group.id, photo).subscribe({
        next: (updated) => {
          this.groupsState.update(updated);
          this.uploadingPhoto = false;
        },
        error: (err) => {
          this.photoError = apiErrorMessage(err, 'No s\'ha pogut canviar la foto');
          this.uploadingPhoto = false;
        }
      });
    } catch (e: any) {
      this.photoError = e?.message || 'No s\'ha pogut preparar la foto';
      this.uploadingPhoto = false;
      this.cdr.detectChanges();
    }
  }

  // ---------- Create ----------

  // ---------- Invite ----------

  openInvite() {
    this.inviteUsername = '';
    this.inviteMsg = '';
    this.showInvite = true;
  }

  sendInvite() {
    const username = this.inviteUsername.trim();
    if (!this.group || !username) return;
    this.groupService.inviteMember(this.group.id, username).subscribe({
      next: () => {
        this.inviteMsg = 'Usuari afegit correctament!';
        this.inviteUsername = '';
        this.loadMembers();
      },
      error: (err) => {
        this.inviteMsg = apiErrorMessage(err, 'Error en convidar');
      }
    });
  }
}
