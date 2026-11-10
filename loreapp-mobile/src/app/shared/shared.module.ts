import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { IonicModule } from '@ionic/angular/lazy';
import { AvatarComponent } from './avatar.component';
import { PhotoViewerComponent } from './photo-viewer.component';

@NgModule({
  imports: [CommonModule, IonicModule],
  declarations: [AvatarComponent, PhotoViewerComponent],
  exports: [AvatarComponent, PhotoViewerComponent]
})
export class SharedModule {}
