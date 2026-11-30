import {
  ChangeDetectionStrategy, ChangeDetectorRef, Component, EventEmitter, Input, NgZone, OnChanges, OnDestroy, Output,
  SimpleChanges
} from '@angular/core';
import { t } from '../i18n/i18n';

const COLORS = ['#f8bccb', '#f2849c', '#e9505f', '#d01f2b'];   // the fifth is the gold gradient
/** SVG ids are shared by the whole document: with two hearts alive (one on a hidden page) each needs its own. */
let hearts = 0;
/** Taps, counted from an empty heart, that reach each level. */
const THRESHOLDS = [1, 4, 9, 17, 28];
/** Taps per second lost on the way to the next level, by the level already reached: the higher, the faster. */
const DRAIN = [0, 1, 1.6, 2.4, 3.2];
const TOP = THRESHOLDS.length;
const STRIPE = 82 / TOP;
/** A touch shorter than this is a tap; from then on the heart shrinks, and after {@code SHRINK_MS} more it is taken off. */
const HOLD_DELAY_MS = 200;
/** Keep in step with the shrinking transition in the styles. */
const SHRINK_MS = 800;
const REST_MS = 700;
const SHAPE = 'M50 88C22 68 4 52 4 31C4 17 15 6 28 6c9 0 18 5 22 13C54 11 63 6 72 6c13 0 24 11 24 25c0 21-18 37-46 57Z';

/**
 * The viewer's heart on a photo, filled by tapping fast. Each level has its colour and costs more taps than the one before;
 * between taps what is on the way to the next level slides back, but a level reached is kept. Holding shrinks the heart a
 * little and then takes it off: it turns white at once and gets its size back. Letting go earlier leaves it as it was.
 * {@code levelChange} fires when a level is reached (1 to 5) and when it is taken off (0).
 */
