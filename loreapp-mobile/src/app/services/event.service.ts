import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class EventService {

  constructor(private http: HttpClient) {}

  getTimeline(groupId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/groups/${groupId}/events`);
  }

  createEvent(groupId: number, event: any) {
    return this.http.post<any>(`${environment.apiUrl}/groups/${groupId}/events`, event);
  }

  getEvent(eventId: number) {
    return this.http.get<any>(`${environment.apiUrl}/events/${eventId}`);
  }

  getComments(eventId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/events/${eventId}/comments`);
  }

  addComment(eventId: number, content: string) {
    return this.http.post<any>(`${environment.apiUrl}/events/${eventId}/comments`, { content });
  }

  getMedia(eventId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/events/${eventId}/media`);
  }

  uploadMedia(eventId: number, photos: Blob[]) {
    const form = new FormData();
    photos.forEach((photo, i) => form.append('files', photo, `foto-${i + 1}.jpg`));
    return this.http.post<any[]>(`${environment.apiUrl}/events/${eventId}/media`, form);
  }

  deleteMedia(mediaId: number) {
    return this.http.delete<void>(`${environment.apiUrl}/media/${mediaId}`);
  }

  getMediaComments(mediaId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/media/${mediaId}/comments`);
  }

  addMediaComment(mediaId: number, content: string) {
    return this.http.post<any>(`${environment.apiUrl}/media/${mediaId}/comments`, { content });
  }
}
