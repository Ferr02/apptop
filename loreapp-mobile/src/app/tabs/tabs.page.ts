import { ChangeDetectionStrategy, Component, OnDestroy, OnInit } from '@angular/core';
import { VoteNoticeService } from '../services/vote-notice.service';

@Component({
  selector: 'app-tabs',
  templateUrl: 'tabs.page.html',
  styleUrls: ['tabs.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class TabsPage implements OnInit, OnDestroy {

  constructor(public voteNotice: VoteNoticeService) {}

  ngOnInit() { this.voteNotice.start(); }

  ngOnDestroy() { this.voteNotice.stop(); }

}
