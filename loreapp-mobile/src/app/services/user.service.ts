import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class UserService {

  constructor(private http: HttpClient) {}

  getMe() {
    return this.http.get<any>(`${environment.apiUrl}/users/me`);
  }

  changeUsername(username: string) {
    return this.http.put<any>(`${environment.apiUrl}/users/me/username`, { username });
  }

  changeEmail(email: string, password: string) {
    return this.http.put<any>(`${environment.apiUrl}/users/me/email`, { email, password });
  }

  changePassword(currentPassword: string, newPassword: string) {
    return this.http.put<void>(`${environment.apiUrl}/users/me/password`, { currentPassword, newPassword });
  }

  deleteAccount(password: string) {
    return this.http.post<void>(`${environment.apiUrl}/users/me/delete`, { password });
  }

  getNotificationSettings() {
    return this.http.get<any>(`${environment.apiUrl}/users/me/notifications`);
  }

  saveNotificationSettings({ chat, plans, groupPhoto, activity }: { chat: boolean; plans: boolean; groupPhoto: boolean; activity: boolean }) {
    return this.http.put<any>(`${environment.apiUrl}/users/me/notifications`, { chat, plans, groupPhoto, activity });
  }

  muteGroup(groupId: number, duration: string) {
    return this.http.put<any>(`${environment.apiUrl}/users/me/notifications/groups/${groupId}`, { duration });
  }

  getInviteAccess() {
    return this.http.get<{ canInvite: boolean }>(`${environment.apiUrl}/invites/access`);
  }

  getInvites() {
    return this.http.get<any[]>(`${environment.apiUrl}/invites`);
  }

  createInvite() {
    return this.http.post<any>(`${environment.apiUrl}/invites`, {});
  }

  revokeInvite(id: number) {
    return this.http.delete<void>(`${environment.apiUrl}/invites/${id}`);
  }

  uploadMyPhoto(photo: Blob) {
    const form = new FormData();
    form.append('file', photo, 'perfil.jpg');
    return this.http.post<any>(`${environment.apiUrl}/users/me/photo`, form);
  }
}
