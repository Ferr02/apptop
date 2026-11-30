import { ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, ViewChild } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { GroupService } from '../../services/group.service';
import { SelectedGroupService } from '../../services/selected-group.service';
import { apiErrorMessage } from '../../utils/errors';
import { t } from '../../i18n/i18n';
import { capitalize, formatDate, formatTime } from '../../i18n/dates';

export const MAX_MESSAGE_LENGTH = 1000;
const PAGE_SIZE = 50;
const POLL_MS = 3000;

/** The group's chat, as a full page (no tab bar). New messages are fetched every few seconds while it is open. */
@Component({
  selector: 'app-chat',
  templateUrl: 'chat.page.html',
  styleUrls: ['chat.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class ChatPage {
  readonly maxLength = MAX_MESSAGE_LENGTH;

  @ViewChild('content', { read: ElementRef }) content?: ElementRef<any>;

  messages: any[] = [];
  loaded = false;
  hasMore = false;
  loadingOlder = false;
  loadError = '';
  sendError = '';
  sending = false;
  draft = '';

  private groupId = 0;
  private timer: any = null;
  private polling = false;

  constructor(
    private route: ActivatedRoute,
    private groupService: GroupService,
    private groupsState: SelectedGroupService,
    private auth: AuthService,
    private cdr: ChangeDetectorRef
  ) {}

  get groupName(): string {
    const selected = this.groupsState.selected;
    return selected && selected.id === this.groupId ? selected.name : t('chat.title');
  }

  ionViewWillEnter() {
    const id = Number(this.route.snapshot.paramMap.get('groupId'));
    if (id !== this.groupId) {
      this.messages = [];
      this.loaded = false;
      this.hasMore = false;
    }
    this.groupId = id;
    this.loadLatest();
    this.stopPolling();
    this.timer = setInterval(() => this.poll(), POLL_MS);
  }

  ionViewWillLeave() {
    this.stopPolling();
  }

  private stopPolling() {
    if (this.timer) clearInterval(this.timer);
    this.timer = null;
  }

  isMine(message: any): boolean {
    return message.userId === this.auth.getUserId();
  }

  // Name and picture only on the first message of a run by the same person.
  startsRun(i: number): boolean {
    return i === 0 || this.messages[i - 1].userId !== this.messages[i].userId || this.startsDay(i);
  }

  startsDay(i: number): boolean {
    return i === 0 || this.dayKey(this.messages[i - 1]) !== this.dayKey(this.messages[i]);
  }

  time(message: any): string {
    return formatTime(this.toDate(message));
  }

  dayLabel(message: any): string {
    const date = this.toDate(message);
    const today = new Date();
    const yesterday = new Date();
    yesterday.setDate(today.getDate() - 1);
    if (date.toDateString() === today.toDateString()) return t('common.today');
    if (date.toDateString() === yesterday.toDateString()) return t('common.yesterday');
    // Only the first letter in capitals ("Dimarts, 10 de novembre"), not every word.
    return capitalize(formatDate(date, { weekday: 'long', day: 'numeric', month: 'long' }));
  }

  private dayKey(message: any): string {
    return this.toDate(message).toDateString();
  }

  private toDate(message: any): Date {
    // The server sends the time with more decimals than a Date accepts everywhere.
    return new Date(String(message.createdAt).substring(0, 23));
  }

  // ---------- Loading ----------

  loadLatest() {
    this.loadError = '';
    this.groupService.getMessages(this.groupId).subscribe({
      next: (latest) => {
        const wasEmpty = this.messages.length === 0;
        this.messages = this.merge(this.messages, latest);
        if (wasEmpty) this.hasMore = latest.length >= PAGE_SIZE;
        this.loaded = true;
        this.cdr.detectChanges();
        if (wasEmpty) this.scrollToBottom();
      },
      error: (err) => {
        this.loadError = apiErrorMessage(err, t('chat.loadFailed'));
        this.cdr.detectChanges();
      }
    });
  }

  loadOlder() {
    if (this.loadingOlder || this.messages.length === 0) return;
    this.loadingOlder = true;
    this.groupService.getMessages(this.groupId, { before: this.messages[0].id }).subscribe({
      next: (older) => {
        this.messages = this.merge(older, this.messages);
        this.hasMore = older.length >= PAGE_SIZE;
        this.loadingOlder = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.loadingOlder = false;
        this.cdr.detectChanges();
      }
    });
  }

  private async poll() {
    if (this.polling || !this.loaded || this.messages.length === 0) return;
    this.polling = true;
    const last = this.messages[this.messages.length - 1].id;
    this.groupService.getMessages(this.groupId, { after: last }).subscribe({
      next: async (news) => {
        this.polling = false;
        if (news.length === 0) return;
        const stick = await this.isNearBottom();
        this.messages = this.merge(this.messages, news);
        this.cdr.detectChanges();
        if (stick) this.scrollToBottom();
      },
      error: () => { this.polling = false; }
    });
  }

  /** Joins two lists by message id, oldest first, without repeating any. */
  private merge(a: any[], b: any[]): any[] {
    const byId = new Map<number, any>();
    [...a, ...b].forEach(m => byId.set(m.id, m));
    return [...byId.values()].sort((x, y) => x.id - y.id);
  }

  // ---------- Sending ----------

  send() {
    const text = this.draft.trim();
    if (!text || this.sending) return;
    this.sending = true;
    this.sendError = '';
    this.groupService.sendMessage(this.groupId, text).subscribe({
      next: (message) => {
        this.sending = false;
        this.draft = '';
        this.messages = this.merge(this.messages, [message]);
        this.cdr.detectChanges();
        this.scrollToBottom();
      },
      error: (err) => {
        this.sending = false;
        this.sendError = apiErrorMessage(err, t('chat.sendFailed'));
        this.cdr.detectChanges();
      }
    });
  }

  // ---------- Scrolling ----------

  private async isNearBottom(): Promise<boolean> {
    try {
      const el: HTMLElement = await this.content?.nativeElement.getScrollElement();
      return !el || el.scrollHeight - el.scrollTop - el.clientHeight < 120;
    } catch {
      return true;
    }
  }

  private scrollToBottom() {
    setTimeout(() => { this.content?.nativeElement.scrollToBottom?.(0); }, 0);
  }
}
