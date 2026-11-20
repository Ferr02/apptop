import { Injectable } from '@angular/core';
import { Subject } from 'rxjs';

/**
 * "Visualization mode" of the Timeline: the header and the tab bar are hidden until you go back.
 * The Timeline sets `onExit` while the mode is on; the global back handler calls `exit()` first.
 */
@Injectable({ providedIn: 'root' })
export class ViewModeService {
  private _active = false;
  /** Emits when the mode is turned on or off (the tab bar repaints on it). */
  readonly changed = new Subject<void>();
  get active() { return this._active; }
  set active(v: boolean) { this._active = v; this.changed.next(); }
  onExit?: () => void;

  /** Leaves the mode if it is on; returns whether it was. */
  exit(): boolean {
    if (!this.active) return false;
    this.onExit?.();
    return true;
  }
}
