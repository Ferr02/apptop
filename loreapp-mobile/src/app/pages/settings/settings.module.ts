import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { IonicModule } from '@ionic/angular/lazy';
import { RouterModule, Routes } from '@angular/router';
import { SettingsPage } from './settings.page';
import { TranslocoModule } from '@jsverse/transloco';

const routes: Routes = [
  { path: '', component: SettingsPage },
  { path: 'notifications', component: SettingsPage, data: { section: 'notifications' } },
  { path: 'account', component: SettingsPage, data: { section: 'account' } },
];

@NgModule({
  imports: [TranslocoModule, CommonModule, FormsModule, IonicModule, RouterModule.forChild(routes), RouterModule],
  declarations: [SettingsPage]
})
export class SettingsPageModule {}
