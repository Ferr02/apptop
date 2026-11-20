import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { AlertController } from '@ionic/angular';
import { AuthService } from '../services/auth.service';
import { GroupService } from '../services/group.service';
import { SelectedGroupService } from '../services/selected-group.service';
import { UserService } from '../services/user.service';
import { VoteNoticeService } from '../services/vote-notice.service';
import { apiErrorMessage } from '../utils/errors';
import { resizeToJpeg } from '../utils/image';
import { environment } from '../../environments/environment';

@Component({
  selector: 'app-tab3',
  templateUrl: 'tab3.page.html',
  styleUrls: ['tab3.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class Tab3Page implements OnInit {
  profile: any = null;
  fromGroup = false;   // opened from the group's member list (shows the back arrow)
  nicknameGroups: any[] = [];   // your nicknames by group: you can read them, not change them
  editing = false;
  viewingPhoto = false;
  uploadingPhoto = false;
  photoError = '';
  editDescription = '';
  voteError = '';

  // ---------- Search (groups and people): the results drop down over the profile ----------
  searchQuery = '';
  groupResults: any[] = [];
  userResults: any[] = [];
  pending = 0;
  failed = false;
  // Result of adding a person to the selected group, by user id.
  rowMsg: { [userId: number]: { text: string; ok: boolean } } = {};
  // Errors of the join requests, by group id.
  groupMsg: { [groupId: number]: string } = {};

  constructor(
    private http: HttpClient,
    private authService: AuthService,
    private groupService: GroupService,
    private groupsState: SelectedGroupService,
    private userService: UserService,
    private cdr: ChangeDetectorRef,
    private alertCtrl: AlertController,
    public voteNotice: VoteNoticeService
  ) {}

  get searching() { return this.pending > 0; }
  get hasQuery() { return !!this.searchQuery.trim(); }
  get groups() { return this.groupsState.groups; }
  get currentGroup() { return this.groupsState.selected; }

  /** Changes the group shown in the Timeline and in Grup (both read the choice when they open). */
  async pickGroup() {
    await this.groupsState.pick(() => this.createGroup());
    this.rowMsg = {};   // the results of "add to <group>" belonged to the previous one
    this.cdr.detectChanges();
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
                this.groupsState.refresh(() => { this.rowMsg = {}; this.cdr.detectChanges(); });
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
  get noResults() { return this.hasQuery && !this.searching && !this.failed && !this.groupResults.length && !this.userResults.length; }

  ngOnInit() {}

  ionViewWillEnter() {
    // Opened from the member list of a group: show the back arrow. From the Perfil tab button there is none.
    this.fromGroup = !!history.state?.fromGroup;
    this.cdr.detectChanges();
    // Needed to know which groups you already belong to and which one people can be added to.
    this.groupsState.refresh();
    this.loadProfile();
    this.voteNotice.refresh();
    this.groupService.getMyNicknames().subscribe({
      next: (groups) => { this.nicknameGroups = groups; }
    });
  }

  loadProfile() {
    this.http.get<any>(`${environment.apiUrl}/users/me`).subscribe({
      next: (p) => { this.profile = p; }
    });
  }

  async onPhotoChosen(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;

    this.uploadingPhoto = true;
    this.photoError = '';
    this.cdr.detectChanges();
    try {
      const photo = await resizeToJpeg(file, 800, 0.85);
      this.userService.uploadMyPhoto(photo).subscribe({
        next: (p) => {
          this.profile = p;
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

  startEdit() {
    this.editDescription = this.profile?.description || '';
    this.editing = true;
  }

  saveProfile() {
    this.http.put<any>(`${environment.apiUrl}/users/me`, { description: this.editDescription }).subscribe({
      next: (p) => {
        this.profile = p;
        this.editing = false;
      }
    });
  }

  vote(v: any, inFavor: boolean) {
    this.voteError = '';
    this.voteNotice.cast(v, inFavor, (err) => {
      this.voteError = apiErrorMessage(err, 'No s\'ha pogut votar');
    });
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
        const me = this.authService.getUserId();
        this.userResults = results.filter(u => u.id !== me);
        this.pending--;
      },
      error: () => this.searchFailed(query)
    });
  }

  /** Closes the results and shows the profile again. */
  clearSearch() {
    this.searchQuery = '';
    this.search();
  }

  private searchFailed(query: string) {
    if (query !== this.searchQuery.trim()) return;
    this.failed = true;
    this.pending = Math.max(0, this.pending - 1);
  }

  requestJoin(group: any) {
    this.groupMsg[group.id] = '';
    this.groupService.requestJoin(group.id).subscribe({
      next: () => { group.status = 'PENDING'; },
      error: (err) => { this.groupMsg[group.id] = apiErrorMessage(err, 'No s\'ha pogut enviar la sol·licitud'); }
    });
  }

  cancelJoin(group: any) {
    this.groupMsg[group.id] = '';
    this.groupService.cancelJoin(group.id).subscribe({
      next: () => { group.status = 'NONE'; },
      error: (err) => { this.groupMsg[group.id] = apiErrorMessage(err, 'No s\'ha pogut cancel·lar'); }
    });
  }

  addToCurrentGroup(user: any) {
    const group = this.currentGroup;
    if (!group) return;
    this.groupService.inviteMember(group.id, user.username).subscribe({
      next: () => { this.rowMsg[user.id] = { text: `Afegit a ${group.name}`, ok: true }; },
      error: (err) => { this.rowMsg[user.id] = { text: apiErrorMessage(err, 'No s\'ha pogut afegir'), ok: false }; }
    });
  }

  /** Asks first: the icon is small and sits at the corner, easy to press by mistake. */
  async logout() {
    const alert = await this.alertCtrl.create({
      header: 'Tancar sessió',
      message: 'Segur que vols tancar la sessió?',
      buttons: [
        { text: 'Cancel·lar', role: 'cancel' },
        { text: 'Tancar sessió', role: 'confirm', handler: () => { this.authService.logout(); } },
      ],
    });
    await alert.present();
  }
}
