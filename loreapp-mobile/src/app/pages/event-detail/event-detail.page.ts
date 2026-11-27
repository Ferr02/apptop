import { ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AlertController, IonContent } from '@ionic/angular/lazy';
import { forkJoin } from 'rxjs';
import { EventService } from '../../services/event.service';
import { AuthService } from '../../services/auth.service';
import { SelectedGroupService } from '../../services/selected-group.service';
import { MAX_PHOTOS_PER_EVENT as MAX_PHOTOS, resizeToJpeg } from '../../utils/image';
import { apiErrorMessage } from '../../utils/errors';

const SWIPE_MIN_PX = 50;
/** Vertical drag, with the page already at its end, that moves to the neighbouring event. */
const EVENT_SWIPE_MIN_PX = 80;

@Component({
  selector: 'app-event-detail',
  templateUrl: 'event-detail.page.html',
  styleUrls: ['event-detail.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager
})
export class EventDetailPage implements OnInit, OnDestroy {
  readonly maxPhotos = MAX_PHOTOS;

  event: any = null;
  comments: any[] = [];
  newComment = '';

  media: any[] = [];
  uploading = false;
  uploadError = '';

  viewerIndex: number | null = null;
  viewerComments: any[] = [];
  viewerComment = '';
  /** The comments of the photo on screen are folded until asked for. */
  showComments = false;
  private swipeStartX = 0;

  // The event's song (a 30 s clip) plays, in a loop, while the photo viewer is open.
  musicMuted = false;
  showMusicPicker = false;
  pendingSong: any = null;
  savingMusic = false;
  musicError = '';
  private audio: HTMLAudioElement | null = null;

  constructor(
    private route: ActivatedRoute,
    private eventService: EventService,
    private alertCtrl: AlertController,
    private cdr: ChangeDetectorRef,
    private auth: AuthService,
    private groups: SelectedGroupService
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
    return new Date(dateStr).toLocaleDateString('ca-ES', { day: 'numeric', month: 'short' });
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
    if (this.switching || this.uploading || this.savingAttendance || this.savingMusic || this.savingHeart) return;
    const id: number | undefined = this.neighbour(direction)?.id;
    if (id === undefined) return;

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
        this.attendanceError = '';
        this.stopMusic();
        this.audio = null;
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
        this.attendanceError = apiErrorMessage(err, 'No s\'ha pogut guardar');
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

  get current(): any {
    return this.viewerIndex === null ? null : this.media[this.viewerIndex];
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

  // ---------- Hearts ----------

  /** Photos with a heart being saved, with the numbers the server last confirmed (to go back to if it fails). */
  private heartSaves = new Map<number, { myHearts: number; totalHearts: number }>();

  get savingHeart(): boolean { return this.heartSaves.size > 0; }

  /** The viewer's heart reached a level (1 to 5) or was taken off (0). Shown at once; saved one request at a time. */
  setHearts(level: number) {
    const photo = this.current;
    if (!photo) return;
    const saving = this.heartSaves.has(photo.id);
    if (!saving) this.heartSaves.set(photo.id, { myHearts: photo.myHearts, totalHearts: photo.totalHearts });
    photo.totalHearts += level - photo.myHearts;
    photo.myHearts = level;
    if (!saving) this.saveHearts(photo);
  }

  private saveHearts(photo: any) {
    const sent: number = photo.myHearts;
    this.eventService.setHearts(photo.id, sent).subscribe({
      next: (r) => {
        // Tapped further while this was on its way: send the newest level too.
        if (photo.myHearts !== sent) {
          this.heartSaves.set(photo.id, { myHearts: r.myHearts, totalHearts: r.totalHearts });
          this.saveHearts(photo);
          return;
        }
        photo.totalHearts = r.totalHearts;
        if (this.event) this.event.totalHearts = r.eventHearts;
        this.heartSaves.delete(photo.id);
      },
      error: () => {
        Object.assign(photo, this.heartSaves.get(photo.id));
        this.heartSaves.delete(photo.id);
      }
    });
  }

  // ---------- Group photo ----------

  savingGroupPhoto = false;

  /** Marks the photo as "everybody in the group appears" (or takes the mark away). It shows in the Wrapped. */
  toggleGroupPhoto() {
    const photo = this.current;
    if (!photo || this.savingGroupPhoto) return;
    this.savingGroupPhoto = true;
    this.eventService.setGroupPhoto(photo.id, !photo.groupPhoto).subscribe({
      next: (r) => { photo.groupPhoto = r.groupPhoto; this.savingGroupPhoto = false; },
      error: () => { this.savingGroupPhoto = false; }
    });
  }

  // ---------- Photos ----------

  async onFilesSelected(ev: Event) {
    const input = ev.target as HTMLInputElement;
    const files = Array.from(input.files ?? []);
    input.value = '';   // lets the same picture be chosen again later
    if (files.length === 0 || !this.event) return;

    if (this.media.length + files.length > MAX_PHOTOS) {
      this.uploadError = `Un event pot tindre com a màxim ${MAX_PHOTOS} fotos (en queden ${MAX_PHOTOS - this.media.length})`;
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
          this.uploadError = apiErrorMessage(err, 'No s\'han pogut pujar les fotos');
          this.uploading = false;
        }
      });
    } catch (e: any) {
      this.uploadError = e?.message || 'No s\'han pogut preparar les fotos';
      this.uploading = false;
      this.cdr.detectChanges();
    }
  }

  openViewer(index: number) {
    this.viewerIndex = index;
    this.showComments = false;
    this.loadViewerComments();
    this.startMusic();   // opening the viewer is a tap, so the phone lets the sound start
  }

  closeViewer() {
    this.viewerIndex = null;
    this.viewerComments = [];
    this.viewerComment = '';
    this.stopMusic();
  }

  // ---------- Music ----------

  private startMusic() {
    const song = this.event?.music;
    if (!song) return;
    if (!this.audio) {
      this.audio = new Audio(song.previewUrl);
      this.audio.loop = true;
    }
    this.audio.muted = this.musicMuted;
    this.audio.play().catch(() => { /* the phone refused to play: the person can still use the rest */ });
  }

  private stopMusic() {
    if (!this.audio) return;
    this.audio.pause();
    this.audio.currentTime = 0;
  }

  toggleMute() {
    this.musicMuted = !this.musicMuted;
    if (this.audio) this.audio.muted = this.musicMuted;
  }

  // Leaving the page (back button, another tab) must silence it; coming back with the viewer open resumes it.
  ionViewWillLeave() { this.stopMusic(); }
  ionViewWillEnter() {
    if (this.viewerIndex !== null) { this.startMusic(); return; }
    // Coming back to the page: the photos may have changed (a group photo marked, hearts, comments) since it was opened.
    if (this.media.length) this.loadMedia(this.eventId);
    if (this.timeline.length) this.loadNeighbours();   // and there may be new events
  }
  ngOnDestroy() { this.stopMusic(); this.audio = null; }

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
        this.audio = null;   // the next time the viewer opens it plays the new song
        this.savingMusic = false;
        this.showMusicPicker = false;
      },
      error: (err) => {
        this.musicError = apiErrorMessage(err, 'No s\'ha pogut guardar la cançó');
        this.pendingSong = null;   // back to the search so another song can be chosen
        this.savingMusic = false;
      }
    });
  }

  step(direction: 1 | -1) {
    if (this.viewerIndex === null) return;
    const next = this.viewerIndex + direction;
    if (next < 0 || next >= this.media.length) return;
    this.viewerIndex = next;
    this.viewerComment = '';
    this.loadViewerComments();
  }

  onSwipeStart(ev: TouchEvent) {
    this.swipeStartX = ev.changedTouches[0].clientX;
  }

  onSwipeEnd(ev: TouchEvent) {
    const dx = ev.changedTouches[0].clientX - this.swipeStartX;
    if (Math.abs(dx) >= SWIPE_MIN_PX) this.step(dx < 0 ? 1 : -1);
  }

  private loadViewerComments() {
    const photo = this.current;
    this.viewerComments = [];
    if (!photo) return;
    this.eventService.getMediaComments(photo.id).subscribe({
      next: (c) => { if (this.current?.id === photo.id) this.viewerComments = c; }
    });
  }

  addViewerComment() {
    const photo = this.current;
    if (!photo || !this.viewerComment.trim()) return;
    this.eventService.addMediaComment(photo.id, this.viewerComment).subscribe({
      next: (comment) => {
        if (this.current?.id !== photo.id) return;
        this.viewerComments = [...this.viewerComments, comment];
        photo.commentCount++;
        this.viewerComment = '';
      }
    });
  }

  async confirmDelete() {
    const photo = this.current;
    if (!photo?.canDelete) return;
    const alert = await this.alertCtrl.create({
      header: 'Esborrar la foto?',
      message: 'També s\'esborraran els seus comentaris. No es pot desfer.',
      buttons: [
        { text: 'Cancel·lar', role: 'cancel' },
        { text: 'Esborrar', role: 'destructive', handler: () => this.deletePhoto(photo) }
      ]
    });
    await alert.present();
  }

  private deletePhoto(photo: any) {
    this.eventService.deleteMedia(photo.id).subscribe({
      next: () => {
        this.media = this.media.filter(m => m.id !== photo.id);
        this.event.mediaCount = this.media.length;
        if (this.media.length === 0) {
          this.closeViewer();
        } else {
          this.viewerIndex = Math.min(this.viewerIndex ?? 0, this.media.length - 1);
          this.loadViewerComments();
        }
      },
      error: (err) => {
        this.uploadError = apiErrorMessage(err, 'No s\'ha pogut esborrar la foto');
        this.closeViewer();
      }
    });
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '';
    const d = new Date(dateStr);
    return d.toLocaleDateString('ca-ES', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
  }

  formatTime(dateStr: string): string {
    if (!dateStr) return '';
    const d = new Date(dateStr);
    return d.toLocaleTimeString('ca-ES', { hour: '2-digit', minute: '2-digit' });
  }
}
