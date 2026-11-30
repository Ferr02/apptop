import {
  AfterViewInit, ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, EventEmitter, Input,
  OnChanges, OnDestroy, Output, SimpleChanges, ViewChild
} from '@angular/core';
import { t } from '../i18n/i18n';
import { formatDate, monthNames } from '../i18n/dates';

const DAYS_BACK = 730;     // how far into the past the strip goes (two years)
const DAYS_AHEAD = 730;    // and into the future
const CELL_W = 44;         // px per day: must match $cell in the styles

interface Day {
  iso: string;
  num: number;
  month: string | null;   // short month name, only on the 1st of the month
  weekend: boolean;
  today: boolean;
  future: boolean;
}

/**
 * A horizontal timeline with every day marked, to choose a date by sliding it: the day under the centre marker is the
 * chosen one (it snaps to it), and a tap on any day brings it to the centre. It opens on {@code value}, or today.
 * Left is the past and right is the future; the line is lighter on the future side, like the Timeline.
 * The value is an ISO calendar day ("2026-11-27"), the same that the new-event form sends.
 */
@Component({
  selector: 'app-date-strip',
  template: `
    <div class="chosen">
      <div class="chosen-text">
        <div class="chosen-date">{{ label }}</div>
        <div class="chosen-rel">{{ relative }}</div>
      </div>
      <!-- Discret: cap a l'esquerra el passat, cap a la dreta el futur -->
      <div class="side-hint"><span>‹ {{ 'dateStrip.past' | transloco }}</span><span>{{ 'dateStrip.future' | transloco }} ›</span></div>
    </div>

    <!-- Per anar lluny sense lliscar tant: un mes arrere o avant -->
    <div class="month-row">
      <button type="button" [attr.aria-label]="'dateStrip.monthBack' | transloco" [disabled]="index === 0" (click)="stepMonth(-1)">
        <ion-icon name="chevron-back-outline"></ion-icon>
      </button>
      <span>{{ monthLabel }}</span>
      <button type="button" [attr.aria-label]="'dateStrip.monthForward' | transloco" [disabled]="index === days.length - 1" (click)="stepMonth(1)">
        <ion-icon name="chevron-forward-outline"></ion-icon>
      </button>
    </div>

    <div class="strip-wrap">
      <div class="centre-marker"></div>

      <div class="strip" #strip (scroll)="onScroll()" (touchstart)="touched = true" (pointerdown)="touched = true">
        <div class="days">
          <button type="button" class="day" *ngFor="let d of days; let i = index; trackBy: trackDay"
                  [class.past]="!d.future && !d.today" [class.future]="d.future" [class.today]="d.today"
                  [class.weekend]="d.weekend" [class.first]="!!d.month" [class.on]="i === index"
                  (click)="goTo(i)">
            <span class="month" *ngIf="d.month">{{ d.month }}</span>
            <span class="tick"></span>
            <span class="num">{{ d.num }}</span>
            <span class="today-tag" *ngIf="d.today">{{ 'dateStrip.today' | transloco }}</span>
          </button>
        </div>
      </div>
    </div>
  `,
  styleUrls: ['date-strip.component.scss'],
  changeDetection: ChangeDetectionStrategy.Eager,
  standalone: false
})
export class DateStripComponent implements AfterViewInit, OnChanges, OnDestroy {
  @Input() value = '';
  @Output() valueChange = new EventEmitter<string>();
  @ViewChild('strip') strip?: ElementRef<HTMLElement>;

  readonly days: Day[];
  /** The day under the centre marker. */
  index: number;
  private readonly todayIso: string;
  private timers: ReturnType<typeof setTimeout>[] = [];
  private observer?: ResizeObserver;
  /** The user has put a finger on the strip: from then on it is theirs and it is not moved on its own any more. */
  touched = false;

  constructor(private cdr: ChangeDetectorRef) {
    const today = new Date();
    today.setHours(12, 0, 0, 0);
    this.todayIso = DateStripComponent.iso(today);
    const months = monthNames('short').map(m => m.toLowerCase());
    this.days = [];
    for (let offset = -DAYS_BACK; offset <= DAYS_AHEAD; offset++) {
      const date = new Date(today.getFullYear(), today.getMonth(), today.getDate() + offset, 12);
      this.days.push({
        iso: DateStripComponent.iso(date),
        num: date.getDate(),
        month: date.getDate() === 1 ? months[date.getMonth()] : null,
        weekend: date.getDay() === 0 || date.getDay() === 6,
        today: offset === 0,
        future: offset > 0
      });
    }
    this.index = DAYS_BACK;
  }

