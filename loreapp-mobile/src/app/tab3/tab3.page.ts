import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { AuthService } from '../services/auth.service';
import { GroupService } from '../services/group.service';
import { UserService } from '../services/user.service';
import { VoteNoticeService } from '../services/vote-notice.service';
import { apiErrorMessage } from '../utils/errors';
import { resizeToJpeg } from '../utils/image';
import { environment } from '../../environments/environment';

@Component({
  selector: 'app-tab3',
  templateUrl: 'tab3.page.html',
  styleUrls: ['tab3.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class Tab3Page implements OnInit {
  profile: any = null;
  nicknameGroups: any[] = [];   // your nicknames by group: you can read them, not change them
  editing = false;
  viewingPhoto = false;
  uploadingPhoto = false;
  photoError = '';
  editDescription = '';
  voteError = '';

  constructor(
    private http: HttpClient,
    private authService: AuthService,
    private groupService: GroupService,
    private userService: UserService,
    private cdr: ChangeDetectorRef,
    public voteNotice: VoteNoticeService
  ) {}

  ngOnInit() {}

  ionViewWillEnter() {
    this.loadProfile();
    this.voteNotice.refresh();
    this.groupService.getMyNicknames().subscribe({
      next: (groups) => { this.nicknameGroups = groups; }
    });
  }

  loadProfile() {
    this.http.get<any>(`${environment.apiUrl}/users/me`).subscribe({
      next: (p) => { this.profile = p; }
    });
  }

  async onPhotoChosen(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;

    this.uploadingPhoto = true;
    this.photoError = '';
    this.cdr.detectChanges();
    try {
      const photo = await resizeToJpeg(file, 800, 0.85);
      this.userService.uploadMyPhoto(photo).subscribe({
        next: (p) => {
          this.profile = p;
          this.uploadingPhoto = false;
        },
        error: (err) => {
          this.photoError = apiErrorMessage(err, 'No s\'ha pogut canviar la foto');
          this.uploadingPhoto = false;
        }
      });
    } catch (e: any) {
      this.photoError = e?.message || 'No s\'ha pogut preparar la foto';
      this.uploadingPhoto = false;
      this.cdr.detectChanges();
    }
  }

  startEdit() {
    this.editDescription = this.profile?.description || '';
    this.editing = true;
  }

  saveProfile() {
    this.http.put<any>(`${environment.apiUrl}/users/me`, { description: this.editDescription }).subscribe({
      next: (p) => {
        this.profile = p;
        this.editing = false;
      }
    });
  }

  vote(v: any, inFavor: boolean) {
    this.voteError = '';
    this.voteNotice.cast(v, inFavor, (err) => {
      this.voteError = apiErrorMessage(err, 'No s\'ha pogut votar');
    });
  }

  logout() {
    this.authService.logout();
  }
}
