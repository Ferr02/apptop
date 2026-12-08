import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { Router } from '@angular/router';
import { EventService } from '../../services/event.service';
import { MemoriesService } from '../../services/memories.service';
import { SelectedGroupService } from '../../services/selected-group.service';
import { EventViewerComponent } from '../../viewer/event-viewer.component';
import { apiErrorMessage } from '../../utils/errors';
import { t } from '../../i18n/i18n';

/** The photo viewer, opened on a random moment of the group's timeline. */
@Component({
  selector: 'app-memories',
  templateUrl: 'memories.page.html',
  styleUrls: ['memories.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class MemoriesPage implements OnInit, OnDestroy {
  @ViewChild(EventViewerComponent) private viewer?: EventViewerComponent;

  events: any[] = [];
  startId: number | null = null;
  loading = false;
  error = '';

  private groupId: number | null = null;
  /** The person went to look at the event: on the way back they carry on where they were. */
  private keep = false;
  private sub?: { unsubscribe(): void };

  constructor(
    private eventService: EventService,
    private memories: MemoriesService,
    private groups: SelectedGroupService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit() {
    this.sub = this.memories.another$.subscribe(() => this.jump());
  }

  ngOnDestroy() {
    this.sub?.unsubscribe();
  }

  ionViewWillEnter() {
    if (this.keep && !this.memories.stale && this.startId !== null && this.groups.selected?.id === this.groupId) {
      this.keep = false;
      this.viewer?.resume();
      return;
    }
    this.keep = false;
    this.jump();
  }

  ionViewWillLeave() {
    this.viewer?.pause();
  }

  /** Loads the events again and starts at another random one. */
  jump() {
    if (this.loading) return;
    this.loading = true;
    this.memories.stale = false;
    this.error = '';
    this.startId = null;   // takes the viewer away: the new one starts afresh
    this.cdr.detectChanges();
    this.groups.refresh(() => {
      const group = this.groups.selected;
      if (!group) { this.finish(null); return; }
      this.groupId = group.id;
      this.eventService.getTimeline(group.id).subscribe({
        next: (events) => {
          this.events = events;
          this.finish(this.memories.pick(events)?.id ?? null);
        },
        error: (err) => {
          this.error = apiErrorMessage(err, t('viewer.loadFailed'));
          this.finish(null);
        }
      });
    });
  }

  private finish(id: number | null) {
    this.loading = false;
    this.startId = id;
    this.cdr.detectChanges();
  }

  openEvent(id: number) {
    this.keep = true;
    this.router.navigate(['/tabs/event', id]);
  }
}
