import { IonicModule } from '@ionic/angular/lazy';
import { SharedModule } from '../shared/shared.module';
import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClientModule } from '@angular/common/http';
import { Tab3Page } from './tab3.page';
import { RouterModule } from '@angular/router';

import { Tab3PageRoutingModule } from './tab3-routing.module';

@NgModule({
  imports: [
    SharedModule,
    IonicModule,
    CommonModule,
    FormsModule,
    HttpClientModule,
    Tab3PageRoutingModule,
    RouterModule
  ],
  declarations: [Tab3Page]
})
export class Tab3PageModule {}
