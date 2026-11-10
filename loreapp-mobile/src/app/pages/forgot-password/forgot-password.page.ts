import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnDestroy } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { apiErrorMessage } from '../../utils/errors';

const MIN_PASSWORD_LENGTH = 6;
// The server ignores a second request made sooner than this, so the button waits too.
const RESEND_SECONDS = 60;

/** Forgotten password: first the e-mail, then the code that arrives and the new password. */
@Component({
  selector: 'app-forgot-password',
  templateUrl: 'forgot-password.page.html',
  styleUrls: ['forgot-password.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager
})
export class ForgotPasswordPage implements OnDestroy {
  step: 'email' | 'code' = 'email';
  email = '';
  code = '';
  password = '';
  repeat = '';
  error = '';
  loading = false;
  resendIn = 0;

  private timer: any = null;

  constructor(
    private auth: AuthService,
    private router: Router,
    private route: ActivatedRoute,
    private cdr: ChangeDetectorRef
  ) {}

  ionViewWillEnter() {
    this.email = this.route.snapshot.queryParamMap.get('email') || this.email;
  }

  ngOnDestroy() {
    this.stopTimer();
  }

  sendCode() {
    const email = this.email.trim();
    if (!email || this.loading) return;
    this.error = '';
    this.loading = true;
    this.auth.forgotPassword(email).subscribe({
      next: () => {
        this.loading = false;
        this.step = 'code';
        this.startTimer();
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.loading = false;
        this.error = apiErrorMessage(err, 'No s\'ha pogut enviar el codi');
        this.cdr.detectChanges();
      }
    });
  }

  resend() {
    if (this.resendIn > 0 || this.loading) return;
    this.sendCode();
  }

  changePassword() {
    if (this.loading) return;
    if (!/^\d{6}$/.test(this.code.trim())) {
      this.error = 'El codi té 6 xifres';
      return;
    }
    if (this.password.length < MIN_PASSWORD_LENGTH) {
      this.error = `La contrasenya ha de tindre almenys ${MIN_PASSWORD_LENGTH} caràcters`;
      return;
    }
    if (this.password !== this.repeat) {
      this.error = 'Les contrasenyes no coincideixen';
      return;
    }
    this.error = '';
    this.loading = true;
    this.auth.resetPassword(this.email.trim(), this.code.trim(), this.password).subscribe({
      next: () => {
        this.loading = false;
        this.router.navigate(['/login'], { queryParams: { reset: 1, email: this.email.trim() } });
      },
      error: (err) => {
        this.loading = false;
        this.error = apiErrorMessage(err, 'No s\'ha pogut canviar la contrasenya');
        this.cdr.detectChanges();
      }
    });
  }

  backToEmail() {
    this.step = 'email';
    this.code = '';
    this.error = '';
    this.stopTimer();
  }

  goToLogin() {
    this.router.navigate(['/login']);
  }

  private startTimer() {
    this.stopTimer();
    this.resendIn = RESEND_SECONDS;
    this.timer = setInterval(() => {
      this.resendIn--;
      if (this.resendIn <= 0) this.stopTimer();
      this.cdr.detectChanges();
    }, 1000);
  }

  private stopTimer() {
    if (this.timer) clearInterval(this.timer);
    this.timer = null;
    if (this.resendIn < 0) this.resendIn = 0;
  }
}
