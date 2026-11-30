import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { IonicModule } from '@ionic/angular/lazy';
import { AvatarComponent } from './avatar.component';
import { PhotoViewerComponent } from './photo-viewer.component';
import { MusicPickerComponent } from './music-picker.component';
import { DateStripComponent } from './date-strip.component';
import { HeartFillComponent } from './heart-fill.component';
import { PinchZoomDirective } from './pinch-zoom.directive';
import { TranslocoModule } from '@jsverse/transloco';
import { WhenPipe } from './when.pipe';

@NgModule({
  imports: [CommonModule, IonicModule, TranslocoModule],
  declarations: [AvatarComponent, PhotoViewerComponent, MusicPickerComponent, DateStripComponent, HeartFillComponent, PinchZoomDirective, WhenPipe],
  exports: [TranslocoModule, WhenPipe, AvatarComponent, PhotoViewerComponent, MusicPickerComponent, DateStripComponent, HeartFillComponent, PinchZoomDirective]
})
export class SharedModule {}
