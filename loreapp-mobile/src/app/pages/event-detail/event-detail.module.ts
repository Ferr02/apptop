import { NgModule } from '@angular/core';
import { SharedModule } from '../../shared/shared.module';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { IonicModule } from '@ionic/angular/lazy';
import { RouterModule, Routes } from '@angular/router';
import { EventDetailPage } from './event-detail.page';
import { ViewerModule } from '../../viewer/viewer.module';

const routes: Routes = [{ path: '', component: EventDetailPage }];

@NgModule({
  imports: [
    SharedModule, ViewerModule, CommonModule, FormsModule, IonicModule, RouterModule.forChild(routes)],
  declarations: [EventDetailPage]
})
export class EventDetailPageModule {}
