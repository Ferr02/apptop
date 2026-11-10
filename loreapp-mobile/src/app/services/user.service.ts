import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class UserService {

  constructor(private http: HttpClient) {}

  getMe() {
    return this.http.get<any>(`${environment.apiUrl}/users/me`);
  }

  uploadMyPhoto(photo: Blob) {
    const form = new FormData();
    form.append('file', photo, 'perfil.jpg');
    return this.http.post<any>(`${environment.apiUrl}/users/me/photo`, form);
  }
}
