import { FEATURES } from '../features';
import { ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, HostListener, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { Router } from '@angular/router';
import { Haptics, ImpactStyle } from '@capacitor/haptics';
import { GroupService } from '../services/group.service';
import { SelectedGroupService } from '../services/selected-group.service';
import { EventService } from '../services/event.service';
import { MAX_PHOTOS_PER_EVENT, prepareImage } from '../utils/image';
import { apiErrorMessage } from '../utils/errors';
import { t } from '../i18n/i18n';
import { formatDate, monthNames } from '../i18n/dates';
import { CameraCaptureService } from '../services/camera-capture.service';

type Side = 'left' | 'right';

// One card on each side of the line, so up to two events fit side by side without touching. A card is always level
// with its marker. When both sides are taken, events share space: events of the same day share a card and take turns
// showing, and cards of different days that overlap take turns being on top.
interface Card {
  y: number;
  side: Side;
  members: any[];
  cluster: Cluster;
  shown: number;       // member currently displayed
  front: boolean;      // on top of its cluster (its marker is the normal size; the ones behind are smaller)
  z: number;
  future: boolean;     // after today: drawn above the "today" dot
  today: boolean;      // on the dot itself: shown in both modes
}

interface Item { event: any; days: number; y: number; }

/**
 * Where the "today" dot is. Past: anchored at the top, the past going down (the default). Future: anchored at the bottom,
 * the plans going up. Free: left wherever the finger dropped it, with the plans above and the past below. In the two
 * anchored modes the other side only shows while the dot is dragged away or the mode changes.
 */
type Mode = 'past' | 'future' | 'free';

interface PullState {
  lastY: number;
  base: number;        // where the finger was when the pull started
  offset: number;      // how far the timeline has been moved
  active: boolean;
  loose: boolean;      // the dot has come off its anchor: it follows the finger 1:1
  startY: number;      // where the dot was on the screen when the drag started
}

// Cards of the same side that overlap each other.
interface Cluster {
  cards: Card[];
  sequence: { card: Card; member: number }[];  // every event of the cluster, in date order
  offset: number;                              // so that both sides do not flip at the very same moment
}

// Inertia after letting go of a drag: the speed fades out with this time constant (ms), so the timeline travels
// speed × GLIDE_TAU_MS further. Below the minimum speed (px per ms) it stays where it was left.
const GLIDE_TAU_MS = 250;
const GLIDE_MIN_SPEED = 0.15;
const SPEED_WINDOW_MS = 100;   // the speed of the finger is measured over its last movements

interface PinchState {
  startDistance: number;
  startPxPerDay: number;
  anchorDays: number;
  anchorScreenY: number;
}

const DAY_MS = 86_400_000;

/** Today as an ISO calendar day ("2026-11-20"), read from the phone's clock: the date the form opens on. */
function todayIso(): string {
  const now = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}
// A card is as tall as one day is on screen, so events of consecutive days do not touch; zoomed out, where a day is only a
// few pixels, it stays at the minimum. Its width is set in the scss.
const MIN_CARD_HEIGHT = 80;
const LANE_GAP = 4;            // min vertical gap between two cards in the same lane
/** From how many photos a card shows one, two and three sheets under it, like a pile of prints. */
const STACK_FROM = [2, 4, 7];
const ROTATE_MS = 3000;        // how often the next event of a group comes to the front
const PIN_MS = 6000;           // how long a card the user tapped stays in front
const ZOOM_BAR_Y = 0;
const BOTTOM_PADDING = 70;
const MAX_ZOOM_DAYS = 5;       // fully zoomed in: today → bottom of the screen = five days
const MIN_ZOOM_DAYS = 91;      // fully zoomed out: three months on screen, scroll for older events
const TICK_DAYS = 7;
const DAY_NUMBERS_MIN_PX = 15;   // from this many px per day every day shows its number on the ribbon
const DAY_MARKS_MIN_PX = 8;      // from here a small dot per day; further out (below this) no marks at all
const DAY_DOTS_MIN_PX = 30;    // zoomed in this much (px per day), every day gets its own dot (about three weeks on screen)
const LONG_PRESS_MS = 500;     // holding a day this long opens the form on that date
const LONG_PRESS_SLOP = 10;    // px the finger may tremble while holding
const LINE_REACH = 28;         // px at each side of the line where a day can be held
const ZOOM_BAR_MIN_PCT = 12;
const DOT_RADIUS = 9;          // px; the dot is "gone" once it is wholly off the screen
const PULL_RELEASE = 70;       // px the finger must drag an anchored dot before it comes loose
const PULL_RESISTANCE = 0.35;  // how much of that first drag the dot follows
const ANCHOR_TOLERANCE = 1;    // px: only rounding; the dot is anchored when it actually reaches the end, never pulled to it
const FREE_SLOP = 6;           // px before a free dot starts following (so that taps stay taps)
const MODE_ANIM_MS = 320;

@Component({
  selector: 'app-tab1',
  templateUrl: 'tab1.page.html',
  styleUrls: ['tab1.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class Tab1Page implements OnInit, OnDestroy {
  @ViewChild('contentEl', { read: ElementRef }) contentEl?: ElementRef<any>;
  @ViewChild('trackEl') trackEl?: ElementRef<HTMLElement>;

  mode: Mode = 'past';
  /** Distance from the top of the screen to the dot in the free mode. */
  private freeY = 0;
  /** The status bar: the timeline runs up under it, but the first card starts below it. */
  private topInset = 0;
  // Centre of the "today" dot = day 0, in timeline coordinates. In the past mode it is near the top (room for the zoom bar
  // and a card centred on it); in the future mode it is near the bottom, above the Passat / Futur buttons.
  nowY = ZOOM_BAR_Y + 18 + MIN_CARD_HEIGHT / 2;
  /** Distance from the top of the screen to the dot in the past mode. */
  private topOffset = ZOOM_BAR_Y + 18 + MIN_CARD_HEIGHT / 2;
  cardHeight = MIN_CARD_HEIGHT;
  /** The height of a card fully zoomed in: the dot's two anchors leave room for it, so they do not move with the zoom. */
  private tallestCard = MIN_CARD_HEIGHT;
  futureLine = { top: 0, height: 0 };
  pastLine = { top: 0, height: 0 };
  hasPast = false;
  hasFuture = false;
  /** Bottom edge of the "no plans yet" text: above the dot, and outside the box in the past mode (it shows when pulled). */
  noPlansY = 0;
  /** While dragging: the anchor the dot would snap to if the finger let go now (its button lights up). */
  snapTarget: 'past' | 'future' | null = null;
  private pull: PullState | null = null;
  private animating = false;
  private animTimer?: ReturnType<typeof setTimeout>;
  readonly zoomBarY = ZOOM_BAR_Y;
  zoomBarPct = ZOOM_BAR_MIN_PCT;

  // The groups and the selected one are shared with the Group tab.
  get groups() { return this.groupsState.groups; }
  get groupsLoaded() { return this.groupsState.loaded; }
  get connectionError() { return this.groupsState.connectionError; }
  get selectedGroup() { return this.groupsState.selected; }
  private shownGroupId: number | null = null;
  events: any[] = [];

  cards: Card[] = [];
  ticks: number[] = [];
  /** One dot per day, only when zoomed in enough. {@code days}: positive in the past, negative in the future. */
  dayDots: { days: number; y: number }[] = [];
  /** What is drawn on the ribbon for each day: its number (zoomed in) or a small dot (zoomed out); black if it has an event. */
  dayMarks: { y: number; label: number | null; event: boolean; future: boolean }[] = [];
  trackDay = (_: number, d: { days: number }) => d.days;
  /** The day being held, to mark it on the line. */
  pressedDay: { days: number; y: number } | null = null;
  private pressTimer?: ReturnType<typeof setTimeout>;
  private pressStart = { x: 0, y: 0 };
  private longPressed = false;
  yearMarks: { year: number; y: number }[] = [];
  /** One band per calendar month behind the timeline; every other month is a bit darker. */
  /** {@code name}: written at the left, just over the change of colour where the month begins (null if that is not drawn). */
  monthBands: { y: number; h: number; shaded: boolean; name: string | null }[] = [];
  timelineHeight = 600;

  private clusters: Cluster[] = [];
  private pinnedEventId: number | null = null;
  private pinnedUntil = 0;
  private viewportHeight = 600;
  private viewportWidth = 400;
  private pxPerDay = 0;
  private userZoomed = false;
  private pinch: PinchState | null = null;
  private samples: { t: number; y: number }[] = [];   // where the finger has just been, to know how fast it let go
  /** The timeline still moving on its own after a drag; {@code finish} leaves it where it is right now. */
  private glide: { frame: number; finish: () => void } | null = null;
  private scrollEl?: HTMLElement;
  private rotation = 0;
  private rotateTimer?: ReturnType<typeof setInterval>;
  private scrollHandler?: () => void;

  todayHidden = false;   // the "today" dot has scrolled out of view: show the shortcut back to it

  newEvent = {
    title: '', description: '', eventDate: todayIso(),
    participantIds: [] as number[], adopteeIds: [] as number[], musicTrackId: null as number | null
  };
  newEventSong: any = null;   // the song chosen in the form (optional, one per event)
  adoptees: any[] = [];
  members: any[] = [];
  showCreateEvent = false;

  readonly maxPhotos = MAX_PHOTOS_PER_EVENT;
  newPhotos: { upload: Blob; preview: string }[] = [];   // chosen in the form, uploaded when the event is created
  preparing = false;
  creating = false;
  createError = '';
  notice = '';
  private noticeTimer?: ReturnType<typeof setTimeout>;

  constructor(
    private groupService: GroupService,
    private groupsState: SelectedGroupService,
    private eventService: EventService,
    private router: Router,
    private cdr: ChangeDetectorRef,
    private capture: CameraCaptureService
  ) {}

  private captureSub?: { unsubscribe(): void };

  ngOnInit() {
    this.captureSub = this.capture.photo$.subscribe(photo => { if (photo) this.useCapturedPhoto(photo); });
  }

  /** A photo from the camera button: a new event of today with it (or one more photo, if the form is already open). */
  private useCapturedPhoto(photo: File) {
    this.capture.taken();
    // The app may have just started: wait for the groups before knowing where the event goes.
    if (!this.groupsLoaded) {
      this.groupsState.refresh(() => this.openWithPhoto(photo));
      return;
    }
    this.openWithPhoto(photo);
  }

  private openWithPhoto(photo: File) {
    if (!this.selectedGroup) {
      this.showNotice(t('tabs.cameraNoGroup'));
      return;
    }
    if (!this.showCreateEvent) this.openCreateEvent(todayIso());
    this.addPhotos([photo]);
  }

  // ---------- Search by filters ----------

  /** The little window beside the filter button: closed, the list of filters, or the year and month of the time filter. */
  filterStep: 'menu' | 'time' | null = null;
  filterYear = new Date().getFullYear();
  filterMonth = new Date().getMonth();   // 0 = January
  readonly monthNames = monthNames('long');
  /** Height the past needs so that the month jumped to can be scrolled to the top, even if it is the oldest one. */
  private minDepth = 0;

  toggleFilter() {
    this.filterStep = this.filterStep ? null : 'menu';
  }

  closeFilter() {
    this.filterStep = null;
    this.cdr.detectChanges();
  }

  /** Starts on the month the timeline is showing, so the first arrow moves from there. */
  openTimeFilter() {
    const el = this.scrollEl;
    let days = 0;
    if (el && this.pxPerDay) {
      // The day at the place a jump leaves its month: the top anchor in the past, the bottom one in the future.
      const anchor = this.mode === 'future' ? this.viewportHeight - this.bottomOffset() : this.topOffset;
      days = Math.round((el.scrollTop + anchor - this.nowY) / this.pxPerDay);
    }
    const shown = new Date(this.todayUtc() - days * DAY_MS);
    this.chooseMonth(shown.getUTCFullYear() * 12 + shown.getUTCMonth());
    this.filterStep = 'time';
  }

  /** Months are counted as year × 12 + month. The range goes from the oldest event to the furthest plan (today included). */
  private monthRange() {
    const now = new Date();
    const current = now.getFullYear() * 12 + now.getMonth();
    const months = this.events.map(e => {
      const [year, month] = String(e.eventDate).split('-').map(Number);
      return year * 12 + month - 1;
    });
    return { current, first: Math.min(current, ...months), last: Math.max(current, ...months) };
  }

  get hasPreviousYear(): boolean { return this.filterYear > Math.floor(this.monthRange().first / 12); }
  get hasNextYear(): boolean { return this.filterYear < Math.floor(this.monthRange().last / 12); }
  get hasPreviousMonth(): boolean { return this.filterYear * 12 + this.filterMonth > this.monthRange().first; }
  get hasNextMonth(): boolean { return this.filterYear * 12 + this.filterMonth < this.monthRange().last; }

  stepYear(delta: number) {
    this.chooseMonth((this.filterYear + delta) * 12 + this.filterMonth);
    this.jumpToMonth();
  }

  /** The month arrows carry over to the next or the previous year. */
  stepMonth(delta: number) {
    this.chooseMonth(this.filterYear * 12 + this.filterMonth + delta);
    this.jumpToMonth();
  }

  /** Chooses a month, kept between the oldest event and the furthest plan. */
  private chooseMonth(index: number) {
    const { first, last } = this.monthRange();
    const within = this.clamp(index, first, last);
    this.filterYear = Math.floor(within / 12);
    this.filterMonth = within % 12;
  }

  /** The chosen month has something in it. */
  get filterMonthHasEvents(): boolean {
    const prefix = `${this.filterYear}-${String(this.filterMonth + 1).padStart(2, '0')}`;
    return this.events.some(e => String(e.eventDate).startsWith(prefix));
  }

  /** Takes the timeline to a month: in the past its last day goes to the top; in the future its first day to the bottom. */
  private jumpToMonth() {
    const year = this.filterYear;
    const month = this.filterMonth;
    const { current } = this.monthRange();
    const index = year * 12 + month;
    const el = this.scrollEl;
    if (!el) return;
    this.glide?.finish();

    const today = this.todayUtc();
    const lastDayAgo = (today - Date.UTC(year, month + 1, 0)) / DAY_MS;
    this.setTrackOffset(0);
    this.mode = index <= current ? 'past' : 'future';
    this.minDepth = index < current ? lastDayAgo * this.pxPerDay + this.viewportHeight : 0;
    this.computeLayout();
    this.cdr.detectChanges();

    if (index < current) {
      el.scrollTop = lastDayAgo * this.pxPerDay;
    } else if (index > current) {
      const firstDayAhead = (Date.UTC(year, month, 1) - today) / DAY_MS;
      el.scrollTop = this.nowY - firstDayAhead * this.pxPerDay - (this.viewportHeight - this.bottomOffset());
    } else {
      el.scrollTop = 0;
    }
    this.onScroll();
  }

  /** How many sheets show under the card of this event: the more photos, the thicker the pile (0 to 3). */
  stackLayers(event: any): number {
    return STACK_FROM.filter(from => (event?.mediaCount || 0) >= from).length;
  }

  ionViewWillEnter() {
    this.loadGroups();
  }

  async ionViewDidEnter() {
    this.scrollEl = await this.contentEl?.nativeElement.getScrollElement();
    if (this.scrollEl && !this.scrollHandler) {
      this.scrollHandler = () => this.onScroll();
      this.scrollEl.addEventListener('scroll', this.scrollHandler, { passive: true });
    }
    this.measureViewport();
    this.startRotation();
  }

  private onScroll() {
    const top = this.scrollEl?.scrollTop ?? 0;
    const hidden = this.mode === 'past'
      ? top > this.nowY + DOT_RADIUS                                   // it went off the top
      : this.mode === 'future'
        && this.nowY - top > this.viewportHeight + DOT_RADIUS;          // it went off the bottom
    if (hidden !== this.todayHidden) {
      this.todayHidden = hidden;
      this.cdr.detectChanges();
    }
  }

  scrollToToday() {
    if (this.mode === 'past') this.contentEl?.nativeElement.scrollToTop(400);
    else this.contentEl?.nativeElement.scrollToBottom(400);
  }

  private readTopInset(): number {
    const probe = document.createElement('div');
    probe.style.cssText = 'position:absolute;visibility:hidden;padding-top:var(--ion-safe-area-top, env(safe-area-inset-top, 0px))';
    document.body.appendChild(probe);
    const px = probe.offsetHeight;
    probe.remove();
    return px;
  }

  @HostListener('window:resize')
  measureViewport() {
    const h = this.contentEl?.nativeElement.offsetHeight;
    const w = this.contentEl?.nativeElement.offsetWidth;
    const inset = this.readTopInset();
    if ((h && h !== this.viewportHeight) || (w && w !== this.viewportWidth) || inset !== this.topInset) {
      this.topInset = inset;
      this.viewportHeight = h || this.viewportHeight;
      this.viewportWidth = w || this.viewportWidth;
      this.relayout();
    }
  }

  /**
   * Lays the timeline out again (new events, a new screen size). In the future mode the dot keeps its place on the screen,
   * or stays at the bottom if it was there; in the past mode the scroll does not need to change.
   */
  private relayout() {
    const el = this.scrollEl;
    const atEnd = !!el && el.scrollTop >= el.scrollHeight - el.clientHeight - 1;
    const dotOnScreen = el ? this.nowY - el.scrollTop : 0;
    this.computeLayout();
    this.cdr.detectChanges();
    if (el && this.mode === 'free') el.scrollTop = 0;
    if (el && this.mode === 'future') {
      el.scrollTop = atEnd ? el.scrollHeight - el.clientHeight : this.nowY - dotOnScreen;
    }
  }

  // ---------- Past / future ----------

  /**
   * Changes the mode. {@code from}: where the dot is on the screen right now (when it was being dragged); it slides from
   * there to its new place. In the free mode that place is {@code from} itself.
   */
  private switchMode(target: Mode, from?: number) {
    const el = this.scrollEl;
    if (target === 'free' && from !== undefined) this.freeY = from;
    if (!el) {
      this.mode = target;
      this.computeLayout();
      return;
    }
    const before = from ?? this.nowY - el.scrollTop;
    this.mode = target;
    this.minDepth = 0;
    this.snapTarget = null;
    this.todayHidden = false;
    this.computeLayout();
    this.cdr.detectChanges();
    el.scrollTop = target === 'future' ? el.scrollHeight - el.clientHeight : 0;
    const after = this.nowY - el.scrollTop;
    const limit = 1.5 * this.viewportHeight;   // the part drawn beyond the visible box
    this.animateTrack(this.clamp(before - after, -limit, limit));
    this.onScroll();
  }

  /** The card belongs to the side that is not being shown: it only appears while the timeline is pulled or moving. */
  isOtherSide(c: Card): boolean {
    if (this.mode === 'free') return false;
    return this.mode === 'past' ? c.future : !c.future && !c.today;
  }

  /** Moves the timeline by {@code offset} px (no animation): used while it is being pulled. */
  private setTrackOffset(offset: number) {
    const el = this.trackEl?.nativeElement;
    if (!el) return;
    el.style.transition = 'none';
    el.style.transform = offset ? `translate3d(0, ${offset}px, 0)` : '';
    el.classList.toggle('moving', !!offset);
  }

  /** Starts the timeline {@code from} px away and slides it back to its place. */
  private animateTrack(from: number) {
    const el = this.trackEl?.nativeElement;
    // Less than a pixel is nothing to animate, and an animation would ignore the next touch while it lasts.
    if (Math.abs(from) < 1) from = 0;
    this.setTrackOffset(from);
    if (!el || !from) return;
    void el.offsetHeight;   // the start position must be applied before the transition begins
    this.animating = true;
    el.style.transition = `transform ${MODE_ANIM_MS}ms cubic-bezier(0.2, 0.8, 0.2, 1)`;
    el.style.transform = 'translate3d(0, 0, 0)';
    clearTimeout(this.animTimer);
    this.animTimer = setTimeout(() => {
      this.animating = false;
      this.setTrackOffset(0);
    }, MODE_ANIM_MS + 30);
  }

  /** The highest and lowest the dot can be on the screen: its two anchors. */
  private dotLimits() {
    const top = this.topOffset;
    return { top, bottom: Math.max(top, this.viewportHeight - this.bottomOffset()) };
  }

  /** The anchor a dot left at {@code y} has reached, or null if it is anywhere short of it (it stays right there). */
  private anchorAt(y: number): 'past' | 'future' | null {
    const { top, bottom } = this.dotLimits();
    if (y <= top + ANCHOR_TOLERANCE) return 'past';
    if (y >= bottom - ANCHOR_TOLERANCE) return 'future';
    return null;
  }

  loadGroups() {
    this.groupsState.refresh(() => this.showSelectedGroup());
  }

  // Loads what belongs to the selected group (the choice itself lives in SelectedGroupService).
  private showSelectedGroup() {
    const group = this.selectedGroup;
    if (!group) {
      this.shownGroupId = null;
      this.events = [];
      this.mode = 'past';
      this.computeLayout();
      return;
    }
    if (group.id !== this.shownGroupId) {
      this.glide?.finish();
      // Another group: back to the default view.
      this.userZoomed = false;
      this.mode = 'past';
      this.minDepth = 0;
      if (this.scrollEl) this.scrollEl.scrollTop = 0;
    }
    this.shownGroupId = group.id;
    this.loadTimeline();
    this.loadMembers();
  }

  loadTimeline(then?: () => void) {
    if (!this.selectedGroup) return;
    this.eventService.getTimeline(this.selectedGroup.id).subscribe({
      next: (events) => {
        this.events = events;
        this.relayout();
        then?.();
      }
    });
  }

  // ---------- Layout ----------

  private cardHeightFor(pxPerDay: number): number {
    return Math.max(MIN_CARD_HEIGHT, Math.floor(pxPerDay - LANE_GAP));
  }

  // The dot's top anchor leaves room for the tallest card, whose height depends on the zoom range, which in turn depends on
  // where the anchor is. Solving usable = height - (18 + (usable / MAX_ZOOM_DAYS - LANE_GAP) / 2) - padding gives:
  private updateAnchors() {
    const usable = (this.viewportHeight - this.topInset - 18 + LANE_GAP / 2 - BOTTOM_PADDING) / (1 + 1 / (2 * MAX_ZOOM_DAYS));
    this.tallestCard = this.cardHeightFor(usable / MAX_ZOOM_DAYS);
    this.topOffset = this.topInset + 18 + this.tallestCard / 2;
  }

  /** Room below the dot in the future mode: half a card, so that today's is seen whole. */
  private bottomOffset(): number {
    return this.tallestCard / 2 + 6;
  }

  private computeLayout() {
    this.updateAnchors();
    const today = this.todayUtc();
    // Days before today: positive in the past, 0 today, negative for the plans.
    const all = this.events.map(e => ({ event: e, days: Math.round((today - Date.parse(e.eventDate)) / DAY_MS) }));
    const eventDays = new Set(all.map(i => i.days));
    const past = all.filter(i => i.days >= 0).sort((a, b) => a.days - b.days);     // today first, then older
    const future = all.filter(i => i.days < 0).sort((a, b) => b.days - a.days);    // tomorrow first, then further
    this.hasPast = past.length > 0;
    this.hasFuture = future.length > 0;

    const oldestDays = past.length ? past[past.length - 1].days : 0;
    const furthestDays = future.length ? -future[future.length - 1].days : 0;
    const { min, max } = this.zoomRange();
    // Until the user pinches, exactly one month (counted back from today) fits between today's dot and the bottom of the screen.
    this.pxPerDay = this.clamp(this.userZoomed ? this.pxPerDay : this.oneMonthPxPerDay(today), min, max);
    const zoomFraction = (this.pxPerDay - min) / (max - min);
    this.zoomBarPct = ZOOM_BAR_MIN_PCT + zoomFraction * (100 - ZOOM_BAR_MIN_PCT);
    this.cardHeight = this.cardHeightFor(this.pxPerDay);

    const v = this.viewportHeight;
    if (this.mode === 'free') {
      const { top, bottom } = this.dotLimits();
      this.freeY = this.clamp(this.freeY, top, bottom);
      this.nowY = this.freeY;
    } else {
      this.nowY = this.mode === 'past'
        ? this.topOffset
        : Math.max(v - this.bottomOffset(), this.topOffset + furthestDays * this.pxPerDay);
    }
    const yFor = (days: number) => this.nowY + days * this.pxPerDay;
    this.noPlansY = this.nowY - this.topOffset - 8;
    const withY =(items: { event: any; days: number }[]) => items.map(i => ({ ...i, y: yFor(i.days) }));

    this.buildCards(withY(past), withY(future));

    if (this.mode === 'past') {
      const deepestCard = Math.max(0, ...this.cards.filter(c => !c.future).map(c => c.y + this.cardHeight / 2));
      this.timelineHeight = Math.max(v, this.minDepth, yFor(oldestDays) + BOTTOM_PADDING, deepestCard + BOTTOM_PADDING / 2);
    } else if (this.mode === 'future') {
      this.timelineHeight = this.nowY + this.bottomOffset();
    } else {
      this.timelineHeight = v;   // nothing to scroll: the finger moves the dot itself
    }

    // The other side is drawn beyond the visible box too (the box clips it): it shows while it is pulled into view
    // and while the mode changes.
    const yMin = this.mode === 'future' ? 0 : -1.5 * v;
    const yMax = this.mode === 'past' ? this.timelineHeight : this.timelineHeight + 1.5 * v;
    this.futureLine = { top: yMin, height: Math.max(0, this.nowY - yMin) };
    this.pastLine = { top: this.nowY, height: Math.max(0, yMax - this.nowY) };

    const daysDown = (yMax - this.nowY) / this.pxPerDay;
    const daysUp = (this.nowY - yMin) / this.pxPerDay;
    this.ticks = [];
    // The weekly dashes only show when the days have no mark of their own (zoomed out a lot).
    if (this.pxPerDay < DAY_MARKS_MIN_PX) {
      for (let d = TICK_DAYS; d <= daysDown; d += TICK_DAYS) this.ticks.push(yFor(d));
      for (let d = TICK_DAYS; d <= daysUp; d += TICK_DAYS) this.ticks.push(yFor(-d));
    }
    this.dayMarks = [];
    if (this.pxPerDay >= DAY_MARKS_MIN_PX) {
      const numbers = this.pxPerDay >= DAY_NUMBERS_MIN_PX;
      for (let d = -Math.floor(daysUp); d <= daysDown; d++) {
        if (d === 0) continue;   // today is the dot itself
        this.dayMarks.push({
          y: yFor(d),
          label: numbers ? new Date(today - d * DAY_MS).getUTCDate() : null,
          event: eventDays.has(d),
          future: d < 0,
        });
      }
    }
    this.dayDots = [];
    if (this.pxPerDay >= DAY_DOTS_MIN_PX) {
      for (let d = -Math.floor(daysUp); d <= daysDown; d++) this.dayDots.push({ days: d, y: yFor(d) });
    }
    this.yearMarks = this.computeYearMarks(today, daysUp, daysDown, yFor);
    this.monthBands = this.computeMonthBands(today, yMin, yMax, yFor);
  }

  // One band per month, from the month drawn at the top of the range back in time: each goes from the first day of the
  // next month (top) to its own first day (bottom). Which ones are shaded depends on the calendar month, so a month keeps
  // its shade as days pass.
  private computeMonthBands(today: number, yMin: number, yMax: number, yFor: (d: number) => number) {
    const bands: { y: number; h: number; shaded: boolean; name: string | null }[] = [];
    const thisYear = new Date(today).getUTCFullYear();
    const top = new Date(today - ((yMin - this.nowY) / this.pxPerDay) * DAY_MS);
    let year = top.getUTCFullYear();
    let month = top.getUTCMonth();
    for (let i = 0; i < 1200; i++) {
      const bottom = yFor((today - Date.UTC(year, month, 1)) / DAY_MS);
      const upper = yFor((today - Date.UTC(year, month + 1, 1)) / DAY_MS);
      const y = Math.max(yMin, upper);
      const end = Math.min(yMax, bottom);
      if (end > y) {
        // The year is only written when it is not this one.
        const name = bottom > yMax ? null : this.monthNames[month] + (year === thisYear ? '' : ` ${year}`);
        bands.push({ y, h: end - y, shaded: (year * 12 + month) % 2 === 1, name });
      }
      if (bottom >= yMax) break;
      if (--month < 0) { month = 11; year--; }
    }
    return bands;
  }

  // Each event takes the first free side (alternating); every card sits at the real height of its date, so each marker
  // has its own straight line. The past is placed going down from today, and then the plans going up from today: each side
  // starts from its card nearest to today, so a plan for tomorrow does not land on top of today's event.
  private buildCards(past: Item[], future: Item[]) {
    const cards: Card[] = [];
    const lastOnSide = new Map<Side, Card>();

    // dir 1: each event is lower than the one before (the past); -1: higher (the future).
    const place = (input: Item[], dir: 1 | -1) => input.forEach((item, i) => {
      const preferred: Side = i % 2 === 0 ? 'right' : 'left';
      const other: Side = preferred === 'right' ? 'left' : 'right';
      const candidates: Side[] = [preferred, other];

      let target = candidates.find(side => {
        const last = lastOnSide.get(side);
        return !last || (item.y - last.y) * dir >= this.cardHeight + LANE_GAP;
      });

      if (!target) {
        // Both sides are taken: use the one whose last card is furthest away, and fewest events.
        let bestScore = -Infinity;
        candidates.forEach(side => {
          const last = lastOnSide.get(side)!;
          const score = (item.y - last.y) * dir * 1000 - last.members.length;
          if (score > bestScore) {
            bestScore = score;
            target = side;
          }
        });
      }

      const side = target!;
      const last = lastOnSide.get(side);
      if (last && Math.abs(item.y - last.y) < 0.5) {
        last.members.push(item.event);   // same day with no free side: share the card
        return;
      }
      const card: Card = {
        y: item.y, side, members: [item.event],
        cluster: null as unknown as Cluster, shown: 0, front: true, z: 1, future: dir < 0, today: item.days === 0
      };
      cards.push(card);
      lastOnSide.set(side, card);
    });

    place(past, 1);
    lastOnSide.clear();
    cards.forEach(c => {
      const nearest = lastOnSide.get(c.side);
      if (!nearest || c.y < nearest.y) lastOnSide.set(c.side, c);
    });
    place(future, -1);

    const clusters: Cluster[] = [];
    (['right', 'left'] as const).forEach(side => {
      let cluster: Cluster | null = null;
      cards.filter(c => c.side === side).sort((a, b) => a.y - b.y).forEach(card => {
        const previous: Card | undefined = cluster?.cards[cluster.cards.length - 1];
        if (!cluster || !previous || card.y - previous.y >= this.cardHeight) {
          cluster = { cards: [], sequence: [], offset: side === 'left' ? 1 : 0 };
          clusters.push(cluster);
        }
        cluster.cards.push(card);
        card.cluster = cluster;
        card.members.forEach((_, member) => cluster!.sequence.push({ card, member }));
      });
    });

    this.cards = cards;
    this.clusters = clusters;
    this.updateRotation();
  }

  // Decides, for every cluster, which event is in front and which one each shared card displays.
  private updateRotation() {
    const pinned = Date.now() < this.pinnedUntil ? this.pinnedEventId : null;

    this.clusters.forEach(cluster => {
      const length = cluster.sequence.length;
      let step = (this.rotation + cluster.offset) % length;
      if (pinned !== null) {
        const index = cluster.sequence.findIndex(s => s.card.members[s.member].id === pinned);
        if (index >= 0) step = index;
      }

      const front = cluster.sequence[step];
      const frontIndex = cluster.cards.indexOf(front.card);

      cluster.cards.forEach((card, i) => {
        card.front = card === front.card;
        if (card.front) {
          card.shown = front.member;
        } else {
          // Cards behind keep showing the event they displayed the last time they were in front.
          for (let back = 0; back < length; back++) {
            const past = cluster.sequence[(step - back + length) % length];
            if (past.card === card) {
              card.shown = past.member;
              break;
            }
          }
        }
        card.z = 1 + cluster.cards.length - Math.abs(i - frontIndex);
      });
    });
  }

  onCardTap(card: Card) {
    if (card.front) {
      this.openEvent(card.members[card.shown]);
      return;
    }
    this.pinnedEventId = card.members[card.shown].id;
    this.pinnedUntil = Date.now() + PIN_MS;
    this.updateRotation();
    this.cdr.detectChanges();
  }

  private startRotation() {
    if (this.rotateTimer) return;
    this.rotateTimer = setInterval(() => {
      if (!this.clusters.some(c => c.sequence.length > 1)) return;
      if (Date.now() >= this.pinnedUntil) this.rotation++;
      this.updateRotation();
      this.cdr.detectChanges();
    }, ROTATE_MS);
  }

  private stopRotation() {
    clearInterval(this.rotateTimer);
    this.rotateTimer = undefined;
  }

  ionViewWillLeave() {
    this.glide?.finish();
    this.filterStep = null;
    this.cancelLongPress();
    this.stopRotation();
  }

  ngOnDestroy() {
    this.captureSub?.unsubscribe();
    this.stopRotation();
    clearTimeout(this.noticeTimer);
    clearTimeout(this.animTimer);
    clearTimeout(this.pressTimer);
    this.newPhotos.forEach(p => URL.revokeObjectURL(p.preview));
    if (this.scrollEl && this.scrollHandler) this.scrollEl.removeEventListener('scroll', this.scrollHandler);
  }

  /**
   * The zoom at which the same day of the previous month (or the last day of it, when that month is shorter: 31 March goes
   * back to 28 February) falls exactly at the bottom edge of the screen, with today's dot at the top.
   */
  private oneMonthPxPerDay(today: number): number {
    const back = new Date(today);
    const day = back.getUTCDate();
    back.setUTCDate(1);
    back.setUTCMonth(back.getUTCMonth() - 1);
    const lastDay = new Date(Date.UTC(back.getUTCFullYear(), back.getUTCMonth() + 1, 0)).getUTCDate();
    back.setUTCDate(Math.min(day, lastDay));
    const days = (today - back.getTime()) / DAY_MS;
    return (this.viewportHeight - this.topOffset) / days;
  }

  private zoomRange() {
    const usable = Math.max(100, this.viewportHeight - this.topOffset - BOTTOM_PADDING);
    return { min: usable / MIN_ZOOM_DAYS, max: usable / MAX_ZOOM_DAYS };
  }

  // A dashed line on each 1 January, labelled with the year that is below it (the older one).
  private computeYearMarks(today: number, daysUp: number, daysDown: number, yFor: (d: number) => number) {
    const marks: { year: number; y: number }[] = [];
    const current = new Date(today).getUTCFullYear();
    for (let year = current; ; year--) {            // this 1 January and older ones, below "today"
      const days = (today - Date.UTC(year, 0, 1)) / DAY_MS;
      if (days > daysDown) break;
      if (days > 0) marks.push({ year: year - 1, y: yFor(days) });
    }
    for (let year = current + 1; ; year++) {        // the coming ones, above "today"
      const days = (today - Date.UTC(year, 0, 1)) / DAY_MS;
      if (-days > daysUp) break;
      marks.push({ year: year - 1, y: yFor(days) });
    }
    return marks;
  }

  // ---------- Touch: one finger drags the dot, two fingers zoom ----------

  /** Holding a day on the line (only while the day dots show) opens the new-event form on that date. */
  private startLongPress(ev: TouchEvent) {
    this.cancelLongPress();
    this.longPressed = false;
    if (ev.touches.length !== 1 || this.animating || !this.dayDots.length) return;
    if ((ev.target as HTMLElement).closest('.tl-card')) return;
    const touch = ev.touches[0];
    const box = (ev.currentTarget as HTMLElement).getBoundingClientRect();
    if (Math.abs(touch.clientX - box.left - box.width / 2) > LINE_REACH) return;
    const days = Math.round((touch.clientY - box.top - this.nowY) / this.pxPerDay);
    this.pressStart = { x: touch.clientX, y: touch.clientY };
    this.pressedDay = { days, y: this.nowY + days * this.pxPerDay };
    this.pressTimer = setTimeout(() => this.createOnDay(days), LONG_PRESS_MS);
    this.cdr.detectChanges();
  }

  private cancelLongPress() {
    clearTimeout(this.pressTimer);
    if (!this.pressedDay) return;
    this.pressedDay = null;
    this.cdr.detectChanges();
  }

  private createOnDay(days: number) {
    this.longPressed = true;
    this.pressedDay = null;
    this.pull = null;
    this.setTrackOffset(0);
    Haptics.impact({ style: ImpactStyle.Medium }).catch(() => { });
    this.openCreateEvent(new Date(this.todayUtc() - days * DAY_MS).toISOString().slice(0, 10));
  }

  onTouchStart(ev: TouchEvent) {
    // A finger on a moving timeline stops it; holding it there must not create an event.
    const stopped = !!this.glide;
    this.glide?.finish();
    this.samples = [];
    if (!stopped) this.startLongPress(ev);
    if (ev.touches.length === 1 && !this.animating) {
      this.pull = { lastY: ev.touches[0].clientY, base: 0, offset: 0, active: false, loose: false, startY: 0 };
      return;
    }
    this.endPull(false);   // a second finger: no pulling while zooming
    if (ev.touches.length !== 2 || !this.scrollEl) return;
    const midY = this.midClientY(ev) - this.scrollEl.getBoundingClientRect().top;
    // If "today" is on screen the zoom stays anchored to it, so the present never slides away.
    const todayY = this.nowY - this.scrollEl.scrollTop;
    const todayVisible = todayY > 0 && todayY < this.viewportHeight;
    this.pinch = {
      startDistance: this.touchDistance(ev),
      startPxPerDay: this.pxPerDay,
      anchorDays: todayVisible ? 0 : (this.scrollEl.scrollTop + midY - this.nowY) / this.pxPerDay,
      anchorScreenY: todayVisible ? todayY : midY,
    };
  }

  onTouchMove(ev: TouchEvent) {
    if (this.longPressed) {
      if (ev.cancelable) ev.preventDefault();
      return;
    }
    if (this.pressedDay && (ev.touches.length !== 1
        || Math.hypot(ev.touches[0].clientX - this.pressStart.x, ev.touches[0].clientY - this.pressStart.y) > LONG_PRESS_SLOP)) {
      this.cancelLongPress();
    }
    if (this.pull && ev.touches.length === 1) {
      this.samples.push({ t: ev.timeStamp, y: ev.touches[0].clientY });
      this.samples = this.samples.filter(p => ev.timeStamp - p.t <= SPEED_WINDOW_MS);
      this.movePull(ev);
      return;
    }
    if (!this.pinch || ev.touches.length !== 2 || !this.scrollEl) return;
    ev.preventDefault();
    const scale = this.touchDistance(ev) / this.pinch.startDistance;
    this.userZoomed = true;
    this.pxPerDay = this.pinch.startPxPerDay * scale;
    this.computeLayout();
    this.cdr.detectChanges();
    this.scrollEl.scrollTop = this.nowY + this.pinch.anchorDays * this.pxPerDay - this.pinch.anchorScreenY;
  }

  onTouchEnd(ev: TouchEvent) {
    this.cancelLongPress();
    // The finger lifting after a long press must not click what has just opened under it.
    if (this.longPressed && ev.cancelable) ev.preventDefault();
    if (ev.touches.length < 2) this.pinch = null;
    if (ev.touches.length === 0) this.endPull(true, this.releaseSpeed(ev.timeStamp));
  }

  /**
   * Dragging the dot. Anchored (past or future): only at the edge where the dot is, moving the finger towards the other
   * side does not scroll; the timeline follows with resistance until the dot comes loose, and from then on 1:1. Free:
   * the timeline simply follows the finger.
   */
  private movePull(ev: TouchEvent) {
    const pull = this.pull!;
    const el = this.scrollEl;
    const y = ev.touches[0].clientY;
    if (!el) return;
    const free = this.mode === 'free';
    const dir = this.mode === 'future' ? -1 : 1;   // anchored: the way the finger takes the dot off its anchor
    if (!pull.active) {
      if (free) {
        if (Math.abs(y - pull.lastY) < FREE_SLOP) return;
        pull.loose = true;
        pull.base = y;
      } else {
        const atEdge = this.mode === 'past'
          ? el.scrollTop <= 0
          : el.scrollTop >= el.scrollHeight - el.clientHeight - 1;
        if (!atEdge || (y - pull.lastY) * dir <= 0) {
          pull.lastY = y;
          return;
        }
        pull.base = pull.lastY;
      }
      pull.active = true;
      pull.startY = this.nowY - el.scrollTop;
    }
    pull.lastY = y;
    const distance = (y - pull.base) * dir;
    if (!pull.loose && distance <= 0) {
      // Back past the starting point before coming loose: the normal scroll takes over again.
      pull.active = false;
      pull.offset = 0;
      this.setTrackOffset(0);
      return;
    }
    if (ev.cancelable) ev.preventDefault();

    let move: number;   // how far the dot goes from where it started, in screen px (down is positive)
    if (free) {
      move = y - pull.base;
    } else {
      if (distance > PULL_RELEASE) pull.loose = true;
      // The same value on both sides of the release, so the dot does not jump when it comes loose.
      const followed = pull.loose
        ? Math.max(0, distance - PULL_RELEASE * (1 - PULL_RESISTANCE))
        : distance * PULL_RESISTANCE;
      move = followed * dir;
    }
    const { top, bottom } = this.dotLimits();
    pull.offset = this.clamp(pull.startY + move, top, bottom) - pull.startY;
    this.setTrackOffset(pull.offset);
    const target = pull.loose ? this.anchorAt(pull.startY + pull.offset) : null;
    this.setSnapTarget(target === this.mode ? null : target);
  }

  /** Speed of the finger as it let go, in px per ms (down is positive); 0 if it had stopped before. */
  private releaseSpeed(now: number): number {
    const recent = this.samples.filter(p => now - p.t <= SPEED_WINDOW_MS);
    if (recent.length < 2) return 0;
    const first = recent[0];
    const last = recent[recent.length - 1];
    return last.t > first.t ? (last.y - first.y) / (last.t - first.t) : 0;
  }

  /** The finger let go ({@code release}) or a second finger came: leave the dot, snap it to an anchor, or put it back. */
  private endPull(release: boolean, speed = 0) {
    const pull = this.pull;
    this.pull = null;
    if (!pull?.active) return;
    this.setSnapTarget(null);
    if (!release || !pull.loose) {
      this.animateTrack(pull.offset);
      return;
    }
    const { top, bottom } = this.dotLimits();
    const from = pull.offset;
    const to = this.clamp(pull.startY + from + speed * GLIDE_TAU_MS, top, bottom) - pull.startY;
    if (Math.abs(speed) < GLIDE_MIN_SPEED || to === from) this.dropDot(pull.startY, from);
    else this.startGlide(pull.startY, from, to);
  }

  /** Slides the timeline from {@code from} to {@code to} px, slowing down, and then drops the dot there. */
  private startGlide(startY: number, from: number, to: number) {
    let offset = from;
    let began: number | null = null;
    const finish = () => {
      cancelAnimationFrame(this.glide!.frame);
      this.glide = null;
      this.setSnapTarget(null);
      this.dropDot(startY, offset);
    };
    const step = (now: number) => {
      began ??= now;
      offset = to - (to - from) * Math.exp(-(now - began) / GLIDE_TAU_MS);
      if (Math.abs(to - offset) < 0.5) {
        offset = to;
        finish();
        return;
      }
      this.setTrackOffset(offset);
      const target = this.anchorAt(startY + offset);
      this.setSnapTarget(target === this.mode ? null : target);
      this.glide!.frame = requestAnimationFrame(step);
    };
    this.glide = { frame: requestAnimationFrame(step), finish };
  }

  /** Leaves the dot {@code offset} px away from where the drag started: free there, or snapped to the anchor nearby. */
  private dropDot(startY: number, offset: number) {
    const y = startY + offset;
    const target = this.anchorAt(y) ?? 'free';
    if (target === this.mode && target !== 'free') this.animateTrack(offset);
    else this.switchMode(target, y);
  }

  private setSnapTarget(target: 'past' | 'future' | null) {
    if (target === this.snapTarget) return;
    this.snapTarget = target;
    this.cdr.detectChanges();
  }

  private touchDistance(ev: TouchEvent): number {
    const [a, b] = [ev.touches[0], ev.touches[1]];
    return Math.hypot(a.clientX - b.clientX, a.clientY - b.clientY);
  }

  private midClientY(ev: TouchEvent): number {
    return (ev.touches[0].clientY + ev.touches[1].clientY) / 2;
  }

  private clamp(v: number, min: number, max: number) {
    return Math.min(max, Math.max(min, v));
  }

  private todayUtc(): number {
    const now = new Date();
    return Date.UTC(now.getFullYear(), now.getMonth(), now.getDate());
  }

  // ---------- Events ----------

  loadMembers() {
    if (!this.selectedGroup) return;
    this.groupService.getMembers(this.selectedGroup.id).subscribe({
      next: (members) => { this.members = members; }
    });
    const groupId = this.selectedGroup.id;
    if (!FEATURES.adoptees) return;
    this.groupService.getAdoptees(groupId).subscribe({
      next: (adoptees) => { if (this.selectedGroup?.id === groupId) this.adoptees = adoptees; },
      error: () => { this.adoptees = []; }
    });
  }

  toggleAdoptee(adopteeId: number) {
    const idx = this.newEvent.adopteeIds.indexOf(adopteeId);
    if (idx > -1) this.newEvent.adopteeIds.splice(idx, 1);
    else this.newEvent.adopteeIds.push(adopteeId);
  }

  isAdopteeSelected(adopteeId: number): boolean {
    return this.newEvent.adopteeIds.includes(adopteeId);
  }

  toggleMember(memberId: number) {
    const idx = this.newEvent.participantIds.indexOf(memberId);
    if (idx > -1) {
      this.newEvent.participantIds.splice(idx, 1);
    } else {
      this.newEvent.participantIds.push(memberId);
    }
  }

  isMemberSelected(memberId: number): boolean {
    return this.newEvent.participantIds.includes(memberId);
  }

  // Each photo is shrunk as soon as it is chosen, so the form only ever holds small pictures.
  async onNewPhotos(ev: Event) {
    const input = ev.target as HTMLInputElement;
    const files = Array.from(input.files ?? []);
    input.value = '';   // lets the same picture be chosen again later
    await this.addPhotos(files);
  }

  private async addPhotos(files: File[]) {
    const room = Math.max(0, MAX_PHOTOS_PER_EVENT - this.newPhotos.length);
    this.createError = files.length > room ? t('create.photoLimit', { max: MAX_PHOTOS_PER_EVENT }) : '';

    this.preparing = true;
    this.cdr.detectChanges();
    for (const file of files.slice(0, room)) {
      try {
        const { upload, preview } = await prepareImage(file);
        this.newPhotos.push({ upload, preview: URL.createObjectURL(preview) });
      } catch (e: any) {
        this.createError = e?.message || t('errors.photoPrepare');
      }
      this.cdr.detectChanges();
    }
    this.preparing = false;
    this.cdr.detectChanges();
  }

  removeNewPhoto(index: number) {
    URL.revokeObjectURL(this.newPhotos[index].preview);
    this.newPhotos.splice(index, 1);
    this.createError = '';
  }

  onSongPicked(song: any) {
    this.newEventSong = song;
    this.newEvent.musicTrackId = song ? song.trackId : null;
  }

  openCreateEvent(date = todayIso()) {
    this.filterStep = null;
    this.newEvent.eventDate = date;
    this.showCreateEvent = true;
    this.cdr.detectChanges();
  }

  closeCreateEvent() {
    if (this.creating) return;
    this.newPhotos.forEach(p => URL.revokeObjectURL(p.preview));
    this.newPhotos = [];
    this.createError = '';
    this.showCreateEvent = false;
  }

  /**
   * The date chosen in the form is after today: it is a plan. Its members mark themselves from the event (whoever creates
   * it is in already), and it has no adoptees (a plan may not happen, so it gives no masterclass points).
   */
  get newEventIsFuture(): boolean {
    const date = this.newEvent.eventDate;
    if (!date) return false;
    const now = new Date();
    const pad = (n: number) => String(n).padStart(2, '0');
    return date > `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
  }

  createEvent() {
    if (this.creating || this.preparing || !this.newEvent.title || !this.newEvent.eventDate) return;
    this.creating = true;
    this.createError = '';
    this.cdr.detectChanges();

    const photos = this.newPhotos.map(p => p.upload);
    const request = this.newEventIsFuture
      ? { ...this.newEvent, participantIds: [], adopteeIds: [], musicTrackId: null }
      : this.newEvent;
    this.eventService.createEvent(this.selectedGroup.id, request).subscribe({
      next: (created) => {
        const plan = !!created?.future;
        if (photos.length === 0) {
          this.finishCreate('', plan);
          return;
        }
        this.eventService.uploadMedia(created.id, photos).subscribe({
          next: () => this.finishCreate('', plan),
          error: (err) => {
            this.finishCreate(
              t('create.photosFailed', { reason: apiErrorMessage(err, t('create.unknownError')) }),
              plan);
          }
        });
      },
      error: (err) => {
        this.createError = apiErrorMessage(err, t('create.failed'));
        this.creating = false;
      }
    });
  }

  /** {@code plan}: the new event is in the future, so the timeline goes to the future mode to show it. */
  private finishCreate(notice = '', plan = false) {
    this.creating = false;
    this.closeCreateEvent();
    this.newEvent = { title: '', description: '', eventDate: todayIso(), participantIds: [], adopteeIds: [], musicTrackId: null };
    this.newEventSong = null;
    this.loadTimeline(plan ? () => { if (this.mode === 'past') this.switchMode('future'); } : undefined);
    if (notice) this.showNotice(notice);
  }

  private showNotice(text: string, ms = 8000) {
    this.notice = text;
    clearTimeout(this.noticeTimer);
    this.noticeTimer = setTimeout(() => {
      this.notice = '';
      this.cdr.detectChanges();
    }, ms);
    this.cdr.detectChanges();
  }

  openEvent(event: any) {
    this.router.navigate(['/tabs/event', event.id]);
  }

  shortDate(dateStr: string): string {
    const sameYear = new Date(dateStr).getUTCFullYear() === new Date().getFullYear();
    return formatDate(dateStr, { day: 'numeric', month: 'short', timeZone: 'UTC', ...(sameYear ? {} : { year: 'numeric' }) });
  }
}
