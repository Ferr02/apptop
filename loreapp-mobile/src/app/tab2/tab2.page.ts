import { ChangeDetectionStrategy, Component } from '@angular/core';
import { AuthService } from '../services/auth.service';
import { GroupService } from '../services/group.service';
import { SelectedGroupService } from '../services/selected-group.service';
import { apiErrorMessage } from '../utils/errors';

/** "Buscar" tab: looks for groups and for people. */
@Component({
  selector: 'app-tab2',
  templateUrl: 'tab2.page.html',
  styleUrls: ['tab2.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class Tab2Page {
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
    private groupService: GroupService,
    private groupsState: SelectedGroupService,
    private auth: AuthService
  ) {}

  get searching() { return this.pending > 0; }
  get hasQuery() { return !!this.searchQuery.trim(); }
  get currentGroup() { return this.groupsState.selected; }
  get noResults() { return this.hasQuery && !this.searching && !this.failed && !this.groupResults.length && !this.userResults.length; }

  ionViewWillEnter() {
    // Needed to know which groups you already belong to and which one people can be added to.
    this.groupsState.refresh();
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
        this.userResults = results.filter(u => u.id !== me);
        this.pending--;
      },
      error: () => this.searchFailed(query)
    });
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
}
