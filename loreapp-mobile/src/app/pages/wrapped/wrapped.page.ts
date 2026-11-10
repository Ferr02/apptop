import { ChangeDetectionStrategy, ChangeDetectorRef, Component } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { GroupService } from '../../services/group.service';
import { apiErrorMessage } from '../../utils/errors';

/**
 * The year of the group in numbers. The server calculates it again every time the page is opened, so a change
 * in the data shows up on the next visit. Whatever list of categories arrives is drawn as it comes.
 */
@Component({
  selector: 'app-wrapped',
  templateUrl: 'wrapped.page.html',
  styleUrls: ['wrapped.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class WrappedPage {
  year = new Date().getFullYear();
  data: any = null;
  loading = false;
  loadError = '';

  private groupId = 0;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private groupService: GroupService,
    private cdr: ChangeDetectorRef
  ) {}

  get isEmpty(): boolean {
    return !!this.data && this.data.totals.length === 0 && this.data.categories.length === 0;
  }

  ionViewWillEnter() {
    this.groupId = Number(this.route.snapshot.paramMap.get('groupId'));
    this.load();
  }

  changeYear(delta: number) {
    this.year += delta;
    this.load();
  }

  load() {
    this.loading = true;
    this.loadError = '';
    const year = this.year;
    this.groupService.getWrapped(this.groupId, year).subscribe({
      next: (data) => {
        if (year !== this.year) return;   // another year was chosen meanwhile
        this.data = data;
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.loadError = apiErrorMessage(err, 'No s\'ha pogut carregar el wrapped');
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }

  openEvent(winner: any) {
    if (winner.eventId) this.router.navigate(['/tabs/event', winner.eventId]);
  }
}
