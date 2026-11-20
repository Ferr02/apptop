import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { Subscription } from 'rxjs';
import { VoteNoticeService } from '../services/vote-notice.service';
import { ChatUnreadService } from '../services/chat-unread.service';
import { PushService } from '../services/push.service';
import { ViewModeService } from '../services/view-mode.service';

@Component({
  selector: 'app-tabs',
  templateUrl: 'tabs.page.html',
  styleUrls: ['tabs.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class TabsPage implements OnInit, OnDestroy {

  constructor(public viewMode: ViewModeService, public voteNotice: VoteNoticeService, private chatUnread: ChatUnreadService, private push: PushService, private cdr: ChangeDetectorRef) {}

  private viewSub = this.viewMode.changed.subscribe(() => this.cdr.detectChanges());

  ngOnInit() { this.voteNotice.start(); this.chatUnread.start(); this.push.start(); }

  ngOnDestroy() { this.viewSub.unsubscribe(); this.voteNotice.stop(); this.chatUnread.stop(); }

}
