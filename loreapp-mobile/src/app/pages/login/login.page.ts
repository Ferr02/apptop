import { ChangeDetectionStrategy, Component } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from '../../services/auth.service';

@Component({
  selector: 'app-login',
  templateUrl: 'login.page.html',
  styleUrls: ['login.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager
})
export class LoginPage {
  email = '';
  password = '';
  error = '';
  info = '';
  loading = false;

  constructor(private authService: AuthService, private router: Router, private route: ActivatedRoute) {}

  // Coming back from "forgot password": say it worked and keep the e-mail so only the new password is typed.
  ionViewWillEnter() {
    const params = this.route.snapshot.queryParamMap;
    if (params.get('expired')) {
      this.error = 'La sessió ha caducat. Torna a entrar.';
    }
    if (params.get('reset')) {
      this.info = 'Contrasenya canviada. Ja pots entrar.';
      this.email = params.get('email') || this.email;
      this.password = '';
    }
  }

  goToForgot() {
    this.router.navigate(['/forgot-password'], { queryParams: this.email.trim() ? { email: this.email.trim() } : {} });
  }

  login() {
    this.error = '';
    this.info = '';
    this.loading = true;
    this.authService.login(this.email, this.password).subscribe({
      next: () => {
        this.loading = false;
        this.router.navigate(['/tabs/tab1']);
      },
      error: (err) => {
        this.loading = false;
        this.error = 'Email o contrasenya incorrectes';
      }
    });
  }

  goToRegister() {
    this.router.navigate(['/register']);
  }
}
