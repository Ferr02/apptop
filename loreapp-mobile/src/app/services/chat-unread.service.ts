import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

/**
 * Unread chat messages per group, for the badge on the chat button. While the app is open it asks the server every
 * 15 seconds (push notifications only reach the phone when the app is not showing). Reading a chat marks it as
 * read on the server.
 */
@Injectable({ providedIn: 'root' })
export class ChatUnreadService {
  private counts: Record<number, number> = {};
  private timer: any = null;

  constructor(private http: HttpClient) {}

  /** Start asking the server (does nothing if already started). */
  start() {
    if (this.timer) return;
    this.refresh();
    this.timer = setInterval(() => this.refresh(), 15000);
  }

  stop() {
    if (this.timer) clearInterval(this.timer);
    this.timer = null;
    this.counts = {};
  }

  refresh() {
    this.http.get<{ groupId: number; count: number }[]>(`${environment.apiUrl}/users/me/chat-unread`).subscribe({
      next: (list) => {
        const counts: Record<number, number> = {};
        list.forEach(u => { counts[u.groupId] = u.count; });
        this.counts = counts;
      },
      error: () => { /* offline or session over: keep what we had, the interceptor handles the session */ }
    });
  }

  count(groupId: number): number {
    return this.counts[groupId] ?? 0;
  }
}
