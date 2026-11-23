import { ChangeDetectionStrategy, Component, NgZone, OnDestroy } from '@angular/core';
import { Router } from '@angular/router';
import { NavController } from '@ionic/angular';
import { ViewModeService } from './services/view-mode.service';
import { App } from '@capacitor/app';
import type { PluginListenerHandle } from '@capacitor/core';

/** The three main pages (the tab bar). Back from any of them goes to the Timeline; from the Timeline it leaves the app. */
const TAB_ROOTS = ['/tabs/tab1', '/tabs/group', '/tabs/tab3'];
/** Pages with nothing behind them: back leaves the app. */
const EXIT_ROUTES = ['/login'];

@Component({
  selector: 'app-root',
  templateUrl: 'app.component.html',
  styleUrls: ['app.component.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class AppComponent implements OnDestroy {
  private backHandle?: Promise<PluginListenerHandle>;

  constructor(
    private router: Router,
    private nav: NavController,
    private zone: NgZone,
    private viewMode: ViewModeService
  ) {
    // The Android back button and the back gesture (swipe from the edge of the screen). Capacitor only tells the page
    // that it happened; going back is up to the app.
    this.backHandle = App.addListener('backButton', () => this.zone.run(() => this.goBack()));
  }

  ngOnDestroy() {
    this.backHandle?.then(h => h.remove());
  }

  private async goBack() {
    // 1. Whatever is open on top of the page closes first.
    if (this.viewMode.exit()) return;   // visualization mode of the Timeline
    const ionic = Array.from(document.querySelectorAll<any>('ion-alert, ion-action-sheet, ion-popover, ion-modal'))
      .filter(el => el.classList.contains('overlay-hidden') === false && typeof el.dismiss === 'function');
    if (ionic.length) {
      await ionic[ionic.length - 1].dismiss();
      return;
    }
    // The app's own forms (create event, invite...) and the group menu are plain overlays that close when their background is
    // tapped: the back button taps it.
    const overlays = document.querySelectorAll<HTMLElement>('.modal-overlay, [data-back-close]');
    if (overlays.length) {
      overlays[overlays.length - 1].click();
      return;
    }

    // 2. Then the page.
    const url = this.router.url.split('?')[0].split('#')[0];
    if (TAB_ROOTS.includes(url)) {
      if (url === '/tabs/tab1') App.exitApp();
      else this.nav.navigateRoot('/tabs/tab1', { animated: false });
    } else if (EXIT_ROUTES.includes(url)) {
      App.exitApp();
    } else if (window.history.length > 1) {
      this.nav.back();   // event, member, chat, wrapped, register...: one step back
    } else {
      this.nav.navigateRoot('/tabs/tab1', { animated: false });
    }
  }
}
