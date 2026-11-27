import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { IonicModule } from '@ionic/angular/lazy';
import { RouterModule, Routes } from '@angular/router';
import { PrivacyPage } from './privacy.page';

const routes: Routes = [{ path: '', component: PrivacyPage }];

@NgModule({
  imports: [CommonModule, IonicModule, RouterModule.forChild(routes)],
  declarations: [PrivacyPage]
})
export class PrivacyPageModule {}