  trackDay = (_: number, d: Day) => d.iso;

  private static iso(date: Date): string {
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
  }

  private indexOf(iso: string): number {
    const found = this.days.findIndex(d => d.iso === iso);
    return found >= 0 ? found : DAYS_BACK;
  }

  get label(): string {
    const [year, month, day] = this.days[this.index].iso.split('-').map(Number);
    const date = new Date(year, month - 1, day);
    const sameYear = year === new Date().getFullYear();
    return formatDate(date, {
      weekday: 'long', day: 'numeric', month: 'long', ...(sameYear ? {} : { year: 'numeric' })
    });
  }

  /** The month of the chosen day ("novembre 2026"). */
  get monthLabel(): string {
    const [year, month] = this.days[this.index].iso.split('-').map(Number);
    return `${monthNames('long')[month - 1]} ${year}`;
  }

  /** The same day one month before or after (the last one, if that month is shorter), within the strip. */
  stepMonth(delta: -1 | 1) {
    const [year, month, day] = this.days[this.index].iso.split('-').map(Number);
    const lastDay = new Date(year, month + delta, 0).getDate();
    const target = DateStripComponent.iso(new Date(year, month - 1 + delta, Math.min(day, lastDay), 12));
    let index = this.days.findIndex(d => d.iso === target);
    if (index < 0) index = delta < 0 ? 0 : this.days.length - 1;
    this.touched = true;            // chosen by the user: the strip is not moved back on its own
    this.index = index;
    this.valueChange.emit(this.days[index].iso);
    this.scrollTo(index, false);    // at once: sliding over a whole month would choose every day on the way
  }

  get relative(): string {
    const diff = this.index - DAYS_BACK;
    if (diff === 0) return t('dateStrip.today');
    if (diff === 1) return t('dateStrip.tomorrow');
    if (diff === -1) return t('dateStrip.yesterday');
    return diff > 0 ? t('dateStrip.inDays', { count: diff }) : t('dateStrip.daysAgo', { count: -diff });
  }

  ngAfterViewInit() {
    this.index = this.indexOf(this.value || this.todayIso);
    this.place();
    // The form is inside a modal that is still opening (and on a cold start it can take a while), so the strip may have
    // no size yet: place it again whenever its size changes, and on a few timers, until the user touches it.
    const el = this.strip?.nativeElement;
    if (el && typeof ResizeObserver !== 'undefined') {
      this.observer = new ResizeObserver(() => this.place());
      this.observer.observe(el);
    }
    [60, 200, 500, 1000, 2000].forEach(ms => this.timers.push(setTimeout(() => this.place(), ms)));
    this.cdr.detectChanges();
  }

  /** Puts the chosen day under the centre marker, unless the strip is not laid out yet or the user is already sliding it. */
  private place() {
    const el = this.strip?.nativeElement;
    if (!el || this.touched || el.clientWidth === 0) return;
    const target = this.index * CELL_W;
    if (Math.abs(el.scrollLeft - target) > 1) el.scrollTo({ left: target, behavior: 'auto' });
  }

  ngOnChanges(changes: SimpleChanges) {
    if (changes['value'] && !changes['value'].firstChange) {
      const wanted = this.indexOf(this.value || this.todayIso);
      if (wanted !== this.index) {
        this.index = wanted;
        this.touched = false;
        this.scrollTo(wanted, false);
      }
    }
  }

  ngOnDestroy() {
    this.timers.forEach(t => clearTimeout(t));
    this.observer?.disconnect();
  }

  /** The strip is being slid: the day under the centre marker is the chosen one. */
  onScroll() {
    const el = this.strip?.nativeElement;
    if (!el) return;
    const index = Math.max(0, Math.min(this.days.length - 1, Math.round(el.scrollLeft / CELL_W)));
    if (index === this.index) return;
    this.index = index;
    this.valueChange.emit(this.days[index].iso);
  }

  goTo(index: number) {
    this.scrollTo(index, true);
  }

  private scrollTo(index: number, smooth: boolean) {
    const el = this.strip?.nativeElement;
    if (!el) return;
    el.scrollTo({ left: index * CELL_W, behavior: smooth ? 'smooth' : 'auto' });
  }
}
