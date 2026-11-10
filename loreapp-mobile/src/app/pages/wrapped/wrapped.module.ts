import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { IonicModule } from '@ionic/angular/lazy';
import { RouterModule, Routes } from '@angular/router';
import { SharedModule } from '../../shared/shared.module';
import { WrappedPage } from './wrapped.page';

const routes: Routes = [{ path: '', component: WrappedPage }];

@NgModule({
  imports: [SharedModule, CommonModule, IonicModule, RouterModule.forChild(routes)],
  declarations: [WrappedPage]
})
export class WrappedPageModule {}
