import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { tap } from 'rxjs/operators';
import { environment } from '../../environments/environment';
import { SelectedGroupService } from './selected-group.service';
import { PushService } from './push.service';

@Injectable({ providedIn: 'root' })
export class AuthService {

  constructor(
    private http: HttpClient,
    private router: Router,
    private selectedGroups: SelectedGroupService,
    private push: PushService
  ) {}

  register(username: string, email: string, password: string, inviteCode: string) {
    return this.http.post<any>(`${environment.apiUrl}/auth/register`, { username, email, password, inviteCode }).pipe(
      tap(res => this.saveSession(res))
    );
  }

  login(email: string, password: string) {
    return this.http.post<any>(`${environment.apiUrl}/auth/login`, { email, password }).pipe(
      tap(res => this.saveSession(res))
    );
  }

  forgotPassword(email: string) {
    return this.http.post<void>(`${environment.apiUrl}/auth/forgot-password`, { email });
  }

  resetPassword(email: string, code: string, newPassword: string) {
    return this.http.post<void>(`${environment.apiUrl}/auth/reset-password`, { email, code, newPassword });
  }

  saveSession(res: any) {
    localStorage.setItem('token', res.token);
    localStorage.setItem('userId', res.userId);
    localStorage.setItem('username', res.username);
  }

  logout() {
    this.push.forgetThisDevice();   // while the session still exists
    this.clearSession();
  }

  /** Forgets the session on this phone without telling the server (the account has just been deleted). */
  clearSession() {
    localStorage.clear();
    this.selectedGroups.reset();
    this.router.navigate(['/login']);
  }

  getUsername(): string {
    return localStorage.getItem('username') || '';
  }

  getUserId(): number {
    return Number(localStorage.getItem('userId'));
  }

  isLoggedIn(): boolean {
    return !!localStorage.getItem('token');
  }
}
