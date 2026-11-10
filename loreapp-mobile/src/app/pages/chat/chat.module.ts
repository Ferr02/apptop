import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { IonicModule } from '@ionic/angular/lazy';
import { RouterModule, Routes } from '@angular/router';
import { SharedModule } from '../../shared/shared.module';
import { ChatPage } from './chat.page';

const routes: Routes = [{ path: '', component: ChatPage }];

@NgModule({
  imports: [SharedModule, CommonModule, FormsModule, IonicModule, RouterModule.forChild(routes)],
  declarations: [ChatPage]
})
export class ChatPageModule {}
