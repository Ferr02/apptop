import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class GroupService {

  constructor(private http: HttpClient) {}

  getMyGroups() {
    return this.http.get<any[]>(`${environment.apiUrl}/groups`);
  }

  searchGroups(name: string) {
    return this.http.get<any[]>(`${environment.apiUrl}/groups/search`, { params: { name } });
  }

  requestJoin(groupId: number) {
    return this.http.post<void>(`${environment.apiUrl}/groups/${groupId}/join-requests`, {});
  }

  cancelJoin(groupId: number) {
    return this.http.delete<void>(`${environment.apiUrl}/groups/${groupId}/join-requests`);
  }

  getJoinRequests(groupId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/groups/${groupId}/join-requests`);
  }

  acceptJoin(requestId: number) {
    return this.http.post<void>(`${environment.apiUrl}/join-requests/${requestId}/accept`, {});
  }

  rejectJoin(requestId: number) {
    return this.http.post<void>(`${environment.apiUrl}/join-requests/${requestId}/reject`, {});
  }

  searchUsers(name: string) {
    return this.http.get<any[]>(`${environment.apiUrl}/users`, { params: { search: name } });
  }

  uploadGroupPhoto(groupId: number, photo: Blob) {
    const form = new FormData();
    form.append('file', photo, 'grup.jpg');
    return this.http.post<any>(`${environment.apiUrl}/groups/${groupId}/photo`, form);
  }

  createGroup(name: string, description: string) {
    return this.http.post<any>(`${environment.apiUrl}/groups`, { name, description });
  }

  getGroup(id: number) {
    return this.http.get<any>(`${environment.apiUrl}/groups/${id}`);
  }

  getMembers(groupId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/groups/${groupId}/members`);
  }

  getMemberProfile(groupId: number, userId: number) {
    return this.http.get<any>(`${environment.apiUrl}/groups/${groupId}/members/${userId}`);
  }

  addNickname(groupId: number, userId: number, text: string) {
    return this.http.post<any>(`${environment.apiUrl}/groups/${groupId}/members/${userId}/nicknames`, { text });
  }

  deleteNickname(nicknameId: number) {
    return this.http.delete<void>(`${environment.apiUrl}/nicknames/${nicknameId}`);
  }

  /** Open votes to show a nickname instead of a name (never the ones about me). */
  getNicknameVotes(groupId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/groups/${groupId}/nickname-votes`);
  }

  /** Votes waiting for my answer in all my groups. */
  getMyPendingVotes() {
    return this.http.get<any[]>(`${environment.apiUrl}/users/me/nickname-votes`);
  }

  proposeNicknameVote(groupId: number, nicknameId: number) {
    return this.http.post<any>(`${environment.apiUrl}/groups/${groupId}/nickname-votes`, { nicknameId });
  }

  castNicknameBallot(voteId: number, inFavor: boolean) {
    return this.http.post<any>(`${environment.apiUrl}/nickname-votes/${voteId}/ballot`, { inFavor });
  }

  getMyNicknames() {
    return this.http.get<any[]>(`${environment.apiUrl}/users/me/nicknames`);
  }

  getWrapped(groupId: number, year: number) {
    return this.http.get<any>(`${environment.apiUrl}/groups/${groupId}/wrapped`, { params: { year } });
  }

  getMessages(groupId: number, opts: { after?: number; before?: number } = {}) {
    const params: any = {};
    if (opts.after != null) params.after = opts.after;
    if (opts.before != null) params.before = opts.before;
    return this.http.get<any[]>(`${environment.apiUrl}/groups/${groupId}/messages`, { params });
  }

  sendMessage(groupId: number, content: string) {
    return this.http.post<any>(`${environment.apiUrl}/groups/${groupId}/messages`, { content });
  }

  getAdoptees(groupId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/groups/${groupId}/adoptees`);
  }

  adopt(groupId: number, name: string, description: string, photo: Blob | null) {
    const form = new FormData();
    form.append('name', name);
    if (description) form.append('description', description);
    if (photo) form.append('file', photo, 'adoptat.jpg');
    return this.http.post<any>(`${environment.apiUrl}/groups/${groupId}/adoptees`, form);
  }

  /** Adoption proposals of the group that are still being voted. */
  getAdopteeVotes(groupId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/groups/${groupId}/adoptee-votes`);
  }

  castAdopteeBallot(voteId: number, inFavor: boolean) {
    return this.http.post<any>(`${environment.apiUrl}/adoptee-votes/${voteId}/ballot`, { inFavor });
  }

  /** Adoption votes waiting for my answer in all my groups. */
  getMyPendingAdopteeVotes() {
    return this.http.get<any[]>(`${environment.apiUrl}/users/me/adoptee-votes`);
  }

  adopteeAction(adopteeId: number, type: 'SIGHTING' | 'INTERACTION' | 'MASTERCLASS') {
    return this.http.post<any>(`${environment.apiUrl}/adoptees/${adopteeId}/actions`, { type });
  }

  /** The logged user leaves the group. */
  leaveGroup(groupId: number) {
    return this.http.delete<void>(`${environment.apiUrl}/groups/${groupId}/members/me`);
  }

  inviteMember(groupId: number, username: string) {
    return this.http.post<any>(`${environment.apiUrl}/groups/${groupId}/invite`, { username });
  }
}
