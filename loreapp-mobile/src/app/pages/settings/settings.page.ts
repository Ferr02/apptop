import { ChangeDetectionStrategy, ChangeDetectorRef, Component } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AlertController } from '@ionic/angular';
import { App } from '@capacitor/app';
import { Capacitor } from '@capacitor/core';
import { PushNotifications } from '@capacitor/push-notifications';
import { Observable } from 'rxjs';
import { AuthService } from '../../services/auth.service';
import { UserService } from '../../services/user.service';
import { apiErrorMessage } from '../../utils/errors';
import { currentLanguage, setLanguage, t } from '../../i18n/i18n';
import { LANGUAGES } from '../../i18n/languages';

type Section = 'username' | 'email' | 'password' | 'delete';

/**
 * "Opcions avançades" and its two pages, "Notificacions" and "Compte" (the route says which one this is).
 * One account option is open at a time.
 */
@Component({
  selector: 'app-settings',
  templateUrl: 'settings.page.html',
  styleUrls: ['settings.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class SettingsPage {

  /** Null on the main page. */
  readonly section: 'notifications' | 'account' | null;
  readonly title: string;
  profile: any = null;
  open: Section | null = null;
  busy = false;
  error = '';
  done = '';

  username = '';
  email = '';
  password = '';          // the current one, to confirm
  newPassword = '';
  repeatPassword = '';

  /** What the server sends or not to this user, and the groups muted. */
  notifications: any = null;
  notificationsError = '';
  /** The two drop-downs, folded each time the page is opened. */
  showKinds = false;
  showMutes = false;
  /** Only the owner of the app sees the invitations. */
  canInvite = false;
  showInvites = false;
  invites: any[] = [];
  invitesError = '';
  creatingInvite = false;
  copiedId: number | null = null;
  /** The phone itself does not let the app notify: nothing chosen here would arrive. */
  blockedByPhone = false;
  version = '';
  readonly languages = LANGUAGES;
  readonly language = currentLanguage;
  readonly changeLanguage = setLanguage;
  readonly kinds = [
    { key: 'chat', label: t('settings.kindChat') },
    { key: 'plans', label: t('settings.kindPlans') },
    { key: 'groupPhoto', label: t('settings.kindGroupPhoto') },
    { key: 'activity', label: t('settings.kindActivity') },
  ];
  readonly muteChoices = [
    { value: 'OFF', label: t('settings.muteOff') },
    { value: 'HOURS_8', label: t('settings.mute8h') },
    { value: 'WEEK', label: t('settings.muteWeek') },
    { value: 'ALWAYS', label: t('settings.muteAlways') },
  ];

  constructor(
    private authService: AuthService,
    private userService: UserService,
    private alertCtrl: AlertController,
    private cdr: ChangeDetectorRef,
    route: ActivatedRoute
  ) {
    this.section = route.snapshot.data['section'] ?? null;
    this.title = t(this.section === 'notifications' ? 'settings.notifications'
      : this.section === 'account' ? 'settings.account' : 'settings.title');
  }

  ionViewWillEnter() {
    document.body.classList.add('flat-bg');   // the strip under the tab bar takes the flat colour of this page
    this.open = null;
    this.showKinds = this.showMutes = this.showInvites = false;
    this.copiedId = null;
    this.invitesError = '';
    this.userService.getInviteAccess().subscribe({
      next: (a) => {
        this.canInvite = a.canInvite;
        if (a.canInvite) this.loadInvites();
        this.cdr.detectChanges();
      },
      error: () => { this.canInvite = false; this.cdr.detectChanges(); }
    });
    this.reset();
    this.loadNotifications();
    this.readPhoneState();
    this.userService.getMe().subscribe({ next: (p) => { this.profile = p; this.cdr.detectChanges(); } });
  }

  ionViewWillLeave() {
    document.body.classList.remove('flat-bg');
    this.reset();   // no passwords left behind
  }

  private loadNotifications() {
    this.notificationsError = '';
    this.userService.getNotificationSettings().subscribe({
      next: (n) => { this.notifications = n; this.cdr.detectChanges(); },
      error: (err) => {
        this.notificationsError = apiErrorMessage(err, t('settings.notificationsLoadFailed'));
        this.cdr.detectChanges();
      }
    });
  }

  private async readPhoneState() {
    if (!Capacitor.isNativePlatform()) return;
    try {
      const info = await App.getInfo();
      this.version = `${info.version} (${info.build})`;
      this.blockedByPhone = (await PushNotifications.checkPermissions()).receive !== 'granted';
    } catch { /* only informative */ }
    this.cdr.detectChanges();
  }

  /** What the folded drop-downs say, so there is no need to open them to know. */
  get kindsSummary(): string {
    const on = this.kinds.filter(k => this.notifications?.[k.key]).length;
    if (on === this.kinds.length) return t('settings.allOn');
    return on === 0 ? t('settings.allOff') : t('settings.someOn', { on, total: this.kinds.length });
  }

  get mutesSummary(): string {
    const muted = (this.notifications?.groups ?? []).filter((g: any) => g.mute !== 'OFF').length;
    return t('settings.mutedGroups', { count: muted });
  }

  setKind(key: string, on: boolean) {
    if (!this.notifications || this.notifications[key] === on) return;
    const next = { ...this.notifications, [key]: on };
    this.notifications = next;
    this.saveNotifications(this.userService.saveNotificationSettings(next));
  }

  muteGroup(group: any, duration: string) {
    this.saveNotifications(this.userService.muteGroup(group.groupId, duration));
  }

  /** The chip that is lit. A temporary mute shows as the choice that fits what is left of it. */
  isChosen(group: any, value: string): boolean {
    if (group.mute !== 'TEMPORARY') return group.mute === value;
    return value === (group.minutesLeft > 8 * 60 ? 'WEEK' : 'HOURS_8');
  }

  muteLeft(group: any): string {
    if (group.mute === 'ALWAYS') return t('settings.muted');
    if (group.mute !== 'TEMPORARY') return '';
    const hours = Math.ceil(group.minutesLeft / 60);
    return hours > 24 ? t('settings.mutedDays', { count: Math.ceil(hours / 24) }) : t('settings.mutedHours', { count: hours });
  }

  /** The screen shows what the server has: if saving fails it is read again. */
  private saveNotifications(request: Observable<any>) {
    this.notificationsError = '';
    request.subscribe({
      next: (n) => { this.notifications = n; this.cdr.detectChanges(); },
      error: (err) => {
        const message = apiErrorMessage(err, t('common.couldNotSave'));
        this.userService.getNotificationSettings().subscribe({
          next: (n) => { this.notifications = n; this.notificationsError = message; this.cdr.detectChanges(); },
          error: () => { this.notificationsError = message; this.cdr.detectChanges(); }
        });
      }
    });
  }

  private loadInvites() {
    this.userService.getInvites().subscribe({
      next: (invites) => { this.invites = invites; this.cdr.detectChanges(); },
      error: (err) => {
        this.invitesError = apiErrorMessage(err, t('settings.invitesLoadFailed'));
        this.cdr.detectChanges();
      }
    });
  }

  createInvite() {
    this.creatingInvite = true;
    this.invitesError = '';
    this.userService.createInvite().subscribe({
      next: (invite) => {
        this.creatingInvite = false;
        this.invites = [invite, ...this.invites];
        this.copyInvite(invite);
      },
      error: (err) => {
        this.creatingInvite = false;
        this.invitesError = apiErrorMessage(err, t('settings.codeFailed'));
        this.cdr.detectChanges();
      }
    });
  }

  /** To paste it in a message to the friend. If the phone does not allow it, the code can be selected by hand. */
  async copyInvite(invite: any) {
    try {
      await navigator.clipboard.writeText(invite.code);
      this.copiedId = invite.id;
    } catch {
      this.copiedId = null;
    }
    this.cdr.detectChanges();
  }

  revokeInvite(invite: any) {
    this.invitesError = '';
    this.userService.revokeInvite(invite.id).subscribe({
      next: () => this.loadInvites(),
      error: (err) => {
        this.invitesError = apiErrorMessage(err, t('settings.revokeFailed'));
        this.loadInvites();
      }
    });
  }

  inviteState(invite: any): string {
    if (invite.status === 'ACTIVE') return t('settings.expiresIn', { count: invite.daysLeft });
    if (invite.status === 'USED') return t('settings.usedBy', { name: invite.usedBy });
    return t(invite.status === 'EXPIRED' ? 'settings.expired' : 'settings.revoked');
  }

  get invitesSummary(): string {
    const active = this.invites.filter(i => i.status === 'ACTIVE').length;
    return t('settings.pendingCodes', { count: active });
  }

  toggle(section: Section) {
    const opening = this.open !== section;
    this.reset();
    this.open = opening ? section : null;
    this.username = this.profile?.username ?? '';
    this.email = this.profile?.email ?? '';
  }

  private reset() {
    this.error = '';
    this.done = '';
    this.password = this.newPassword = this.repeatPassword = '';
  }

  saveUsername() {
    if (!this.username.trim()) { this.error = t('settings.writeName'); return; }
    this.send(this.userService.changeUsername(this.username.trim()), (p) => {
      this.profile = p;
      localStorage.setItem('username', p.username);
      this.finish(t('settings.nameChanged'));
    });
  }

  saveEmail() {
    if (!this.email.trim() || !this.password) { this.error = t('settings.fillBoth'); return; }
    this.send(this.userService.changeEmail(this.email.trim(), this.password), (session) => {
      this.authService.saveSession(session);   // the token carries the e-mail
      this.profile = { ...this.profile, email: session.email };
      this.finish(t('settings.emailChanged'));
    });
  }

  savePassword() {
    if (!this.password || !this.newPassword) { this.error = t('settings.fillAll'); return; }
    if (this.newPassword.length < 6) { this.error = t('forgot.tooShort', { min: 6 }); return; }
    if (this.newPassword !== this.repeatPassword) { this.error = t('settings.newMismatch'); return; }
    this.send(this.userService.changePassword(this.password, this.newPassword), () => this.finish(t('settings.passwordChanged')));
  }

  async deleteAccount() {
    if (!this.password) { this.error = t('settings.confirmWithPassword'); return; }
    const alert = await this.alertCtrl.create({
      header: t('settings.deleteAccount'),
      message: t('settings.deleteConfirm'),
      buttons: [
        { text: t('common.cancel'), role: 'cancel' },
        {
          text: t('settings.deleteShort'), role: 'destructive',
          handler: () => { this.send(this.userService.deleteAccount(this.password), () => this.authService.clearSession()); }
        },
      ],
    });
    await alert.present();
  }

  async logout() {
    const alert = await this.alertCtrl.create({
      header: t('settings.signOut'),
      message: t('settings.signOutConfirm'),
      buttons: [
        { text: t('common.cancel'), role: 'cancel' },
        { text: t('settings.signOut'), role: 'confirm', handler: () => { this.authService.logout(); } },
      ],
    });
    await alert.present();
  }

  private send(request: Observable<any>, then: (result: any) => void) {
    this.busy = true;
    this.error = '';
    this.done = '';
    this.cdr.detectChanges();
    request.subscribe({
      next: (result) => { this.busy = false; then(result); this.cdr.detectChanges(); },
      error: (err) => {
        this.busy = false;
        this.error = apiErrorMessage(err, t('common.couldNotSave'));
        this.cdr.detectChanges();
      }
    });
  }

  private finish(message: string) {
    this.reset();
    this.open = null;
    this.done = message;
  }
}
