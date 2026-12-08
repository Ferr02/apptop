import {
  ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, EventEmitter, Input, OnDestroy, OnInit, Output, ViewChild
} from '@angular/core';
import { AlertController } from '@ionic/angular/lazy';
import { forkJoin } from 'rxjs';
import { EventService } from '../services/event.service';
import { apiErrorMessage } from '../utils/errors';
import { t } from '../i18n/i18n';
import { formatAgo, formatDate } from '../i18n/dates';

/** Sideways finger travel that changes photo, and vertical travel that changes event. */
const PHOTO_SWIPE_PX = 50;
const EVENT_SWIPE_PX = 70;

interface Loaded {
  event: any;
  media: any[];
}

/**
 * The full-screen photo viewer. Sideways goes through the photos of an event; up and down goes through the group's events
 * in time, as on the Timeline: dragging the finger up brings the older one, down the newer one. Used when a photo is tapped
 * in an event and by the Memories tab.
 */
@Component({
  selector: 'app-event-viewer',
  templateUrl: 'event-viewer.component.html',
  styleUrls: ['event-viewer.component.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class EventViewerComponent implements OnInit, OnDestroy {
  /** The group's events (as the timeline gives them); those without photos are skipped. */
  @Input() events: any[] = [];
  @Input() startEventId = 0;
  @Input() startIndex = 0;
  /** Inside a tab: it fills its container, leaving the tab bar, and has no close button. */
  @Input() embedded = false;
  @Input() startMuted = false;
  /** The viewer was closed while showing this event. */
  @Output() closed = new EventEmitter<number>();
  /** The title was tapped. */
  @Output() openEvent = new EventEmitter<number>();

  @ViewChild('stage') private stage?: ElementRef<HTMLElement>;

  event: any = null;
  media: any[] = [];
  index = 0;
  loadError = '';

  comments: any[] = [];
  comment = '';
  commentError = '';
  /** The comments of the photo on screen are folded until asked for. */
  showComments = false;

  muted = false;
  savingGroupPhoto = false;

  /** Events with photos, oldest first. */
  private list: any[] = [];
  /** What has been asked for, by event id: the neighbours are fetched before they are needed. */
  private cache = new Map<number, Loaded>();
  private switching = false;
  private destroyed = false;
  private paused = false;
  private audio: HTMLAudioElement | null = null;
  private swipe: { x: number; y: number } | null = null;
  /** Photos with a heart being saved, with the numbers the server last confirmed (to go back to if it fails). */
  private heartSaves = new Map<number, { myHearts: number; totalHearts: number }>();

  constructor(private eventService: EventService, private alertCtrl: AlertController, private cdr: ChangeDetectorRef) {}

  ngOnInit() {
    this.muted = this.startMuted;
    this.list = this.events.filter(e => e.mediaCount > 0)
      .sort((a, b) => a.eventDate.localeCompare(b.eventDate) || a.id - b.id);
    // The Memories tab shows the events in a random order (from the one it starts at); from an event they go by date.
    if (this.embedded) this.shuffleFrom(this.startEventId);
    this.show(this.startEventId, this.startIndex);
  }

  /** Mixes the list at random, leaving the event it starts at first. */
  private shuffleFrom(firstId: number) {
    const l = this.list;
    for (let i = l.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [l[i], l[j]] = [l[j], l[i]];
    }
    const at = l.findIndex(e => e.id === firstId);
    if (at > 0) l.unshift(...l.splice(at, 1));
  }

  ngOnDestroy() {
    this.destroyed = true;
    this.stopMusic();
  }

  get current(): any {
    return this.media[this.index] ?? null;
  }

  get date(): string {
    return this.event ? formatDate(this.event.eventDate, { day: 'numeric', month: 'long', year: 'numeric' }) : '';
  }

  get ago(): string {
    return this.event ? formatAgo(this.event.eventDate) : '';
  }

  // ---------- Moving between events and photos ----------

  private position(): number {
    return this.list.findIndex(e => e.id === this.event?.id);
  }

  private fetch(id: number, done: (loaded: Loaded) => void, failed?: (err: any) => void) {
    const cached = this.cache.get(id);
    if (cached) { done(cached); return; }
    forkJoin({ event: this.eventService.getEvent(id), media: this.eventService.getMedia(id) }).subscribe({
      next: (loaded) => { this.cache.set(id, loaded); done(loaded); },
      error: (err) => failed?.(err)
    });
  }

  /** {@code direction}: which way it comes in from, for the animation (1 newer, -1 older, 0 none). */
  private show(id: number, index = 0, direction: 1 | -1 | 0 = 0) {
    this.switching = true;
    this.fetch(id, ({ event, media }) => {
      if (this.destroyed) return;
      this.switching = false;
      this.loadError = '';
      this.event = event;
      this.media = media;
      this.index = Math.min(index, Math.max(0, media.length - 1));
      this.stopMusic();
      this.audio = null;
      this.startMusic();
      this.showPhoto();
      this.cdr.detectChanges();
      if (direction) {
        this.stage?.nativeElement.animate(
          [{ transform: `translateY(${direction * -60}px)`, opacity: 0 }, { transform: 'none', opacity: 1 }],
          { duration: 220, easing: 'ease-out' }
        );
      }
      this.prefetch();
    }, (err) => {
      this.switching = false;
      this.loadError = apiErrorMessage(err, t('viewer.loadFailed'));
      this.cdr.detectChanges();
    });
  }

  private prefetch() {
    const at = this.position();
    for (const neighbour of [this.list[at - 1], this.list[at + 1]]) {
      // Only the first picture of each neighbour: whoever flicks through does not download everything.
      if (neighbour) this.fetch(neighbour.id, ({ media }) => { if (media[0]) new Image().src = media[0].fullUrl; });
    }
  }

  private goToEvent(direction: 1 | -1) {
    if (this.switching || this.heartSaves.size) return;
    const at = this.position();
    const next = at < 0 ? undefined : this.list[at + direction];
    if (next) this.show(next.id, 0, direction);
  }

  step(direction: 1 | -1) {
    const next = this.index + direction;
    if (next < 0 || next >= this.media.length) return;
    this.index = next;
    this.showPhoto();
  }

  private showPhoto() {
    this.comment = '';
    this.commentError = '';
    this.loadComments();
  }

  onSwipeStart(ev: TouchEvent) {
    const touch = ev.changedTouches[0];
    this.swipe = ev.touches.length === 1 ? { x: touch.clientX, y: touch.clientY } : null;
  }

  /** {@code zooming}: the gesture was used to enlarge or move the picture. */
  onSwipeEnd(ev: TouchEvent, zooming: boolean) {
    const start = this.swipe;
    this.swipe = null;
    if (!start || zooming) return;
    const dx = ev.changedTouches[0].clientX - start.x;
    const dy = ev.changedTouches[0].clientY - start.y;
    if (Math.abs(dx) >= PHOTO_SWIPE_PX && Math.abs(dx) > Math.abs(dy)) this.step(dx < 0 ? 1 : -1);
    else if (Math.abs(dy) >= EVENT_SWIPE_PX && Math.abs(dy) > Math.abs(dx) * 1.2) this.goToEvent(dy > 0 ? 1 : -1);
  }

  close() {
    this.stopMusic();
    this.closed.emit(this.event?.id ?? this.startEventId);
  }

  // ---------- Music: the event's 30 s clip, in a loop ----------

  private startMusic() {
    const song = this.event?.music;
    if (!song || this.paused || this.destroyed) return;
    if (!this.audio) {
      this.audio = new Audio(song.previewUrl);
      this.audio.loop = true;
    }
    this.audio.muted = this.muted;
    this.audio.play().catch(() => { /* the phone refused to play: the person can still use the rest */ });
  }

  private stopMusic() {
    this.audio?.pause();
  }

  toggleMute() {
    this.muted = !this.muted;
    if (this.audio) this.audio.muted = this.muted;
    if (!this.muted) this.startMusic();
  }

  /** The page that holds the viewer is no longer on screen. */
  pause() {
    this.paused = true;
    this.stopMusic();
  }

  resume() {
    this.paused = false;
    this.startMusic();
  }

  // ---------- Comments ----------

  private loadComments() {
    const photo = this.current;
    this.comments = [];
    if (!photo) return;
    this.eventService.getMediaComments(photo.id).subscribe({
      next: (c) => { if (this.current?.id === photo.id) this.comments = c; }
    });
  }

  addComment() {
    const photo = this.current;
    if (!photo || !this.comment.trim()) return;
    this.eventService.addMediaComment(photo.id, this.comment).subscribe({
      next: (comment) => {
        photo.commentCount++;
        if (this.current?.id !== photo.id) return;
        this.comments = [...this.comments, comment];
        this.comment = '';
      }
    });
  }

  async confirmDeleteComment(comment: any) {
    const photo = this.current;
    await this.confirm(t('event.deleteCommentTitle'), t('event.cannotUndo'), () => {
      this.commentError = '';
      this.eventService.deleteComment(comment.id).subscribe({
        next: () => {
          this.comments = this.comments.filter(c => c.id !== comment.id);
          photo.commentCount--;
        },
        error: (err) => { this.commentError = apiErrorMessage(err, t('event.commentDeleteFailed')); }
      });
    });
  }

  private async confirm(header: string, message: string, accept: () => void) {
    const alert = await this.alertCtrl.create({
      header,
      message,
      buttons: [
        { text: t('common.cancel'), role: 'cancel' },
        { text: t('common.delete'), role: 'destructive', handler: accept }
      ]
    });
    await alert.present();
  }

  // ---------- Hearts ----------

  /** The viewer's heart reached a level (1 to 5) or was taken off (0). Shown at once; saved one request at a time. */
  setHearts(level: number) {
    const photo = this.current;
    if (!photo) return;
    const saving = this.heartSaves.has(photo.id);
    if (!saving) this.heartSaves.set(photo.id, { myHearts: photo.myHearts, totalHearts: photo.totalHearts });
    photo.totalHearts += level - photo.myHearts;
    photo.myHearts = level;
    if (!saving) this.saveHearts(photo, this.event);
  }

  private saveHearts(photo: any, event: any) {
    const sent: number = photo.myHearts;
    this.eventService.setHearts(photo.id, sent).subscribe({
      next: (r) => {
        // Tapped further while this was on its way: send the newest level too.
        if (photo.myHearts !== sent) {
          this.heartSaves.set(photo.id, { myHearts: r.myHearts, totalHearts: r.totalHearts });
          this.saveHearts(photo, event);
          return;
        }
        photo.totalHearts = r.totalHearts;
        event.totalHearts = r.eventHearts;
        this.heartSaves.delete(photo.id);
      },
      error: () => {
        Object.assign(photo, this.heartSaves.get(photo.id));
        this.heartSaves.delete(photo.id);
      }
    });
  }

  // ---------- Group photo and deleting ----------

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

  async confirmDeletePhoto() {
    const photo = this.current;
    if (!photo?.canDelete) return;
    await this.confirm(t('event.deletePhotoTitle'), t('event.deletePhotoMessage'), () => this.deletePhoto(photo));
  }

  private deletePhoto(photo: any) {
    this.eventService.deleteMedia(photo.id).subscribe({
      next: () => {
        const id = this.event.id;
        this.media = this.media.filter(m => m.id !== photo.id);
        this.cache.set(id, { event: this.event, media: this.media });
        if (this.media.length) {
          this.index = Math.min(this.index, this.media.length - 1);
          this.showPhoto();
          return;
        }
        // That was the event's last photo: on to a neighbour, or out if there is none.
        const at = this.position();
        const next = this.list[at - 1] ?? this.list[at + 1];
        this.list.splice(at, 1);
        if (next) this.show(next.id);
        else this.close();
      },
      error: (err) => { this.commentError = apiErrorMessage(err, t('event.photoDeleteFailed')); this.showComments = true; }
    });
  }
}
