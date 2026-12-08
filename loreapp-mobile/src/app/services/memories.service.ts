import { Injectable } from '@angular/core';
import { Subject } from 'rxjs';

/** An event from today back to this many days is still fresh in the memory: it is not offered while there are older ones. */
const RECENT_DAYS = 14;
/** The last moments offered are not repeated while there are others. */
const REMEMBERED = 10;

/** Chooses the random moments of the Memories tab. */
@Injectable({ providedIn: 'root' })
export class MemoriesService {
  private readonly asked = new Subject<void>();
  /** Somebody wants another moment. */
  readonly another$ = this.asked.asObservable();
  private shown: number[] = [];
  /** An event was changed or deleted: what the Memories tab had on screen may no longer be true. */
  stale = false;

  invalidate() { this.stale = true; }

  another() { this.asked.next(); }

  /** A random event among those with photos, or null if there is none. */
  pick(events: any[]): any {
    const withPhotos = events.filter(e => e.mediaCount > 0);
    const limit = Date.now() - RECENT_DAYS * 86_400_000;
    const older = withPhotos.filter(e => Date.parse(e.eventDate) < limit);
    let pool = older.length ? older : withPhotos;
    const unseen = pool.filter(e => !this.shown.includes(e.id));
    if (unseen.length) pool = unseen;
    // with everything seen, at least not the one that has just been on screen
    else if (pool.length > 1) pool = pool.filter(e => e.id !== this.shown[this.shown.length - 1]);
    const chosen = pool[Math.floor(Math.random() * pool.length)] ?? null;
    if (chosen) this.shown = [...this.shown.filter(id => id !== chosen.id), chosen.id].slice(-REMEMBERED);
    return chosen;
  }
}
