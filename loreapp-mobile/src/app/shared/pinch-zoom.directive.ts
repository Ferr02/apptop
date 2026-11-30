import { Directive, ElementRef, OnDestroy, OnInit } from '@angular/core';

const MAX_SCALE = 4;

/**
 * Pinch with two fingers to enlarge the picture inside the element, and drag with one to move around it while enlarged.
 * The element is the whole area that takes the gesture; the picture is the {@code img} inside it. A new picture starts
 * at its normal size.
 */
@Directive({
  selector: '[appPinchZoom]',
  exportAs: 'appPinchZoom',
  standalone: false,
})
export class PinchZoomDirective implements OnInit, OnDestroy {

  private scale = 1;
  private x = 0;
  private y = 0;
  /** The fingers at the previous event: where they were (their middle point) and how far apart. */
  private last: { x: number; y: number; spread: number } | null = null;
  /**
   * True when the current (or just finished) gesture was for zooming, so whoever owns the element must not also take it as
   * a tap or as a swipe to another picture.
   */
  claimed = false;

  constructor(private host: ElementRef<HTMLElement>) {}

  ngOnInit() {
    const el = this.host.nativeElement;
    el.style.touchAction = 'none';
    el.style.overflow = 'hidden';
    el.addEventListener('touchstart', this.onStart, { passive: true });
    el.addEventListener('touchmove', this.onMove, { passive: false });
    el.addEventListener('touchend', this.onEnd);
    el.addEventListener('touchcancel', this.onEnd);
    // "load" does not bubble: it is caught on its way down to the picture.
    el.addEventListener('load', this.reset, true);
  }

  ngOnDestroy() {
    const el = this.host.nativeElement;
    el.removeEventListener('touchstart', this.onStart);
    el.removeEventListener('touchmove', this.onMove);
    el.removeEventListener('touchend', this.onEnd);
    el.removeEventListener('touchcancel', this.onEnd);
    el.removeEventListener('load', this.reset, true);
  }

  private reset = () => {
    this.scale = 1;
    this.x = this.y = 0;
    this.last = null;
    this.apply();
  };

  private onStart = (ev: TouchEvent) => {
    if (ev.touches.length === 1) this.claimed = this.scale > 1;
    else this.claimed = true;
    this.last = this.fingers(ev.touches);
  };

  private onEnd = (ev: TouchEvent) => {
    // One finger may stay after a pinch: it carries on from where it is, without a jump.
    this.last = ev.touches.length ? this.fingers(ev.touches) : null;
    if (!ev.touches.length && this.scale < 1.05) this.reset();
  };

  private onMove = (ev: TouchEvent) => {
    const img = this.host.nativeElement.querySelector('img');
    const before = this.last;
    if (!img || !before || (ev.touches.length < 2 && this.scale === 1)) return;
    ev.preventDefault();
    const now = this.fingers(ev.touches);
    this.last = now;

    const scale = before.spread && now.spread
      ? Math.min(MAX_SCALE, Math.max(1, this.scale * now.spread / before.spread))
      : this.scale;
    // The point of the picture that was under the fingers stays under them.
    const box = img.getBoundingClientRect();
    const centreX = box.left + box.width / 2 - this.x;
    const centreY = box.top + box.height / 2 - this.y;
    const ratio = scale / this.scale;
    this.x = now.x - centreX - (before.x - centreX - this.x) * ratio;
    this.y = now.y - centreY - (before.y - centreY - this.y) * ratio;
    this.scale = scale;

    // Never further than the edges of the picture.
    const area = this.host.nativeElement;
    const limitX = Math.max(0, (img.offsetWidth * scale - area.clientWidth) / 2);
    const limitY = Math.max(0, (img.offsetHeight * scale - area.clientHeight) / 2);
    this.x = Math.min(limitX, Math.max(-limitX, this.x));
    this.y = Math.min(limitY, Math.max(-limitY, this.y));
    this.apply();
  };

  private fingers(touches: TouchList): { x: number; y: number; spread: number } {
    const a = touches[0], b = touches[1];
    if (!b) return { x: a.clientX, y: a.clientY, spread: 0 };
    return {
      x: (a.clientX + b.clientX) / 2,
      y: (a.clientY + b.clientY) / 2,
      spread: Math.hypot(a.clientX - b.clientX, a.clientY - b.clientY),
    };
  }

  private apply() {
    const img = this.host.nativeElement.querySelector('img');
    if (img) img.style.transform = this.scale === 1 ? '' : `translate(${this.x}px, ${this.y}px) scale(${this.scale})`;
  }
}
