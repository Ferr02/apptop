import { ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, HostListener, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { Router } from '@angular/router';
import { ViewModeService } from '../services/view-mode.service';
import { GroupService } from '../services/group.service';
import { SelectedGroupService } from '../services/selected-group.service';
import { EventService } from '../services/event.service';
import { MAX_PHOTOS_PER_EVENT, prepareImage } from '../utils/image';
import { apiErrorMessage } from '../utils/errors';

type Side = 'left' | 'right';
type Lane = 0 | 1;   // 0 = next to the line, 1 = further out

// Every side has two lanes, so up to four events fit side by side without touching. A card is always
// level with its marker. Only when all four lanes are taken do events share space: events of the
// same day share a card and take turns showing, and cards of different days that overlap take turns
// being on top.
interface Card {
  y: number;
  side: Side;
  lane: Lane;
  members: any[];
  cluster: Cluster;
  shown: number;       // member currently displayed
  front: boolean;      // on top of its cluster (its marker is the normal size; the ones behind are smaller)
  z: number;
}

// Cards of the same side that overlap each other.
interface Cluster {
  cards: Card[];
  sequence: { card: Card; member: number }[];  // every event of the cluster, in date order
  offset: number;                              // so that both sides do not flip at the very same moment
}

interface PinchState {
  startDistance: number;
  startPxPerDay: number;
  anchorDays: number;
  anchorScreenY: number;
}

const DAY_MS = 86_400_000;
// The card width depends on the screen (see --card-w in the scss); the height is a fixed share of it.
const DEFAULT_CARD_HEIGHT = 72;
const CARD_HEIGHT_RATIO = 0.82;   // height / width, same as aspect-ratio in the scss
// These three give the BASE card width, from which the card height comes (it must match --card-w in the scss). The cards
// themselves have no margins: the inner one is LANE_GAP_X wider and the outer one EDGE wider, filling those spaces.
const CONNECTOR = 16;          // same as $connector in the scss
const LANE_GAP_X = 6;          // same as $lane-gap in the scss
const EDGE = 8;                // same as $edge in the scss
const LANE_GAP = 4;            // min vertical gap between two cards in the same lane
const ROTATE_MS = 3000;        // how often the next event of a group comes to the front
const PIN_MS = 6000;           // how long a card the user tapped stays in front
const ZOOM_BAR_Y = 0;
const BOTTOM_PADDING = 70;
const MAX_ZOOM_DAYS = 7;       // fully zoomed in: today → bottom of the screen = one week
const MIN_ZOOM_DAYS = 91;      // fully zoomed out: three months on screen, scroll for older events
const TICK_DAYS = 7;
const ZOOM_BAR_MIN_PCT = 12;

@Component({
  selector: 'app-tab1',
  templateUrl: 'tab1.page.html',
  styleUrls: ['tab1.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class Tab1Page implements OnInit, OnDestroy {
  @ViewChild('contentEl', { read: ElementRef }) contentEl?: ElementRef<any>;

  // Centre of the "today" dot = day 0; leaves room above it for the zoom bar and a card centred on it.
  nowY = ZOOM_BAR_Y + 18 + DEFAULT_CARD_HEIGHT / 2;
  private cardHeight = DEFAULT_CARD_HEIGHT;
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
  yearMarks: { year: number; y: number }[] = [];
  /** One band per calendar month behind the timeline; every other month is a bit darker. */
  monthBands: { y: number; h: number; shaded: boolean }[] = [];
  timelineHeight = 600;

  private clusters: Cluster[] = [];
  private pinnedEventId: number | null = null;
  private pinnedUntil = 0;
  private viewportHeight = 600;
  private viewportWidth = 400;
  private pxPerDay = 0;
  private userZoomed = false;
  private pinch: PinchState | null = null;
  private scrollEl?: HTMLElement;
  private rotation = 0;
  private rotateTimer?: ReturnType<typeof setInterval>;
  private scrollHandler?: () => void;

  todayHidden = false;   // the "today" dot has scrolled out of view: show the shortcut back to it

  newEvent = {
    title: '', description: '', eventDate: '',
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
    public viewMode: ViewModeService
  ) {}

  ngOnInit() {}

  // ---------- Visualization mode: header and tab bar hidden until you go back ----------

  enterViewMode() {
    this.viewMode.active = true;
    this.viewMode.onExit = () => this.exitViewMode();
    this.cdr.detectChanges();
    setTimeout(() => this.measureViewport(), 50);
  }

  exitViewMode() {
    if (!this.viewMode.active) return;
    this.viewMode.active = false;
    this.cdr.detectChanges();
    setTimeout(() => this.measureViewport(), 50);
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
    const hidden = (this.scrollEl?.scrollTop ?? 0) > this.nowY + 9;   // dot radius
    if (hidden !== this.todayHidden) {
      this.todayHidden = hidden;
      this.cdr.detectChanges();
    }
  }

  scrollToToday() {
    this.contentEl?.nativeElement.scrollToTop(400);
  }

  @HostListener('window:resize')
  measureViewport() {
    const h = this.contentEl?.nativeElement.offsetHeight;
    const w = this.contentEl?.nativeElement.offsetWidth;
    if ((h && h !== this.viewportHeight) || (w && w !== this.viewportWidth)) {
      this.viewportHeight = h || this.viewportHeight;
      this.viewportWidth = w || this.viewportWidth;
      this.computeLayout();
      this.cdr.detectChanges();
    }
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
      this.computeLayout();
      return;
    }
    if (group.id !== this.shownGroupId) this.userZoomed = false;
    this.shownGroupId = group.id;
    this.loadTimeline();
    this.loadMembers();
  }

  loadTimeline() {
    if (!this.selectedGroup) return;
    this.eventService.getTimeline(this.selectedGroup.id).subscribe({
      next: (events) => {
        this.events = events;
        this.computeLayout();
      }
    });
  }

  // ---------- Layout ----------

  // Same formula as --card-w in the scss: two lanes fit between the line and the screen edge.
  private updateCardSize() {
    const width = (this.viewportWidth / 2 - CONNECTOR - LANE_GAP_X - EDGE) / 2;
    this.cardHeight = Math.max(30, Math.round(width * CARD_HEIGHT_RATIO));
    this.nowY = ZOOM_BAR_Y + 18 + this.cardHeight / 2;
  }

  private computeLayout() {
    this.updateCardSize();
    const today = this.todayUtc();
    const sorted = this.events
      .map(e => ({ event: e, days: Math.max(0, Math.round((today - Date.parse(e.eventDate)) / DAY_MS)) }))
      .sort((a, b) => a.days - b.days);

    const oldestDays = sorted.length ? sorted[sorted.length - 1].days : 0;
    const { min, max } = this.zoomRange();
    // Until the user pinches, the zoom sits in the middle of its range (not three months, not one week).
    // Until the user pinches, exactly one month (counted back from today) fits between today's dot and the bottom of the screen.
    this.pxPerDay = this.clamp(this.userZoomed ? this.pxPerDay : this.oneMonthPxPerDay(today), min, max);
    const zoomFraction = (this.pxPerDay - min) / (max - min);
    this.zoomBarPct = ZOOM_BAR_MIN_PCT + zoomFraction * (100 - ZOOM_BAR_MIN_PCT);
    const yFor = (days: number) => this.nowY + days * this.pxPerDay;

    this.buildCards(sorted.map(s => ({ event: s.event, days: s.days, y: yFor(s.days) })));

    const deepestCard = Math.max(0, ...this.cards.map(c => c.y + this.cardHeight / 2));
    this.timelineHeight = Math.max(
      this.viewportHeight,
      yFor(oldestDays) + BOTTOM_PADDING,
      deepestCard + BOTTOM_PADDING / 2
    );

    const bottomDays = (this.timelineHeight - this.nowY) / this.pxPerDay;
    this.ticks = [];
    for (let d = TICK_DAYS; d <= bottomDays; d += TICK_DAYS) this.ticks.push(yFor(d));
    this.yearMarks = this.computeYearMarks(today, bottomDays, yFor);
    this.monthBands = this.computeMonthBands(today, yFor);
  }

  // The current month starts at the very top; each older month goes from where the newer one ends to its own
  // first day. Which ones are shaded depends on the calendar month, so a month keeps its shade as days pass.
  private computeMonthBands(today: number, yFor: (d: number) => number) {
    const bands: { y: number; h: number; shaded: boolean }[] = [];
    const now = new Date(today);
    let year = now.getUTCFullYear();
    let month = now.getUTCMonth();
    let top = 0;
    for (let i = 0; i < 600 && top < this.timelineHeight; i++) {
      const start = Math.min(yFor((today - Date.UTC(year, month, 1)) / DAY_MS), this.timelineHeight);
      bands.push({ y: top, h: Math.max(0, start - top), shaded: (year * 12 + month) % 2 === 1 });
      top = start;
      if (--month < 0) { month = 11; year--; }
    }
    return bands;
  }

  // Events go newest first. Each one takes the first free lane (alternating sides, inner lane before
  // outer lane); every card sits at the real height of its date, so each marker has its own straight line.
  private buildCards(input: { event: any; days: number; y: number }[]) {
    const cards: Card[] = [];
    const lastInLane = new Map<string, Card>();
    const laneKey = (side: Side, lane: Lane) => `${side}:${lane}`;

    input.forEach((item, i) => {
      const preferred: Side = i % 2 === 0 ? 'right' : 'left';
      const other: Side = preferred === 'right' ? 'left' : 'right';
      const candidates: [Side, Lane][] = [[preferred, 0], [other, 0], [preferred, 1], [other, 1]];

      let target = candidates.find(([side, lane]) => {
        const last = lastInLane.get(laneKey(side, lane));
        return !last || item.y - last.y >= this.cardHeight + LANE_GAP;
      });

      if (!target) {
        // All four lanes are taken: use the one whose last card is furthest away, and fewest events.
        let bestScore = -Infinity;
        candidates.forEach(candidate => {
          const last = lastInLane.get(laneKey(...candidate))!;
          const score = (item.y - last.y) * 1000 - last.members.length;
          if (score > bestScore) {
            bestScore = score;
            target = candidate;
          }
        });
      }

      const [side, lane] = target!;
      const last = lastInLane.get(laneKey(side, lane));
      if (last && Math.abs(item.y - last.y) < 0.5) {
        last.members.push(item.event);   // same day in a crowded lane: share the card
        return;
      }
      const card: Card = {
        y: item.y, side, lane, members: [item.event],
        cluster: null as unknown as Cluster, shown: 0, front: true, z: 1
      };
      cards.push(card);
      lastInLane.set(laneKey(side, lane), card);
    });

    const clusters: Cluster[] = [];
    (['right', 'left'] as const).forEach(side => {
      ([0, 1] as const).forEach(lane => {
        let cluster: Cluster | null = null;
        cards.filter(c => c.side === side && c.lane === lane).sort((a, b) => a.y - b.y).forEach(card => {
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
    this.exitViewMode();
    this.stopRotation();
  }

  ngOnDestroy() {
    this.viewMode.active = false;
    this.stopRotation();
    clearTimeout(this.noticeTimer);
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
    return (this.viewportHeight - this.nowY) / days;
  }

  private zoomRange() {
    const usable = Math.max(100, this.viewportHeight - this.nowY - BOTTOM_PADDING);
    return { min: usable / MIN_ZOOM_DAYS, max: usable / MAX_ZOOM_DAYS };
  }

  private computeYearMarks(today: number, bottomDays: number, yFor: (d: number) => number) {
    const marks: { year: number; y: number }[] = [];
    for (let year = new Date(today).getUTCFullYear(); ; year--) {
      const days = (today - Date.UTC(year, 0, 1)) / DAY_MS;
      if (days > bottomDays) break;
      if (days > 0) marks.push({ year: year - 1, y: yFor(days) });
    }
    return marks;
  }

  // ---------- Pinch zoom ----------

  onTouchStart(ev: TouchEvent) {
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
    if (ev.touches.length < 2) this.pinch = null;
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

    const room = Math.max(0, MAX_PHOTOS_PER_EVENT - this.newPhotos.length);
    this.createError = files.length > room ? `Un event pot tindre com a màxim ${MAX_PHOTOS_PER_EVENT} fotos` : '';

    this.preparing = true;
    this.cdr.detectChanges();
    for (const file of files.slice(0, room)) {
      try {
        const { upload, preview } = await prepareImage(file);
        this.newPhotos.push({ upload, preview: URL.createObjectURL(preview) });
      } catch (e: any) {
        this.createError = e?.message || 'No s\'ha pogut preparar la foto';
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

  closeCreateEvent() {
    if (this.creating) return;
    this.newPhotos.forEach(p => URL.revokeObjectURL(p.preview));
    this.newPhotos = [];
    this.createError = '';
    this.showCreateEvent = false;
  }

  createEvent() {
    if (this.creating || this.preparing || !this.newEvent.title || !this.newEvent.eventDate) return;
    this.creating = true;
    this.createError = '';
    this.cdr.detectChanges();

    const photos = this.newPhotos.map(p => p.upload);
    this.eventService.createEvent(this.selectedGroup.id, this.newEvent).subscribe({
      next: (created) => {
        if (photos.length === 0) {
          this.finishCreate();
          return;
        }
        this.eventService.uploadMedia(created.id, photos).subscribe({
          next: () => this.finishCreate(),
          error: (err) => {
            this.finishCreate(
              `L'event s'ha creat, però no s'han pogut pujar les fotos: ${apiErrorMessage(err, 'error desconegut')}. Pots afegir-les des de l'event.`);
          }
        });
      },
      error: (err) => {
        this.createError = apiErrorMessage(err, 'No s\'ha pogut crear l\'event');
        this.creating = false;
      }
    });
  }

  private finishCreate(notice = '') {
    this.creating = false;
    this.closeCreateEvent();
    this.newEvent = { title: '', description: '', eventDate: '', participantIds: [], adopteeIds: [], musicTrackId: null };
    this.newEventSong = null;
    this.loadTimeline();
    if (notice) this.showNotice(notice);
  }

  private showNotice(text: string) {
    this.notice = text;
    clearTimeout(this.noticeTimer);
    this.noticeTimer = setTimeout(() => {
      this.notice = '';
      this.cdr.detectChanges();
    }, 8000);
    this.cdr.detectChanges();
  }

  openEvent(event: any) {
    this.router.navigate(['/tabs/event', event.id]);
  }

  shortDate(dateStr: string): string {
    const months = ['gen', 'febr', 'març', 'abr', 'maig', 'juny', 'jul', 'ag', 'set', 'oct', 'nov', 'des'];
    const d = new Date(dateStr);
    const year = d.getUTCFullYear();
    const base = `${d.getUTCDate()} ${months[d.getUTCMonth()]}`;
    return year === new Date().getFullYear() ? base : `${base} ${year}`;
  }
}
