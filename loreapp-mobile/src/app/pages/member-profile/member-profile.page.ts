import { ChangeDetectionStrategy, Component } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { GroupService } from '../../services/group.service';
import { VoteNoticeService } from '../../services/vote-notice.service';
import { apiErrorMessage } from '../../utils/errors';
import { t } from '../../i18n/i18n';

export const MAX_NICKNAME_LENGTH = 30;

/** Read-only profile of another member of the group; the only thing that can be changed here is the nicknames. */
@Component({
  selector: 'app-member-profile',
  templateUrl: 'member-profile.page.html',
  styleUrls: ['member-profile.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class MemberProfilePage {
  readonly maxLength = MAX_NICKNAME_LENGTH;

  profile: any = null;
  loadError = '';
  viewingPhoto = false;
  newNickname = '';
  nicknameError = '';
  saving = false;
  /** The open vote about this person, if any (the person themself never gets one). */
  vote: any = null;
  voteError = '';

  private groupId = 0;
  private userId = 0;

  constructor(
    private route: ActivatedRoute,
    private groupService: GroupService,
    private voteNotice: VoteNoticeService
  ) {}

  ionViewWillEnter() {
    this.groupId = Number(this.route.snapshot.paramMap.get('groupId'));
    this.userId = Number(this.route.snapshot.paramMap.get('userId'));
    this.load();
  }

  load() {
    this.loadError = '';
    this.groupService.getMemberProfile(this.groupId, this.userId).subscribe({
      next: (profile) => {
        this.profile = profile;
        this.loadVote();
        this.voteNotice.refresh();   // my vote may have changed what is pending
      },
      error: (err) => { this.loadError = apiErrorMessage(err, t('member.loadFailed')); }
    });
  }

  private loadVote() {
    this.voteError = '';
    this.groupService.getNicknameVotes(this.groupId).subscribe({
      next: (votes) => { this.vote = votes.find((v: any) => v.targetId === this.userId) || null; },
      error: () => { this.vote = null; }
    });
  }

  /** Whether a new vote can be started from here: not on myself, and nothing open or active for this person. */
  get canPropose(): boolean {
    return !!this.profile && !this.profile.self && !this.profile.realName && !this.vote;
  }

  propose(nickname: any) {
    this.voteError = '';
    this.groupService.proposeNicknameVote(this.groupId, nickname.id).subscribe({
      // The vote may already be decided (e.g. a tiny group): reload everything to show the result.
      next: () => this.load(),
      error: (err) => { this.voteError = apiErrorMessage(err, t('member.voteStartFailed')); }
    });
  }

  cast(inFavor: boolean) {
    if (!this.vote) return;
    this.voteError = '';
    this.groupService.castNicknameBallot(this.vote.id, inFavor).subscribe({
      next: () => this.load(),
      error: (err) => { this.voteError = apiErrorMessage(err, t('common.couldNotVote')); this.loadVote(); }
    });
  }

  addNickname() {
    const text = this.newNickname.trim();
    if (!text || this.saving) return;
    this.saving = true;
    this.nicknameError = '';
    this.groupService.addNickname(this.groupId, this.userId, text).subscribe({
      next: (nickname) => {
        this.profile.nicknames = [...this.profile.nicknames, nickname];
        this.newNickname = '';
        this.saving = false;
      },
      error: (err) => {
        this.nicknameError = apiErrorMessage(err, t('member.nicknameAddFailed'));
        this.saving = false;
      }
    });
  }

  deleteNickname(nickname: any) {
    this.groupService.deleteNickname(nickname.id).subscribe({
      next: () => {
        this.profile.nicknames = this.profile.nicknames.filter((n: any) => n.id !== nickname.id);
      },
      error: (err) => { this.nicknameError = apiErrorMessage(err, t('member.deleteFailed')); }
    });
  }
}
