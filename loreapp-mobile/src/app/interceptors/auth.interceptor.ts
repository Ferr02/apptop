import { ApplicationRef, Injectable, inject } from '@angular/core';
import { Router } from '@angular/router';
import { HttpRequest, HttpHandler, HttpEvent, HttpInterceptor, HttpErrorResponse, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { tap } from 'rxjs/operators';
import { currentLanguage } from '../i18n/i18n';

@Injectable()
export class AuthInterceptor implements HttpInterceptor {
  private appRef = inject(ApplicationRef);
  private router = inject(Router);

  intercept(request: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    request = request.clone({ setHeaders: { 'Accept-Language': currentLanguage } });
    const token = localStorage.getItem('token');
    if (token) {
      request = request.clone({
        setHeaders: { Authorization: `Bearer ${token}` }
      });
    }
    // The app runs zoneless and appRef.tick() skips unmarked views: force a full re-render
    // from the root once the subscriber has processed the response.
    const refresh = () => queueMicrotask(() =>
      this.appRef.components.forEach(c => {
        c.changeDetectorRef.markForCheck();
        c.changeDetectorRef.detectChanges();
      })
    );
    const url = request.url;
    return next.handle(request).pipe(tap({
      next: (event) => {
        // The server sends a new token when the session is half used up: keeping it keeps the user signed in.
        if (event instanceof HttpResponse) {
          const renewed = event.headers.get('X-Auth-Token');
          if (renewed && localStorage.getItem('token')) localStorage.setItem('token', renewed);
        }
        refresh();
      },
      error: (err) => {
        // The server answers 401/403 when the session token is missing or has expired.
        // Only the first request that fails with the current session counts: background polling goes on after it,
        // and without this it would keep throwing the user back to the login (e.g. out of the password recovery).
        const sessionExpired = !!token && localStorage.getItem('token') === token
          && err instanceof HttpErrorResponse
          && (err.status === 401 || err.status === 403)
          && !url.includes('/auth/');
        if (sessionExpired) {
          localStorage.clear();
          this.router.navigate(['/login'], { queryParams: { expired: 1 } });
        }
        refresh();
      }
    }));
  }
}
