import { Injectable } from '@angular/core';
import { BehaviorSubject } from 'rxjs';

/** Takes the photo just made with the tab bar's camera button to the Timeline, which may not exist yet. */
@Injectable({ providedIn: 'root' })
export class CameraCaptureService {
  private readonly pending = new BehaviorSubject<File | null>(null);
  readonly photo$ = this.pending.asObservable();

  send(photo: File) { this.pending.next(photo); }

  /** Whoever uses the photo says so, so it is not used again. */
  taken() { this.pending.next(null); }
}
