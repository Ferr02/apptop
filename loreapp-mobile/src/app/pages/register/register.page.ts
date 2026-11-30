import { ChangeDetectionStrategy, Component } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { environment } from '../../../environments/environment';
import { t } from '../../i18n/i18n';

@Component({
  selector: 'app-register',
  templateUrl: 'register.page.html',
  styleUrls: ['register.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager
})
export class RegisterPage {
  username = '';
  email = '';
  password = '';
  inviteCode = '';
  readonly inviteRequired = environment.inviteRequired;
  error = '';
  loading = false;

  constructor(private authService: AuthService, private router: Router) {}

  register() {
    this.error = '';
    if (this.inviteRequired && !this.inviteCode.trim()) { this.error = t('register.writeCode'); return; }
    this.loading = true;
    this.authService.register(this.username, this.email, this.password, this.inviteCode).subscribe({
      next: () => {
        this.loading = false;
        this.router.navigate(['/tabs/tab1']);
      },
      error: (err) => {
        this.loading = false;
        this.error = err.error?.message || t('register.failed');
      }
    });
  }

  goToLogin() {
    this.router.navigate(['/login']);
  }
}
