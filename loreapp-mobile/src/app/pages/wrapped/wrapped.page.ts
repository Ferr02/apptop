import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnDestroy } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { SystemBars } from '@capacitor/core';
import { GroupService } from '../../services/group.service';
import { apiErrorMessage } from '../../utils/errors';
import { t } from '../../i18n/i18n';

/** One screen of the slideshow: one of the best photos of the year. `id` is its position, so each slide is drawn from scratch. */
interface Slide {
  id: number;
  photo: any;
}

/** A press longer than this is a "hold" (it pauses the slideshow), not a tap (it changes slide). */
const TAP_MS = 250;

/**
 * The year of the group as a slideshow, like stories: one full-screen slide for each of the best photos of the year. The bar at the top fills while a slide is shown and then moves on to the next; tap on the right
 * for the next slide, on the left for the previous one, hold to pause.
 *
 * Photos are always shown whole, with black bars. Turned sideways (to show it on a TV) it fills the screen, and the screen
 * is not allowed to switch off while the page is open.
 *
 * The songs of the year's events play in the background, one after another (they are 30 s previews).
 *
 * The server calculates the content again every time the page is opened. Whatever list of categories arrives is
 * drawn as it comes.
 */
@Component({
  selector: 'app-wrapped',
  templateUrl: 'wrapped.page.html',
  styleUrls: ['wrapped.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class WrappedPage implements OnDestroy {
  year = new Date().getFullYear();
  data: any = null;
  loading = false;
  loadError = '';

  slides: Slide[] = [];
  index = 0;
  paused = false;

  muted = false;
  songIndex = 0;

  private groupId = 0;
  private audio: HTMLAudioElement | null = null;
  private pressedAt = 0;
  private active = false;
  private wakeLock: any = null;
  private landscape = window.matchMedia('(orientation: landscape)');
  /** Sideways the phone's own bars are hidden too: the whole screen is for the photo. */
  private onRotate = () => {
    const hide = this.active && this.landscape.matches;
    (hide ? SystemBars.hide() : SystemBars.show()).catch(() => { });
  };
  /** The system drops the wake lock when the app goes to the background: ask again on the way back. */
  private onVisibility = () => { if (document.visibilityState === 'visible') this.keepScreenOn(); };

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private groupService: GroupService,
    private cdr: ChangeDetectorRef
  ) {}

  get isEmpty(): boolean {
    return !!this.data && this.slides.length === 0;
  }

  get songs(): any[] { return this.data?.songs ?? []; }
  get currentSong(): any { return this.songs[this.songIndex] ?? null; }
  get slide(): Slide | null { return this.slides[this.index] ?? null; }
  /** A one-element list: the slide on screen. Used with trackBy so a new slide is a new element. */
  get visible(): Slide[] { return this.slide ? [this.slide] : []; }
  trackSlide = (_: number, s: Slide) => s.id;

  ionViewWillEnter() {
    this.groupId = Number(this.route.snapshot.paramMap.get('groupId'));
    this.active = true;
    document.addEventListener('visibilitychange', this.onVisibility);
    this.keepScreenOn();
    this.landscape.addEventListener('change', this.onRotate);
    this.onRotate();
    this.load();
  }

  ionViewWillLeave() { this.leave(); }
  ngOnDestroy() { this.leave(); }

  private leave() {
    this.active = false;
    document.removeEventListener('visibilitychange', this.onVisibility);
    this.wakeLock?.release().catch(() => { });
    this.wakeLock = null;
    this.landscape.removeEventListener('change', this.onRotate);
    this.onRotate();   // no longer active: the bars come back
    this.stopMusic();
  }

  /** Where the phone does not allow it, the screen simply switches off as usual. */
  private async keepScreenOn() {
    try {
      const lock = await (navigator as any).wakeLock?.request('screen');
      if (this.active) this.wakeLock = lock;
      else lock?.release();
    } catch { /* not supported or refused */ }
  }

  changeYear(delta: number) {
    this.year += delta;
    this.load();
  }

  load() {
    this.loading = true;
    this.loadError = '';
    this.stopMusic();
    const year = this.year;
    this.groupService.getWrapped(this.groupId, year).subscribe({
      next: (data) => {
        if (year !== this.year) return;   // another year was chosen meanwhile
        this.data = data;
        this.loading = false;
        this.buildSlides();
        this.startMusic();
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.loadError = apiErrorMessage(err, t('wrapped.loadFailed'));
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }

  // ---------- Slides ----------

  /** One slide per photo, best first, as chosen by the server, and last the group photo (everybody appears), if marked. */
  private buildSlides() {
    const photos: any[] = (this.data.topPhotos ?? []).map((photo: any) => ({ ...photo }));
    const group = this.data.groupPhoto;
    if (group) {
      const chosen = photos.find((p) => p.mediaId === group.mediaId);   // already among the best: move it to the end
      if (chosen) photos.splice(photos.indexOf(chosen), 1);
      photos.push({ ...group, isGroupPhoto: true });
    }
    this.slides = photos.map((photo, id) => ({ id, photo }));
    this.index = 0;
    this.paused = false;
  }

  /** The bar of the current slide has filled up. */
  next() {
    if (this.index < this.slides.length - 1) this.index++;
  }

  previous() {
    if (this.index > 0) this.index--;
  }

  /** Finger down: pause. */
  press() {
    this.pressedAt = Date.now();
    this.paused = true;
  }

  /** Finger up: a short press changes slide (direction -1 or 1); a long one only resumes. */
  release(direction: -1 | 1) {
    this.paused = false;
    if (Date.now() - this.pressedAt < TAP_MS) {
      if (direction < 0) this.previous(); else this.next();
    }
    // A tap is also the moment the phone lets sound start, if it refused before.
    if (this.audio && this.audio.paused && !this.muted) this.audio.play().catch(() => { });
    this.cdr.detectChanges();
  }

  cancelPress() { this.paused = false; }

  openEvent(winner: any) {
    if (winner.eventId) this.router.navigate(['/tabs/event', winner.eventId]);
  }

  // ---------- Music ----------

  /** Plays the year's songs one after another, and starts over after the last one. */
  private startMusic() {
    if (!this.songs.length) return;
    this.songIndex = 0;
    this.playSong();
  }

  private playSong() {
    const song = this.currentSong;
    if (!song) return;
    if (!this.audio) this.audio = new Audio();
    this.audio.onended = () => {
      this.songIndex = (this.songIndex + 1) % this.songs.length;
      this.playSong();
      this.cdr.detectChanges();
    };
    this.audio.src = song.previewUrl;
    this.audio.muted = this.muted;
    this.audio.play().catch(() => { /* the phone refused: the first tap will start it */ });
  }

  private stopMusic() {
    if (!this.audio) return;
    this.audio.onended = null;
    this.audio.pause();
    this.audio.removeAttribute('src');
    this.audio = null;
  }

  toggleMute() {
    this.muted = !this.muted;
    if (this.audio) this.audio.muted = this.muted;
  }
}
