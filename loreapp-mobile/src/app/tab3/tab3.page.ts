import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { forkJoin, map, of, switchMap } from 'rxjs';
import { EventService } from '../services/event.service';
import { GroupService } from '../services/group.service';
import { UserService } from '../services/user.service';
import { VoteNoticeService } from '../services/vote-notice.service';
import { apiErrorMessage } from '../utils/errors';
import { resizeToJpeg } from '../utils/image';
import { environment } from '../../environments/environment';
import { t } from '../i18n/i18n';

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

  // Try the plan reminders (development: only an administrator, and only if the server allows it).
  testEvents: any[] = [];   // newest first, of the groups you administer
  testEventId: number | null = null;
  testing = false;
  testResult = '';

  constructor(
    private http: HttpClient,
    private groupService: GroupService,
    private userService: UserService,
    private cdr: ChangeDetectorRef,
    public voteNotice: VoteNoticeService,
    private eventService: EventService
  ) {}

  private loadTestEvents() {
    this.groupService.getMyGroups().pipe(
      switchMap(groups => groups.length
        ? forkJoin(groups.map(g => this.eventService.getTimeline(g.id).pipe(
            map(events => events.map(e => ({ ...e, groupName: g.name }))))))
        : of([]))
    ).subscribe({
      next: (timelines) => {
        this.testEvents = timelines.flat()
          .filter(e => e.canTestReminders)
          .sort((a, b) => b.eventDate.localeCompare(a.eventDate) || b.id - a.id);
        if (!this.testEvents.some(e => e.id === this.testEventId)) this.testEventId = this.testEvents[0]?.id ?? null;
      }
    });
  }

  testReminders(stage: 'first' | 'second' | 'both') {
    if (this.testEventId === null || this.testing) return;
    this.testing = true;
    this.testResult = '';
    this.eventService.testReminders(this.testEventId, stage).subscribe({
      next: (r) => {
        const parts: string[] = [];
        if (r.firstSentTo >= 0) parts.push(t('profile.testFirst', { count: r.firstSentTo }));
        if (r.secondSentTo >= 0) parts.push(t('profile.testSecond', { count: r.secondSentTo }));
        this.testResult = t('profile.testSent', { detail: parts.join(' · ') });
        this.testing = false;
      },
      error: (err) => {
        this.testResult = apiErrorMessage(err, t('profile.testFailed'));
        this.testing = false;
      }
    });
  }

  ngOnInit() {}

  ionViewWillEnter() {
    // Opened from the member list of a group: show the back arrow. From the Perfil tab button there is none.
    this.fromGroup = !!history.state?.fromGroup;
    this.cdr.detectChanges();
    this.loadProfile();
    this.voteNotice.refresh();
    this.loadTestEvents();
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
          this.photoError = apiErrorMessage(err, t('errors.photoChange'));
          this.uploadingPhoto = false;
        }
      });
    } catch (e: any) {
      this.photoError = e?.message || t('errors.photoPrepare');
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
      this.voteError = apiErrorMessage(err, t('common.couldNotVote'));
    });
  }
}
