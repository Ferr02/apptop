import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { IonicModule } from '@ionic/angular/lazy';
import { RouterModule, Routes } from '@angular/router';
import { RegisterPage } from './register.page';
import { TranslocoModule } from '@jsverse/transloco';

const routes: Routes = [{ path: '', component: RegisterPage }];

@NgModule({
  imports: [TranslocoModule, CommonModule, FormsModule, IonicModule, RouterModule.forChild(routes)],
  declarations: [RegisterPage]
})
export class RegisterPageModule {}
