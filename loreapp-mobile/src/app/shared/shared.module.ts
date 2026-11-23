import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { IonicModule } from '@ionic/angular/lazy';
import { AvatarComponent } from './avatar.component';
import { PhotoViewerComponent } from './photo-viewer.component';
import { MusicPickerComponent } from './music-picker.component';
import { DateStripComponent } from './date-strip.component';

@NgModule({
  imports: [CommonModule, IonicModule],
  declarations: [AvatarComponent, PhotoViewerComponent, MusicPickerComponent, DateStripComponent],
  exports: [AvatarComponent, PhotoViewerComponent, MusicPickerComponent, DateStripComponent]
})
export class SharedModule {}
