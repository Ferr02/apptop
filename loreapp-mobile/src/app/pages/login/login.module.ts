import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { IonicModule } from '@ionic/angular/lazy';
import { RouterModule, Routes } from '@angular/router';
import { LoginPage } from './login.page';
import { TranslocoModule } from '@jsverse/transloco';

const routes: Routes = [{ path: '', component: LoginPage }];

@NgModule({
  imports: [TranslocoModule, CommonModule, FormsModule, IonicModule, RouterModule.forChild(routes)],
  declarations: [LoginPage]
})
export class LoginPageModule {}
