import { ChangeDetectionStrategy, ChangeDetectorRef, Component, EventEmitter, Input, OnDestroy, Output } from '@angular/core';
import { MusicService } from '../services/music.service';
import { apiErrorMessage } from '../utils/errors';
import { t } from '../i18n/i18n';

/**
 * Chooses ONE song: search box, results with a 30-second clip to listen to before choosing, and the chosen song
 * with a button to remove it. Used when creating an event and when adding the song afterwards.
 * It only tells the parent which song was chosen ({@code selectedChange}); saving it is up to the parent.
 */
@Component({
  selector: 'app-music-picker',
  template: `
    <div class="chosen" *ngIf="selected">
      <img class="cover" [src]="selected.coverUrl" alt="">
      <div class="info">
        <div class="title">{{ selected.title }}</div>
        <div class="artist">{{ selected.artist }}</div>
      </div>
      <button type="button" class="round" (click)="toggle(selected)" [attr.aria-label]="'music.listen' | transloco">
        <ion-icon [name]="playingId === selected.trackId ? 'pause' : 'play'"></ion-icon>
      </button>
      <button type="button" class="round" *ngIf="removable" (click)="remove()" [attr.aria-label]="'music.remove' | transloco">
        <ion-icon name="close"></ion-icon>
      </button>
    </div>

    <div *ngIf="!selected">
      <input class="search" type="search" [placeholder]="'music.searchPlaceholder' | transloco"
             [value]="query" (input)="onInput($any($event.target).value)" maxlength="100">
      <div class="status" *ngIf="searching">{{ 'music.searching' | transloco }}</div>
      <div class="status error" *ngIf="error">{{ error }}</div>
      <div class="status" *ngIf="!searching && !error && searched && results.length === 0">{{ 'music.noResults' | transloco }}</div>

      <div class="result" *ngFor="let song of results">
        <img class="cover" [src]="song.coverUrl" alt="" loading="lazy">
        <div class="info">
          <div class="title">{{ song.title }}</div>
          <div class="artist">{{ song.artist }}</div>
        </div>
        <button type="button" class="round" (click)="toggle(song)" [attr.aria-label]="'music.listen' | transloco">
          <ion-icon [name]="playingId === song.trackId ? 'pause' : 'play'"></ion-icon>
        </button>
        <button type="button" class="pick" (click)="choose(song)">{{ 'music.choose' | transloco }}</button>
      </div>
    </div>
  `,
  styles: [`
    :host { display: block; }
    .search {
      width: 100%; box-sizing: border-box; height: 40px; padding: 0 12px;
      border: 1px solid var(--lore-line); border-radius: 10px; background: var(--lore-soft); font-size: 15px;
    }
    .status { margin: 8px 2px; font-size: 13px; color: var(--lore-muted); }
    .status.error { color: #c00; }
    .chosen, .result { display: flex; align-items: center; gap: 10px; padding: 8px 0; }
    .chosen { padding: 8px 10px; background: var(--lore-soft); border-radius: 12px; }
    .result { border-bottom: 1px solid var(--lore-line); }
    .cover { width: 44px; height: 44px; border-radius: 8px; object-fit: cover; flex-shrink: 0; background: var(--lore-soft); }
    .info { flex: 1; min-width: 0; }
    .title { font-size: 14px; font-weight: 600; color: #111; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .artist { font-size: 12px; color: var(--lore-muted); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .round {
      width: 34px; height: 34px; border-radius: 50%; border: 0; background: var(--lore-soft); color: #111;
      display: flex; align-items: center; justify-content: center; flex-shrink: 0; padding: 0;
    }
    .round ion-icon { font-size: 18px; }
    .pick {
      height: 32px; padding: 0 14px; border: 1px solid #111; border-radius: 16px;
      background: var(--lore-surface); color: #111; font-weight: 600; font-size: 13px; flex-shrink: 0;
    }
  `],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class MusicPickerComponent implements OnDestroy {
  @Input() selected: any = null;
  @Input() removable = true;
  @Output() selectedChange = new EventEmitter<any>();

  query = '';
  results: any[] = [];
  searching = false;
  searched = false;
  error = '';
  playingId: number | null = null;

  private timer: any = null;
  private audio: HTMLAudioElement | null = null;

  constructor(private music: MusicService, private cdr: ChangeDetectorRef) {}

  onInput(value: string) {
    this.query = value;
    clearTimeout(this.timer);
    this.error = '';
    if (value.trim().length < 2) {
      this.results = [];
      this.searched = false;
      this.searching = false;
      return;
    }
    // Wait until the person stops typing, to ask the server once instead of once per letter.
    this.timer = setTimeout(() => this.search(value.trim()), 400);
  }

  private search(text: string) {
    this.searching = true;
    this.music.search(text).subscribe({
      next: (songs) => {
        if (text !== this.query.trim()) return;   // an older search arriving late
        this.results = songs;
        this.searching = false;
        this.searched = true;
      },
      error: (err) => {
        this.error = apiErrorMessage(err, t('music.failed'));
        this.searching = false;
      }
    });
  }

  toggle(song: any) {
    if (this.playingId === song.trackId) {
      this.stop();
      return;
    }
    this.stop();
    this.audio = new Audio(song.previewUrl);
    this.audio.onended = () => { this.playingId = null; this.cdr.detectChanges(); };
    this.audio.play().catch(() => { this.playingId = null; this.cdr.detectChanges(); });
    this.playingId = song.trackId;
  }

  choose(song: any) {
    this.stop();
    this.selected = song;
    this.selectedChange.emit(song);
  }

  remove() {
    this.stop();
    this.selected = null;
    this.results = [];
    this.query = '';
    this.searched = false;
    this.selectedChange.emit(null);
  }

  ngOnDestroy() {
    clearTimeout(this.timer);
    this.stop();
  }

  private stop() {
    if (this.audio) {
      this.audio.pause();
      this.audio = null;
    }
    this.playingId = null;
  }
}
