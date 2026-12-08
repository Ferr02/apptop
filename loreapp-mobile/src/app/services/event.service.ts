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

  /** Development: an administrator sends the plan reminders now. {@code stage}: first, second or both. */
  testReminders(eventId: number, stage: 'first' | 'second' | 'both') {
    return this.http.post<{ firstSentTo: number; secondSentTo: number }>(
      `${environment.apiUrl}/events/${eventId}/test-reminders`, { stage });
  }

  /** Marks (going) or unmarks the viewer as a participant; only until the day of the event. */
  setAttendance(eventId: number, going: boolean) {
    return this.http.put<any>(`${environment.apiUrl}/events/${eventId}/attendance`, { going });
  }

  /** Sets the event's song: only its creator, and only during the first 48 hours. */
  setMusic(eventId: number, trackId: number) {
    return this.http.put<any>(`${environment.apiUrl}/events/${eventId}/music`, { trackId });
  }

  getComments(eventId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/events/${eventId}/comments`);
  }

  addComment(eventId: number, content: string) {
    return this.http.post<any>(`${environment.apiUrl}/events/${eventId}/comments`, { content });
  }

  /** Title, description, date and participants: only the event's creator or the group's administrator. */
  updateEvent(eventId: number, changes: { title: string; description: string; eventDate: string; participantIds: number[] }) {
    return this.http.put<any>(`${environment.apiUrl}/events/${eventId}`, changes);
  }

  deleteEvent(eventId: number) {
    return this.http.delete<void>(`${environment.apiUrl}/events/${eventId}`);
  }

  /** An event or photo comment: only its author or the group's administrator. */
  deleteComment(commentId: number) {
    return this.http.delete<void>(`${environment.apiUrl}/comments/${commentId}`);
  }

  getMedia(eventId: number) {
    return this.http.get<any[]>(`${environment.apiUrl}/events/${eventId}/media`);
  }

  uploadMedia(eventId: number, photos: Blob[]) {
    const form = new FormData();
    photos.forEach((photo, i) => form.append('files', photo, `foto-${i + 1}.jpg`));
    return this.http.post<any[]>(`${environment.apiUrl}/events/${eventId}/media`, form);
  }

  /** The level of the viewer's heart on a photo: 1 to 5, or 0 to take it off. Returns my hearts, the photo's total and the event's. */
  setHearts(mediaId: number, hearts: number) {
    return this.http.put<{ myHearts: number; totalHearts: number; eventHearts: number }>(
      `${environment.apiUrl}/media/${mediaId}/hearts`, { hearts });
  }

  /** Marks (or unmarks) a photo as the group photo: everybody in the group appears in it. */
  setGroupPhoto(mediaId: number, groupPhoto: boolean) {
    return this.http.put<any>(`${environment.apiUrl}/media/${mediaId}/group-photo`, { groupPhoto });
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
