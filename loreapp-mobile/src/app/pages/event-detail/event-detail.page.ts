import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AlertController } from '@ionic/angular/lazy';
import { EventService } from '../../services/event.service';
import { AuthService } from '../../services/auth.service';
import { MAX_PHOTOS_PER_EVENT as MAX_PHOTOS, resizeToJpeg } from '../../utils/image';
import { apiErrorMessage } from '../../utils/errors';

const SWIPE_MIN_PX = 50;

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
    private auth: AuthService
  ) {}

  // ---------- Attendance (events from today on: each member marks themselves) ----------

  savingAttendance = false;
  attendanceError = '';

  // ---------- Try the plan reminders (development: only an administrator, and only if the server allows it) ----------

  testing = false;
  testResult = '';

  testReminders(stage: 'first' | 'second' | 'both') {
    if (!this.event || this.testing) return;
    this.testing = true;
    this.testResult = '';
    this.eventService.testReminders(this.event.id, stage).subscribe({
      next: (r) => {
        const parts: string[] = [];
        if (r.firstSentTo >= 0) parts.push(`primer: ${r.firstSentTo} apuntats`);
        if (r.secondSentTo >= 0) parts.push(`segon: ${r.secondSentTo} sense fotos`);
        this.testResult = 'Enviat (' + parts.join(' · ') + ')';
        this.testing = false;
      },
      error: (err) => {
        this.testResult = apiErrorMessage(err, 'No s\'han pogut enviar els avisos');
        this.testing = false;
      }
    });
  }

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
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.loadEvent(id);
    this.loadComments(id);
    this.loadMedia(id);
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
    this.eventService.addComment(this.event.id, this.newComment).subscribe({
      next: (comment) => {
        this.comments.push(comment);
        this.newComment = '';
      }
    });
  }

  // ---------- Hearts ----------

  savingHeart = false;

  /**
   * Tap the first heart for one, the second for two. Tapping the heart you already reached takes one away, so a heart
   * that was given can also be taken back.
   */
  setHearts(count: 1 | 2) {
    const photo = this.current;
    if (!photo || this.savingHeart) return;
    const hearts = photo.myHearts === count ? count - 1 : count;
    this.savingHeart = true;
    this.eventService.setHearts(photo.id, hearts).subscribe({
      next: (r) => {
        photo.myHearts = r.myHearts;
        photo.totalHearts = r.totalHearts;
        if (this.event) this.event.totalHearts = r.eventHearts;
        this.savingHeart = false;
      },
      error: () => { this.savingHeart = false; }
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
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (this.media.length) this.loadMedia(id);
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
