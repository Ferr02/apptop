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
  readonly kinds = [
    { key: 'chat', label: 'Missatges del xat' },
    { key: 'plans', label: 'Recordatoris de plans' },
    { key: 'groupPhoto', label: 'Foto de grup (al desembre)' },
  ];
  readonly muteChoices = [
    { value: 'OFF', label: 'No' },
    { value: 'HOURS_8', label: '8 hores' },
    { value: 'WEEK', label: '1 setmana' },
    { value: 'ALWAYS', label: 'Sempre' },
  ];

  constructor(
    private authService: AuthService,
    private userService: UserService,
    private alertCtrl: AlertController,
    private cdr: ChangeDetectorRef,
    route: ActivatedRoute
  ) {
    this.section = route.snapshot.data['section'] ?? null;
    this.title = this.section === 'notifications' ? 'Notificacions' : this.section === 'account' ? 'Compte' : 'Opcions avançades';
  }

  ionViewWillEnter() {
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

  ionViewWillLeave() { this.reset(); }   // no passwords left behind

  private loadNotifications() {
    this.notificationsError = '';
    this.userService.getNotificationSettings().subscribe({
      next: (n) => { this.notifications = n; this.cdr.detectChanges(); },
      error: (err) => {
        this.notificationsError = apiErrorMessage(err, 'No s\'han pogut carregar les notificacions');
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
    if (on === this.kinds.length) return 'Totes activades';
    return on === 0 ? 'Totes desactivades' : `${on} de ${this.kinds.length} activades`;
  }

  get mutesSummary(): string {
    const muted = (this.notifications?.groups ?? []).filter((g: any) => g.mute !== 'OFF').length;
    if (muted === 0) return 'Cap grup silenciat';
    return muted === 1 ? '1 grup silenciat' : `${muted} grups silenciats`;
  }

  setKind(key: string, on: boolean) {
    if (!this.notifications || this.notifications[key] === on) return;
    const next = { ...this.notifications, [key]: on };
    this.notifications = next;
    this.saveNotifications(this.userService.saveNotificationSettings(next.chat, next.plans, next.groupPhoto));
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
    if (group.mute === 'ALWAYS') return 'Silenciat';
    if (group.mute !== 'TEMPORARY') return '';
    const hours = Math.ceil(group.minutesLeft / 60);
    return hours > 24 ? `Silenciat, queden ${Math.ceil(hours / 24)} dies` : `Silenciat, queden ${hours} h`;
  }

  /** The screen shows what the server has: if saving fails it is read again. */
  private saveNotifications(request: Observable<any>) {
    this.notificationsError = '';
    request.subscribe({
      next: (n) => { this.notifications = n; this.cdr.detectChanges(); },
      error: (err) => {
        const message = apiErrorMessage(err, 'No s\'ha pogut guardar');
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
        this.invitesError = apiErrorMessage(err, 'No s\'han pogut carregar les invitacions');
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
        this.invitesError = apiErrorMessage(err, 'No s\'ha pogut crear el codi');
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
        this.invitesError = apiErrorMessage(err, 'No s\'ha pogut anul·lar');
        this.loadInvites();
      }
    });
  }

  inviteState(invite: any): string {
    if (invite.status === 'ACTIVE') return invite.daysLeft === 1 ? 'Caduca hui o demà' : `Caduca en ${invite.daysLeft} dies`;
    if (invite.status === 'USED') return `Usat per ${invite.usedBy}`;
    return invite.status === 'EXPIRED' ? 'Caducat' : 'Anul·lat';
  }

  get invitesSummary(): string {
    const active = this.invites.filter(i => i.status === 'ACTIVE').length;
    if (active === 0) return 'Cap codi pendent';
    return active === 1 ? '1 codi pendent' : `${active} codis pendents`;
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
    if (!this.username.trim()) { this.error = 'Escriu un nom'; return; }
    this.send(this.userService.changeUsername(this.username.trim()), (p) => {
      this.profile = p;
      localStorage.setItem('username', p.username);
      this.finish('Nom canviat');
    });
  }

  saveEmail() {
    if (!this.email.trim() || !this.password) { this.error = 'Omple els dos camps'; return; }
    this.send(this.userService.changeEmail(this.email.trim(), this.password), (session) => {
      this.authService.saveSession(session);   // the token carries the e-mail
      this.profile = { ...this.profile, email: session.email };
      this.finish('Correu canviat');
    });
  }

  savePassword() {
    if (!this.password || !this.newPassword) { this.error = 'Omple tots els camps'; return; }
    if (this.newPassword.length < 6) { this.error = 'La contrasenya ha de tindre almenys 6 caràcters'; return; }
    if (this.newPassword !== this.repeatPassword) { this.error = 'Les dues contrasenyes noves no coincideixen'; return; }
    this.send(this.userService.changePassword(this.password, this.newPassword), () => this.finish('Contrasenya canviada'));
  }

  async deleteAccount() {
    if (!this.password) { this.error = 'Escriu la contrasenya per a confirmar'; return; }
    const alert = await this.alertCtrl.create({
      header: 'Borrar el compte',
      message: 'No es pot desfer. Segur que vols borrar el compte?',
      buttons: [
        { text: 'Cancel·lar', role: 'cancel' },
        {
          text: 'Borrar', role: 'destructive',
          handler: () => { this.send(this.userService.deleteAccount(this.password), () => this.authService.clearSession()); }
        },
      ],
    });
    await alert.present();
  }

  async logout() {
    const alert = await this.alertCtrl.create({
      header: 'Tancar sessió',
      message: 'Segur que vols tancar la sessió?',
      buttons: [
        { text: 'Cancel·lar', role: 'cancel' },
        { text: 'Tancar sessió', role: 'confirm', handler: () => { this.authService.logout(); } },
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
        this.error = apiErrorMessage(err, 'No s\'ha pogut guardar');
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
