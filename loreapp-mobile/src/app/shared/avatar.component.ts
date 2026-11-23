import { ChangeDetectionStrategy, Component, Input } from '@angular/core';

/** A person's picture, or their initial on black when they have none. */
@Component({
  selector: 'app-avatar',
  template: `
    <span class="avatar" [class.rounded]="shape === 'rounded'"
          [style.width.px]="size" [style.height.px]="size" [style.fontSize.px]="size * 0.45">
      <img *ngIf="photo" [src]="photo" alt="" [style.transform]="zoom !== 1 ? 'scale(' + zoom + ')' : null">
      <ng-container *ngIf="!photo">{{ initial }}</ng-container>
    </span>
  `,
  styles: [`
    :host { display: inline-flex; flex-shrink: 0; }
    .avatar {
      display: flex;
      align-items: center;
      justify-content: center;
      border-radius: 50%;
      background: var(--lore-pop);
      color: var(--lore-on-pop);
      font-weight: 700;
      overflow: hidden;
      line-height: 1;
    }
    .avatar.rounded { border-radius: 30%; }
    img { width: 100%; height: 100%; object-fit: cover; display: block; }
  `],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class AvatarComponent {
  @Input() name: string | null | undefined = '';
  @Input() photo: string | null | undefined = null;
  @Input() size = 40;
  @Input() shape: 'circle' | 'rounded' = 'circle';
  /** Magnifies the picture inside its box (the box crops it), to show only the centre of the photo. */
  @Input() zoom = 1;

  get initial(): string {
    return (this.name ?? '').charAt(0).toUpperCase();
  }
}
