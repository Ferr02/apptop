import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { IonicModule } from '@ionic/angular/lazy';
import { RouterModule, Routes } from '@angular/router';
import { SharedModule } from '../../shared/shared.module';
import { ViewerModule } from '../../viewer/viewer.module';
import { MemoriesPage } from './memories.page';

const routes: Routes = [{ path: '', component: MemoriesPage }];

@NgModule({
  imports: [CommonModule, IonicModule, SharedModule, ViewerModule, RouterModule.forChild(routes)],
  declarations: [MemoriesPage]
})
export class MemoriesPageModule {}
