import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Capacitor } from '@capacitor/core';
import { PushNotifications, PushNotificationSchema } from '@capacitor/push-notifications';
import { environment } from '../../environments/environment';
import { ChatUnreadService } from './chat-unread.service';
import { SelectedGroupService } from './selected-group.service';
import { t } from '../i18n/i18n';

const TOKEN_KEY = 'pushToken';

/**
 * Push notifications (Firebase Cloud Messaging). Only on the phone, never in the browser.
 *  - On login the phone asks permission, gets its token from Firebase and tells our server, which uses it to
 *    send notifications to this user.
 *  - Tapping a notification opens the screen it is about: the group's chat, or the event (plan reminder, new event or photos).
 *  - On logout the server is told to forget this phone, so the next person using it does not get these messages.
 * Notifications are shown also with the app open (see capacitor.config.ts), except a chat message of the chat on screen.
 */
@Injectable({ providedIn: 'root' })
export class PushService {
  private listening = false;

  constructor(private http: HttpClient, private router: Router, private chatUnread: ChatUnreadService,
              private groups: SelectedGroupService) {}

  /** Call once logged in (each time: a new login on the same phone must register the phone for the new user). */
  async start() {
    if (!Capacitor.isNativePlatform()) return;
    try {
      if (!this.listening) {
        this.listening = true;
        await PushNotifications.createChannel({
          id: 'chat', name: t('push.chat'), description: t('push.chatDescription'), importance: 4, visibility: 1
        });
        await PushNotifications.createChannel({
          id: 'plans', name: t('push.plans'), description: t('push.plansDescription'), importance: 4, visibility: 1
        });
        await PushNotifications.createChannel({
          id: 'activity', name: t('push.activity'), description: t('push.activityDescription'), importance: 3, visibility: 1
        });
        PushNotifications.addListener('registration', (token) => this.sendTokenToServer(token.value));
        PushNotifications.addListener('registrationError', (e) => console.warn('Push registration failed', e));
        PushNotifications.addListener('pushNotificationReceived', (notification) => this.received(notification));
        PushNotifications.addListener('pushNotificationActionPerformed', (action) => this.open(action.notification.data));
      }
      let permission = await PushNotifications.checkPermissions();
      if (permission.receive.startsWith('prompt')) permission = await PushNotifications.requestPermissions();
      if (permission.receive === 'granted') await PushNotifications.register();
    } catch (e) {
      console.warn('Push could not start', e);
    }
  }

  private async received(notification: PushNotificationSchema) {
    this.chatUnread.refresh();
    // The message is already in front of the person: take its notification away again.
    const data = notification.data;
    if (data?.['type'] !== 'chat' || this.router.url.split('?')[0] !== `/chat/${data['groupId']}`) return;
    const { notifications } = await PushNotifications.getDeliveredNotifications();
    const shown = notifications.filter(n => n.title === notification.title && n.body === notification.body);
    if (shown.length) await PushNotifications.removeDeliveredNotifications({ notifications: shown });
  }

  /** Call BEFORE the session is cleared: the request needs it. */
  forgetThisDevice() {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) return;
    this.http.post<void>(`${environment.apiUrl}/users/me/devices/unregister`, { token }).subscribe({ error: () => { } });
  }

  private sendTokenToServer(token: string) {
    localStorage.setItem(TOKEN_KEY, token);
    this.http.post<void>(`${environment.apiUrl}/users/me/devices`, { token }).subscribe({ error: () => { } });
  }

  private open(data: { [key: string]: string }) {
    if (data?.['type'] === 'chat' && data['groupId']) {
      this.router.navigate(['/chat', Number(data['groupId'])]);
    } else if (data?.['type'] === 'event' && data['eventId']) {
      this.router.navigate(['/tabs/event', Number(data['eventId'])]);
    } else if (data?.['type'] === 'group' && data['groupId']) {
      // The December group photo reminder: show that group.
      this.groups.refresh(() => {
        const group = this.groups.groups.find(g => g.id === Number(data['groupId']));
        if (group) this.groups.select(group);
        this.router.navigate(['/tabs/group']);
      });
    }
  }
}