@Component({
  selector: 'app-heart-fill',
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    <button type="button" class="pad" [class.down]="pressing" [class.done]="settled" [class.holding]="holding" [attr.aria-label]="label"
            (pointerdown)="press($event)" (pointerup)="release(true)" (pointercancel)="release(false)"
            (pointerleave)="release(false)" (contextmenu)="$event.preventDefault()"
            (keydown.enter)="key($event, true)" (keyup.enter)="key($event, false)">
      <svg viewBox="0 0 100 92" aria-hidden="true">
        <defs>
          <clipPath [attr.id]="id + '-shape'"><path [attr.d]="shape"></path></clipPath>
          <linearGradient [attr.id]="id + '-gold'" gradientUnits="userSpaceOnUse" x1="15" y1="85" x2="85" y2="8">
            <stop offset="0" stop-color="#b5121b"></stop>
            <stop offset=".55" stop-color="#d9481c"></stop>
            <stop offset="1" stop-color="#f6c33c"></stop>
          </linearGradient>
        </defs>
        <g [attr.clip-path]="'url(#' + id + '-shape)'">
          <rect x="0" y="0" width="100" height="92" fill="#fff"></rect>
          <rect *ngFor="let s of stripes" x="0" width="100" [attr.y]="s.y" [attr.height]="s.height" [attr.fill]="s.fill"></rect>
        </g>
        <path [attr.d]="shape" fill="none" stroke="#111" stroke-width="3"></path>
      </svg>
    </button>
  `,
  styles: [`
    .pad {
      display: block; width: 66px; padding: 2px; border: 0; background: none; cursor: pointer; touch-action: none;
      user-select: none; -webkit-user-select: none; -webkit-touch-callout: none; -webkit-tap-highlight-color: transparent;
    }
    svg { display: block; width: 100%; height: auto; overflow: visible; transition: transform 0.08s; }
    .pad.down svg { transform: scale(0.9); }
    .pad.holding svg { transform: scale(0.72); transition: transform 0.8s ease-out; }
    .pad.done svg { animation: pop 0.45s ease-out; }
    @keyframes pop { 45% { transform: scale(1.18); } }
    @media (prefers-reduced-motion: reduce) { svg { transition: none; } .pad.done svg { animation: none; } }
  `]
})
export class HeartFillComponent implements OnChanges, OnDestroy {

  /** The photo the heart belongs to: a different one starts from its own level. */
  @Input() mediaId = 0;
  @Input() level = 0;
  @Output() levelChange = new EventEmitter<number>();

  readonly shape = SHAPE;
  readonly id = `heart-${++hearts}`;

  private color(level: number): string {
    return COLORS[level] ?? `url(#${this.id}-gold)`;
  }
  stripes: { y: number; height: number; fill: string }[] = [];
  pressing = false;
  settled = false;
  holding = false;

  private taps = 0;
  private held = false;
  private frame = 0;
  private shrinkTimer?: ReturnType<typeof setTimeout>;
  private holdTimer?: ReturnType<typeof setTimeout>;
  private lastTap = 0;
  private lastFrame = 0;

  constructor(private cdr: ChangeDetectorRef, private zone: NgZone) {}

  get label(): string {
    const reached = this.reached();
    return reached ? t('hearts.yours', { level: t(`hearts.level${reached}`) }) : t('hearts.give');
  }

  ngOnChanges(changes: SimpleChanges) {
    // The same level coming back from the page must not throw away what is on the way to the next one.
    if (!changes['mediaId'] && this.level === this.reached()) return;
    this.stop();
    this.stopShrinking();
    this.taps = this.level ? THRESHOLDS[Math.min(this.level, TOP) - 1] : 0;
    this.settled = false;
    this.paint(this.level > 0);
  }

  ngOnDestroy() {
    this.stop();
    this.stopShrinking();
    clearTimeout(this.holdTimer);
  }

  press(ev?: PointerEvent) {
    if (ev && ev.button !== 0) return;
    this.pressing = true;
    this.held = false;
    this.holdTimer = setTimeout(() => this.startShrinking(), HOLD_DELAY_MS);
  }

  release(counts: boolean) {
    if (!this.pressing) return;
    this.pressing = false;
    clearTimeout(this.holdTimer);
    if (!this.held) {
      if (counts) this.tap();
    } else if (this.holding) {
      // Let go before it turned white: back to how it was.
      this.stopShrinking();
      this.run();
    }
  }

  key(ev: Event, down: boolean) {
    ev.preventDefault();
    if (down && !(ev as KeyboardEvent).repeat) this.press();
    if (!down) this.release(true);
  }

  private reached(): number {
    return THRESHOLDS.filter(n => this.taps >= n - 1e-9).length;
  }

  private tap() {
    const before = this.reached();
    this.settled = false;
    if (before < TOP) {
      this.taps += 1;
      // Reaching a level keeps exactly that level.
      if (this.reached() > before) this.taps = THRESHOLDS[before];
    }
    this.lastTap = performance.now();
    const after = this.reached();
    this.buzz(after > before ? 45 : 8);
    this.paint(false);
    if (after > before) this.levelChange.emit(after);
    this.run();
  }

  private startShrinking() {
    // An empty heart has nothing to take off: the touch still counts as a tap.
    if (!this.reached()) return;
    this.held = true;
    this.holding = true;
    this.stop();
    this.cdr.detectChanges();
    this.shrinkTimer = setTimeout(() => this.takeOff(), SHRINK_MS);
  }

  private stopShrinking() {
    clearTimeout(this.shrinkTimer);
    this.holding = false;
  }

  private takeOff() {
    // Its size comes back right away, even with the finger still on it.
    this.holding = false;
    this.pressing = false;
    this.taps = 0;
    this.settled = false;
    this.paint(false);
    this.cdr.detectChanges();
    this.buzz(80);
    this.levelChange.emit(0);
  }

  // Runs while there is something to slide back or the heart has not settled yet.
  private run() {
    if (this.frame) return;
    this.lastFrame = performance.now();
    this.zone.runOutsideAngular(() => this.frame = requestAnimationFrame(this.step));
  }

  private step = (now: number) => {
    const seconds = Math.min(0.1, Math.max(0, now - this.lastFrame) / 1000);
    this.lastFrame = now;
    const level = this.reached();
    const kept = level ? THRESHOLDS[level - 1] : 0;
    if (level < TOP) this.taps = Math.max(kept, this.taps - DRAIN[level] * seconds);
    // Nothing left to lose and no more taps coming: the whole heart takes the colour reached.
    const rest = level > 0 && !this.pressing && this.taps === kept && now - this.lastTap > REST_MS;
    if (rest) this.settled = true;
    this.paint(rest);
    this.cdr.detectChanges();
    this.frame = rest || (!level && !this.taps) ? 0 : requestAnimationFrame(this.step);
  };

  private stop() {
    cancelAnimationFrame(this.frame);
    this.frame = 0;
  }

  /** {@code solid}: one colour from top to bottom; otherwise one stripe per level, the next one partly filled. */
  private paint(solid: boolean) {
    const reached = this.reached();
    if (solid && reached) {
      this.stripes = [{ y: 0, height: 92, fill: this.color(reached - 1) }];
      return;
    }
    this.stripes = THRESHOLDS.map((upTo, i) => {
      const from = i ? THRESHOLDS[i - 1] : 0;
      const height = Math.min(1, Math.max(0, (this.taps - from) / (upTo - from))) * (STRIPE - 0.8);
      return { y: 88 - i * STRIPE - height, height, fill: this.color(i) };
    });
  }

  private buzz(ms: number) {
    try { navigator.vibrate?.(ms); } catch { /* the phone has no vibration */ }
  }
}
