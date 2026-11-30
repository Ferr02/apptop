import { ChangeDetectionStrategy, Component, EventEmitter, Input, Output } from '@angular/core';

/**
 * A picture shown whole on the full screen (over the header and the tab bar); a tap anywhere closes it, except while it
 * is enlarged by pinching it.
 * With {@code canChange} it also offers a button to choose another picture (even when there is none yet):
 * the chosen file comes out through {@code photoChosen} and the owner uploads it.
 */
@Component({
  selector: 'app-photo-viewer',
  template: `
    <ion-modal class="photo-modal" [isOpen]="open && (!!src || canChange)" (didDismiss)="closed.emit()">
      <ng-template>
        <div class="photo-viewer" appPinchZoom #zoom="appPinchZoom" (click)="zoom.claimed || closed.emit()">
          <div class="photo-backdrop" aria-hidden="true" *ngIf="src" [style.background-image]="'url(&quot;' + src + '&quot;)'"></div>
          <img *ngIf="src" [src]="src" [alt]="alt">
          <div class="photo-viewer-empty" *ngIf="!src">{{ 'photoViewer.empty' | transloco }}</div>
          <ion-spinner *ngIf="busy" name="crescent" class="photo-viewer-spinner"></ion-spinner>
          <button class="photo-viewer-close" [attr.aria-label]="'common.close' | transloco" (click)="$event.stopPropagation(); closed.emit()">
            <ion-icon name="close-outline"></ion-icon>
          </button>
          <div class="photo-viewer-bar" *ngIf="canChange" (click)="$event.stopPropagation()">
            <div class="photo-viewer-error" *ngIf="error">{{ error }}</div>
            <label class="photo-viewer-change" [class.disabled]="busy">
              <ion-icon name="camera-outline"></ion-icon>
              {{ (src ? 'photoViewer.change' : 'photoViewer.add') | transloco }}
              <input type="file" accept="image/*" [disabled]="busy" (change)="photoChosen.emit($event)">
            </label>
          </div>
        </div>
      </ng-template>
    </ion-modal>
  `,
  styles: [`
    .photo-modal {
      --width: 100%;
      --height: 100%;
      --background: #000;
      --border-radius: 0;
    }
    .photo-viewer {
      position: relative;
      width: 100%;
      height: 100%;
      background: #000;
      display: flex;
      align-items: center;
      justify-content: center;
    }
    .photo-viewer img { position: relative; max-width: 100%; max-height: 100%; object-fit: contain; }
    .photo-viewer-close {
      z-index: 1;
      position: absolute;
      top: calc(env(safe-area-inset-top, 0px) + 12px);
      right: 12px;
      width: 40px;
      height: 40px;
      border: 0;
      border-radius: 50%;
      background: rgba(255, 255, 255, 0.18);
      color: #fff;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 0;
    }
    .photo-viewer-close ion-icon { font-size: 24px; }
    .photo-viewer-empty { color: #888; font-size: 15px; }
    .photo-viewer-spinner { position: absolute; color: #fff; }
    .photo-viewer-bar {
      z-index: 1;
      position: absolute;
      left: 0;
      right: 0;
      bottom: calc(env(safe-area-inset-bottom, 0px) + 28px);
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 8px;
    }
    .photo-viewer-error {
      max-width: 85%;
      padding: 6px 12px;
      border-radius: 10px;
      background: rgba(0, 0, 0, 0.7);
      color: #ff8a8a;
      font-size: 13px;
      text-align: center;
    }
    .photo-viewer-change {
      position: relative;
      display: inline-flex;
      align-items: center;
      gap: 8px;
      padding: 12px 22px;
      border-radius: 24px;
      background: #fff;
      color: #111;
      font-size: 15px;
      font-weight: 700;
      overflow: hidden;
    }
    .photo-viewer-change.disabled { opacity: 0.5; }
    .photo-viewer-change ion-icon { font-size: 20px; pointer-events: none; }
    .photo-viewer-change input {
      position: absolute;
      inset: 0;
      width: 100%;
      height: 100%;
      opacity: 0;
      cursor: pointer;
    }
  `],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class PhotoViewerComponent {
  @Input() open = false;
  @Input() src: string | null | undefined = null;
  @Input() alt = '';
  @Input() canChange = false;
  @Input() busy = false;
  @Input() error = '';
  @Output() closed = new EventEmitter<void>();
  @Output() photoChosen = new EventEmitter<Event>();
}
