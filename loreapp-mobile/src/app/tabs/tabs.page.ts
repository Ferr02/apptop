import { AfterViewInit, ChangeDetectionStrategy, Component, ComponentRef, ElementRef, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { Router } from '@angular/router';
import { IonTabs, ToastController } from '@ionic/angular/lazy';
import { VoteNoticeService } from '../services/vote-notice.service';
import { ChatUnreadService } from '../services/chat-unread.service';
import { PushService } from '../services/push.service';
import { CameraCaptureService } from '../services/camera-capture.service';
import { saveToGallery } from '../utils/gallery';
import { t } from '../i18n/i18n';
import { MemoriesService } from '../services/memories.service';

/** The three main views, in the order of the tab bar, and the element each one is drawn in. */
const TABS = ['tab1', 'group', 'tab3'];
const TAB_ELEMENTS = ['app-tab1', 'app-group', 'app-tab3'];
/** Finger travel before deciding whether the gesture is sideways (a swipe) or vertical (a scroll). */
const DECIDE_PX = 10;
/** Letting go changes the view past this part of the width, or with a quick flick. */
const COMMIT_RATIO = 0.35;
const FLICK_PX_PER_MS = 0.4;
const FLICK_MIN_PX = 30;
const SETTLE_MS = 220;
/** Gestures that start here belong to the control itself, not to the page. */
const OWN_GESTURE = 'input, textarea, select, ion-input, ion-textarea, ion-searchbar, ion-range, app-date-strip';
/** Anything open on top of the page: while it is there, swiping does not change the view. */
const OPEN_OVERLAY = '.modal-overlay, [data-back-close], '
  + ['ion-alert', 'ion-action-sheet', 'ion-popover', 'ion-modal'].map(tag => `${tag}:not(.overlay-hidden)`).join(', ');

interface Swipe {
  x: number;
  y: number;
  index: number;
  dragging: boolean;
  dx: number;
  lastX: number;
  lastTime: number;
  speed: number;
  page?: HTMLElement;
  side?: HTMLElement;
}

@Component({
  selector: 'app-tabs',
  templateUrl: 'tabs.page.html',
  styleUrls: ['tabs.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class TabsPage implements OnInit, AfterViewInit, OnDestroy {

  @ViewChild(IonTabs) private tabs?: IonTabs;
  private swipe: Swipe | null = null;
  /** True while a released page is still sliding into place: no new swipe until it ends. */
  private settling = false;
  private warmed = false;
  /** While the other main views are being created, the page area is not shown. */
  warming = false;

  constructor(public voteNotice: VoteNoticeService, private chatUnread: ChatUnreadService, private push: PushService,
              private router: Router, private host: ElementRef<HTMLElement>, private capture: CameraCaptureService,
              private memories: MemoriesService, private toasts: ToastController) {}

  /** Tapping the Memories icon while already there jumps to another moment. */
  onMemoriesTap() {
    if (this.router.url.startsWith('/tabs/memories')) this.memories.another();
  }

  /** Back from the camera: go to the Timeline, which opens the new event with this photo. */
  async onPhotoTaken(ev: Event) {
    const input = ev.target as HTMLInputElement;
    const photo = input.files?.[0];
    input.value = '';
    if (!photo) return;   // the camera was closed without taking anything
    // The copy for the phone, whether or not the event gets published. It does not hold up the form.
    saveToGallery(photo).catch(async (error) => {
      console.warn('Gallery save failed', error);
      const toast = await this.toasts.create({ message: t('tabs.cameraNotSaved'), duration: 4000, position: 'top' });
      await toast.present();
    });
    if (this.currentTab() !== 0) await this.router.navigate(['/tabs/tab1']);
    this.capture.send(photo);
  }

  // A sideways drag on a main view brings in the one next to it, following the finger: left for the next, right for the
  // previous. The listeners are added by hand because touchmove has to be able to stop the vertical scroll.
  ngAfterViewInit() {
    const el = this.host.nativeElement;
    el.addEventListener('touchstart', this.onTouchStart, { passive: true });
    el.addEventListener('touchmove', this.onTouchMove, { passive: false });
    el.addEventListener('touchend', this.onTouchEnd);
    el.addEventListener('touchcancel', this.onTouchCancel);
    // Once the first view has had time to appear.
    setTimeout(() => this.warmUp(), 500);
  }

  /** The position of the open main view, or -1 inside the pages opened from them (event, member, settings...). */
  private currentTab(): number {
    const url = this.router.url.split('?')[0].split('#')[0];
    return TABS.findIndex(tab => url === `/tabs/${tab}`);
  }

  private pageOf(index: number): HTMLElement | undefined {
    return this.host.nativeElement.querySelector<HTMLElement>(`ion-router-outlet > ${TAB_ELEMENTS[index]}`) ?? undefined;
  }

  // Ionic stops redrawing the pages that are not showing, so what one loaded while hidden has to be drawn before it slides in.
  // It has no public way to ask for that.
  private draw(page: HTMLElement) {
    const views: { element: HTMLElement; ref: ComponentRef<unknown> }[] = (this.tabs as any)?.outlet?.stackCtrl?.views ?? [];
    views.find(view => view.element === page)?.ref.changeDetectorRef.detectChanges();
  }

  /** Whether the touched element is inside something that scrolls sideways by itself. */
  private scrollsSideways(target: Element): boolean {
    for (let el: Element | null = target; el && el.tagName !== 'ION-ROUTER-OUTLET'; el = el.parentElement) {
      if (el.scrollWidth > el.clientWidth + 1 && /auto|scroll/.test(getComputedStyle(el).overflowX)) return true;
    }
    return false;
  }

  private onTouchStart = (ev: TouchEvent) => {
    if (this.settling) return;
    // A second finger (pinch zoom) cancels the swipe.
    if (ev.touches.length !== 1) { this.onTouchCancel(); return; }
    const target = ev.target as Element;
    const index = this.currentTab();
    if (index < 0 || this.warming || target.closest(OWN_GESTURE) || document.querySelector(OPEN_OVERLAY)
        || this.scrollsSideways(target)) {
      this.swipe = null;
      return;
    }
    const { clientX: x, clientY: y } = ev.touches[0];
    this.swipe = { x, y, index, dragging: false, dx: 0, lastX: x, lastTime: ev.timeStamp, speed: 0 };
  };

  private onTouchMove = (ev: TouchEvent) => {
    const swipe = this.swipe;
    if (!swipe) return;
    if (ev.touches.length !== 1) { this.onTouchCancel(); return; }
    const { clientX, clientY } = ev.touches[0];
    const dx = clientX - swipe.x;
    if (!swipe.dragging) {
      const dy = clientY - swipe.y;
      if (Math.abs(dx) < DECIDE_PX && Math.abs(dy) < DECIDE_PX) return;
      // Not clearly sideways, or the scroll has already started: it is not a swipe.
      if (Math.abs(dx) < 1.5 * Math.abs(dy) || !ev.cancelable) { this.swipe = null; return; }
      swipe.dragging = true;
      swipe.page = this.pageOf(swipe.index);
    }
    if (ev.cancelable) ev.preventDefault();
    if (ev.timeStamp > swipe.lastTime) swipe.speed = (clientX - swipe.lastX) / (ev.timeStamp - swipe.lastTime);
    swipe.lastX = clientX;
    swipe.lastTime = ev.timeStamp;

    const step = dx < 0 ? 1 : -1;
    const exists = !!TABS[swipe.index + step];
    const neighbour = exists ? this.pageOf(swipe.index + step) : undefined;
    if (neighbour !== swipe.side) {
      if (swipe.side) this.release(swipe.side, true);
      swipe.side = neighbour;
      neighbour?.classList.remove('ion-page-hidden');
      if (neighbour) this.draw(neighbour);
    }
    // At either end there is nothing to bring in, so the page stays still.
    swipe.dx = exists ? dx : 0;
    this.place(swipe, swipe.dx, step);
  };

  private onTouchEnd = (ev: TouchEvent) => {
    const swipe = this.swipe;
    this.swipe = null;
    if (!swipe?.dragging) return;
    const step = swipe.dx < 0 ? 1 : -1;
    const width = this.host.nativeElement.clientWidth;
    // A flick only counts if the finger was still moving, and in the same direction, when it left.
    const flick = ev.timeStamp - swipe.lastTime < 100 && swipe.speed * -step > FLICK_PX_PER_MS
      && Math.abs(swipe.dx) > FLICK_MIN_PX;
    this.settle(swipe, step, swipe.dx !== 0 && (flick || Math.abs(swipe.dx) > width * COMMIT_RATIO));
  };

  private onTouchCancel = () => {
    const swipe = this.swipe;
    this.swipe = null;
    if (swipe?.dragging) this.settle(swipe, swipe.dx < 0 ? 1 : -1, false);
  };

  private place(swipe: Swipe, dx: number, step: number) {
    const width = this.host.nativeElement.clientWidth;
    if (swipe.page) swipe.page.style.transform = `translateX(${dx}px)`;
    if (swipe.side) swipe.side.style.transform = `translateX(${dx + step * width}px)`;
  }

  /** Slides the pages to where they end up after letting go, and then changes the view if it has to. */
  private async settle(swipe: Swipe, step: number, change: boolean) {
    this.settling = true;
    for (const el of [swipe.page, swipe.side]) {
      if (el) el.style.transition = `transform ${SETTLE_MS}ms ease-out`;
    }
    this.place(swipe, change ? -step * this.host.nativeElement.clientWidth : 0, step);
    await wait(SETTLE_MS);
    try {
      if (change) {
        await this.tabs?.select(TABS[swipe.index + step]);
        // Ionic swaps which page is visible just after the navigation ends.
        await wait(80);
      }
    } finally {
      if (swipe.page) this.release(swipe.page, false);
      if (swipe.side) this.release(swipe.side, !change);
      this.settling = false;
    }
  }

  private release(el: HTMLElement, hide: boolean) {
    el.style.transform = '';
    el.style.transition = '';
    if (hide) el.classList.add('ion-page-hidden');
  }

  // A main view does not exist until it has been visited, and then there would be nothing to see next to the open one
  // while dragging. So the first time a main view shows, the other two are visited once and it comes back. If the app opened
  // on another page (a notification), it is done on the first change of tab.
  async warmUp() {
    const current = this.currentTab();
    if (this.warmed || current < 0) return;
    this.warmed = true;
    this.warming = true;
    try {
      for (const tab of [...TABS.filter((_, i) => i !== current), TABS[current]]) {
        await this.tabs?.select(tab);
        await wait(80);
      }
    } finally {
      this.warming = false;
    }
  }

  ngOnInit() { this.voteNotice.start(); this.chatUnread.start(); this.push.start(); }

  ngOnDestroy() {
    const el = this.host.nativeElement;
    el.removeEventListener('touchstart', this.onTouchStart);
    el.removeEventListener('touchmove', this.onTouchMove);
    el.removeEventListener('touchend', this.onTouchEnd);
    el.removeEventListener('touchcancel', this.onTouchCancel);
    this.voteNotice.stop();
    this.chatUnread.stop();
  }

}

function wait(ms: number): Promise<void> {
  return new Promise(resolve => setTimeout(resolve, ms));
}
