import { FEATURES } from '../../features';
import { ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AlertController, IonContent, NavController } from '@ionic/angular/lazy';
import { forkJoin } from 'rxjs';
import { EventService } from '../../services/event.service';
import { GroupService } from '../../services/group.service';
import { MemoriesService } from '../../services/memories.service';
import { AuthService } from '../../services/auth.service';
import { SelectedGroupService } from '../../services/selected-group.service';
import { MAX_PHOTOS_PER_EVENT as MAX_PHOTOS, resizeToJpeg } from '../../utils/image';
import { apiErrorMessage } from '../../utils/errors';
import { t } from '../../i18n/i18n';
import { EventViewerComponent } from '../../viewer/event-viewer.component';
import { formatDate, formatTime } from '../../i18n/dates';

/** Vertical drag, with the page already at its end, that moves to the neighbouring event. */
const EVENT_SWIPE_MIN_PX = 80;

@Component({
  selector: 'app-event-detail',
  templateUrl: 'event-detail.page.html',
  styleUrls: ['event-detail.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager
})
export class EventDetailPage implements OnInit {
  readonly maxPhotos = MAX_PHOTOS;
  readonly features = FEATURES;

  event: any = null;
  comments: any[] = [];
  newComment = '';
  commentError = '';

  media: any[] = [];
  uploading = false;
  uploadError = '';

  /** Where the photo viewer was opened, while it is open. */
  viewer: { eventId: number; index: number } | null = null;
  @ViewChild(EventViewerComponent) private viewerRef?: EventViewerComponent;

  // Choosing the event's song.
  showMusicPicker = false;
  pendingSong: any = null;
  savingMusic = false;
  musicError = '';

  constructor(
    private route: ActivatedRoute,
    private eventService: EventService,
    private alertCtrl: AlertController,
    private cdr: ChangeDetectorRef,
    private auth: AuthService,
    private groups: SelectedGroupService,
    private groupService: GroupService,
    private memories: MemoriesService,
    private nav: NavController
  ) {}

  // ---------- Swiping to the next or previous event in time ----------

  @ViewChild(IonContent) private content?: IonContent;
  @ViewChild('container') private container?: ElementRef<HTMLElement>;
  private eventId = 0;
  /** The events of this event's group, oldest first. */
  private timeline: any[] = [];
  private scrollEl: HTMLElement | null = null;
  private pageSwipe: { x: number; y: number; atTop: boolean; atBottom: boolean } | null = null;
  switching = false;

  private loadNeighbours() {
    if (!this.groups.loaded || this.groups.connectionError) {
      this.groups.refresh(() => this.findInTimelines());
    } else {
      this.findInTimelines();
    }
  }

  /** The event does not say its group: look in the selected one first, then in the others (it may come from a notification). */
  private findInTimelines(candidates?: any[]) {
    const selected = this.groups.selected;
    const [group, ...rest] = candidates
      ?? (selected ? [selected, ...this.groups.groups.filter(g => g.id !== selected.id)] : []);
    if (!group) return;
    this.eventService.getTimeline(group.id).subscribe({
      next: (events) => {
        if (!events.some(e => e.id === this.eventId)) { this.findInTimelines(rest); return; }
        // Events of the same day keep the order in which they were created.
        this.timeline = [...events].sort((a, b) => a.eventDate.localeCompare(b.eventDate) || a.id - b.id);
      }
    });
  }

  /** The event next in time: 1 towards the future, -1 towards the past. */
  private neighbour(direction: 1 | -1): any {
    const index = this.timeline.findIndex(e => e.id === this.eventId);
    return index < 0 ? undefined : this.timeline[index + direction];
  }

  // As on the timeline: the future is above, the past below.
  get newerEvent(): any { return this.neighbour(1); }
  get olderEvent(): any { return this.neighbour(-1); }

  shortDate(dateStr: string): string {
    return formatDate(dateStr, { day: 'numeric', month: 'short' });
  }

  onPageSwipeStart(ev: TouchEvent) {
    const el = this.scrollEl;
    if (!el || ev.touches.length !== 1) { this.pageSwipe = null; return; }
    this.pageSwipe = {
      x: ev.touches[0].clientX,
      y: ev.touches[0].clientY,
      atTop: el.scrollTop <= 1,
      atBottom: el.scrollTop + el.clientHeight >= el.scrollHeight - 1
    };
  }

  /**
   * Dragging down brings what is above (the following event in time), dragging up what is below (the earlier one); only if
   * the page could not scroll that way.
   */
  onPageSwipeEnd(ev: TouchEvent) {
    const start = this.pageSwipe;
    this.pageSwipe = null;
    if (!start) return;
    const dx = ev.changedTouches[0].clientX - start.x;
    const dy = ev.changedTouches[0].clientY - start.y;
    if (Math.abs(dy) < EVENT_SWIPE_MIN_PX || Math.abs(dy) < Math.abs(dx) * 1.5) return;
    if (dy > 0 && start.atTop) this.goToNeighbour(1);
    if (dy < 0 && start.atBottom) this.goToNeighbour(-1);
  }

  goToNeighbour(direction: 1 | -1) {
    // Not while something of this event is still being saved: the answer would land on the other one.
    if (this.switching || this.uploading || this.savingAttendance || this.savingMusic) return;
    const id: number | undefined = this.neighbour(direction)?.id;
    if (id === undefined) return;

    this.showEvent(id, direction);
  }

  /** Puts another event on this page; {@code direction} is where it comes in from. */
  private showEvent(id: number, direction: 1 | -1) {
    this.switching = true;
    forkJoin({
      event: this.eventService.getEvent(id),
      comments: this.eventService.getComments(id),
      media: this.eventService.getMedia(id)
    }).subscribe({
      next: ({ event, comments, media }) => {
        this.eventId = id;
        this.event = event;
        this.comments = comments;
        this.media = media;
        this.newComment = '';
        this.uploadError = '';
        this.commentError = '';
        this.attendanceError = '';
        this.switching = false;
        this.content?.scrollToTop(0);
        this.container?.nativeElement.animate(
          [{ transform: `translateY(${direction * -60}px)`, opacity: 0 }, { transform: 'none', opacity: 1 }],
          { duration: 220, easing: 'ease-out' }
        );
      },
      error: () => { this.switching = false; }   // stay on the event that is on screen
    });
  }

  // ---------- Attendance (events from today on: each member marks themselves) ----------

  savingAttendance = false;
  attendanceError = '';

  get imGoing(): boolean {
    const me = this.auth.getUserId();
    return !!this.event?.participants?.some((p: any) => p.id === me);
  }

  toggleAttendance() {
    if (!this.event || this.savingAttendance) return;
    this.savingAttendance = true;
    this.attendanceError = '';
    this.eventService.setAttendance(this.event.id, !this.imGoing).subscribe({
      next: (updated) => {
        this.event = updated;
        this.savingAttendance = false;
      },
      error: (err) => {
        this.attendanceError = apiErrorMessage(err, t('common.couldNotSave'));
        this.savingAttendance = false;
      }
    });
  }

  ngOnInit() {
    this.eventId = Number(this.route.snapshot.paramMap.get('id'));
    this.loadEvent(this.eventId);
    this.loadComments(this.eventId);
    this.loadMedia(this.eventId);
    this.loadNeighbours();
  }

  async ionViewDidEnter() {
    this.scrollEl = (await this.content?.getScrollElement()) ?? null;
  }

  loadEvent(id: number) {
    this.eventService.getEvent(id).subscribe({
      next: (e) => { this.event = e; }
    });
  }

  loadComments(id: number) {
    this.eventService.getComments(id).subscribe({
      next: (c) => { this.comments = c; }
    });
  }

  loadMedia(id: number) {
    this.eventService.getMedia(id).subscribe({
      next: (m) => { this.media = m; }
    });
  }

  addComment() {
    if (!this.newComment.trim() || !this.event) return;
    const eventId = this.event.id;
    this.eventService.addComment(eventId, this.newComment).subscribe({
      next: (comment) => {
        if (this.event?.id !== eventId) return;   // swiped to another event meanwhile
        this.comments.push(comment);
        this.newComment = '';
      }
    });
  }

  async confirmDeleteComment(comment: any) {
    const alert = await this.alertCtrl.create({
      header: t('event.deleteCommentTitle'),
      message: t('event.cannotUndo'),
      buttons: [
        { text: t('common.cancel'), role: 'cancel' },
        { text: t('common.delete'), role: 'destructive', handler: () => this.deleteComment(comment) }
      ]
    });
    await alert.present();
  }

  private deleteComment(comment: any) {
    this.commentError = '';
    this.eventService.deleteComment(comment.id).subscribe({
      next: () => { this.comments = this.comments.filter(c => c.id !== comment.id); },
      error: (err) => { this.commentError = apiErrorMessage(err, t('event.commentDeleteFailed')); }
    });
  }

  // ---------- Photos ----------

  async onFilesSelected(ev: Event) {
    const input = ev.target as HTMLInputElement;
    const files = Array.from(input.files ?? []);
    input.value = '';   // lets the same picture be chosen again later
    if (files.length === 0 || !this.event) return;

    if (this.media.length + files.length > MAX_PHOTOS) {
      this.uploadError = t('event.photoLimit', { max: MAX_PHOTOS, left: MAX_PHOTOS - this.media.length });
      return;
    }

    this.uploadError = '';
    this.uploading = true;
    this.cdr.detectChanges();
    try {
      const photos = await Promise.all(files.map(file => resizeToJpeg(file)));
      this.eventService.uploadMedia(this.event.id, photos).subscribe({
        next: (added) => {
          this.media = [...this.media, ...added];
          this.event.mediaCount = this.media.length;
          this.uploading = false;
        },
        error: (err) => {
          this.uploadError = apiErrorMessage(err, t('event.uploadFailed'));
          this.uploading = false;
        }
      });
    } catch (e: any) {
      this.uploadError = e?.message || t('event.prepareFailed');
      this.uploading = false;
      this.cdr.detectChanges();
    }
  }

  // ---------- Editing and deleting ----------

  /** The form while it is open. */
  edit: { title: string; description: string; eventDate: string; participantIds: number[] } | null = null;
  members: any[] = [];
  saving = false;
  editError = '';

  get editIsFuture(): boolean {
    const now = new Date();
    const pad = (n: number) => String(n).padStart(2, '0');
    return !!this.edit && this.edit.eventDate > `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
  }

  openEdit() {
    if (!this.event?.canEdit) return;
    this.editError = '';
    this.members = [];
    this.edit = {
      title: this.event.title,
      description: this.event.description ?? '',
      eventDate: this.event.eventDate,
      participantIds: this.event.participants.map((p: any) => p.id)
    };
    this.groupService.getMembers(this.event.groupId).subscribe({
      next: (members) => { this.members = members.map(m => ({ id: m.userId ?? m.id, username: m.username })); }
    });
  }

  closeEdit() {
    if (!this.saving) this.edit = null;
  }

  isChosen(id: number): boolean {
    return !!this.edit?.participantIds.includes(id);
  }

  toggleParticipant(id: number) {
    if (!this.edit) return;
    this.edit.participantIds = this.isChosen(id)
      ? this.edit.participantIds.filter(p => p !== id)
      : [...this.edit.participantIds, id];
  }

  saveEdit() {
    if (!this.edit || this.saving) return;
    if (!this.edit.title.trim()) { this.editError = t('edit.needsTitle'); return; }
    this.saving = true;
    this.editError = '';
    this.eventService.updateEvent(this.eventId, this.edit).subscribe({
      next: (updated) => {
        this.event = updated;
        this.saving = false;
        this.edit = null;
        this.memories.invalidate();
        this.loadNeighbours();   // the date may have moved it
      },
      error: (err) => {
        this.editError = apiErrorMessage(err, t('edit.saveFailed'));
        this.saving = false;
      }
    });
  }

  async confirmDeleteEvent() {
    const alert = await this.alertCtrl.create({
      header: t('edit.delete'),
      message: t('edit.deleteConfirm'),
      buttons: [
        { text: t('common.cancel'), role: 'cancel' },
        { text: t('common.delete'), role: 'destructive', handler: () => this.deleteEvent() }
      ]
    });
    await alert.present();
  }

  private deleteEvent() {
    this.saving = true;
    this.editError = '';
    this.eventService.deleteEvent(this.eventId).subscribe({
      next: () => {
        this.saving = false;
        this.edit = null;
        this.memories.invalidate();
        // Not "back": where we came from may still be showing the deleted event.
        this.nav.navigateRoot('/tabs/tab1');
      },
      error: (err) => {
        this.editError = apiErrorMessage(err, t('edit.deleteFailed'));
        this.saving = false;
      }
    });
  }

  // ---------- Photo viewer ----------

  /** The events the viewer can go through: the group's, or at least this one while they are not known yet. */
  viewerEvents: any[] = [];

  openViewer(index: number) {
    const known = this.timeline.some(e => e.id === this.eventId);
    this.viewerEvents = known
      // this page knows better than the timeline how many photos this event has now
      ? this.timeline.map(e => e.id === this.eventId ? { ...e, mediaCount: this.media.length } : e)
      : [{ ...this.event, mediaCount: this.media.length }];
    this.viewer = { eventId: this.eventId, index };
  }

  /** Back from the viewer, to the event that was on screen, which may not be the one it was opened from. */
  closeViewer(id: number) {
    this.viewer = null;
    if (id !== this.eventId) {
      this.showEvent(id, 1);
      return;
    }
    this.loadEvent(id);   // hearts, photos and their comments may have changed
    this.loadMedia(id);
    this.loadNeighbours();
  }

  // Leaving the page (back button, another tab) must silence the viewer's music; coming back resumes it.
  ionViewWillLeave() { this.viewerRef?.pause(); document.body.classList.remove('on-event'); }

  goBack() {
    if (window.history.length > 1) this.nav.back();
    else this.nav.navigateBack('/tabs/tab1');
  }

  ionViewWillEnter() {
    // The strip under the tab bar takes the colour of this page.
    document.body.classList.add('on-event');
    // This page is kept when another tab is chosen, and it may have moved to a neighbouring event since it was opened.
    // Whoever comes back here asked for the event of the address, so that is the one to show.
    const asked = Number(this.route.snapshot.paramMap.get('id'));
    if (asked !== this.eventId) {
      this.viewer = null;
      this.edit = null;
      this.event = null;   // not even for a moment the other one
      this.comments = [];
      this.media = [];
      this.eventId = asked;
      this.loadEvent(asked);
      this.loadComments(asked);
      this.loadMedia(asked);
      this.loadNeighbours();
      return;
    }
    if (this.viewer) { this.viewerRef?.resume(); return; }
    // Coming back to the page: the photos may have changed (a group photo marked, hearts, comments) since it was opened.
    if (this.media.length) this.loadMedia(this.eventId);
    if (this.timeline.length) this.loadNeighbours();   // and there may be new events
  }

  openMusicPicker() {
    this.musicError = '';
    this.pendingSong = null;
    this.showMusicPicker = true;
  }

  onMusicChosen(song: any) {
    if (!song || !this.event || this.savingMusic) return;
    this.pendingSong = song;
    this.savingMusic = true;
    this.musicError = '';
    this.eventService.setMusic(this.event.id, song.trackId).subscribe({
      next: (updated) => {
        this.event = updated;
        this.savingMusic = false;
        this.showMusicPicker = false;
      },
      error: (err) => {
        this.musicError = apiErrorMessage(err, t('event.songFailed'));
        this.pendingSong = null;   // back to the search so another song can be chosen
        this.savingMusic = false;
      }
    });
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '';
    return formatDate(dateStr, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
  }

  formatTime(dateStr: string): string {
    if (!dateStr) return '';
    return formatTime(dateStr);
  }
}
