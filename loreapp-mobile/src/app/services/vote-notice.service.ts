import { FEATURES } from '../features';
import { Injectable } from '@angular/core';
import { GroupService } from './group.service';

/**
 * Votes waiting for my answer, in all my groups: nicknames and adoptions. The "Perfil" tab shows a badge with the
 * count and the profile page lists them. Votes do not send push notifications yet, so the app simply asks the
 * server every now and then. Every item carries a `kind` ('nickname' or 'adoptee') so the page knows how to draw it.
 */
@Injectable({ providedIn: 'root' })
export class VoteNoticeService {
  pending: any[] = [];

  private nicknameVotes: any[] = [];
  private adopteeVotes: any[] = [];
  private timer: any = null;

  constructor(private groupService: GroupService) {}

  /** Start asking the server every 30 s (does nothing if already started). */
  start() {
    if (this.timer) return;
    this.refresh();
    this.timer = setInterval(() => this.refresh(), 30000);
  }

  stop() {
    if (this.timer) clearInterval(this.timer);
    this.timer = null;
    this.nicknameVotes = [];
    this.adopteeVotes = [];
    this.pending = [];
  }

  refresh() {
    this.groupService.getMyPendingVotes().subscribe({
      next: (votes) => { this.nicknameVotes = votes.map(v => ({ ...v, kind: 'nickname' })); this.rebuild(); },
      error: () => { /* offline or session over: keep what we had, the interceptor handles the session */ }
    });
    if (FEATURES.adoptees) this.groupService.getMyPendingAdopteeVotes().subscribe({
      next: (votes) => { this.adopteeVotes = votes.map(v => ({ ...v, kind: 'adoptee' })); this.rebuild(); },
      error: () => { }
    });
  }

  /** Answer a vote; whatever the result, ask again so the list is right. */
  cast(vote: any, inFavor: boolean, onError: (err: any) => void) {
    const request = vote.kind === 'adoptee'
      ? this.groupService.castAdopteeBallot(vote.id, inFavor)
      : this.groupService.castNicknameBallot(vote.id, inFavor);
    request.subscribe({
      next: () => this.refresh(),
      error: (err) => { onError(err); this.refresh(); }
    });
  }

  private rebuild() {
    this.pending = [...this.nicknameVotes, ...this.adopteeVotes]
      .sort((a, b) => String(a.endsAt).localeCompare(String(b.endsAt)));
  }
}
